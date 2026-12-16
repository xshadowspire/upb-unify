import { useEffect, useState } from "react";
import { Link, Navigate, NavLink, useNavigate, useParams } from "react-router-dom";
import { Flag, ScrollText } from "lucide-react";
import { facultiesApi, moderationApi } from "../api/client";
import { ModerationButtons } from "../components/Moderation";
import { Alert, CommunityCode, EmptyState, TimeAgo } from "../components/ui";
import useTitle from "../components/useTitle";
import { useAuth } from "../context/AuthContext";
import { appendPage } from "../utils/feed";
import { reportSummary } from "../utils/moderation";
import { isAdmin } from "../utils/permissions";

// What the moderator reads after a decision; the reporters always learn that a moderator looked.
const DONE = {
  dismiss: "Kept as it is. The reporters were told a moderator looked.",
  hide: "Hidden. The author and the reporters were notified.",
  remove: "Removed. The author and the reporters were notified.",
  restore: "Visible again. The author and the reporters were notified.",
};

const VERBS = { HIDE: "hid", REMOVE: "removed", RESTORE: "restored", DISMISS: "dismissed the reports on" };

// userflow §8.2: a faculty's moderators, and the admin for every faculty, work through its open reports and
// read what was decided. log picks the tab; the faculty comes from the address.
export default function Mod({ log = false }) {
  const { user, loading } = useAuth();
  const { faculty } = useParams();
  const navigate = useNavigate();
  useTitle(log ? "Moderation log" : "Reports");
  const [codes, setCodes] = useState(null);
  const [error, setError] = useState("");
  const admin = isAdmin(user);

  useEffect(() => {
    if (!user) return;
    if (!admin) {
      setCodes(user.moderatorOf ?? []);
      return;
    }
    facultiesApi
      .list()
      .then((list) => setCodes(list.map((f) => f.code)))
      .catch((err) => setError(err.message));
  }, [user, admin]);

  if (!user) return loading ? null : <Navigate to="/login" replace />;
  if (error) {
    return (
      <main id="main" className="shell page page-narrow">
        <Alert>{error}</Alert>
      </main>
    );
  }
  if (codes === null) return null;
  if (codes.length === 0) {
    return (
      <main id="main" className="shell page page-narrow">
        <Alert>Only faculty moderators and the admin can open this page.</Alert>
      </main>
    );
  }
  if (!faculty) return <Navigate to={`/mod/${codes[0]}`} replace />;

  return (
    <main id="main" className="shell page page-narrow">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1>Moderation</h1>
        {codes.length > 1 && (
          <label className="flex items-center gap-2 text-sm">
            Faculty
            <select
              className="input w-auto"
              value={faculty.toUpperCase()}
              onChange={(e) => navigate(`/mod/${e.target.value}${log ? "/log" : ""}`)}
            >
              {codes.map((code) => (
                <option key={code}>{code}</option>
              ))}
            </select>
          </label>
        )}
      </div>
      <nav className="segmented mt-4 w-fit" aria-label="Moderation">
        <NavLink to={`/mod/${faculty}`} end>
          Reports
        </NavLink>
        <NavLink to={`/mod/${faculty}/log`}>Log</NavLink>
      </nav>
      {/* A new faculty is a new list: an answer for the old one cannot land in it. */}
      {log ? <ModLog key={faculty} faculty={faculty} /> : <ReportQueue key={faculty} faculty={faculty} />}
    </main>
  );
}

function ReportQueue({ faculty }) {
  const [items, setItems] = useState(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  useEffect(() => {
    moderationApi
      .queue(faculty)
      .then(setItems)
      .catch((err) => setError(err.message));
  }, [faculty]);

  // Throws on failure, so the row keeps the note the moderator typed.
  async function decide(item, action, reason) {
    setNotice("");
    await moderationApi.act(item.targetType === "POST" ? "posts" : "comments", item.id, action, reason);
    setItems((list) => list.filter((i) => i.id !== item.id));
    setNotice(DONE[action]);
  }

  return (
    <>
      {error && <Alert className="mt-4">{error}</Alert>}
      {notice && (
        <Alert tone="success" className="mt-4">
          {notice}
        </Alert>
      )}
      {items === null ? (
        !error && <p className="mt-6 text-muted">Loading…</p>
      ) : items.length === 0 ? (
        <div className="mt-6">
          <EmptyState icon={Flag}>No open reports in {faculty}. When students report a post or a comment, it shows up here.</EmptyState>
        </div>
      ) : (
        <ul className="mt-6 grid gap-4">
          {items.map((item) => (
            <QueueRow key={item.id} item={item} onDecide={decide} />
          ))}
        </ul>
      )}
    </>
  );
}

function QueueRow({ item, onDecide }) {
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState("");
  const post = item.targetType === "POST";
  const link = post ? `/post/${item.postId}` : `/post/${item.postId}#comment-${item.id}`;
  const noun = post ? "post" : "comment";

  async function act(action) {
    if (action === "remove" && !reason.trim()) {
      setProblem("Write a reason before removing. The author will see it.");
      return;
    }
    setBusy(true);
    setProblem("");
    try {
      await onDecide(item, action, reason.trim());
    } catch (err) {
      setProblem(err.message);
      setBusy(false);
    }
  }

  return (
    <li className="panel panel-pad">
      <div className="meta">
        <span>{post ? "Post" : "Comment"}</span>
        <CommunityCode name={item.community} />
        <span>by {item.author ?? "[deleted]"}</span>
        <span>
          reported <TimeAgo value={item.firstReportedAt} />
        </span>
      </div>
      <h2 className="mt-2 text-lg font-semibold">
        <Link className="text-link" to={link}>
          {post ? item.postTitle : `Comment on “${item.postTitle}”`}
        </Link>
      </h2>
      {item.content && <p className="mt-2 line-clamp-4 whitespace-pre-line text-[15px]">{item.content}</p>}
      {item.status === "HIDDEN" && (
        <Alert tone="info" className="mt-3">
          Hidden after {item.reports} reports. Restore it or remove it.
        </Alert>
      )}
      <p className="mt-3 font-semibold">{reportSummary(item.reasons)}</p>
      {item.details.length > 0 && (
        <ul className="mt-1 grid gap-1 text-[15px] text-muted">
          {item.details.map((detail, i) => (
            <li key={i}>“{detail}”</li>
          ))}
        </ul>
      )}
      <div className="field mt-4">
        <label htmlFor={`reason-${item.id}`}>Reason</label>
        <input
          id={`reason-${item.id}`}
          className="input"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          maxLength={500}
          aria-describedby={`reason-hint-${item.id}`}
        />
        <p id={`reason-hint-${item.id}`} className="hint">
          Needed to remove. The author sees it when you hide, remove or restore the {noun}.
        </p>
      </div>
      {problem && <Alert className="mt-3">{problem}</Alert>}
      <fieldset className="form-actions" disabled={busy}>
        <legend className="sr-only">Decide on this {noun}</legend>
        {item.status === "PUBLISHED" && (
          <button className="btn btn-secondary btn-sm" type="button" onClick={() => act("dismiss")}>
            Keep
          </button>
        )}
        <ModerationButtons status={item.status} onModerate={act} />
      </fieldset>
    </li>
  );
}

function ModLog({ faculty }) {
  const [items, setItems] = useState(null);
  const [nextCursor, setNextCursor] = useState(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    moderationApi
      .log(faculty)
      .then((page) => {
        setItems(page.items);
        setNextCursor(page.nextCursor);
      })
      .catch((err) => setError(err.message));
  }, [faculty]);

  async function loadMore() {
    setLoadingMore(true);
    setError("");
    try {
      const page = await moderationApi.log(faculty, nextCursor);
      setItems((current) => appendPage(current, page.items));
      setNextCursor(page.nextCursor);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoadingMore(false);
    }
  }

  return (
    <>
      {error && <Alert className="mt-4">{error}</Alert>}
      {items === null ? (
        !error && <p className="mt-6 text-muted">Loading…</p>
      ) : items.length === 0 ? (
        <div className="mt-6">
          <EmptyState icon={ScrollText}>
            Nothing in the log yet. Every hide, removal, restore and kept report in {faculty} shows up here.
          </EmptyState>
        </div>
      ) : (
        <ol className="panel rows mt-6">
          {items.map((entry) => (
            <li key={entry.id} className="px-5 py-3">
              <p>
                <strong>{entry.actor ?? "The system"}</strong> {VERBS[entry.action] ?? entry.action.toLowerCase()}{" "}
                {entry.targetType === "POST" ? "the post" : "a comment on"}{" "}
                <Link
                  className="text-link"
                  to={entry.commentId ? `/post/${entry.postId}#comment-${entry.commentId}` : `/post/${entry.postId}`}
                >
                  “{entry.postTitle}”
                </Link>
              </p>
              {entry.reason && <p className="mt-1 text-[15px] text-muted">Reason: {entry.reason}</p>}
              <div className="meta mt-1">
                <CommunityCode name={entry.community} />
                <TimeAgo value={entry.createdAt} />
              </div>
            </li>
          ))}
        </ol>
      )}
      {nextCursor && (
        <div className="mt-4 flex justify-center">
          <button type="button" className="btn btn-secondary" onClick={loadMore} disabled={loadingMore}>
            {loadingMore ? "Loading…" : "Load more"}
          </button>
        </div>
      )}
    </>
  );
}
