import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import { ArrowLeft, Download, FileText, MessageCircle, Pencil, Pin, PinOff, Trash2 } from "lucide-react";
import { attachmentsApi, commentsApi, postsApi } from "../api/client";
import CommentThread, { countComments } from "../components/CommentThread";
import { PostBadges, PostImage } from "../components/PostCard";
import VoteBar from "../components/VoteBar";
import { Alert, CommunityCode, TimeAgo, commentsLabel } from "../components/ui";
import useTitle from "../components/useTitle";
import { useAuth } from "../context/AuthContext";
import NotFound from "./NotFound";
import { canModerate, canParticipate, participationLock } from "../utils/permissions";
import { formatSize } from "../utils/format";
import { MATERIAL_KINDS } from "../utils/posts";

const small = { size: 16, strokeWidth: 1.75, "aria-hidden": true };

export default function PostDetail() {
  const { id } = useParams();
  const { hash } = useLocation();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [post, setPost] = useState(null);
  const [comments, setComments] = useState([]);
  const [error, setError] = useState("");
  const [editing, setEditing] = useState(false);
  const [commentText, setCommentText] = useState("");
  const [freshId, setFreshId] = useState(null);
  const [missing, setMissing] = useState(false);
  useTitle(post?.title);

  async function load() {
    const [nextPost, nextComments] = await Promise.all([postsApi.get(id), commentsApi.list(id)]);
    setPost(nextPost);
    setComments(nextComments || []);
  }

  // A notification links to #comment-<id>: that comment is brought into view like one you just posted.
  // The hash is a dependency so a second notification for the same post loads the new comment too.
  useEffect(() => {
    setMissing(false);
    load()
      .then(() => setFreshId(hash.startsWith("#comment-") ? hash.slice("#comment-".length) : null))
      .catch((err) => {
        setError(err.message);
        setMissing(err.status === 404);
      });
  }, [id, hash]);

  // Every action reports its failure in the page instead of failing silently, and tells the caller
  // whether it worked, so a form clears only after its text was saved.
  const act = (fn) => async (...args) => {
    setError("");
    try {
      await fn(...args);
      return true;
    } catch (err) {
      setError(err.message);
      return false;
    }
  };

  const votePost = act(async (voteType) => {
    const result = await postsApi.vote(id, voteType);
    setPost((current) => ({ ...current, ...result }));
  });

  const savePost = act(async (event) => {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const updated = await postsApi.update(id, {
      title: String(form.get("title")),
      content: String(form.get("content") || ""),
    });
    setPost(updated);
    setEditing(false);
  });

  const togglePin = act(async () => {
    setPost(await (post.pinned ? postsApi.unpin(id) : postsApi.pin(id)));
  });

  const removePost = act(async () => {
    if (!window.confirm("Delete this post? It will show as [deleted] and its comments stay. This cannot be undone.")) return;
    await postsApi.remove(id);
    navigate("/");
  });

  const addComment = act(async (parentId, content) => {
    const created = await commentsApi.create(id, content, parentId);
    await load();
    setFreshId(created?.id ?? null);
    if (!parentId) setCommentText("");
  });

  // A deleted or mistyped post: the not-found page, which also keeps it out of search engines.
  if (missing) return <NotFound />;

  if (!post) {
    return (
      <main id="main" className="shell page page-narrow">
        {error ? (
          <Alert>{error}</Alert>
        ) : (
          <div className="panel panel-pad" aria-busy="true" aria-label="Loading post">
            <span className="skeleton h-4 w-48" />
            <span className="skeleton mt-4 h-8 w-4/5" />
            <span className="skeleton mt-4 h-4 w-full" />
            <span className="skeleton mt-2 h-4 w-3/4" />
          </div>
        )}
      </main>
    );
  }

  const mine = user?.username === post.author;
  // Moderators of the post's faculty and the admin may delete anyone's post and comments there.
  const moderator = canModerate(user, post.faculty);
  const member = canParticipate(user, post.faculty);
  const lock = participationLock(user, post.faculty);
  const total = countComments(comments);

  return (
    <main id="main" className="shell page page-narrow">
      <Link to={`/c/${post.community}`} className="mb-4 inline-flex min-h-6 items-center gap-1.5 text-sm text-muted hover:text-fg">
        <ArrowLeft {...small} />
        Back to {post.community}
      </Link>
      {error && <Alert className="mb-4">{error}</Alert>}

      <article className="panel panel-pad">
        <div className="meta">
          <CommunityCode name={post.community} />
          <PostBadges post={post} />
          <span className="author">{post.author}</span>
          <TimeAgo value={post.createdAt} />
        </div>
        {editing ? (
          <form className="reveal mt-5" onSubmit={savePost}>
            <div className="field">
              <label htmlFor="title">Title</label>
              {/* Saved formatting takes 2 chars per bold letter, so the edit fields allow twice the length; the server counts characters. */}
              <input id="title" className="input" name="title" defaultValue={post.title} required minLength={3} maxLength={300} />
            </div>
            <div className="field">
              <label htmlFor="content">Text</label>
              <textarea id="content" className="input" name="content" defaultValue={post.content || ""} maxLength={20000} />
            </div>
            <div className="form-actions">
              <button className="btn btn-primary" type="submit">
                Save changes
              </button>
              <button className="btn btn-ghost" type="button" onClick={() => setEditing(false)}>
                Cancel
              </button>
            </div>
          </form>
        ) : (
          <>
            <h1 className="mt-3">{post.title}</h1>
            {post.content ? <p className="prose-body mt-4">{post.content}</p> : null}
          </>
        )}
        {post.material && (
          <dl className="material-grid mt-5">
            <div>
              <dt>Course</dt>
              <dd>{post.material.courseName}</dd>
            </div>
            <div>
              <dt>Year</dt>
              <dd>{post.material.studyYear}</dd>
            </div>
            <div>
              <dt>Semester</dt>
              <dd>{post.material.semester}</dd>
            </div>
            <div>
              <dt>Kind</dt>
              <dd>{MATERIAL_KINDS[post.material.kind]}</dd>
            </div>
          </dl>
        )}
        {post.attachments?.length > 0 && (
          <ul className="file-list mt-4" aria-label="Files">
            {post.attachments.map((file) => (
              <li key={file.id}>
                <FileText size={18} strokeWidth={1.75} aria-hidden="true" />
                <span className="file-name">{file.name}</span>
                <span className="num text-sm text-muted">{formatSize(file.size)}</span>
                <a className="btn btn-ghost btn-sm" href={attachmentsApi.downloadUrl(file.id)} aria-label={`Download ${file.name}`}>
                  <Download size={16} strokeWidth={1.75} aria-hidden="true" />
                  Download
                </a>
              </li>
            ))}
          </ul>
        )}
        <PostImage post={post} />
        <div className="mt-6 flex flex-wrap items-center gap-2">
          {!post.deleted && (
            <VoteBar layout="row" score={post.score} userVote={post.userVote} disabled={!user} lockedReason={lock} onVote={votePost} />
          )}
          <a href="#comments" className="btn btn-ghost btn-sm">
            <MessageCircle {...small} />
            {commentsLabel(total)}
          </a>
          {(mine || (moderator && !post.deleted)) && !editing && (
            <div className="ml-auto flex gap-1">
              {/* Pinned posts open the community's page; at most 3 per community. */}
              {moderator && !post.deleted && (
                <button className="btn btn-ghost btn-sm" type="button" onClick={togglePin}>
                  {post.pinned ? <PinOff {...small} /> : <Pin {...small} />}
                  {post.pinned ? "Unpin" : "Pin"}
                </button>
              )}
              {mine && (
                <button className="btn btn-ghost btn-sm" type="button" onClick={() => setEditing(true)}>
                  <Pencil {...small} />
                  Edit
                </button>
              )}
              <button className="btn btn-ghost btn-sm" type="button" onClick={removePost}>
                <Trash2 {...small} />
                Delete
              </button>
            </div>
          )}
        </div>
      </article>

      <section id="comments" className="panel panel-pad mt-6 scroll-mt-20" aria-labelledby="comments-title">
        <h2 id="comments-title">
          Comments <span className="num font-normal text-muted">{total}</span>
        </h2>
        {post.deleted ? (
          <p className="mt-3 text-muted">This post is deleted. Its comments stay, but no new ones can be added.</p>
        ) : lock ? (
          <p className="mt-3 text-muted">{lock}. Everyone can read.</p>
        ) : user ? (
          <form
            className="mt-4"
            onSubmit={(e) => {
              e.preventDefault();
              if (commentText.trim()) addComment(null, commentText.trim());
            }}
          >
            <label className="sr-only" htmlFor="new-comment">
              Write a comment
            </label>
            <textarea
              id="new-comment"
              className="input"
              value={commentText}
              onChange={(e) => setCommentText(e.target.value)}
              placeholder="Write a comment"
              maxLength={1000}
            />
            <div className="mt-3 flex justify-end">
              <button className="btn btn-primary" type="submit" disabled={!commentText.trim()}>
                Comment
              </button>
            </div>
          </form>
        ) : (
          <p className="mt-3 text-muted">
            <Link className="text-link" to="/login">
              Log in
            </Link>{" "}
            to comment.
          </p>
        )}
        <CommentThread
          comments={comments}
          user={user}
          canReply={member}
          canModerate={moderator}
          voteLock={lock}
          freshId={freshId}
          onVote={act(async (commentId, voteType) => {
            await commentsApi.vote(commentId, voteType);
            await load();
          })}
          onReply={post.deleted ? null : (parentId, content) => addComment(parentId, content)}
          onEdit={act(async (commentId, content) => {
            await commentsApi.update(commentId, content);
            await load();
          })}
          onDelete={act(async (commentId) => {
            if (!window.confirm("Delete this comment?")) return;
            await commentsApi.remove(commentId);
            await load();
          })}
        />
      </section>
    </main>
  );
}
