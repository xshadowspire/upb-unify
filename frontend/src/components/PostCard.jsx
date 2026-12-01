import { Link } from "react-router-dom";
import VoteBar from "./VoteBar";
import { formatRelative } from "../utils/format";

export default function PostCard({ post, onVote, canVote }) {
  return (
    <article className="card post-card group">
      <VoteBar score={post.score} userVote={post.userVote} onVote={onVote} disabled={!canVote} />
      <div className="post-body">
        <div className="meta">
          <Link className="rounded-md bg-blue-50 px-2 py-0.5 !text-blue-800 hover:bg-blue-100" to={`/c/${post.subreddit}`}>c/{post.subreddit}</Link>
          <span>·</span>
          <span>u/{post.author}</span>
          <span>·</span>
          <span>{formatRelative(post.createdAt)}</span>
        </div>
        <h2 className="post-title text-slate-900 transition-colors group-hover:text-blue-800">
          <Link to={`/post/${post.id}`} className="focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-500">{post.title}</Link>
        </h2>
        {post.content ? <p className="post-content leading-relaxed">{post.content}</p> : null}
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
        <div className="mt-4 flex items-center gap-2 border-t border-slate-100 pt-3 text-sm text-slate-500">
          <Link className="inline-flex items-center gap-1.5 rounded-lg px-2 py-1 font-medium transition hover:bg-blue-50 hover:text-blue-800" to={`/post/${post.id}`}>
            <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
              <path d="M21 11.5a8.4 8.4 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.4 8.4 0 0 1-3.8-.9L3 21l1.9-5.7a8.4 8.4 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.4 8.4 0 0 1 3.8-.9h.5a8.5 8.5 0 0 1 8 8v.5Z" />
            </svg>
            {post.commentCount || 0} comments
          </Link>
        </div>
      </div>
    </article>
  );
}
