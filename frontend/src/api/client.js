import axios from "axios";

export const REFRESH_KEY = "upbunify_refresh_token";
// Fired when the server refuses the refresh token (logged out elsewhere, password changed, token expired).
export const SESSION_ENDED = "upbunify:session-ended";

// The access token (30 minutes) lives only in memory; the refresh token (14 days) is in localStorage,
// so a page reload keeps the session. Before refresh tokens the 24-hour token sat under "upbunify_token".
let accessToken = null;
let renewAt = 0;
localStorage.removeItem("upbunify_token");

// A GET with an expired token is answered as anonymous (no 401), so the feed would quietly lose the
// user's votes. The token is renewed before that, at 90% of its life. The life comes from the token
// (exp - iat), so a wrong clock on this computer does not matter.
function renewTime(token) {
  const payload = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
  return Date.now() + (payload.exp - payload.iat) * 900;
}

export function getApiBase() {
  const fromEnv = import.meta.env.VITE_API_BASE_URL;
  return fromEnv && String(fromEnv).trim() ? String(fromEnv).replace(/\/$/, "") : "";
}

export function hasSession() {
  return Boolean(localStorage.getItem(REFRESH_KEY));
}

/** Keeps { accessToken, refreshToken } from login, verify, refresh or a password change. */
export function setSession(data) {
  accessToken = data.accessToken;
  renewAt = renewTime(data.accessToken);
  localStorage.setItem(REFRESH_KEY, data.refreshToken);
}

export function clearSession() {
  accessToken = null;
  localStorage.removeItem(REFRESH_KEY);
}

/** Logout: forget the tokens here and tell the server, so the refresh token stops working everywhere. */
export function endSession() {
  const refreshToken = localStorage.getItem(REFRESH_KEY);
  clearSession();
  if (refreshToken) http.post("/auth/logout", { refreshToken }, { skipAuth: true }).catch(() => {});
}

let refreshing = null;

/**
 * Gets a new access token with the refresh token. Resolves true when it worked and false when the server
 * refused the token (the session is over); a network error rejects and keeps the session.
 * One refresh at a time, across tabs too: they share the refresh token, and the server treats a token
 * used twice as stolen and ends every session. The token is read inside the lock, after any other tab's refresh.
 */
export function refreshSession() {
  refreshing ??= withRefreshLock(async () => {
    const refreshToken = localStorage.getItem(REFRESH_KEY);
    if (!refreshToken) return false;
    try {
      const response = await http.post("/auth/refresh", { refreshToken }, { skipAuth: true });
      setSession(response.data);
      return true;
    } catch (error) {
      if (error.response?.status !== 401) throw error;
      clearSession();
      window.dispatchEvent(new Event(SESSION_ENDED));
      return false;
    }
  }).finally(() => {
    refreshing = null;
  });
  return refreshing;
}

function withRefreshLock(task) {
  return navigator.locks ? navigator.locks.request("upbunify-refresh", task) : task();
}

export class ApiError extends Error {
  constructor(message, status, payload) {
    super(message);
    this.status = status;
    this.payload = payload;
  }
}

// Erorile vin ca ProblemDetail (RFC 9457): { status, detail, code, errors? }.
function errorMessage(payload, fallback) {
  if (!payload) return fallback;
  if (payload.errors?.length) return payload.errors.map((error) => error.message).join(". ");
  // An empty body (a proxy's bare 500 or 502) must still produce a message, or the failure is silent.
  if (typeof payload.detail === "string" && payload.detail.trim()) return payload.detail;
  if (typeof payload.message === "string" && payload.message.trim()) return payload.message;
  return fallback;
}

const http = axios.create({
  baseURL: getApiBase() + "/api/v1",
  timeout: 12000,
  headers: { Accept: "application/json" },
});

http.interceptors.request.use(async (config) => {
  if (config.skipAuth) return config;
  // After a page load only the refresh token is left, and near its end the access token is renewed.
  if (hasSession() && (!accessToken || Date.now() >= renewAt)) await refreshSession().catch(() => false);
  if (accessToken) config.headers.Authorization = "Bearer " + accessToken;
  return config;
});

export async function api(path, options = {}) {
  const { method = "GET", body, headers = {}, isForm, timeout, skipAuth, retried } = options;
  try {
    const response = await http.request({
      url: path,
      method,
      data: body,
      skipAuth,
      timeout, // undefined keeps the 12 s default
      headers: {
        ...headers,
        ...(isForm ? {} : body !== undefined ? { "Content-Type": "application/json" } : {}),
      },
    });

    if (typeof response.data === "string" && response.data.trimStart().startsWith("<")) {
      throw new ApiError(
        "The app did not reach the API. Set VITE_API_BASE_URL to your Spring Boot origin on Netlify.",
        response.status
      );
    }

    return response.data;
  } catch (error) {
    if (error instanceof ApiError) throw error;

    if (axios.isAxiosError(error) && !error.response) {
      throw new ApiError("Could not reach the UPB Unify API. Check that the backend is running.", 0);
    }

    if (axios.isAxiosError(error) && error.response) {
      if (error.response.status === 401 && error.config?.headers?.Authorization && !retried) {
        // The access token expired (30 minutes): get a new one and send the request once more.
        const renewed = await refreshSession().catch(() => null);
        if (renewed) return api(path, { ...options, retried: true });
        // The session ended (password changed or logged out on another device): a write goes to the
        // login page, so nothing typed is lost silently. For reads, AuthContext clears the user.
        if (renewed === false && method !== "GET") window.location.assign("/login");
      }
      let payload = error.response.data;
      if (typeof payload === "string") {
        if (payload.trimStart().startsWith("<")) {
          throw new ApiError(
            "The app did not reach the API. Set VITE_API_BASE_URL to your Spring Boot origin on Netlify.",
            error.response.status
          );
        }
        try {
          payload = JSON.parse(payload);
        } catch {
          payload = { message: payload };
        }
      }

      throw new ApiError(
        errorMessage(
          payload,
          error.response.status >= 500
            ? "The UPB Unify server ran into a problem. Try again in a moment."
            : `Request failed (${error.response.status})`
        ),
        error.response.status,
        payload
      );
    }

    throw new ApiError(error.message || "Network error", 0);
  }
}

export const authApi = {
  // skipAuth: a wrong password is a 401 too, and must not start a token refresh.
  login: (username, password) =>
    api("/auth/login", { method: "POST", body: { username, password }, skipAuth: true }),
  // Contul nou primește { verificationId, email }; tokenul vine abia de la verify, după codul din email.
  register: (username, email, password) =>
    api("/auth/register", { method: "POST", body: { username, email, password } }),
  verify: (verificationId, code) => api("/auth/verify", { method: "POST", body: { verificationId, code } }),
  resendCode: (verificationId) => api("/auth/resend-code", { method: "POST", body: { verificationId } }),
  me: () => api("/auth/me"),
  updateMe: (body) => api("/auth/me", { method: "PUT", body }),
  changePassword: (currentPassword, newPassword) =>
    api("/auth/me/password", { method: "PUT", body: { currentPassword, newPassword } }),
  deleteMe: (password) => api("/auth/me", { method: "DELETE", body: { password } }),
};

export const postsApi = {
  // Feed-ul vine pe pagini: { items, nextCursor }; nextCursor e null pe ultima pagină.
  // Feed-ul principal: scope ALL/FACULTY/FOLLOWING, sort NEW/HOT/TOP, type gol = toate tipurile.
  feed: ({ scope, sort, type, cursor }) => {
    const params = new URLSearchParams({ scope, sort });
    if (type) params.set("type", type);
    if (cursor) params.set("cursor", cursor);
    return api(`/posts?${params}`);
  },
  byCommunity: (name, cursor) =>
    api(`/communities/${encodeURIComponent(name)}/posts${cursor ? `?cursor=${encodeURIComponent(cursor)}` : ""}`),
  get: (id) => api(`/posts/${id}`),
  // The 12 s default also counts the upload: a 5 MB photo on slow Wi-Fi would time out, or time out after
  // the post was saved, so a second click would publish it twice.
  create: (formData) => api("/posts", { method: "POST", body: formData, isForm: true, timeout: 120000 }),
  update: (id, body) => api(`/posts/${id}`, { method: "PUT", body }),
  remove: (id) => api(`/posts/${id}`, { method: "DELETE" }),
  vote: (id, voteType) => api(`/posts/${id}/vote`, { method: "PUT", body: { voteType } }),
  // A faculty's library: its newest materials, which the page filters.
  materials: (slug) => api(`/faculties/${encodeURIComponent(slug)}/materials`),
  // Moderators only; both answer with the post.
  pin: (id) => api(`/posts/${id}/pin`, { method: "PUT" }),
  unpin: (id) => api(`/posts/${id}/pin`, { method: "DELETE" }),
};

export const commentsApi = {
  list: (postId) => api(`/posts/${postId}/comments`),
  create: (postId, content, parentId) =>
    api(`/posts/${postId}/comments`, {
      method: "POST",
      body: { content, parentId: parentId || null },
    }),
  update: (id, content) => api(`/comments/${id}`, { method: "PUT", body: { content } }),
  remove: (id) => api(`/comments/${id}`, { method: "DELETE" }),
  vote: (id, voteType) => api(`/comments/${id}/vote`, { method: "PUT", body: { voteType } }),
};

export const communitiesApi = {
  list: () => api("/communities"),
  get: (name) => api(`/communities/${encodeURIComponent(name)}`),
  byCreator: (username) => api(`/communities/by-creator/${encodeURIComponent(username)}`),
  create: (body) => api("/communities", { method: "POST", body }),
  update: (name, body) => api(`/communities/${encodeURIComponent(name)}`, { method: "PUT", body }),
  remove: (name) => api(`/communities/${encodeURIComponent(name)}`, { method: "DELETE" }),
  // Both answer with the community, its new followerCount and following.
  follow: (name) => api(`/communities/${encodeURIComponent(name)}/follow`, { method: "PUT" }),
  unfollow: (name) => api(`/communities/${encodeURIComponent(name)}/follow`, { method: "DELETE" }),
};

export const filtersApi = {
  list: () => api("/filters"),
};

export const attachmentsApi = {
  // One file of a material, before publishing: { id, name, size, mimeType }. Up to 10 MB, so the long timeout.
  upload: (file) => {
    const body = new FormData();
    body.append("file", file);
    return api("/uploads", { method: "POST", body, isForm: true, timeout: 120000 });
  },
  // A plain link: the server answers with a redirect to a signed link that works for 5 minutes.
  downloadUrl: (id) => `${getApiBase()}/api/v1/attachments/${id}/download`,
};

export const facultiesApi = {
  list: () => api("/faculties"),
};

// The logged-in account's notifications, newest first, 20 a page: { items, nextCursor }.
export const notificationsApi = {
  list: (cursor) => api(`/notifications${cursor ? `?cursor=${encodeURIComponent(cursor)}` : ""}`),
  unreadCount: () => api("/notifications/unread-count"),
  // { ids: [...] } marks those, { all: true } marks every one.
  read: (body) => api("/notifications/read", { method: "POST", body }),
};

// Faza 4: anyone logged in reports a post or comment once; the faculty's moderators hide, remove (with a
// reason the author sees), restore, or keep it (dismiss the reports). target is "posts" or "comments", action
// "hide", "remove", "restore" or "dismiss". queue and log are the /mod page, by faculty code.
export const moderationApi = {
  report: (targetType, targetId, reason, details) =>
    api("/reports", { method: "POST", body: { targetType, targetId, reason, details: details || null } }),
  act: (target, id, action, reason) =>
    api(`/mod/${target}/${id}/${action}`, { method: "POST", body: { reason: reason || null } }),
  queue: (faculty) => api(`/mod/${encodeURIComponent(faculty)}/reports`),
  log: (faculty, cursor) =>
    api(`/mod/${encodeURIComponent(faculty)}/log${cursor ? `?cursor=${encodeURIComponent(cursor)}` : ""}`),
};

// Only the admin may call these (PermissionService); the /admin page shows them.
export const adminApi = {
  moderators: () => api("/admin/moderators"),
  appoint: (faculty, username) =>
    api(`/admin/faculties/${encodeURIComponent(faculty)}/moderators/${encodeURIComponent(username)}`, { method: "PUT" }),
  remove: (faculty, username) =>
    api(`/admin/faculties/${encodeURIComponent(faculty)}/moderators/${encodeURIComponent(username)}`, { method: "DELETE" }),
  users: (q) => api(`/admin/users${q ? `?q=${encodeURIComponent(q)}` : ""}`),
  // days: 1, 7 or 30; null = permanent.
  suspend: (username, days, reason) =>
    api(`/admin/users/${encodeURIComponent(username)}/suspend`, { method: "POST", body: { days, reason } }),
  unsuspend: (username) => api(`/admin/users/${encodeURIComponent(username)}/unsuspend`, { method: "POST" }),
  // filters: { actor, action, faculty, from, to }; the empty ones are left out.
  audit: (filters, cursor) => {
    const query = new URLSearchParams(Object.entries({ ...filters, cursor }).filter(([, value]) => value)).toString();
    return api(`/admin/audit${query ? `?${query}` : ""}`);
  },
};

// Mod demo: emailurile pe care aplicația le-ar trimite, cel mai nou primul.
export const demoInboxApi = {
  list: (requestId) => api(`/demo-inbox?requestId=${encodeURIComponent(requestId)}`),
};
