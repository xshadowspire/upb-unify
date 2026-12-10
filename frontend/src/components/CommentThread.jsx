import { useEffect, useRef, useState } from "react";
import { Pencil, Reply, Trash2 } from "lucide-react";
import VoteBar from "./VoteBar";
import { TimeAgo } from "./ui";

const small = { size: 16, strokeWidth: 1.75, "aria-hidden": true };
// Same limit as CommentService.MAX_COMMENT_LEVEL: the API refuses replies below the 15th level.
const MAX_LEVEL = 15;

// canReply: the viewer may take part in this post's community; canModerate: they may delete anyone's comment.
function CommentItem({ comment, level, user, canReply, canModerate, voteLock, freshId, onVote, onReply, onEdit, onDelete }) {
  const [replyOpen, setReplyOpen] = useState(false);
  const [reply, setReply] = useState("");
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(comment.content);
  const mine = user?.username === comment.author;
  const fresh = comment.id === freshId;
  const self = useRef(null);

  // A comment you just posted is brought into view, then its wash (CSS .is-fresh) fades out. One opened from a
  // notification link (#comment-<id>) is centred, so the thread around it shows too.
  useEffect(() => {
    if (!fresh) return;
    const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const linked = window.location.hash === `#comment-${comment.id}`;
    self.current?.scrollIntoView({ block: linked ? "center" : "nearest", behavior: reduce ? "auto" : "smooth" });
  }, [fresh, comment.id]);

  return (
    <li ref={self} className={`comment${fresh ? " is-fresh" : ""}`}>
      <div className="meta">
        <span className="author">{comment.author}</span>
        <TimeAgo value={comment.createdAt} />
      </div>
      {editing ? (
        <form
          className="reveal mt-2"
          onSubmit={async (e) => {
            e.preventDefault();
            if (await onEdit(comment.id, draft)) setEditing(false); // on failure the form stays open with the text
          }}
        >
          <label className="sr-only" htmlFor={`edit-${comment.id}`}>
            Edit comment
          </label>
          <textarea id={`edit-${comment.id}`} className="input" value={draft} onChange={(e) => setDraft(e.target.value)} maxLength={2000} />
          <div className="mt-2 flex gap-2">
            <button className="btn btn-primary btn-sm" type="submit">
              Save
            </button>
            <button className="btn btn-ghost btn-sm" type="button" onClick={() => setEditing(false)}>
              Cancel
            </button>
          </div>
        </form>
      ) : (
        <p className="prose-body mt-1">{comment.content}</p>
      )}
      <div className="comment-actions">
        {/* A deleted comment keeps its place for the replies, but takes no votes or new replies. */}
        {!comment.deleted && (
          <VoteBar
            layout="inline"
            score={comment.score}
            userVote={comment.userVote}
            disabled={!user}
            lockedReason={voteLock}
            onVote={(type) => onVote(comment.id, type)}
          />
        )}
        {user && canReply && onReply && !comment.deleted && level < MAX_LEVEL && (
          <button className="btn btn-ghost btn-sm" type="button" aria-expanded={replyOpen} onClick={() => setReplyOpen((v) => !v)}>
            <Reply {...small} />
            Reply
          </button>
        )}
        {mine && !editing && (
          <button className="btn btn-ghost btn-sm" type="button" onClick={() => setEditing(true)}>
            <Pencil {...small} />
            Edit
          </button>
        )}
        {(mine || canModerate) && !comment.deleted && !editing && (
          <button className="btn btn-ghost btn-sm" type="button" onClick={() => onDelete(comment.id)}>
            <Trash2 {...small} />
            Delete
          </button>
        )}
      </div>
      {replyOpen && (
        <form
          className="reveal mt-2"
          onSubmit={async (e) => {
            e.preventDefault();
            if (!reply.trim()) return;
            if (await onReply(comment.id, reply.trim())) {
              setReply("");
              setReplyOpen(false);
            }
          }}
        >
          <label className="sr-only" htmlFor={`reply-${comment.id}`}>
            Reply to {comment.author}
          </label>
          <textarea
            id={`reply-${comment.id}`}
            className="input"
            value={reply}
            onChange={(e) => setReply(e.target.value)}
            placeholder={`Reply to ${comment.author}`}
            maxLength={1000}
          />
          <div className="mt-2 flex gap-2">
            <button className="btn btn-primary btn-sm" type="submit">
              Post reply
            </button>
            <button className="btn btn-ghost btn-sm" type="button" onClick={() => setReplyOpen(false)}>
              Cancel
            </button>
          </div>
        </form>
      )}
      {comment.replies?.length > 0 && (
        <ul className="comment-list mt-1">
          {comment.replies.map((child) => (
            <CommentItem
              key={child.id}
              comment={child}
              level={level + 1}
              user={user}
              canReply={canReply}
              canModerate={canModerate}
              voteLock={voteLock}
              freshId={freshId}
              onVote={onVote}
              onReply={onReply}
              onEdit={onEdit}
              onDelete={onDelete}
            />
          ))}
        </ul>
      )}
    </li>
  );
}

export default function CommentThread(props) {
  if (!props.comments?.length) {
    return <p className="mt-4 text-muted">No comments yet. Start the discussion.</p>;
  }
  return (
    <ul className="comment-list">
      {props.comments.map((comment) => (
        <CommentItem key={comment.id} comment={comment} level={1} {...props} />
      ))}
    </ul>
  );
}

export function countComments(list = []) {
  return list.reduce((sum, c) => sum + 1 + countComments(c.replies), 0);
}
