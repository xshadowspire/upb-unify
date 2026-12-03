import { useState } from "react";
import { Link } from "react-router-dom";
import { LoaderCircle, MessageCircle } from "lucide-react";
import VoteBar from "./VoteBar";
import { CommunityCode, TimeAgo, commentsLabel } from "./ui";

// One post in the feed: a flat sheet with a 1 px border, 12 px from the next (docs/DESIGN.md, Layout).
export default function PostCard({ post, onVote, canVote }) {
  // The entrance plays once: React re-inserts cards on a re-sort, which would restart it and blink the feed.
  const [entered, setEntered] = useState(false);
  return (
    <article
      className={entered ? "post-row" : "post-row is-entering"}
      style={{ viewTransitionName: `post-${post.id}` }}
      onAnimationEnd={(e) => e.target === e.currentTarget && setEntered(true)}
    >
      <VoteBar score={post.score} userVote={post.userVote} onVote={onVote} disabled={!canVote} />
      <div className="min-w-0">
        <div className="meta">
          <CommunityCode name={post.subreddit} />
          <span className="author">{post.author}</span>
          <TimeAgo value={post.createdAt} />
        </div>
        <h2 className="post-row-title">
          <Link to={`/post/${post.id}`}>{post.title}</Link>
        </h2>
        {post.content ? <p className="excerpt">{post.content}</p> : null}
        <PostImage post={post} />
        <div className="row-footer">
          <Link to={`/post/${post.id}#comments`}>
            <MessageCircle size={16} strokeWidth={1.75} aria-hidden="true" />
            {commentsLabel(post.commentCount)}
          </Link>
        </div>
      </div>
    </article>
  );
}

export function PostImage({ post }) {
  if (post.imageStatus === "PENDING") {
    return (
      <div className="post-image image-pending">
        <LoaderCircle size={16} strokeWidth={1.75} className="animate-spin" aria-hidden="true" />
        The image is being processed.
      </div>
    );
  }
  if (!post.imageUrl || post.imageStatus === "FAILED") return null;
  return (
    <div className="post-image">
      <img src={post.imageUrl} alt={post.title} loading="lazy" />
    </div>
  );
}
