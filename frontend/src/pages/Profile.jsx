import { useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { authApi } from "../api/client";
import { useAuth } from "../context/AuthContext";

export default function Profile() {
  const { user, setUser, logout } = useAuth();
  const navigate = useNavigate();
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  if (!user) return <Navigate to="/login" replace />;

  async function saveProfile(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setError("");
    try {
      const updated = await authApi.updateMe({
        displayName: String(form.get("displayName") || "").trim(),
        avatarUrl: String(form.get("avatarUrl") || "").trim(),
      });
      setUser(updated);
      setMessage("Profile updated.");
    } catch (err) {
      setError(err.message);
    }
  }

  async function changePassword(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setError("");
    try {
      await authApi.changePassword(form.get("currentPassword"), form.get("newPassword"));
      setMessage("Password changed.");
      event.currentTarget.reset();
    } catch (err) {
      setError(err.message);
    }
  }

  async function deleteAccount(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    if (!window.confirm("Delete your account and all of your content?")) return;
    try {
      await authApi.deleteMe(form.get("password"));
      logout();
      navigate("/");
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <main className="page" style={{ maxWidth: 640 }}>
      <h1>Your profile</h1>
      {message && <p className="muted">{message}</p>}
      {error && <div className="alert">{error}</div>}

      <form className="card sidebar-card" onSubmit={saveProfile} style={{ marginTop: 16 }}>
        <h3>Account</h3>
        <p className="muted">u/{user.username} · {user.email}</p>
        <div className="field">
          <label htmlFor="displayName">Display name</label>
          <input id="displayName" name="displayName" defaultValue={user.displayName || ""} maxLength={50} />
        </div>
        <div className="field">
          <label htmlFor="avatarUrl">Avatar URL</label>
          <input id="avatarUrl" name="avatarUrl" defaultValue={user.avatarUrl || ""} maxLength={255} />
        </div>
        <div className="actions">
          <button className="btn" type="submit">
            Save profile
          </button>
        </div>
      </form>

      <form className="card sidebar-card" onSubmit={changePassword} style={{ marginTop: 16 }}>
        <h3>Password</h3>
        <div className="field">
          <label htmlFor="currentPassword">Current password</label>
          <input id="currentPassword" name="currentPassword" type="password" required />
        </div>
        <div className="field">
          <label htmlFor="newPassword">New password</label>
          <input id="newPassword" name="newPassword" type="password" required minLength={8} />
        </div>
        <div className="actions">
          <button className="btn ghost" type="submit">
            Change password
          </button>
        </div>
      </form>

      <form className="card sidebar-card" onSubmit={deleteAccount} style={{ marginTop: 16 }}>
        <h3>Delete account</h3>
        <div className="field">
          <label htmlFor="password">Confirm with password</label>
          <input id="password" name="password" type="password" required />
        </div>
        <div className="actions">
          <button className="btn danger" type="submit">
            Delete account
          </button>
        </div>
      </form>
    </main>
  );
}
