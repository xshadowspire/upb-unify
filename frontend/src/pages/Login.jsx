import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

export default function Login() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);

  if (user) return <Navigate to="/" replace />;

  async function onSubmit(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setPending(true);
    setError("");
    try {
      await login(form.get("username"), form.get("password"));
      navigate("/");
    } catch (err) {
      setError(err.message || "Could not log in");
    } finally {
      setPending(false);
    }
  }

  return (
    <div className="auth-wrap">
      <form className="card auth-card" onSubmit={onSubmit}>
        <h1>Log in to UPB Unify</h1>
        <p className="muted">Use your campus account to join the discussion.</p>
        {error && <div className="alert">{error}</div>}
        <div className="field">
          <label htmlFor="username">Username</label>
          <input id="username" name="username" required autoComplete="username" />
        </div>
        <div className="field">
          <label htmlFor="password">Password</label>
          <input id="password" name="password" type="password" required autoComplete="current-password" />
        </div>
        <div className="actions">
          <button className="btn" disabled={pending} type="submit">
            {pending ? "Signing in…" : "Log in"}
          </button>
        </div>
        <p className="muted">
          New here? <Link to="/register">Create an account</Link>
        </p>
      </form>
    </div>
  );
}
