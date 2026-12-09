import { useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { communitiesApi } from "../api/client";
import { Alert } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import useTitle from "../components/useTitle";

export default function CreateCommunity() {
  const { user, loading } = useAuth();
  useTitle("New community");
  const navigate = useNavigate();
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);

  if (!user) return loading ? null : <Navigate to="/login" replace />;
  const faculty = user.faculty;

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
        // The admin has no faculty and no select; the server makes their community open to all.
        kind: form.get("kind") || null,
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
      <p className="mt-1 text-muted">
        {faculty
          ? `It goes under the ${faculty.code} community, and only ${faculty.code} students can post in it.`
          : "It is open to students of every faculty."}
      </p>
      <form className="panel panel-pad mt-6" onSubmit={onSubmit}>
        {error && <Alert className="mb-5">{error}</Alert>}
        {faculty && (
          <div className="field">
            <label htmlFor="kind">Kind</label>
            <select id="kind" className="input" name="kind" defaultValue="CLUB">
              <option value="YEAR">Year of study</option>
              <option value="COURSE">Course</option>
              <option value="CLUB">Club or group</option>
            </select>
          </div>
        )}
        <div className="field">
          <label htmlFor="name">Short name</label>
          <input id="name" className="input" name="name" required minLength={3} maxLength={50} pattern="[a-zA-Z0-9_]+" placeholder="acs_an1" aria-describedby="name-hint" />
          <span id="name-hint" className="hint">
            Letters, numbers and underscores. It becomes the link, for example /c/acs_an1, and cannot be changed later.
          </span>
        </div>
        <div className="field">
          <label htmlFor="displayName">Display name</label>
          <input id="displayName" className="input" name="displayName" required minLength={3} maxLength={50} placeholder="ACS · Anul 1" />
        </div>
        <div className="field">
          <label htmlFor="description">Description</label>
          <textarea id="description" className="input" name="description" required maxLength={500} />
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
