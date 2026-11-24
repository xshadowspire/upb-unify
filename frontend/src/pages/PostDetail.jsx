import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { commentsApi, postsApi } from "../api/client";
import CommentThread from "../components/CommentThread";
import VoteBar from "../components/VoteBar";
import { useAuth } from "../context/AuthContext";
import { formatRelative } from "../utils/format";

export default function PostDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [post, setPost] = useState(null);
  const [comments, setComments] = useState([]);
  const [error, setError] = useState("");
  const [editing, setEditing] = useState(false);
  const [commentText, setCommentText] = useState("");

  async function load() {
    const [nextPost, nextComments] = await Promise.all([postsApi.get(id), commentsApi.list(id)]);
    setPost(nextPost);
    setComments(nextComments || []);
  }

  useEffect(() => {
    load().catch((err) => setError(err.message));
  }, [id]);

  async function votePost(voteType) {
    const result = await postsApi.vote(id, voteType);
    setPost((current) => ({ ...current, ...result }));
  }

  async function savePost(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const updated = await postsApi.update(id, {
      title: String(form.get("title")),
      content: String(form.get("content") || ""),
    });
    setPost(updated);
    setEditing(false);
  }

  async function removePost() {
    if (!window.confirm("Delete this post?")) return;
    await postsApi.remove(id);
    navigate("/");
  }

  async function addComment(parentId, content) {
    await commentsApi.create(id, content, parentId);
    await load();
  }

  if (error && !post) {
    return (
      <main className="page">
        <div className="alert">{error}</div>
      </main>
    );
  }

  if (!post) {
    return (
      <main className="page">
        <div className="card empty">Loading post…</div>
      </main>
    );
  }

  const mine = user?.username === post.author;

  return (
    <main className="page" style={{ maxWidth: 820 }}>
      <article className="card post-card">
        <VoteBar score={post.score} userVote={post.userVote} disabled={!user} onVote={votePost} />
        <div className="post-body">
          <div className="meta">
            <Link to={`/c/${post.subreddit}`}>c/{post.subreddit}</Link>
            <span>· u/{post.author} · {formatRelative(post.createdAt)}</span>
          </div>
          {editing ? (
            <form onSubmit={savePost}>
              <div className="field">
                <input name="title" defaultValue={post.title} required minLength={3} maxLength={300} />
              </div>
              <div className="field">
                <textarea name="content" defaultValue={post.content || ""} maxLength={10000} />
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
            <>
              <h1 className="post-title">{post.title}</h1>
              {post.content ? <p className="post-content">{post.content}</p> : null}
            </>
          )}
          {post.imageStatus === "PENDING" && (
            <div className="post-image">
              <div className="image-pending">Image is processing…</div>
            </div>
          )}
          {post.imageUrl && post.imageStatus !== "FAILED" && post.imageStatus !== "PENDING" && (
            <div className="post-image">
              <img src={post.imageUrl} alt="" />
            </div>
          )}
          {mine && !editing && (
            <div className="actions">
              <button className="btn ghost small" type="button" onClick={() => setEditing(true)}>
                Edit
              </button>
              <button className="btn danger small" type="button" onClick={removePost}>
                Delete
              </button>
            </div>
          )}
        </div>
      </article>

      <section className="card sidebar-card" style={{ marginTop: 16 }}>
        <h3>Comments</h3>
        {user ? (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (!commentText.trim()) return;
              addComment(null, commentText.trim()).then(() => setCommentText(""));
            }}
          >
            <div className="field">
              <textarea
                value={commentText}
                onChange={(e) => setCommentText(e.target.value)}
                placeholder="Share a thought"
                maxLength={1000}
              />
            </div>
            <button className="btn small" type="submit">
              Comment
            </button>
          </form>
        ) : (
          <p className="muted">
            <Link to="/login">Log in</Link> to comment.
          </p>
        )}
        <CommentThread
          comments={comments}
          user={user}
          onVote={async (commentId, voteType) => {
            await commentsApi.vote(commentId, voteType);
            await load();
          }}
          onReply={(parentId, content) => addComment(parentId, content)}
          onEdit={async (commentId, content) => {
            await commentsApi.update(commentId, content);
            await load();
          }}
          onDelete={async (commentId) => {
            await commentsApi.remove(commentId);
            await load();
          }}
        />
      </section>
    </main>
  );
}
