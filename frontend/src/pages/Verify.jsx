import { useEffect, useRef, useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { Inbox } from "lucide-react";
import { authApi, demoInboxApi } from "../api/client";
import { Alert } from "../components/ui";
import { pendingVerification, useAuth } from "../context/AuthContext";
import { formatRelative } from "../utils/format";
import useTitle from "../components/useTitle";

// Serverul refuză alt cod mai devreme de un minut; numărătoarea arată cât mai e.
const RESEND_WAIT = 60;

export default function Verify() {
  const { user, verify } = useAuth();
  useTitle("Check your email");
  const navigate = useNavigate();
  const [pending] = useState(pendingVerification);
  const [code, setCode] = useState("");
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const [wait, setWait] = useState(RESEND_WAIT);
  const [inboxOpen, setInboxOpen] = useState(false);
  const [messages, setMessages] = useState(null);
  const inboxRef = useRef(null);

  useEffect(() => {
    if (wait <= 0) return undefined;
    const timer = setTimeout(() => setWait((seconds) => seconds - 1), 1000);
    return () => clearTimeout(timer);
  }, [wait]);

  // Pe telefon Inbox-ul apare sub formular: îl aducem sus când se deschide (pe desktop e deja lângă formular).
  useEffect(() => {
    if (inboxOpen && window.matchMedia("(max-width: 767px)").matches) inboxRef.current?.scrollIntoView({ block: "start" });
  }, [inboxOpen]);

  if (user) return <Navigate to="/" replace />;

  if (!pending) {
    return (
      <main id="main" className="shell page">
        <div className="mx-auto w-full max-w-[400px] md:pt-6">
          <h1>Check your email</h1>
          <p className="mt-1 text-muted">
            No code is waiting in this tab.{" "}
            <Link className="text-link" to="/login">
              Log in
            </Link>{" "}
            to get a new one, or{" "}
            <Link className="text-link" to="/register">
              create an account
            </Link>
            .
          </p>
        </div>
      </main>
    );
  }

  function loadInbox() {
    demoInboxApi
      .list(pending.verificationId)
      .then(setMessages)
      .catch((err) => setError(err.message));
  }

  function toggleInbox() {
    if (!inboxOpen) loadInbox();
    setInboxOpen(!inboxOpen);
  }

  async function onSubmit(event) {
    event.preventDefault();
    setBusy(true);
    setError("");
    setMessage("");
    try {
      await verify(pending.verificationId, code);
      navigate("/", { replace: true });
    } catch (err) {
      setError(err.message || "Could not check the code. Try again.");
      if (err.payload?.code === "CODE_EXPIRED") setCode("");
    } finally {
      setBusy(false);
    }
  }

  async function resend() {
    setError("");
    setMessage("");
    try {
      await authApi.resendCode(pending.verificationId);
      setWait(RESEND_WAIT);
      setCode("");
      setMessage("We sent a new code. The old one no longer works.");
      if (inboxOpen) loadInbox();
    } catch (err) {
      setError(err.message);
    }
  }

  const latestCode = messages?.[0]?.body.match(/\b\d{6}\b/)?.[0];

  return (
    <main id="main" className="shell page">
      <div className={`mx-auto grid w-full gap-6 md:pt-6 ${inboxOpen ? "max-w-[880px] md:grid-cols-2" : "max-w-[400px]"}`}>
        <div className="min-w-0">
          <h1>Check your email</h1>
          <p className="mt-1 text-muted">
            We sent a 6-digit code to <strong className="break-all text-fg">{pending.email}</strong>.
          </p>
          <p className="panel mt-4 px-3.5 py-2.5 text-[15px]">
            Demo mode: UPB Unify does not send real emails. Your code is in the demo inbox.
          </p>
          <form className="panel panel-pad mt-4" onSubmit={onSubmit}>
            {error && <Alert className="mb-5">{error}</Alert>}
            {message && (
              <Alert tone="success" className="mb-5">
                {message}
              </Alert>
            )}
            <div className="field">
              <label htmlFor="code">Verification code</label>
              <input
                id="code"
                className="input text-center text-2xl tracking-[0.4em]"
                name="code"
                value={code}
                onChange={(event) => setCode(event.target.value.replace(/\D/g, "").slice(0, 6))}
                inputMode="numeric"
                autoComplete="one-time-code"
                pattern="\d{6}"
                required
                aria-describedby="code-hint"
              />
              <span id="code-hint" className="hint">
                6 digits. The code expires in 15 minutes.
              </span>
            </div>
            <button className="btn btn-primary btn-block mt-6" disabled={busy || code.length !== 6} type="submit">
              {busy ? "Checking…" : "Verify"}
            </button>
            <div className="mt-4 flex flex-wrap items-center justify-between gap-3 text-[15px]">
              <button
                className="text-link disabled:cursor-default disabled:font-normal disabled:text-muted disabled:no-underline"
                type="button"
                onClick={resend}
                disabled={wait > 0}
              >
                {wait > 0 ? `Send a new code in ${wait} s` : "Send a new code"}
              </button>
              <button className="text-link" type="button" onClick={toggleInbox} aria-expanded={inboxOpen}>
                {inboxOpen ? "Close demo inbox" : "Open demo inbox"}
              </button>
            </div>
          </form>
        </div>

        {inboxOpen && (
          <section ref={inboxRef} className="panel panel-pad reveal min-w-0 scroll-mt-20 self-start" aria-labelledby="demo-inbox-title">
            <h2 id="demo-inbox-title" className="flex items-center gap-2">
              <Inbox size={20} strokeWidth={1.75} aria-hidden="true" />
              Demo inbox
            </h2>
            <p className="mt-1 text-[15px] text-muted">The emails UPB Unify would send you show up here.</p>
            {messages === null ? (
              <p className="mt-5 text-[15px] text-muted">Loading…</p>
            ) : messages.length === 0 ? (
              <p className="mt-5 text-[15px] text-muted">No emails yet.</p>
            ) : (
              messages.map((mail, index) => (
                <article key={`${mail.createdAt}-${index}`} className="mt-5 border-t border-line pt-4">
                  <div className="meta">
                    <span className="break-all">To: {mail.to}</span>
                    <span>{formatRelative(mail.createdAt)}</span>
                  </div>
                  <h3 className="mt-1 font-semibold">{mail.subject}</h3>
                  <p className="mt-2 whitespace-pre-line text-[15px]">{mail.body}</p>
                  {index === 0 && latestCode && (
                    <button className="btn btn-secondary btn-sm mt-3" type="button" onClick={() => setCode(latestCode)}>
                      Use this code
                    </button>
                  )}
                </article>
              ))
            )}
          </section>
        )}
      </div>
    </main>
  );
}
