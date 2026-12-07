import { createContext, useContext, useEffect, useMemo, useState } from "react";
import { authApi, getToken, setToken } from "../api/client";

const AuthContext = createContext(null);

// sessionStorage, nu localStorage: pe un calculator din laborator, codul în așteptare dispare odată cu tabul.
const PENDING_KEY = "upbunify_pending_verification";

function savePendingVerification({ verificationId, email }) {
  sessionStorage.setItem(PENDING_KEY, JSON.stringify({ verificationId, email }));
}

/** Contul care așteaptă codul din email ({ verificationId, email }), sau null. */
export function pendingVerification() {
  try {
    return JSON.parse(sessionStorage.getItem(PENDING_KEY));
  } catch {
    return null;
  }
}

async function startSession(data, setUser) {
  setToken(data.accessToken);
  const profile = await authApi.me().catch(() => data.user);
  setUser(profile);
  return profile;
}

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
        let data;
        try {
          data = await authApi.login(username, password);
        } catch (err) {
          // Parola e bună, dar emailul n-a fost confirmat: pagina /verify continuă cu codul.
          if (err.payload?.code === "EMAIL_NOT_VERIFIED") savePendingVerification(err.payload);
          throw err;
        }
        return startSession(data, setUser);
      },
      async register(username, email, password) {
        const data = await authApi.register(username, email, password);
        savePendingVerification(data);
        return data;
      },
      async verify(verificationId, code) {
        const data = await authApi.verify(verificationId, code);
        sessionStorage.removeItem(PENDING_KEY);
        return startSession(data, setUser);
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
