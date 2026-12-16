import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { Flag, LogOut, ShieldCheck } from "lucide-react";
import { authApi, setSession } from "../api/client";
import { Alert, Avatar } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { PASSWORD_HINT, passwordProblem } from "../utils/password";
import { isAdmin } from "../utils/permissions";
import useTitle from "../components/useTitle";

export default function Profile() {
  const { user, loading, setUser, logout } = useAuth();
  useTitle("Profile");
  const navigate = useNavigate();
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  if (!user) return loading ? null : <Navigate to="/login" replace />;

  function report(text) {
    setError("");
    setMessage(text);
  }

  async function saveProfile(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    try {
      const updated = await authApi.updateMe({
        displayName: String(form.get("displayName") || "").trim(),
      });
      setUser(updated);
      report("Profile saved.");
    } catch (err) {
      setMessage("");
      setError(err.message);
    }
  }

  async function changePassword(event) {
    event.preventDefault();
    const formElement = event.currentTarget; // read before await: React clears currentTarget afterwards
    const form = new FormData(formElement);
    const problem = passwordProblem(String(form.get("newPassword") || ""));
    if (problem) {
      setMessage("");
      setError(problem);
      return;
    }
    try {
      // The new password ends every other session; this device keeps going with the fresh tokens.
      const data = await authApi.changePassword(form.get("currentPassword"), form.get("newPassword"));
      setSession(data);
      formElement.reset();
      report("Password changed. Other devices are logged out.");
    } catch (err) {
      setMessage("");
      setError(err.message);
    }
  }

  async function deleteAccount(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    if (!window.confirm("Delete your account? Your posts and comments will show as [deleted]. This cannot be undone.")) return;
    try {
      await authApi.deleteMe(form.get("password"));
      logout();
      navigate("/");
    } catch (err) {
      setMessage("");
      setError(err.message);
    }
  }

  return (
    <main id="main" className="shell page page-narrow">
      <div className="flex flex-wrap items-center gap-4">
        <Avatar user={user} size={56} />
        <div className="min-w-0 flex-1">
          <h1 className="truncate">{user.displayName || user.username}</h1>
          <div className="meta mt-1">
            <span>{user.username}</span>
            <span>{user.email}</span>
            {user.faculty && <span title={user.faculty.name}>{user.faculty.code}</span>}
            {user.moderatorOf?.length > 0 && <span>Moderator of {user.moderatorOf.join(", ")}</span>}
          </div>
        </div>
        {/* On a phone the account menu is hidden, so moderators reach /mod and the admin /admin from here. */}
        {(isAdmin(user) || user.moderatorOf?.length > 0) && (
          <Link className="btn btn-secondary" to="/mod">
            <Flag size={16} strokeWidth={1.75} aria-hidden="true" />
            Moderation
          </Link>
        )}
        {isAdmin(user) && (
          <Link className="btn btn-secondary" to="/admin">
            <ShieldCheck size={16} strokeWidth={1.75} aria-hidden="true" />
            Admin
          </Link>
        )}
        <button
          className="btn btn-secondary"
          type="button"
          onClick={() => {
            logout();
            navigate("/");
          }}
        >
          <LogOut size={16} strokeWidth={1.75} aria-hidden="true" />
          Log out
        </button>
      </div>

      {message && (
        <Alert tone="success" className="mt-6">
          {message}
        </Alert>
      )}
      {error && <Alert className="mt-6">{error}</Alert>}

      <form className="panel panel-pad mt-6" onSubmit={saveProfile}>
        <h2 className="mb-5">Profile</h2>
        <div className="field">
          <label htmlFor="displayName">Display name</label>
          <input id="displayName" className="input" name="displayName" defaultValue={user.displayName || ""} maxLength={50} />
        </div>
        <div className="form-actions">
          <button className="btn btn-primary" type="submit">
            Save profile
          </button>
        </div>
      </form>

      <form className="panel panel-pad mt-4" onSubmit={changePassword}>
        <h2 className="mb-5">Password</h2>
        <div className="field">
          <label htmlFor="currentPassword">Current password</label>
          <input id="currentPassword" className="input" name="currentPassword" type="password" required autoComplete="current-password" />
        </div>
        <div className="field">
          <label htmlFor="newPassword">New password</label>
          <input
            id="newPassword"
            className="input"
            name="newPassword"
            type="password"
            required
            minLength={8}
            maxLength={64}
            autoComplete="new-password"
            aria-describedby="new-password-hint"
          />
          <span id="new-password-hint" className="hint">
            {PASSWORD_HINT}
          </span>
        </div>
        <div className="form-actions">
          <button className="btn btn-secondary" type="submit">
            Change password
          </button>
        </div>
      </form>

      <form className="panel panel-pad mt-4" onSubmit={deleteAccount}>
        <h2>Delete account</h2>
        <p className="mb-5 mt-1 text-[15px] text-muted">Your posts and comments will show as [deleted], and replies from other students stay. This cannot be undone.</p>
        <div className="field">
          <label htmlFor="password">Confirm with your password</label>
          <input id="password" className="input" name="password" type="password" required autoComplete="current-password" />
        </div>
        <div className="form-actions">
          <button className="btn btn-danger" type="submit">
            Delete account
          </button>
        </div>
      </form>
    </main>
  );
}
