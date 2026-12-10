import { useEffect, useState } from "react";
import { Navigate, useNavigate, useSearchParams } from "react-router-dom";
import { attachmentsApi, communitiesApi, filtersApi, postsApi } from "../api/client";
import { Alert } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { formatSize } from "../utils/format";
import { canModerate, canParticipate } from "../utils/permissions";
import { MATERIAL_KINDS } from "../utils/posts";
import useTitle from "../components/useTitle";

const MAX_FILES = 5;
const MAX_FILE_BYTES = 10 * 1024 * 1024;
const FILE_TYPES = ".pdf,.docx,.pptx,.xlsx,.zip";

const TYPES = [
  ["DISCUSSION", "Discussion"],
  ["MATERIAL", "Material"],
  ["ANNOUNCEMENT", "Announcement"],
];

export default function CreatePost() {
  const { user, loading } = useAuth();
  useTitle("New post");
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [communities, setCommunities] = useState([]);
  const [filters, setFilters] = useState([]);
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);
  const [communityName, setCommunityName] = useState(params.get("community") || "");
  const [type, setType] = useState("DISCUSSION");
  // The files of a material: each is uploaded as soon as it is picked, and Publish sends only their ids.
  const [files, setFiles] = useState([]);
  const uploading = files.some((file) => file.status === "uploading");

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

  function addFiles(event) {
    const picked = [...event.target.files].slice(0, MAX_FILES - files.length);
    event.target.value = "";
    for (const file of picked) {
      const key = crypto.randomUUID();
      // Refused here, with the server's message, instead of after sending up to 10 MB for nothing.
      if (file.size > MAX_FILE_BYTES) {
        setFiles((current) => [...current, { key, name: file.name, size: file.size, status: "error", error: "Files can be at most 10 MB" }]);
        continue;
      }
      setFiles((current) => [...current, { key, name: file.name, size: file.size, status: "uploading" }]);
      attachmentsApi
        .upload(file)
        .then((saved) => setFiles((current) => current.map((f) => (f.key === key ? { ...f, id: saved.id, status: "done" } : f))))
        .catch((err) =>
          setFiles((current) => current.map((f) => (f.key === key ? { ...f, status: "error", error: err.message } : f))),
        );
    }
  }

  async function onSubmit(event) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const image = data.get("image");
    if (!image || image.size === 0) data.delete("image");
    if (!data.get("filter")) data.delete("filter");
    if (postType === "MATERIAL") {
      files.filter((file) => file.status === "done").forEach((file) => data.append("attachmentIds", file.id));
    }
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
            <div className="field">
              <label htmlFor="files">Files</label>
              {files.length < MAX_FILES && (
                <input
                  id="files"
                  className="input"
                  type="file"
                  multiple
                  accept={FILE_TYPES}
                  aria-describedby="files-hint"
                  onChange={addFiles}
                />
              )}
              <span id="files-hint" className="hint">
                Optional. Up to {MAX_FILES} files: PDF, Word, PowerPoint, Excel or ZIP, up to 10 MB each.
              </span>
              {files.length > 0 && (
                <ul className="file-list mt-2" aria-label="Chosen files" aria-live="polite">
                  {files.map((file) => (
                    <li key={file.key}>
                      <span className="file-name">{file.name}</span>
                      <span className={`text-sm ${file.status === "error" ? "file-error" : "text-muted"}`}>
                        {file.status === "uploading" ? "Uploading…" : file.status === "error" ? file.error : formatSize(file.size)}
                      </span>
                      <button
                        className="btn btn-ghost btn-sm"
                        type="button"
                        disabled={file.status === "uploading"}
                        aria-label={`Remove ${file.name}`}
                        onClick={() => setFiles((current) => current.filter((f) => f.key !== file.key))}
                      >
                        Remove
                      </button>
                    </li>
                  ))}
                </ul>
              )}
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
          <button className="btn btn-primary" disabled={pending || uploading} type="submit">
            {pending ? "Publishing…" : uploading ? "Uploading files…" : "Publish"}
          </button>
          <button className="btn btn-ghost" type="button" onClick={() => navigate(-1)}>
            Cancel
          </button>
        </div>
      </form>
    </main>
  );
}
