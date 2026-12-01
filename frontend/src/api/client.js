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

function errorMessage(payload, fallback) {
  if (!payload) return fallback;
  if (payload.error?.message) return payload.error.message;
  if (payload.error?.details?.length) {
    return payload.error.details.map((detail) => detail.message).join(". ");
  }
  if (typeof payload.message === "string") return payload.message;
  return fallback;
}

const http = axios.create({
  baseURL: getApiBase(),
  timeout: 12000,
  headers: { Accept: "application/json" },
});

http.interceptors.request.use((config) => {
  const token = getToken();
  if (token) config.headers.Authorization = "Bearer " + token;
  return config;
});

export async function api(path, { method = "GET", body, headers = {}, isForm } = {}) {
  try {
    const response = await http.request({
      url: path,
      method,
      data: body,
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
        errorMessage(payload, `Request failed (${error.response.status})`),
        error.response.status,
        payload
      );
    }

    throw new ApiError(error.message || "Network error", 0);
  }
}

export function unwrap(payload) {
  if (payload && typeof payload === "object" && "data" in payload) return payload.data;
  return payload;
}

export const authApi = {
  login: (username, password) =>
    api("/auth/login", { method: "POST", body: { username, password } }).then(unwrap),
  register: (username, email, password) =>
    api("/auth/register", { method: "POST", body: { username, email, password } }).then(unwrap),
  me: () => api("/auth/me").then(unwrap),
  updateMe: (body) => api("/auth/me", { method: "PUT", body }).then(unwrap),
  changePassword: (currentPassword, newPassword) =>
    api("/auth/me/password", { method: "PUT", body: { currentPassword, newPassword } }).then(unwrap),
  deleteMe: (password) => api("/auth/me", { method: "DELETE", body: { password } }).then(unwrap),
};

export const postsApi = {
  list: (subreddit) => {
    const query = subreddit ? `?subreddit=${encodeURIComponent(subreddit)}` : "";
    return api(`/posts${query}`).then(unwrap);
  },
  byCommunity: (name) => api(`/subreddits/${encodeURIComponent(name)}/posts`).then(unwrap),
  get: (id) => api(`/posts/${id}`).then(unwrap),
  create: (formData) => api("/posts", { method: "POST", body: formData, isForm: true }).then(unwrap),
  update: (id, body) => api(`/posts/${id}`, { method: "PUT", body }).then(unwrap),
  remove: (id) => api(`/posts/${id}`, { method: "DELETE" }).then(unwrap),
  vote: (id, voteType) => api(`/posts/${id}/vote`, { method: "PUT", body: { voteType } }).then(unwrap),
};

export const commentsApi = {
  list: (postId) => api(`/posts/${postId}/comments`).then(unwrap),
  create: (postId, content, parentId) =>
    api(`/posts/${postId}/comments`, {
      method: "POST",
      body: { content, parentId: parentId || null },
    }).then(unwrap),
  update: (id, content) => api(`/comments/${id}`, { method: "PUT", body: { content } }).then(unwrap),
  remove: (id) => api(`/comments/${id}`, { method: "DELETE" }).then(unwrap),
  vote: (id, voteType) => api(`/comments/${id}/vote`, { method: "PUT", body: { voteType } }).then(unwrap),
};

export const communitiesApi = {
  list: async () => {
    const payload = await api("/subreddits");
    if (payload?.data) return payload.data;
    return unwrap(payload) || [];
  },
  get: (name) => api(`/subreddits/${encodeURIComponent(name)}`).then(unwrap),
  byCreator: (username) => api(`/subreddits/by-creator/${encodeURIComponent(username)}`).then(unwrap),
  create: (body) => api("/subreddits", { method: "POST", body }).then(unwrap),
  update: (name, body) => api(`/subreddits/${encodeURIComponent(name)}`, { method: "PUT", body }).then(unwrap),
  remove: (name) => api(`/subreddits/${encodeURIComponent(name)}`, { method: "DELETE" }).then(unwrap),
};

export const filtersApi = {
  list: () => api("/filters").then(unwrap),
};
