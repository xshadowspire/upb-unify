import { createContext, useContext, useEffect, useMemo, useState } from "react";
import {
  authApi,
  clearSession,
  endSession,
  hasSession,
  REFRESH_KEY,
  SESSION_ENDED,
  setSession,
} from "../api/client";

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
  setSession(data);
  const profile = await authApi.me().catch(() => data.user);
  setUser(profile);
  return profile;
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    if (!hasSession()) {
      setLoading(false);
      return undefined;
    }
    // The client gets an access token with the refresh token before this request.
    authApi
      .me()
      .then((profile) => {
        if (!cancelled) setUser(profile);
      })
      .catch((err) => {
        if (cancelled) return;
        // The session is not cleared here: if the refresh failed (backend restarting, 429 in a full lab), this request
        // went without a token and got 401, but the refresh token is still good for the next page load.
        // refreshSession() clears the session itself when the server really refuses the token.
        setUser(null);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  // Back on the tab, the profile is read again, so a suspension, its lift or a new moderator role shows without a reload.
  useEffect(() => {
    const back = () => {
      if (document.visibilityState === "visible" && hasSession()) {
        authApi
          .me()
          .then(setUser)
          .catch(() => {});
      }
    };
    document.addEventListener("visibilitychange", back);
    return () => document.removeEventListener("visibilitychange", back);
  }, []);

  // The server refused the refresh token, or another tab logged out: this tab is logged out too.
  useEffect(() => {
    const ended = () => setUser(null);
    const otherTab = (event) => {
      if (event.key === REFRESH_KEY && !event.newValue) {
        clearSession();
        setUser(null);
      }
    };
    window.addEventListener(SESSION_ENDED, ended);
    window.addEventListener("storage", otherTab);
    return () => {
      window.removeEventListener(SESSION_ENDED, ended);
      window.removeEventListener("storage", otherTab);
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
        endSession();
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
