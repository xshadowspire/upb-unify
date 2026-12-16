import { useEffect, useRef, useState } from "react";
import { Navigate, NavLink } from "react-router-dom";
import { UserMinus, Users as UsersIcon } from "lucide-react";
import { adminApi, facultiesApi } from "../api/client";
import ModerationLog from "../components/ModerationLog";
import { Alert, EmptyState, TimeAgo } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { suspensionLabel } from "../utils/format";
import { isAdmin } from "../utils/permissions";
import useTitle from "../components/useTitle";

const TITLES = { moderators: "Admin", users: "Users", audit: "Audit" };

// The suspension lengths of userflow §9; "" = permanently.
const LENGTHS = [
  ["1", "1 day"],
  ["7", "7 days"],
  ["30", "30 days"],
  ["", "Permanently"],
];

const ACTIONS = [
  ["", "Any action"],
  ["HIDE", "Hide"],
  ["REMOVE", "Remove"],
  ["RESTORE", "Restore"],
  ["DISMISS", "Keep (reports dismissed)"],
  ["SUSPEND", "Suspend"],
  ["UNSUSPEND", "Lift suspension"],
  ["APPOINT_MOD", "Appoint moderator"],
  ["REVOKE_MOD", "Remove moderator"],
];

// userflow §9: the admin appoints faculty moderators, suspends accounts and reads every decision in the Audit.
// tab comes from the route.
export default function Admin({ tab = "moderators" }) {
  const { user, loading } = useAuth();
  useTitle(TITLES[tab]);
  const [faculties, setFaculties] = useState([]);
  const [error, setError] = useState("");
  const admin = isAdmin(user);

  useEffect(() => {
    if (!admin) return;
    facultiesApi
      .list()
      .then(setFaculties)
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

  return (
    <main id="main" className="shell page page-narrow">
      <h1>Admin</h1>
      <nav className="segmented mt-4 w-fit" aria-label="Admin">
        <NavLink to="/admin" end>
          Moderators
        </NavLink>
        <NavLink to="/admin/users">Users</NavLink>
        <NavLink to="/admin/audit">Audit</NavLink>
      </nav>
      {error && <Alert className="mt-4">{error}</Alert>}
      {tab === "users" ? <Users /> : tab === "audit" ? <Audit faculties={faculties} /> : <Moderators faculties={faculties} />}
    </main>
  );
}

function Moderators({ faculties }) {
  const [moderators, setModerators] = useState([]);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [pending, setPending] = useState(false);

  useEffect(() => {
    adminApi
      .moderators()
      .then(setModerators)
      .catch((err) => setError(err.message));
  }, []);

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
    <>
      <p className="mt-4 text-muted">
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
    </>
  );
}

// Up to 20 accounts by username or email, the newest first when the search is empty.
function Users() {
  const [query, setQuery] = useState("");
  const [searched, setSearched] = useState("");
  const [users, setUsers] = useState(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  // Only the last search may fill the list: an older, slower answer is dropped.
  const latest = useRef(0);

  function search(text) {
    const ticket = ++latest.current;
    setError("");
    setNotice("");
    adminApi
      .users(text)
      .then((list) => {
        if (ticket !== latest.current) return;
        setUsers(list);
        setSearched(text);
      })
      .catch((err) => ticket === latest.current && setError(err.message));
  }

  useEffect(() => {
    search("");
  }, []);

  function changed(updated, message) {
    setUsers((list) => list.map((account) => (account.username === updated.username ? updated : account)));
    setNotice(message);
  }

  return (
    <>
      <form
        className="mt-6 flex gap-2"
        role="search"
        onSubmit={(event) => {
          event.preventDefault();
          search(query.trim());
        }}
      >
        <label htmlFor="user-search" className="sr-only">
          Username or email
        </label>
        <input
          id="user-search"
          className="input"
          type="search"
          placeholder="Username or email"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          maxLength={100}
        />
        <button className="btn btn-primary" type="submit">
          Search
        </button>
      </form>
      {error && <Alert className="mt-4">{error}</Alert>}
      {notice && (
        <Alert tone="success" className="mt-4">
          {notice}
        </Alert>
      )}
      {users === null ? (
        !error && <p className="mt-6 text-muted">Loading…</p>
      ) : users.length === 0 ? (
        <div className="mt-6">
          <EmptyState icon={UsersIcon}>No account matches “{searched}”. Try part of the username or of the email.</EmptyState>
        </div>
      ) : (
        <>
          <ul className="panel rows mt-6">
            {users.map((account) => (
              <UserRow key={account.username} account={account} onChange={changed} />
            ))}
          </ul>
          {users.length === 20 && (
            <p className="mt-3 text-sm text-muted">Showing the first 20. Search for a name or an email to find the others.</p>
          )}
        </>
      )}
    </>
  );
}

function UserRow({ account, onChange }) {
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState("");
  const id = `user-${account.username}`;

  async function suspend(event) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const reason = String(data.get("reason")).trim();
    if (!reason) {
      setProblem("Write a reason. The student sees it in their notification.");
      return;
    }
    setBusy(true);
    setProblem("");
    try {
      const updated = await adminApi.suspend(account.username, data.get("days") ? Number(data.get("days")) : null, reason);
      setOpen(false);
      onChange(
        updated,
        `${account.username} is suspended ${suspensionLabel(updated.suspendedUntil)}. They were notified with the reason.`,
      );
    } catch (err) {
      setProblem(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function lift() {
    if (!window.confirm(`Lift the suspension of ${account.username}?`)) return;
    setBusy(true);
    setProblem("");
    try {
      onChange(await adminApi.unsuspend(account.username), `${account.username} can post, comment and vote again.`);
    } catch (err) {
      setProblem(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <li className="px-5 py-3">
      <div className="flex flex-wrap items-start gap-x-3 gap-y-2">
        <div className="min-w-0 flex-1">
          <p className="truncate">
            <span className="font-semibold">{account.displayName || account.username}</span>
            {account.displayName && <span className="ml-2 text-sm text-muted">{account.username}</span>}
          </p>
          <p className="truncate text-sm text-muted">{account.email}</p>
        </div>
        {account.role !== "ADMIN" &&
          (account.suspendedUntil ? (
            <button className="btn btn-secondary btn-sm" type="button" onClick={lift} disabled={busy}>
              Lift suspension
            </button>
          ) : (
            <button
              className="btn btn-ghost btn-sm"
              type="button"
              onClick={() => setOpen((value) => !value)}
              aria-expanded={open}
              aria-controls={`${id}-suspend`}
            >
              Suspend
            </button>
          ))}
      </div>
      <div className="meta mt-1">
        {account.faculty && <span>{account.faculty}</span>}
        {account.role === "ADMIN" && <span className="post-badge post-badge-strong">Admin</span>}
        {account.moderatorOf.map((code) => (
          <span key={code} className="post-badge">
            Moderator of {code}
          </span>
        ))}
        {account.suspendedUntil && (
          <span className="post-badge post-badge-danger">Suspended {suspensionLabel(account.suspendedUntil)}</span>
        )}
        {account.createdAt && (
          <span>
            joined <TimeAgo value={account.createdAt} />
          </span>
        )}
      </div>
      {problem && <Alert className="mt-3">{problem}</Alert>}
      {open && (
        <form id={`${id}-suspend`} className="mt-3" onSubmit={suspend}>
          <div className="field">
            <label htmlFor={`${id}-days`}>How long</label>
            <select id={`${id}-days`} name="days" className="input" defaultValue="7">
              {LENGTHS.map(([value, label]) => (
                <option key={label} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor={`${id}-reason`}>Reason</label>
            <input id={`${id}-reason`} name="reason" className="input" maxLength={500} aria-describedby={`${id}-reason-hint`} />
            <p id={`${id}-reason-hint`} className="hint">
              The student sees it. They can still log in and read, but not post, comment, vote or report.
            </p>
          </div>
          <div className="form-actions">
            <button className="btn btn-ghost btn-sm" type="button" onClick={() => setOpen(false)}>
              Cancel
            </button>
            <button className="btn btn-danger btn-sm" type="submit" disabled={busy}>
              {busy ? "Suspending…" : "Suspend"}
            </button>
          </div>
        </form>
      )}
    </li>
  );
}

// Every decision of the moderators, the automatic hides and the admin's own, with filters. An empty filter is left out.
function Audit({ faculties }) {
  const [filters, setFilters] = useState({});
  const filtered = Object.values(filters).some(Boolean);

  function apply(event) {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(event.currentTarget));
    setFilters({ ...data, actor: String(data.actor).trim() });
  }

  return (
    <>
      <form className="panel panel-pad mt-6" onSubmit={apply} onReset={() => setFilters({})}>
        <div className="field-row">
          <div className="field">
            <label htmlFor="audit-actor">Who</label>
            <input id="audit-actor" name="actor" className="input" placeholder="Username" maxLength={50} autoComplete="off" />
          </div>
          <div className="field">
            <label htmlFor="audit-action">Action</label>
            <select id="audit-action" name="action" className="input" defaultValue="">
              {ACTIONS.map(([value, label]) => (
                <option key={label} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="audit-faculty">Faculty</label>
            <select id="audit-faculty" name="faculty" className="input" defaultValue="">
              <option value="">Any faculty</option>
              {faculties.map((faculty) => (
                <option key={faculty.code} value={faculty.code}>
                  {faculty.code} · {faculty.name}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="audit-from">From</label>
            <input id="audit-from" name="from" type="date" className="input" />
          </div>
          <div className="field">
            <label htmlFor="audit-to">To</label>
            <input id="audit-to" name="to" type="date" className="input" />
          </div>
        </div>
        <div className="form-actions">
          <button className="btn btn-ghost" type="reset">
            Clear
          </button>
          <button className="btn btn-primary" type="submit">
            Apply
          </button>
        </div>
      </form>
      <ModerationLog
        key={JSON.stringify(filters)}
        load={(cursor) => adminApi.audit(filters, cursor)}
        empty={
          filtered
            ? "No decision matches these filters."
            : "Nothing in the log yet. Every decision of the moderators and the admin shows up here."
        }
      />
    </>
  );
}
