import PostCard from "./PostCard";

// Shared by the feed and the community page: loading rows, empty state, list, "load more".
export default function PostList({ posts, loading, canVote, onVote, empty, nextCursor, loadingMore, onLoadMore }) {
  if (loading) {
    return (
      <div className="post-stack" aria-busy="true" aria-label="Loading posts">
        {[0, 1, 2].map((i) => (
          <div className="post-row" key={i}>
            <span className="skeleton mx-auto h-[76px] w-7" />
            <div>
              <span className="skeleton h-4 w-40" />
              <span className="skeleton mt-3 h-5 w-4/5" />
              <span className="skeleton mt-2 h-4 w-full" />
              <span className="skeleton mt-2 h-4 w-2/3" />
            </div>
          </div>
        ))}
      </div>
    );
  }

  // Search filters only the loaded pages, so "load more" stays even when nothing matches yet.
  const more = nextCursor && (
    <div className="mt-4 flex justify-center">
      <button type="button" className="btn btn-secondary" onClick={onLoadMore} disabled={loadingMore}>
        {loadingMore ? "Loading…" : "Load more posts"}
      </button>
    </div>
  );

  return (
    <>
      {posts.length ? (
        <div className="post-stack">
          {posts.map((post) => (
            <PostCard key={post.id} post={post} canVote={canVote} onVote={(type) => onVote(post.id, type)} />
          ))}
        </div>
      ) : (
        <div className="panel">{empty}</div>
      )}
      {more}
    </>
  );
}
