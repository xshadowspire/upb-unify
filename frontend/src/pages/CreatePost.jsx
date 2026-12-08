import { useEffect, useState } from "react";
import { Navigate, useNavigate, useSearchParams } from "react-router-dom";
import { communitiesApi, filtersApi, postsApi } from "../api/client";
import { Alert } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { canModerate, canParticipate } from "../utils/permissions";
import { MATERIAL_KINDS } from "../utils/posts";

const TYPES = [
  ["DISCUSSION", "Discussion"],
  ["MATERIAL", "Material"],
  ["ANNOUNCEMENT", "Announcement"],
];

export default function CreatePost() {
  const { user, loading } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [communities, setCommunities] = useState([]);
  const [filters, setFilters] = useState([]);
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);
  const [communityName, setCommunityName] = useState(params.get("community") || "");
  const [type, setType] = useState("DISCUSSION");

  useEffect(() => {
    communitiesApi.list().then(setCommunities).catch((err) => setError(err.message));
    filtersApi.list().then(setFilters).catch(() => setFilters([]));
  }, []);

  // Wait for the saved session to load, or a page refresh would bounce a logged-in user to /login.
  if (!user) return loading ? null : <Navigate to="/login" replace />;

  // Announcements come only from the community's faculty moderators and the admin, as on the server.
  const chosen = communities.find((community) => community.name === communityName);
  const canAnnounce = Boolean(chosen) && canModerate(user, chosen.faculty);
  const postType = type === "ANNOUNCEMENT" && !canAnnounce ? "DISCUSSION" : type;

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
            onChange={(e) => setCommunityName(e.target.value)}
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
        <fieldset className="field">
          <legend>Type</legend>
          <div className="segmented">
            {TYPES.filter(([value]) => value !== "ANNOUNCEMENT" || canAnnounce).map(([value, label]) => (
              <label key={value}>
                <input type="radio" name="type" value={value} checked={postType === value} onChange={() => setType(value)} />
                {label}
              </label>
            ))}
          </div>
        </fieldset>
        {postType === "MATERIAL" && (
          <>
            <div className="field">
              <label htmlFor="courseName">Course</label>
              <input id="courseName" className="input" name="courseName" required maxLength={100} />
            </div>
            <div className="field-row">
              <div className="field">
                <label htmlFor="studyYear">Year</label>
                <select id="studyYear" className="input" name="studyYear" required defaultValue="">
                  <option value="" disabled>
                    Choose
                  </option>
                  {[1, 2, 3, 4, 5, 6].map((year) => (
                    <option key={year} value={year}>
                      Year {year}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="semester">Semester</label>
                <select id="semester" className="input" name="semester" required defaultValue="">
                  <option value="" disabled>
                    Choose
                  </option>
                  <option value="1">Semester 1</option>
                  <option value="2">Semester 2</option>
                </select>
              </div>
              <div className="field">
                <label htmlFor="materialKind">Kind</label>
                <select id="materialKind" className="input" name="materialKind" required defaultValue="">
                  <option value="" disabled>
                    Choose
                  </option>
                  {Object.entries(MATERIAL_KINDS).map(([value, label]) => (
                    <option key={value} value={value}>
                      {label}
                    </option>
                  ))}
                </select>
              </div>
            </div>
          </>
        )}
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
