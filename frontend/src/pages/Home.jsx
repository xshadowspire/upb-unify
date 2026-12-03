import { useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { MessagesSquare, SearchX } from "lucide-react";
import { communitiesApi, postsApi } from "../api/client";
import PostList from "../components/PostList";
import { Alert, CommunityCode, EmptyState } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { withViewTransition } from "../utils/motion";

export default function Home() {
  const { user } = useAuth();
  const [params] = useSearchParams();
  const rawQuery = (params.get("q") || "").trim();
  const query = rawQuery.toLowerCase();
  const [posts, setPosts] = useState([]);
  const [nextCursor, setNextCursor] = useState(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const [communities, setCommunities] = useState([]);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [sort, setSort] = useState("new");

  // Each post carries a view-transition-name, so the reorder slides every sheet to its new place.
  function changeSort(next) {
    if (next !== sort) withViewTransition(() => setSort(next));
  }

  useEffect(() => {
    let cancelled = false;
    Promise.all([postsApi.list(), communitiesApi.list()])
      .then(([page, nextCommunities]) => {
        if (cancelled) return;
        setPosts(page.items);
        setNextCursor(page.nextCursor);
        setCommunities(nextCommunities || []);
      })
      .catch((err) => {
        if (!cancelled) setError(err.message);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const visible = useMemo(() => {
    const filtered = query
      ? posts.filter(
          (post) =>
            post.title?.toLowerCase().includes(query) ||
            post.content?.toLowerCase().includes(query) ||
            post.subreddit?.toLowerCase().includes(query)
        )
      : [...posts];
    return filtered.sort((a, b) =>
      sort === "top" ? (b.score || 0) - (a.score || 0) : new Date(b.createdAt || 0) - new Date(a.createdAt || 0)
    );
  }, [posts, query, sort]);

  async function loadMore() {
    setLoadingMore(true);
    try {
      const page = await postsApi.list(nextCursor);
      setPosts((current) => [...current, ...page.items]);
      setNextCursor(page.nextCursor);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoadingMore(false);
    }
  }

  async function vote(postId, voteType) {
    if (!user) return;
    try {
      const result = await postsApi.vote(postId, voteType);
      setPosts((current) => current.map((post) => (post.id === postId ? { ...post, ...result } : post)));
    } catch (err) {
      setError(err.message);
    }
  }

  // Only the first load can leave an error with no posts; then "nobody has posted" would be false.
  const loadFailed = Boolean(error) && posts.length === 0;

  const empty = query ? (
    <EmptyState icon={SearchX}>
      No posts match “{rawQuery}”{nextCursor ? " in the posts loaded so far" : ""}. Try another word, or clear the search.
    </EmptyState>
  ) : (
    <EmptyState
      icon={MessagesSquare}
      action={
        <Link className="btn btn-secondary" to={user ? "/submit" : "/register"}>
          {user ? "Write the first post" : "Create an account"}
        </Link>
      }
    >
      Nobody has posted yet. Start the first discussion.
    </EmptyState>
  );

  return (
    <main id="main" className="shell page">
      <div className="with-rail">
        <section aria-labelledby="feed-title">
          {!user && (
            <p className="panel mb-5 px-4 py-2.5 text-[15px]">
              Discussions from every Politehnica faculty.{" "}
              <Link className="text-link" to="/register">
                Create an account
              </Link>{" "}
              to post and vote.
            </p>
          )}
          <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
            <h1 id="feed-title">{query ? `Results for “${rawQuery}”` : "Feed"}</h1>
            <div className="segmented" role="group" aria-label="Sort posts">
              <button type="button" aria-pressed={sort === "new"} onClick={() => changeSort("new")}>
                Latest
              </button>
              <button type="button" aria-pressed={sort === "top"} onClick={() => changeSort("top")}>
                Top
              </button>
            </div>
          </div>
          {error && <Alert className="mb-4">{error}</Alert>}
          {!loadFailed && (
            <PostList
              posts={visible}
              loading={loading}
              canVote={Boolean(user)}
              onVote={vote}
              empty={empty}
              nextCursor={nextCursor}
              loadingMore={loadingMore}
              onLoadMore={loadMore}
            />
          )}
        </section>

        <aside className="rail" aria-labelledby="communities-title">
          <div className="panel overflow-hidden">
            <div className="flex items-baseline justify-between px-5 pb-3 pt-4">
              <h2 id="communities-title" className="section-title">
                Communities
              </h2>
              {!loading && !loadFailed && <span className="num text-sm text-muted">{communities.length}</span>}
            </div>
            {communities.length > 0 ? (
              <ul className="directory rows border-t border-line">
                {communities.slice(0, 8).map((community) => (
                  <li key={community.id || community.name}>
                    <Link className="px-5 py-2.5 hover:bg-surface-muted" to={`/c/${community.name}`}>
                      <CommunityCode name={community.name} link={false} />
                      <span className="line-clamp-2 min-w-0 text-[15px] leading-5">{community.displayName || community.name}</span>
                      <span className="num text-sm text-muted" title="Posts">
                        {community.postCount || 0}
                        <span className="sr-only"> posts</span>
                      </span>
                    </Link>
                  </li>
                ))}
              </ul>
            ) : (
              !loading && !loadFailed && <p className="border-t border-line px-5 py-4 text-sm text-muted">No communities yet.</p>
            )}
            <div className="flex items-center justify-between gap-3 border-t border-line px-5 py-3">
              <Link className="text-link text-sm" to="/communities">
                All communities
              </Link>
              {user && (
                <Link className="btn btn-secondary btn-sm" to="/communities/new">
                  New community
                </Link>
              )}
            </div>
          </div>
        </aside>
      </div>
    </main>
  );
}
