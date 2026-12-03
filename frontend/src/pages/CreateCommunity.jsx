import { useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { communitiesApi } from "../api/client";
import { Alert } from "../components/ui";
import { useAuth } from "../context/AuthContext";

export default function CreateCommunity() {
  const { user, loading } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);

  if (!user) return loading ? null : <Navigate to="/login" replace />;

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
    <main id="main" className="shell page page-narrow">
      <h1>New community</h1>
      <form className="panel panel-pad mt-6" onSubmit={onSubmit}>
        {error && <Alert className="mb-5">{error}</Alert>}
        <div className="field">
          <label htmlFor="name">Short name</label>
          <input id="name" className="input" name="name" required minLength={3} maxLength={50} pattern="[a-zA-Z0-9_]+" placeholder="acs" aria-describedby="name-hint" />
          <span id="name-hint" className="hint">
            Letters, numbers and underscores. It becomes the link, for example /c/acs, and cannot be changed later.
          </span>
        </div>
        <div className="field">
          <label htmlFor="displayName">Display name</label>
          <input id="displayName" className="input" name="displayName" required minLength={3} maxLength={50} placeholder="Automatică și Calculatoare" />
        </div>
        <div className="field">
          <label htmlFor="description">Description</label>
          <textarea id="description" className="input" name="description" required maxLength={500} />
        </div>
        <div className="field">
          <label htmlFor="iconUrl">Icon URL</label>
          <input id="iconUrl" className="input" name="iconUrl" type="url" maxLength={255} aria-describedby="icon-hint" />
          <span id="icon-hint" className="hint">
            Optional. A square image works best.
          </span>
        </div>
        <div className="form-actions">
          <button className="btn btn-primary" disabled={pending} type="submit">
            {pending ? "Creating…" : "Create community"}
          </button>
          <button className="btn btn-ghost" type="button" onClick={() => navigate(-1)}>
            Cancel
          </button>
        </div>
      </form>
    </main>
  );
}
