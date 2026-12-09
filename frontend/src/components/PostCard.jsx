import { useState } from "react";
import { Link } from "react-router-dom";
import { MessageCircle, Paperclip } from "lucide-react";
import VoteBar from "./VoteBar";
import { CommunityCode, TimeAgo, commentsLabel } from "./ui";
import { participationLock } from "../utils/permissions";
import { MATERIAL_KINDS } from "../utils/posts";

// One post in the feed: a flat sheet with a 1 px border, 12 px from the next (docs/DESIGN.md, Layout).
export default function PostCard({ post, onVote, user }) {
  // The entrance plays once: React re-inserts cards on a re-sort, which would restart it and blink the feed.
  const [entered, setEntered] = useState(false);
  return (
    <article
      className={entered ? "post-row" : "post-row is-entering"}
      onAnimationEnd={(e) => e.target === e.currentTarget && setEntered(true)}
    >
      <VoteBar
        score={post.score}
        userVote={post.userVote}
        onVote={onVote}
        disabled={!user}
        lockedReason={participationLock(user, post.faculty)}
      />
      <div className="min-w-0">
        <div className="meta">
          <CommunityCode name={post.community} />
          <PostBadges post={post} />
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
          {post.attachments?.length > 0 && (
            <span className="inline-flex items-center gap-1.5">
              <Paperclip size={16} strokeWidth={1.75} aria-hidden="true" />
              {post.attachments.length === 1 ? "1 file" : `${post.attachments.length} files`}
            </span>
          )}
        </div>
      </div>
    </article>
  );
}

// What kind of post it is, before the author: pinned, an announcement, or a material and its course.
export function PostBadges({ post }) {
  return (
    <>
      {post.pinned && <span className="post-badge post-badge-strong">Pinned</span>}
      {post.type === "ANNOUNCEMENT" && <span className="post-badge post-badge-strong">Announcement</span>}
      {post.material && (
        <span className="post-badge">
          {MATERIAL_KINDS[post.material.kind]} · {post.material.courseName}
        </span>
      )}
    </>
  );
}

// The photo is processed before the post is saved, so a post either has a finished image or none.
export function PostImage({ post }) {
  if (!post.imageUrl) return null;
  return (
    <div className="post-image">
      <img src={post.imageUrl} alt={post.title} loading="lazy" />
    </div>
  );
}
