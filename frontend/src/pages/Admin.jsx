import { useEffect, useState } from "react";
import { Navigate } from "react-router-dom";
import { UserMinus } from "lucide-react";
import { adminApi, facultiesApi } from "../api/client";
import { Alert, TimeAgo } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { isAdmin } from "../utils/permissions";
import useTitle from "../components/useTitle";

// The admin appoints faculty moderators here; the full admin panel (reports, suspensions, audit log) is Faza 4.
export default function Admin() {
  const { user, loading } = useAuth();
  useTitle("Admin");
  const [faculties, setFaculties] = useState([]);
  const [moderators, setModerators] = useState([]);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [pending, setPending] = useState(false);
  const admin = isAdmin(user);

  useEffect(() => {
    if (!admin) return;
    Promise.all([facultiesApi.list(), adminApi.moderators()])
      .then(([nextFaculties, nextModerators]) => {
        setFaculties(nextFaculties);
        setModerators(nextModerators);
      })
      .catch((err) => setError(err.message));
  }, [admin]);

  if (!user) return loading ? null : <Navigate to="/login" replace />;
  if (!admin) {
    return (
      <main id="main" className="shell page page-narrow">
        <Alert>Only the admin can open this page.</Alert>
      </main>
    );
  }

  async function appoint(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const faculty = String(data.get("faculty"));
    const username = String(data.get("username")).trim();
    setPending(true);
    setError("");
    setNotice("");
    try {
      await adminApi.appoint(faculty, username);
      setModerators(await adminApi.moderators());
      setNotice(`${username} is now a moderator of ${faculty}. They see the new buttons after their next page load.`);
      form.reset();
    } catch (err) {
      setError(err.message);
    } finally {
      setPending(false);
    }
  }

  async function remove(moderator) {
    if (!window.confirm(`Remove ${moderator.username} as moderator of ${moderator.faculty}?`)) return;
    setError("");
    setNotice("");
    try {
      await adminApi.remove(moderator.faculty, moderator.username);
      setModerators(await adminApi.moderators());
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <main id="main" className="shell page page-narrow">
      <h1>Admin</h1>
      <p className="mt-2 text-muted">
        Moderators can hide, remove and restore posts and comments in their faculty's communities, and edit those communities.
      </p>

      <form className="panel panel-pad mt-6" onSubmit={appoint}>
        <h2>Appoint a moderator</h2>
        {error && <Alert className="mt-4">{error}</Alert>}
        {notice && (
          <Alert tone="success" className="mt-4">
            {notice}
          </Alert>
        )}
        <div className="field mt-4">
          <label htmlFor="faculty">Faculty</label>
          <select id="faculty" className="input" name="faculty" required defaultValue="">
            <option value="" disabled>
              Choose a faculty
            </option>
            {faculties.map((faculty) => (
              <option key={faculty.code} value={faculty.code}>
                {faculty.code} · {faculty.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label htmlFor="username">Username</label>
          <input id="username" className="input" name="username" required maxLength={50} autoComplete="off" />
        </div>
        <div className="form-actions">
          <button className="btn btn-primary" type="submit" disabled={pending}>
            {pending ? "Saving…" : "Appoint moderator"}
          </button>
        </div>
      </form>

      <section className="panel panel-pad mt-6" aria-labelledby="moderators-title">
        <h2 id="moderators-title">
          Moderators <span className="num font-normal text-muted">{moderators.length}</span>
        </h2>
        {moderators.length === 0 ? (
          <p className="mt-3 text-muted">No moderators yet.</p>
        ) : (
          <ul className="mt-3 divide-y divide-line">
            {moderators.map((moderator) => (
              <li key={`${moderator.faculty}-${moderator.username}`} className="flex flex-wrap items-center gap-x-4 gap-y-1 py-3">
                <span className="w-16 font-semibold">{moderator.faculty}</span>
                <span className="min-w-0 flex-1 truncate">
                  {moderator.displayName || moderator.username}
                  {moderator.displayName && <span className="ml-2 text-sm text-muted">{moderator.username}</span>}
                </span>
                <span className="text-sm text-muted">
                  appointed <TimeAgo value={moderator.appointedAt} />
                </span>
                <button className="btn btn-ghost btn-sm" type="button" onClick={() => remove(moderator)}>
                  <UserMinus size={16} strokeWidth={1.75} aria-hidden="true" />
                  Remove
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </main>
  );
}
