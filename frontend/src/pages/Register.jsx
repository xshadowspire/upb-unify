import { useEffect, useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { facultiesApi } from "../api/client";
import { Alert } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { PASSWORD_HINT, passwordProblem } from "../utils/password";
import useTitle from "../components/useTitle";

export default function Register() {
  const { user, register } = useAuth();
  useTitle("Create account");
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);
  const [faculties, setFaculties] = useState([]);
  const [email, setEmail] = useState("");

  // Doar pentru indiciul de sub email; dacă lista nu vine, serverul tot verifică domeniul la trimitere.
  useEffect(() => {
    facultiesApi.list().then(setFaculties).catch(() => {});
  }, []);

  if (user) return <Navigate to="/" replace />;

  const domain = email.includes("@") ? email.split("@").pop().trim().toLowerCase() : "";
  const faculty = faculties.find((f) => f.domains.includes(domain));

  async function onSubmit(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const password = String(form.get("password") || "");
    const problem = passwordProblem(password);
    if (problem) {
      setError(problem);
      return;
    }
    setPending(true);
    setError("");
    try {
      await register(form.get("username"), form.get("email"), password);
      navigate("/verify");
    } catch (err) {
      setError(err.message || "Could not create the account. Try again.");
    } finally {
      setPending(false);
    }
  }

  return (
    <main id="main" className="shell page">
      <div className="mx-auto w-full max-w-[400px] md:pt-6">
        <h1>Create your account</h1>
        <p className="mt-1 text-muted">You need an account to post, comment and vote.</p>
        {/* Visitors of the demo are rarely UPB students: any address on a faculty domain works, since no email is sent. */}
        <p className="panel mt-4 px-3.5 py-2.5 text-[15px]">
          Demo mode: no real emails are sent. No UPB address? Make one up, like mihai.marcu@stud.etti.upb.ro. Your
          code shows up in the demo inbox.
        </p>
        <form className="panel panel-pad mt-4" onSubmit={onSubmit}>
          {error && <Alert className="mb-5">{error}</Alert>}
          <div className="field">
            <label htmlFor="username">Username</label>
            <input
              id="username"
              className="input"
              name="username"
              required
              minLength={3}
              maxLength={20}
              pattern="[a-zA-Z0-9_]+"
              autoComplete="username"
              aria-describedby="username-hint"
            />
            <span id="username-hint" className="hint">
              3 to 20 letters, numbers or underscores.
            </span>
          </div>
          <div className="field">
            <label htmlFor="email">Email</label>
            <input
              id="email"
              className="input"
              name="email"
              type="email"
              required
              autoComplete="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              aria-describedby="email-hint"
            />
            <span id="email-hint" className="hint" aria-live="polite">
              {faculty ? `Faculty: ${faculty.code}, ${faculty.name}` : "Your UPB student address, like name@stud.acs.upb.ro."}
            </span>
          </div>
          <div className="field">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              className="input"
              name="password"
              type="password"
              required
              minLength={8}
              maxLength={64}
              autoComplete="new-password"
              aria-describedby="password-hint"
            />
            <span id="password-hint" className="hint">
              {PASSWORD_HINT}
            </span>
          </div>
          <button className="btn btn-primary btn-block mt-6" disabled={pending} type="submit">
            {pending ? "Creating account…" : "Create account"}
          </button>
        </form>
        <p className="mt-4 text-[15px] text-muted">
          Already have an account?{" "}
          <Link className="text-link" to="/login">
            Log in
          </Link>
        </p>
      </div>
    </main>
  );
}
