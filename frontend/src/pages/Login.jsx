import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { Alert } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import useTitle from "../components/useTitle";

export default function Login() {
  const { user, login } = useAuth();
  useTitle("Log in");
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
      if (err.payload?.code === "EMAIL_NOT_VERIFIED") {
        navigate("/verify");
        return;
      }
      setError(err.message || "Could not log in. Check your username or email and your password.");
    } finally {
      setPending(false);
    }
  }

  return (
    <main id="main" className="shell page">
      <div className="mx-auto w-full max-w-[400px] md:pt-6">
        <h1>Log in</h1>
        <p className="mt-1 text-muted">Use your username or your UPB email, and your password.</p>
        <form className="panel panel-pad mt-6" onSubmit={onSubmit}>
          {error && <Alert className="mb-5">{error}</Alert>}
          <div className="field">
            <label htmlFor="username">Username or email</label>
            <input id="username" className="input" name="username" required autoComplete="username" />
          </div>
          <div className="field">
            <label htmlFor="password">Password</label>
            <input id="password" className="input" name="password" type="password" required autoComplete="current-password" />
          </div>
          <button className="btn btn-primary btn-block mt-6" disabled={pending} type="submit">
            {pending ? "Logging in…" : "Log in"}
          </button>
        </form>
        <p className="mt-4 text-[15px] text-muted">
          New to UPB Unify?{" "}
          <Link className="text-link" to="/register">
            Create an account
          </Link>
        </p>
      </div>
    </main>
  );
}
