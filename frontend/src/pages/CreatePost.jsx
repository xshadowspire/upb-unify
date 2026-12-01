import { useEffect, useState } from "react";
import { Navigate, useNavigate, useSearchParams } from "react-router-dom";
import { communitiesApi, filtersApi, postsApi } from "../api/client";
import { useAuth } from "../context/AuthContext";

export default function CreatePost() {
  const { user } = useAuth();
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

  if (!user) return <Navigate to="/login" replace />;

  async function onSubmit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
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
    <main className="page">
      <form className="card sidebar-card" onSubmit={onSubmit} style={{ maxWidth: 720 }}>
        <h1>Create a post</h1>
        {error && <div className="alert">{error}</div>}
        <div className="field">
          <label htmlFor="subreddit">Community</label>
          <select id="subreddit" name="subreddit" required defaultValue={params.get("community") || ""}>
            <option value="" disabled>
              Choose a community
            </option>
            {communities.map((community) => (
              <option key={community.name} value={community.name}>
                c/{community.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label htmlFor="title">Title</label>
          <input id="title" name="title" required minLength={3} maxLength={150} />
        </div>
        <div className="field">
          <label htmlFor="content">Text</label>
          <textarea id="content" name="content" maxLength={10000} />
        </div>
        <div className="field">
          <label htmlFor="image">Image (optional, max 5MB)</label>
          <input id="image" name="image" type="file" accept="image/*" />
        </div>
        {filters?.length > 0 && (
          <div className="field">
            <label htmlFor="filter">Image filter</label>
            <select id="filter" name="filter" defaultValue="">
              <option value="">None</option>
              {filters.map((filter) => (
                <option key={filter.id} value={filter.id}>
                  {filter.label || filter.name}
                </option>
              ))}
            </select>
          </div>
        )}
        <div className="actions">
          <button className="btn" disabled={pending} type="submit">
            {pending ? "Publishing…" : "Publish"}
          </button>
        </div>
      </form>
    </main>
  );
}
