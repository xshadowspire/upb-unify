import { useEffect, useState } from "react";
import { Navigate, useNavigate, useSearchParams } from "react-router-dom";
import { communitiesApi, filtersApi, postsApi } from "../api/client";
import { Alert } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { canParticipate } from "../utils/permissions";

export default function CreatePost() {
  const { user, loading } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [communities, setCommunities] = useState([]);
  const [filters, setFilters] = useState([]);
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);

  useEffect(() => {
    communitiesApi.list().then(setCommunities).catch((err) => setError(err.message));
    filtersApi.list().then(setFilters).catch(() => setFilters([]));
  }, []);

  // Wait for the saved session to load, or a page refresh would bounce a logged-in user to /login.
  if (!user) return loading ? null : <Navigate to="/login" replace />;

  async function onSubmit(event) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const image = data.get("image");
    if (!image || image.size === 0) data.delete("image");
    if (!data.get("filter")) data.delete("filter");
    setPending(true);
    setError("");
    try {
      const created = await postsApi.create(data);
      navigate(`/post/${created.id}`);
    } catch (err) {
      setError(err.message);
    } finally {
      setPending(false);
    }
  }

  return (
    <main id="main" className="shell page page-narrow">
      <h1>New post</h1>
      <form className="panel panel-pad mt-6" onSubmit={onSubmit}>
        {error && <Alert className="mb-5">{error}</Alert>}
        <div className="field">
          <label htmlFor="community">Community</label>
          {/* The list arrives after the first render and React applies defaultValue only once: the key rebuilds the
              select when it arrives, so "Post here" keeps its community instead of the browser picking the first. */}
          <select
            key={communities.length}
            id="community"
            className="input"
            name="community"
            required
            defaultValue={params.get("community") || ""}
          >
            <option value="" disabled>
              Choose a community
            </option>
            {/* Only where the server lets you post: your faculty's communities and the open ones. */}
            {communities.filter((community) => canParticipate(user, community.faculty)).map((community) => (
              <option key={community.name} value={community.name}>
                {community.displayName ? `${community.displayName} (${community.name})` : community.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label htmlFor="title">Title</label>
          <input id="title" className="input" name="title" required minLength={3} maxLength={150} />
        </div>
        <div className="field">
          <label htmlFor="content">Text</label>
          <textarea id="content" className="input min-h-[180px]" name="content" maxLength={10000} />
        </div>
        <div className="field">
          <label htmlFor="image">Image</label>
          <input id="image" className="input" name="image" type="file" accept="image/jpeg,image/png" aria-describedby="image-hint" />
          <span id="image-hint" className="hint">
            Optional. JPEG or PNG, up to 5 MB.
          </span>
        </div>
        {filters?.length > 0 && (
          <div className="field">
            <label htmlFor="filter">Image filter</label>
            <select id="filter" className="input" name="filter" defaultValue="">
              <option value="">No filter</option>
              {filters.map((filter) => (
                <option key={filter.id} value={filter.id}>
                  {filter.label || filter.name}
                </option>
              ))}
            </select>
          </div>
        )}
        <div className="form-actions">
          <button className="btn btn-primary" disabled={pending} type="submit">
            {pending ? "Publishing…" : "Publish"}
          </button>
          <button className="btn btn-ghost" type="button" onClick={() => navigate(-1)}>
            Cancel
          </button>
        </div>
      </form>
    </main>
  );
}
