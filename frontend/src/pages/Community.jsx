import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { ArrowLeft, MessagesSquare, Pencil, Plus, Trash2 } from "lucide-react";
import { communitiesApi, postsApi } from "../api/client";
import PostList from "../components/PostList";
import { Alert, CommunityCode, EmptyState } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { canModerate, canParticipate } from "../utils/permissions";

const small = { size: 16, strokeWidth: 1.75, "aria-hidden": true };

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
    setCommunity(null);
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
    try {
      const result = await postsApi.vote(postId, voteType);
      setPosts((current) => current.map((post) => (post.id === postId ? { ...post, ...result } : post)));
    } catch (err) {
      setError(err.message);
    }
  }

  async function saveCommunity(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    try {
      const updated = await communitiesApi.update(name, {
        displayName: String(form.get("displayName")).trim(),
        description: String(form.get("description")).trim(),
      });
      setCommunity(updated);
      setEditing(false);
    } catch (err) {
      setError(err.message);
    }
  }

  async function removeCommunity() {
    if (!window.confirm(`Delete the community ${name}? This cannot be undone.`)) return;
    try {
      await communitiesApi.remove(name);
      navigate("/communities");
    } catch (err) {
      setError(err.message);
    }
  }

  // The creator edits their community; a moderator of its faculty (or the admin) may too.
  const manages = owned || canModerate(user, community?.faculty);
  const member = canParticipate(user, community?.faculty);

  const back = (
    <Link to="/communities" className="mb-4 inline-flex min-h-6 items-center gap-1.5 text-sm text-muted hover:text-fg">
      <ArrowLeft {...small} />
      Communities
    </Link>
  );

  if (error && !community) {
    return (
      <main id="main" className="shell page page-narrow">
        {back}
        <Alert>{error}</Alert>
      </main>
    );
  }

  return (
    <main id="main" className="shell page page-narrow">
      {back}
      <header className="panel panel-pad mb-6">
        {community ? (
          <div className="flex flex-wrap items-start gap-x-6 gap-y-4">
            <div className="min-w-0 flex-1">
              <div className="flex flex-wrap items-baseline gap-x-4 gap-y-2">
                {community.iconUrl && <img src={community.iconUrl} alt="" className="h-14 w-14 rounded-md object-cover" />}
                <CommunityCode name={community.name} large link={false} />
                <span className="num text-sm text-muted">
                  {community.postCount || 0} {community.postCount === 1 ? "post" : "posts"}
                </span>
                <span className="text-sm text-muted">{community.faculty ? `${community.faculty} students` : "Open to all faculties"}</span>
              </div>
              <h1 className="mt-4">{community.displayName || community.name}</h1>
              {community.description && <p className="prose-body mt-2 text-muted">{community.description}</p>}
            </div>
            <div className="flex flex-wrap gap-2">
              {member && (
                <Link className="btn btn-secondary" to={`/submit?community=${encodeURIComponent(community.name)}`}>
                  <Plus {...small} />
                  Post here
                </Link>
              )}
              {manages && (
                <>
                  <button className="btn btn-ghost" type="button" aria-expanded={editing} onClick={() => setEditing((v) => !v)}>
                    <Pencil {...small} />
                    Edit
                  </button>
                  {/* Only an empty community can go: the API refuses while any post points at it. */}
                  {community.postCount === 0 && (
                    <button className="btn btn-danger" type="button" onClick={removeCommunity}>
                      <Trash2 {...small} />
                      Delete
                    </button>
                  )}
                </>
              )}
            </div>
          </div>
        ) : (
          <div aria-busy="true" aria-label="Loading community">
            <span className="skeleton h-14 w-32" />
            <span className="skeleton mt-4 h-7 w-2/3" />
            <span className="skeleton mt-3 h-4 w-full max-w-md" />
          </div>
        )}
        {editing && community && (
          <form className="reveal mt-6 border-t border-line pt-6" onSubmit={saveCommunity}>
            {error && <Alert className="mb-5">{error}</Alert>}
            <div className="field">
              <label htmlFor="displayName">Display name</label>
              <input id="displayName" className="input" name="displayName" defaultValue={community.displayName} required minLength={3} maxLength={50} />
            </div>
            <div className="field">
              <label htmlFor="description">Description</label>
              <textarea id="description" className="input" name="description" defaultValue={community.description} maxLength={500} />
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
        )}
      </header>

      <div>
        {error && community && !editing && <Alert className="mb-4">{error}</Alert>}
        <PostList
          posts={posts}
          loading={!community}
          user={user}
          onVote={vote}
          empty={
            <EmptyState
              icon={MessagesSquare}
              action={
                member && (
                  <Link className="btn btn-secondary" to={`/submit?community=${encodeURIComponent(name)}`}>
                    Write the first post
                  </Link>
                )
              }
            >
              No posts in {name} yet.
            </EmptyState>
          }
          nextCursor={nextCursor}
          loadingMore={loadingMore}
          onLoadMore={loadMore}
        />
      </div>
    </main>
  );
}
