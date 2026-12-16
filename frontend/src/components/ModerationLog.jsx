import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { ScrollText } from "lucide-react";
import { Alert, CommunityCode, EmptyState, TimeAgo } from "./ui";
import { appendPage } from "../utils/feed";
import { suspensionLabel } from "../utils/format";

const VERBS = { HIDE: "hid", REMOVE: "removed", RESTORE: "restored", DISMISS: "dismissed the reports on" };

// The log of /mod/:faculty/log and of the admin's Audit, newest first, with Load more. load(cursor) returns a page;
// the parent gives the list a new key for a new query, so an answer for the old one cannot land in it.
export default function ModerationLog({ load, empty }) {
  const first = useRef(load);
  const [items, setItems] = useState(null);
  const [nextCursor, setNextCursor] = useState(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    first
      .current()
      .then((page) => {
        setItems(page.items);
        setNextCursor(page.nextCursor);
      })
      .catch((err) => setError(err.message));
  }, []);

  async function loadMore() {
    setLoadingMore(true);
    setError("");
    try {
      const page = await load(nextCursor);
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
          <EmptyState icon={ScrollText}>{empty}</EmptyState>
        </div>
      ) : (
        <ol className="panel rows mt-6">
          {items.map((entry) => (
            <li key={entry.id} className="px-5 py-3">
              <p>
                <strong>{entry.actor ?? "The system"}</strong> <Decision entry={entry} />
              </p>
              {entry.reason && <p className="mt-1 text-[15px] text-muted">Reason: {entry.reason}</p>}
              <div className="meta mt-1">
                {entry.community ? <CommunityCode name={entry.community} /> : entry.faculty && <span>{entry.faculty}</span>}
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

// What was decided: on a post or a comment, or (only in the Audit) the admin's decision on an account.
function Decision({ entry }) {
  const account = <strong>{entry.account}</strong>;
  switch (entry.action) {
    case "SUSPEND":
      return (
        <>
          suspended {account} {suspensionLabel(entry.until)}
        </>
      );
    case "UNSUSPEND":
      return <>lifted the suspension of {account}</>;
    case "APPOINT_MOD":
      return (
        <>
          made {account} a moderator of {entry.faculty}
        </>
      );
    case "REVOKE_MOD":
      return (
        <>
          removed {account} as moderator of {entry.faculty}
        </>
      );
    default:
      return (
        <>
          {VERBS[entry.action] ?? entry.action.toLowerCase()} {entry.targetType === "POST" ? "the post" : "a comment on"}{" "}
          <Link
            className="text-link"
            to={entry.commentId ? `/post/${entry.postId}#comment-${entry.commentId}` : `/post/${entry.postId}`}
          >
            “{entry.postTitle}”
          </Link>
        </>
      );
  }
}
