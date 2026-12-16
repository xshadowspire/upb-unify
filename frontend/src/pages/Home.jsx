import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { MessagesSquare, SearchX } from "lucide-react";
import { communitiesApi, postsApi } from "../api/client";
import PostList from "../components/PostList";
import { Alert, CommunityCode, EmptyState } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { FEED_SORTS, FEED_TYPES, appendPage, feedFor, feedScopes, readFeedChoice, saveFeedChoice } from "../utils/feed";

export default function Home() {
  const { user, loading: authLoading } = useAuth();
  const [params] = useSearchParams();
  const rawQuery = (params.get("q") || "").trim();
  const query = rawQuery.toLowerCase();
  const [posts, setPosts] = useState([]);
  const [nextCursor, setNextCursor] = useState(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const [communities, setCommunities] = useState([]);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [choice, setChoice] = useState(readFeedChoice);
  const feed = feedFor(user, choice);
  const scopes = feedScopes(user);
  // Counts the feeds loaded so far: a "Load more" answer that arrives after a switch belongs to the old feed.
  const feedVersion = useRef(0);

  // From the saved choice, not from feed: a visitor's "All" would otherwise replace the student's tab for good.
  function choose(changes) {
    const next = { ...choice, ...changes };
    setChoice(next);
    saveFeedChoice(next);
  }

  useEffect(() => {
    let cancelled = false;
    communitiesApi
      .list()
      .then((list) => {
        if (!cancelled) setCommunities(list || []);
      })
      .catch((err) => {
        if (!cancelled) setError(err.message);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    // The saved tab may need the account: wait until the session is back, or a student would land on "All".
    if (authLoading) return undefined;
    feedVersion.current += 1;
    let cancelled = false;
    setLoading(true);
    setError("");
    postsApi
      .feed({ scope: feed.scope, sort: feed.sort, type: feed.type })
      .then((page) => {
        if (cancelled) return;
        setPosts(page.items);
        setNextCursor(page.nextCursor);
      })
      .catch((err) => {
        if (cancelled) return;
        setPosts([]);
        setNextCursor(null);
        setError(err.message);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [authLoading, feed.scope, feed.sort, feed.type]);

  // The server already sends the feed in the chosen order.
  const visible = useMemo(
    () =>
      query
        ? posts.filter(
            (post) =>
              post.title?.toLowerCase().includes(query) ||
              post.content?.toLowerCase().includes(query) ||
              post.community?.toLowerCase().includes(query)
          )
        : posts,
    [posts, query]
  );

  async function loadMore() {
    const version = feedVersion.current;
    setLoadingMore(true);
    try {
      const page = await postsApi.feed({ ...feed, cursor: nextCursor });
      if (version !== feedVersion.current) return;
      setPosts((current) => appendPage(current, page.items));
      setNextCursor(page.nextCursor);
    } catch (err) {
      if (version === feedVersion.current) setError(err.message);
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

  // The search only looks at the loaded posts of this tab and type, so it says so and offers everything.
  const narrowed = feed.scope !== "ALL" || feed.type !== "";
  const empty = query ? (
    <EmptyState
      icon={SearchX}
      action={
        narrowed && (
          <button type="button" className="btn btn-secondary" onClick={() => choose({ scope: "ALL", type: "" })}>
            Search all posts
          </button>
        )
      }
    >
      No posts {narrowed ? "in this feed " : ""}match “{rawQuery}”{nextCursor ? " among those loaded so far" : ""}. Try
      another word, or clear the search.
    </EmptyState>
  ) : feed.type ? (
    <EmptyState icon={MessagesSquare}>
      No {FEED_TYPES.find(({ value }) => value === feed.type).label.toLowerCase()} here yet. Pick “All types” to see the rest.
    </EmptyState>
  ) : feed.scope === "FOLLOWING" ? (
    <EmptyState
      icon={MessagesSquare}
      action={
        <Link className="btn btn-secondary" to="/communities">
          Browse communities
        </Link>
      }
    >
      Posts from the communities you follow show up here.
    </EmptyState>
  ) : feed.sort === "TOP" ? (
    <EmptyState icon={MessagesSquare}>Nobody has posted in the last 7 days.</EmptyState>
  ) : (
    <EmptyState
      icon={MessagesSquare}
      action={
        <Link className="btn btn-secondary" to={user ? "/submit" : "/register"}>
          {user ? "Write the first post" : "Create an account"}
        </Link>
      }
    >
      {feed.scope === "FACULTY" ? "Nobody from your faculty has posted yet." : "Nobody has posted yet."} Start the first
      discussion.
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
          <h1 id="feed-title" className="mb-4">
            {query ? `Results for “${rawQuery}”` : "Feed"}
          </h1>
          {/* Off while a next page loads, so it cannot land in the newly chosen feed. */}
          <div className="mb-4 flex flex-wrap items-center gap-3">
            {scopes.length > 1 && (
              <fieldset disabled={loadingMore}>
                <legend className="sr-only">Show posts from</legend>
                <div className="segmented">
                  {scopes.map(({ value, label }) => (
                    <label key={value}>
                      <input
                        type="radio"
                        name="feed-scope"
                        value={value}
                        checked={feed.scope === value}
                        onChange={() => choose({ scope: value })}
                      />
                      {label}
                    </label>
                  ))}
                </div>
              </fieldset>
            )}
            <div className="flex flex-wrap gap-2 sm:ml-auto">
              <select
                className="input w-auto"
                aria-label="Sort"
                value={feed.sort}
                disabled={loadingMore}
                onChange={(event) => choose({ sort: event.target.value })}
              >
                {FEED_SORTS.map(({ value, label }) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
              <select
                className="input w-auto"
                aria-label="Post type"
                value={feed.type}
                disabled={loadingMore}
                onChange={(event) => choose({ type: event.target.value })}
              >
                {FEED_TYPES.map(({ value, label }) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
            </div>
          </div>
          {error && <Alert className="mb-4">{error}</Alert>}
          {!loadFailed && (
            <PostList
              posts={visible}
              loading={loading}
              user={user}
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
