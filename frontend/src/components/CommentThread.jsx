import { useState } from "react";
import VoteBar from "./VoteBar";
import { formatRelative } from "../utils/format";

function CommentItem({ comment, user, onVote, onReply, onEdit, onDelete }) {
  const [replyOpen, setReplyOpen] = useState(false);
  const [reply, setReply] = useState("");
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(comment.content);
  const mine = user?.username === comment.author;

  return (
    <div className="comment">
      <div style={{ display: "grid", gridTemplateColumns: "44px minmax(0, 1fr)" }}>
        <VoteBar
          score={comment.score}
          userVote={comment.userVote}
          disabled={!user}
          onVote={(type) => onVote(comment.id, type)}
        />
        <div>
          <div className="comment-head">
            <strong>u/{comment.author}</strong>
            <span className="muted">{formatRelative(comment.createdAt)}</span>
          </div>
          {editing ? (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                onEdit(comment.id, draft);
                setEditing(false);
              }}
            >
              <div className="field">
                <textarea value={draft} onChange={(e) => setDraft(e.target.value)} maxLength={1000} />
              </div>
              <div className="actions">
                <button className="btn small" type="submit">
                  Save
                </button>
                <button className="btn ghost small" type="button" onClick={() => setEditing(false)}>
                  Cancel
                </button>
              </div>
            </form>
          ) : (
            <p className="post-content">{comment.content}</p>
          )}
          <div className="actions">
            {user && (
              <button className="btn ghost small" type="button" onClick={() => setReplyOpen((v) => !v)}>
                Reply
              </button>
            )}
            {mine && (
              <>
                <button className="btn ghost small" type="button" onClick={() => setEditing(true)}>
                  Edit
                </button>
                <button className="btn ghost small" type="button" onClick={() => onDelete(comment.id)}>
                  Delete
                </button>
              </>
            )}
          </div>
          {replyOpen && (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (!reply.trim()) return;
                onReply(comment.id, reply.trim());
                setReply("");
                setReplyOpen(false);
              }}
            >
              <div className="field">
                <textarea
                  value={reply}
                  onChange={(e) => setReply(e.target.value)}
                  placeholder="Write a reply"
                  maxLength={1000}
                />
              </div>
              <button className="btn small" type="submit">
                Post reply
              </button>
            </form>
          )}
        </div>
      </div>
      {comment.replies?.length > 0 && (
        <div className="replies">
          {comment.replies.map((child) => (
            <CommentItem
              key={child.id}
              comment={child}
              user={user}
              onVote={onVote}
              onReply={onReply}
              onEdit={onEdit}
              onDelete={onDelete}
            />
          ))}
        </div>
      )}
    </div>
  );
}

export default function CommentThread(props) {
  if (!props.comments?.length) {
    return <div className="empty">No comments yet. Start the discussion.</div>;
  }
  return (
    <div>
      {props.comments.map((comment) => (
        <CommentItem key={comment.id} comment={comment} {...props} />
      ))}
    </div>
  );
}
