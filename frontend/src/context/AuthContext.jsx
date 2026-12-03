import { createContext, useContext, useEffect, useMemo, useState } from "react";
import { authApi, getToken, setToken } from "../api/client";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    if (!getToken()) {
      setLoading(false);
      return undefined;
    }
    authApi
      .me()
      .then((profile) => {
        if (!cancelled) setUser(profile);
      })
      .catch((err) => {
        if (cancelled) return;
        // Only a rejected token ends the session; a restart or a Wi-Fi drop must not log everyone out.
        if (err.status === 401) setToken(null);
        setUser(null);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const value = useMemo(
    () => ({
      user,
      loading,
      async login(username, password) {
        const data = await authApi.login(username, password);
        setToken(data.accessToken);
        const profile = await authApi.me().catch(() => data.user);
        setUser(profile);
        return profile;
      },
      async register(username, email, password) {
        const data = await authApi.register(username, email, password);
        setToken(data.accessToken);
        const profile = await authApi.me().catch(() => data.user);
        setUser(profile);
        return profile;
      },
      logout() {
        setToken(null);
        setUser(null);
      },
      setUser,
    }),
    [user, loading]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within AuthProvider");
  return ctx;
}
