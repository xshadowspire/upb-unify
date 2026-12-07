import axios from "axios";

const TOKEN_KEY = "upbunify_token";

export function getApiBase() {
  const fromEnv = import.meta.env.VITE_API_BASE_URL;
  return fromEnv && String(fromEnv).trim() ? String(fromEnv).replace(/\/$/, "") : "";
}

export function getToken() {
  return localStorage.getItem(TOKEN_KEY);
}

export function setToken(token) {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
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

http.interceptors.request.use((config) => {
  const token = getToken();
  if (token) config.headers.Authorization = "Bearer " + token;
  return config;
});

export async function api(path, { method = "GET", body, headers = {}, isForm, timeout } = {}) {
  try {
    const response = await http.request({
      url: path,
      method,
      data: body,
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
      // A write refused with a token means the session ended (it expired, or the password changed on
      // another device): drop the token and log in again. The check on page load is AuthContext's job.
      if (error.response.status === 401 && error.config?.headers?.Authorization && method !== "GET") {
        setToken(null);
        window.location.assign("/login");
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
  login: (username, password) =>
    api("/auth/login", { method: "POST", body: { username, password } }),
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
  list: (cursor) => api(`/posts${cursor ? `?cursor=${encodeURIComponent(cursor)}` : ""}`),
  byCommunity: (name, cursor) =>
    api(`/subreddits/${encodeURIComponent(name)}/posts${cursor ? `?cursor=${encodeURIComponent(cursor)}` : ""}`),
  get: (id) => api(`/posts/${id}`),
  // The 12 s default also counts the upload: a 5 MB photo on slow Wi-Fi would time out, or time out after
  // the post was saved, so a second click would publish it twice.
  create: (formData) => api("/posts", { method: "POST", body: formData, isForm: true, timeout: 120000 }),
  update: (id, body) => api(`/posts/${id}`, { method: "PUT", body }),
  remove: (id) => api(`/posts/${id}`, { method: "DELETE" }),
  vote: (id, voteType) => api(`/posts/${id}/vote`, { method: "PUT", body: { voteType } }),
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
  list: () => api("/subreddits"),
  get: (name) => api(`/subreddits/${encodeURIComponent(name)}`),
  byCreator: (username) => api(`/subreddits/by-creator/${encodeURIComponent(username)}`),
  create: (body) => api("/subreddits", { method: "POST", body }),
  update: (name, body) => api(`/subreddits/${encodeURIComponent(name)}`, { method: "PUT", body }),
  remove: (name) => api(`/subreddits/${encodeURIComponent(name)}`, { method: "DELETE" }),
};

export const filtersApi = {
  list: () => api("/filters"),
};

export const facultiesApi = {
  list: () => api("/faculties"),
};

// Mod demo: emailurile pe care aplicația le-ar trimite, cel mai nou primul.
export const demoInboxApi = {
  list: (requestId) => api(`/demo-inbox?requestId=${encodeURIComponent(requestId)}`),
};
