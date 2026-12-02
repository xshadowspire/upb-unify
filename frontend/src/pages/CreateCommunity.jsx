import { useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { communitiesApi } from "../api/client";
import { useAuth } from "../context/AuthContext";

export default function CreateCommunity() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);

  if (!user) return <Navigate to="/login" replace />;

  async function onSubmit(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setPending(true);
    setError("");
    try {
      const created = await communitiesApi.create({
        name: String(form.get("name")).trim(),
        displayName: String(form.get("displayName")).trim(),
        description: String(form.get("description")).trim(),
        iconUrl: String(form.get("iconUrl") || "").trim() || null,
      });
      navigate(`/c/${created.name}`);
    } catch (err) {
      setError(err.message);
    } finally {
      setPending(false);
    }
  }

  return (
    <main className="page">
      <form className="card sidebar-card" onSubmit={onSubmit} style={{ maxWidth: 640 }}>
        <h1>Create a community</h1>
        {error && <div className="alert">{error}</div>}
        <div className="field">
          <label htmlFor="name">Short name</label>
          <input id="name" name="name" required minLength={3} maxLength={50} pattern="[a-zA-Z0-9_]+" placeholder="acs" />
        </div>
        <div className="field">
          <label htmlFor="displayName">Display name</label>
          <input id="displayName" name="displayName" required minLength={3} maxLength={50} placeholder="Automatică și Calculatoare" />
        </div>
        <div className="field">
          <label htmlFor="description">Description</label>
          <textarea id="description" name="description" required maxLength={500} />
        </div>
        <div className="field">
          <label htmlFor="iconUrl">Icon URL (optional)</label>
          <input id="iconUrl" name="iconUrl" type="url" maxLength={255} />
        </div>
        <div className="actions">
          <button className="btn" disabled={pending} type="submit">
            {pending ? "Creating…" : "Create community"}
          </button>
        </div>
      </form>
    </main>
  );
}
