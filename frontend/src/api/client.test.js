import { AxiosError } from "axios";
import { beforeEach, describe, expect, it, vi } from "vitest";

// The session rules of client.js, against a fake server: no browser and no backend needed.
const REFRESH_KEY = "upbunify_refresh_token";
const jwt = (name) => `h.${btoa(JSON.stringify({ sub: name, iat: 1000, exp: 2800 }))}.s`; // 30 minutes
const A1 = jwt("A1");
const A2 = jwt("A2");

let server; // (call) => [status, data]; a call looks like "GET /posts A1" or "POST /auth/refresh r1"
let calls;

function fakeAdapter(config) {
  const method = config.method.toUpperCase();
  const token = config.headers?.Authorization?.replace("Bearer ", "");
  const who =
    config.url === "/auth/refresh" ? JSON.parse(config.data).refreshToken : token === A1 ? "A1" : token === A2 ? "A2" : "";
  const call = `${method} ${config.url}${who ? " " + who : ""}`;
  calls.push(call);
  const [status, data = {}] = server(call) ?? [404];
  const response = { data, status, statusText: "", headers: {}, config, request: {} };
  return status < 400
    ? Promise.resolve(response)
    : Promise.reject(new AxiosError(`Request failed with status code ${status}`, "ERR_BAD_REQUEST", config, {}, response));
}

function memoryStorage() {
  const items = new Map();
  return {
    getItem: (key) => (items.has(key) ? items.get(key) : null),
    setItem: (key, value) => items.set(key, String(value)),
    removeItem: (key) => items.delete(key),
  };
}

// A fresh client.js, as after a page load: the access token lives only in memory.
async function loadClient() {
  vi.resetModules();
  const { default: axios } = await import("axios");
  axios.defaults.adapter = fakeAdapter;
  return import("./client.js");
}

beforeEach(() => {
  calls = [];
  vi.stubGlobal("localStorage", memoryStorage());
  vi.stubGlobal("window", Object.assign(new EventTarget(), { location: { assign: vi.fn() } }));
});

describe("session client", () => {
  it("refreshes once after a 401 and sends the request again", async () => {
    const client = await loadClient();
    client.setSession({ accessToken: A1, refreshToken: "r1" });
    server = (call) =>
      ({
        "GET /posts A1": [401],
        "POST /auth/refresh r1": [200, { accessToken: A2, refreshToken: "r2" }],
        "GET /posts A2": [200, { items: [] }],
      })[call];

    await expect(client.api("/posts")).resolves.toEqual({ items: [] });
    expect(calls).toEqual(["GET /posts A1", "POST /auth/refresh r1", "GET /posts A2"]);
    expect(localStorage.getItem(REFRESH_KEY)).toBe("r2");
  });

  it("gets an access token before the first request after a page load, once for parallel requests", async () => {
    localStorage.setItem(REFRESH_KEY, "r1");
    const client = await loadClient();
    server = (call) =>
      ({
        "POST /auth/refresh r1": [200, { accessToken: A2, refreshToken: "r2" }],
        "GET /auth/me A2": [200, { username: "ana" }],
        "GET /posts A2": [200, { items: [] }],
      })[call];

    await Promise.all([client.api("/auth/me"), client.api("/posts")]);
    expect(calls.filter((call) => call.startsWith("POST /auth/refresh"))).toEqual(["POST /auth/refresh r1"]);
    expect(calls).toContain("GET /auth/me A2");
    expect(calls).toContain("GET /posts A2");
  });

  it("keeps the session when the refresh fails for another reason (429 in a full lab, a restart)", async () => {
    localStorage.setItem(REFRESH_KEY, "r1");
    const client = await loadClient();
    const ended = vi.fn();
    window.addEventListener(client.SESSION_ENDED, ended);
    server = (call) => ({ "POST /auth/refresh r1": [429], "GET /auth/me": [401] })[call];

    await expect(client.api("/auth/me")).rejects.toMatchObject({ status: 401 });
    expect(localStorage.getItem(REFRESH_KEY)).toBe("r1");
    expect(ended).not.toHaveBeenCalled();
  });

  it("ends the session when the server refuses the refresh token, and a write goes to the login page", async () => {
    const client = await loadClient();
    client.setSession({ accessToken: A1, refreshToken: "r1" });
    const ended = vi.fn();
    window.addEventListener(client.SESSION_ENDED, ended);
    server = (call) => ({ "PUT /posts/1/vote A1": [401], "POST /auth/refresh r1": [401] })[call];

    await expect(client.api("/posts/1/vote", { method: "PUT", body: { voteType: "up" } })).rejects.toMatchObject({
      status: 401,
    });
    expect(localStorage.getItem(REFRESH_KEY)).toBeNull();
    expect(ended).toHaveBeenCalledOnce();
    expect(window.location.assign).toHaveBeenCalledWith("/login");
  });
});
