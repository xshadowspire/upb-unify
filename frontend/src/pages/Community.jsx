import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { communitiesApi, postsApi } from "../api/client";
import PostCard from "../components/PostCard";
import { useAuth } from "../context/AuthContext";
import { initials } from "../utils/format";

export default function Community() {
  const { name } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [community, setCommunity] = useState(null);
  const [posts, setPosts] = useState([]);
  const [nextCursor, setNextCursor] = useState(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const [owned, setOwned] = useState(false);
  const [editing, setEditing] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    setError("");
    Promise.all([
      communitiesApi.get(name),
      postsApi.byCommunity(name),
      user ? communitiesApi.byCreator(user.username).catch(() => []) : Promise.resolve([]),
    ])
      .then(([nextCommunity, nextPosts, ownedList]) => {
        if (cancelled) return;
        setCommunity(nextCommunity);
        setPosts(nextPosts.items);
        setNextCursor(nextPosts.nextCursor);
        setOwned((ownedList || []).some((item) => item.name === name));
      })
      .catch((err) => {
        if (!cancelled) setError(err.message);
      });
    return () => {
      cancelled = true;
    };
  }, [name, user]);

  async function loadMore() {
    setLoadingMore(true);
    try {
      const page = await postsApi.byCommunity(name, nextCursor);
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
    const result = await postsApi.vote(postId, voteType);
    setPosts((current) => current.map((post) => (post.id === postId ? { ...post, ...result } : post)));
  }

  async function saveCommunity(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    try {
      const updated = await communitiesApi.update(name, {
        displayName: String(form.get("displayName")).trim(),
        description: String(form.get("description")).trim(),
        iconUrl: String(form.get("iconUrl") || "").trim() || null,
      });
      setCommunity(updated);
      setEditing(false);
    } catch (err) {
      setError(err.message);
    }
  }

  async function removeCommunity() {
    if (!window.confirm("Delete this community?")) return;
    await communitiesApi.remove(name);
    navigate("/communities");
  }

  if (error && !community) {
    return (
      <main className="page">
        <div className="alert">{error}</div>
      </main>
    );
  }

  if (!community) {
    return (
      <main className="page">
        <div className="card empty">Loading community…</div>
      </main>
    );
  }

  return (
    <main className="page">
      <section className="card sidebar-card" style={{ marginBottom: 20 }}>
        <div className="community-header">
          <span className="icon-circle" style={{ width: 56, height: 56, fontSize: "1rem" }}>
            {community.iconUrl ? <img src={community.iconUrl} alt="" /> : initials(community.displayName || community.name)}
          </span>
          <div style={{ flex: 1 }}>
            <h1>{community.displayName || community.name}</h1>
            <div className="muted">c/{community.name}</div>
            <p>{community.description}</p>
            <div className="actions">
              {user && (
                <Link className="btn small" to={`/submit?community=${encodeURIComponent(community.name)}`}>
                  New post
                </Link>
              )}
              {owned && (
                <>
                  <button className="btn ghost small" type="button" onClick={() => setEditing((v) => !v)}>
                    Edit
                  </button>
                  <button className="btn danger small" type="button" onClick={removeCommunity}>
                    Delete
                  </button>
                </>
              )}
            </div>
          </div>
        </div>
        {editing && (
          <form onSubmit={saveCommunity}>
            <div className="field">
              <label>Display name</label>
              <input name="displayName" defaultValue={community.displayName} required minLength={3} maxLength={50} />
            </div>
            <div className="field">
              <label>Description</label>
              <textarea name="description" defaultValue={community.description} maxLength={500} />
            </div>
            <div className="field">
              <label>Icon URL</label>
              <input name="iconUrl" defaultValue={community.iconUrl || ""} maxLength={255} />
            </div>
            <div className="actions">
              <button className="btn small" type="submit">
                Save
              </button>
            </div>
          </form>
        )}
      </section>
      <div className="stack">
        {posts.map((post) => (
          <PostCard key={post.id} post={post} canVote={Boolean(user)} onVote={(type) => vote(post.id, type)} />
        ))}
        {!posts.length && <div className="card empty">No posts in this community yet.</div>}
        {nextCursor && (
          <button type="button" className="btn ghost" onClick={loadMore} disabled={loadingMore}>
            {loadingMore ? "Loading…" : "Load more"}
          </button>
        )}
      </div>
    </main>
  );
}
