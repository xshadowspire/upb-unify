import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

export default function Register() {
  const { user, register } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);

  if (user) return <Navigate to="/" replace />;

  async function onSubmit(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const password = String(form.get("password") || "");
    if (password.length < 8) {
      setError("Password must be at least 8 characters");
      return;
    }
    setPending(true);
    setError("");
    try {
      await register(form.get("username"), form.get("email"), password);
      navigate("/");
    } catch (err) {
      setError(err.message || "Could not create account");
    } finally {
      setPending(false);
    }
  }

  return (
    <div className="auth-wrap">
      <form className="card auth-card" onSubmit={onSubmit}>
        <h1>Join UPB Unify</h1>
        <p className="muted">A simple place for Politehnica students to share and discuss.</p>
        {error && <div className="alert">{error}</div>}
        <div className="field">
          <label htmlFor="username">Username</label>
          <input id="username" name="username" required minLength={3} maxLength={20} pattern="[a-zA-Z0-9_]+" />
        </div>
        <div className="field">
          <label htmlFor="email">Email</label>
          <input id="email" name="email" type="email" required />
        </div>
        <div className="field">
          <label htmlFor="password">Password</label>
          <input id="password" name="password" type="password" required minLength={8} />
        </div>
        <div className="actions">
          <button className="btn" disabled={pending} type="submit">
            {pending ? "Creating…" : "Create account"}
          </button>
        </div>
        <p className="muted">
          Already have an account? <Link to="/login">Log in</Link>
        </p>
      </form>
    </div>
  );
}
