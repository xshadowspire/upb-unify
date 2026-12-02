import { useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { communitiesApi, postsApi } from "../api/client";
import PostCard from "../components/PostCard";
import { useAuth } from "../context/AuthContext";
import { initials } from "../utils/format";

export default function Home() {
  const { user } = useAuth();
  const [params] = useSearchParams();
  const query = (params.get("q") || "").trim().toLowerCase();
  const [posts, setPosts] = useState([]);
  const [nextCursor, setNextCursor] = useState(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const [communities, setCommunities] = useState([]);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [sort, setSort] = useState("new");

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
      sort === "top"
        ? (b.score || 0) - (a.score || 0)
        : new Date(b.createdAt || 0) - new Date(a.createdAt || 0)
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
      setPosts((current) =>
        current.map((post) => (post.id === postId ? { ...post, ...result } : post))
      );
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <main className="page">
      <section className="hero relative overflow-hidden">
        <div className="relative z-10 max-w-2xl">
          <div className="mb-3 inline-flex items-center gap-2 rounded-full border border-white/20 bg-white/10 px-3 py-1 text-xs font-semibold tracking-wide text-blue-100">
            <span className="h-1.5 w-1.5 rounded-full bg-sky-300" />
            THE STUDENT COMMUNITY
          </div>
          <h1>Campus life, in good company.</h1>
          <p>
            Your place to swap notes, find your people, and talk about everything happening at Politehnica.
          </p>
          <div className="mt-6 flex flex-wrap items-center gap-3">
            <Link className="btn !border-white !bg-white !text-blue-900 hover:!bg-blue-50" to={user ? "/submit" : "/register"}>
              Start a conversation <span aria-hidden="true">→</span>
            </Link>
            <span className="text-sm text-blue-100/90">Made for the UPB community</span>
          </div>
        </div>
        <div className="pointer-events-none absolute -right-10 -top-20 hidden h-72 w-72 rounded-full border border-white/10 sm:block" />
        <div className="pointer-events-none absolute -right-2 -top-12 hidden h-56 w-56 rounded-full border border-white/10 sm:block" />
        <div className="pointer-events-none absolute -bottom-36 right-28 hidden h-60 w-60 rounded-full bg-sky-400/10 blur-2xl sm:block" />
      </section>
      <div className="layout-grid">
        <section className="stack" aria-label="Community feed">
          <div className="mb-1 flex flex-wrap items-end justify-between gap-3">
            <div>
              <p className="mb-1 text-xs font-bold uppercase tracking-[0.16em] text-blue-700">Your campus feed</p>
              <h2 className="m-0 text-xl font-bold tracking-tight text-slate-900">
                {query ? `Results for “${params.get("q")}”` : "The latest conversations"}
              </h2>
            </div>
            <div className="flex items-center gap-1 rounded-xl border border-slate-200 bg-white p-1 shadow-sm" aria-label="Sort posts">
              <button
                type="button"
                onClick={() => setSort("new")}
                aria-pressed={sort === "new"}
                className={`rounded-lg px-3 py-1.5 text-sm font-semibold transition ${sort === "new" ? "bg-blue-50 text-blue-800" : "text-slate-500 hover:text-slate-800"}`}
              >
                Latest
              </button>
              <button
                type="button"
                onClick={() => setSort("top")}
                aria-pressed={sort === "top"}
                className={`rounded-lg px-3 py-1.5 text-sm font-semibold transition ${sort === "top" ? "bg-blue-50 text-blue-800" : "text-slate-500 hover:text-slate-800"}`}
              >
                Top
              </button>
            </div>
          </div>
          {error && <div className="alert">{error}</div>}
          {loading && <div className="card empty">Gathering the latest conversations…</div>}
          {!loading && visible.length === 0 && (
            <div className="card empty">
              <div className="mx-auto mb-3 grid h-12 w-12 place-items-center rounded-2xl bg-blue-50 text-xl text-blue-700" aria-hidden="true">✳</div>
              {query ? "No conversations match that search yet." : "It’s quiet around here. Start the first conversation."}
              {!query && <div className="mt-4"><Link className="btn small" to={user ? "/submit" : "/register"}>Create a post</Link></div>}
            </div>
          )}
          {visible.map((post) => (
            <PostCard key={post.id} post={post} canVote={Boolean(user)} onVote={(type) => vote(post.id, type)} />
          ))}
          {nextCursor && (
            <button type="button" className="btn ghost" onClick={loadMore} disabled={loadingMore}>
              {loadingMore ? "Loading…" : "Load more"}
            </button>
          )}
        </section>
        <aside className="stack" aria-label="Campus communities">
          <div className="card sidebar-card">
            <div className="mb-4 flex items-center justify-between gap-2">
              <div>
                <p className="mb-1 text-[11px] font-bold uppercase tracking-[0.14em] text-blue-700">Find your people</p>
                <h3 className="!mb-0 !text-base">Popular communities</h3>
              </div>
              <span className="rounded-full bg-blue-50 px-2.5 py-1 text-xs font-semibold text-blue-800">{communities.length}</span>
            </div>
            {communities.slice(0, 6).map((community, index) => (
              <Link className="community-row -mx-2 rounded-xl px-2 transition hover:bg-blue-50/70" key={community.id || community.name} to={`/c/${community.name}`}>
                <span className={`icon-circle !h-10 !w-10 !rounded-xl ${index % 2 ? "!bg-indigo-50 !text-indigo-700" : ""}`}>
                  {community.iconUrl ? <img src={community.iconUrl} alt="" /> : initials(community.displayName || community.name)}
                </span>
                <span className="min-w-0">
                  <strong className="block truncate text-sm">{community.displayName || community.name}</strong>
                  <span className="muted text-xs">c/{community.name} · {community.postCount || 0} posts</span>
                </span>
              </Link>
            ))}
            {!communities.length && !loading && <p className="muted text-sm">Communities will show up here.</p>}
            <div className="actions">
              <Link className="btn ghost small" to="/communities">Explore all</Link>
              {user && <Link className="btn small" to="/communities/new">Create one</Link>}
            </div>
          </div>
          <div className="card sidebar-card !bg-gradient-to-br !from-blue-950 !to-blue-800 !text-white">
            <div className="mb-3 grid h-10 w-10 place-items-center rounded-xl bg-white/10 text-lg" aria-hidden="true">✦</div>
            <h3 className="!mb-1 !text-base !text-white">Good things happen together.</h3>
            <p className="!mb-4 text-sm leading-relaxed text-blue-100">Ask a question, share a useful resource, or help a classmate out.</p>
            <Link className="inline-flex items-center gap-2 text-sm font-semibold text-white hover:text-blue-100" to={user ? "/submit" : "/register"}>
              {user ? "Write a post" : "Join the community"} <span aria-hidden="true">→</span>
            </Link>
          </div>
          <p className="px-2 text-xs leading-relaxed text-slate-400">
            UPB Unify is a student-led space for the Universitatea Politehnica din București community.
          </p>
        </aside>
      </div>
    </main>
  );
}
