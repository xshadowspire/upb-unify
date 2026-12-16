import { useEffect, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { ArrowLeft, BookOpen, MessagesSquare, Pencil, Plus, Trash2, UserCheck, UserPlus } from "lucide-react";
import { communitiesApi, postsApi } from "../api/client";
import PostList from "../components/PostList";
import { Alert, CommunityCode, EmptyState } from "../components/ui";
import useTitle from "../components/useTitle";
import { useAuth } from "../context/AuthContext";
import NotFound from "./NotFound";
import { KIND_LABELS } from "../utils/communities";
import { canModerate, canParticipate, isSuspended } from "../utils/permissions";

const small = { size: 16, strokeWidth: 1.75, "aria-hidden": true };

export default function Community() {
  const { name } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [community, setCommunity] = useState(null);
  const [posts, setPosts] = useState([]);
  const [nextCursor, setNextCursor] = useState(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const [editing, setEditing] = useState(false);
  const [followPending, setFollowPending] = useState(false);
  const [subCommunities, setSubCommunities] = useState([]);
  const [error, setError] = useState("");
  const [missing, setMissing] = useState(false);
  // Counts the communities loaded so far: a "Load more" answer that arrives after a switch belongs to the old one.
  const feedVersion = useRef(0);
  useTitle(community ? community.displayName || community.name : null);

  useEffect(() => {
    feedVersion.current += 1;
    let cancelled = false;
    setError("");
    setMissing(false);
    setCommunity(null);
    Promise.all([communitiesApi.get(name), postsApi.byCommunity(name)])
      .then(([nextCommunity, nextPosts]) => {
        if (cancelled) return;
        setCommunity(nextCommunity);
        setPosts(nextPosts.items);
        setNextCursor(nextPosts.nextCursor);
      })
      .catch((err) => {
        if (cancelled) return;
        setError(err.message);
        setMissing(err.status === 404);
      });
    return () => {
      cancelled = true;
    };
  }, [name, user]);

  async function loadMore() {
    const version = feedVersion.current;
    setLoadingMore(true);
    try {
      const page = await postsApi.byCommunity(name, nextCursor);
      if (version !== feedVersion.current) return;
      // An announcement that turned 7 days old since page 1 leaves the top and comes again further down: skip it.
      setPosts((current) => [...current, ...page.items.filter((post) => !current.some((shown) => shown.id === post.id))]);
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

  // Only a faculty's main community lists the ones under it; the list is small, so it is filtered here.
  useEffect(() => {
    setSubCommunities([]);
    if (community?.kind !== "FACULTY") return undefined;
    let cancelled = false;
    communitiesApi
      .list()
      .then((all) => {
        if (!cancelled) setSubCommunities(all.filter((item) => item.parent === community.name));
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [community?.kind, community?.name]);

  async function toggleFollow() {
    setFollowPending(true);
    try {
      setCommunity(await (community.following ? communitiesApi.unfollow(name) : communitiesApi.follow(name)));
    } catch (err) {
      setError(err.message);
    } finally {
      setFollowPending(false);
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

  // The creator edits their community; a moderator of its faculty (or the admin) may too. A suspended creator may
  // still delete it, like their posts, but not edit it.
  const owned = Boolean(user && community?.creator === user.username);
  const manages = (owned && !isSuspended(user)) || canModerate(user, community?.faculty);
  // Only an empty community can go: the API refuses while any post points at it,
  // and a faculty's main community never goes, since the others sit under it.
  const removable = (owned || manages) && community?.postCount === 0 && community?.kind !== "FACULTY";
  const member = canParticipate(user, community?.faculty);

  const back = (
    <nav aria-label="Breadcrumb" className="mb-4 flex min-h-6 flex-wrap items-center gap-1.5 text-sm text-muted">
      <Link to="/communities" className="inline-flex items-center gap-1.5 hover:text-fg">
        <ArrowLeft {...small} />
        Communities
      </Link>
      {community?.parent && (
        <>
          <span aria-hidden="true">/</span>
          <Link to={`/c/${community.parent}`} className="hover:text-fg">
            {community.parent}
          </Link>
        </>
      )}
    </nav>
  );

  // A deleted or mistyped community: the not-found page, which also keeps it out of search engines.
  if (missing) return <NotFound />;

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
                <span className="num text-sm text-muted">
                  {community.followerCount || 0} {community.followerCount === 1 ? "follower" : "followers"}
                </span>
                <span className="text-sm text-muted">
                  {KIND_LABELS[community.kind] && `${KIND_LABELS[community.kind]} · `}
                  {community.faculty ? `${community.faculty} students` : "Open to all faculties"}
                </span>
              </div>
              <h1 className="mt-4">{community.displayName || community.name}</h1>
              {community.description && <p className="prose-body mt-2 text-muted">{community.description}</p>}
            </div>
            <div className="flex flex-wrap gap-2">
              {user && (
                <button
                  className={`btn ${community.following ? "btn-ghost" : "btn-primary"}`}
                  type="button"
                  aria-pressed={community.following}
                  disabled={followPending}
                  onClick={toggleFollow}
                >
                  {community.following ? <UserCheck {...small} /> : <UserPlus {...small} />}
                  {community.following ? "Following" : "Follow"}
                </button>
              )}
              {community.faculty && (
                // A faculty's slug is its code in lower case (V6__faculties.sql).
                <Link className="btn btn-ghost" to={`/materials/${community.faculty.toLowerCase()}`}>
                  <BookOpen {...small} />
                  Materials
                </Link>
              )}
              {member && (
                <Link className="btn btn-secondary" to={`/submit?community=${encodeURIComponent(community.name)}`}>
                  <Plus {...small} />
                  Post here
                </Link>
              )}
              {manages && (
                <button className="btn btn-ghost" type="button" aria-expanded={editing} onClick={() => setEditing((v) => !v)}>
                  <Pencil {...small} />
                  Edit
                </button>
              )}
              {removable && (
                <button className="btn btn-danger" type="button" onClick={removeCommunity}>
                  <Trash2 {...small} />
                  Delete
                </button>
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

      {community?.kind === "FACULTY" && (
        <section className="panel panel-pad mb-6" aria-labelledby="sub-heading">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 id="sub-heading" className="text-base">
              Years, courses and clubs
            </h2>
            {/* A student's new community always goes under their own faculty. */}
            {user?.faculty?.code === community.faculty && (
              <Link className="btn btn-ghost" to="/communities/new">
                <Plus {...small} />
                New
              </Link>
            )}
          </div>
          {subCommunities.length > 0 ? (
            <ul className="mt-3 flex flex-wrap gap-2">
              {subCommunities.map((sub) => (
                <li key={sub.id}>
                  <Link className="btn btn-secondary" to={`/c/${sub.name}`}>
                    {sub.displayName || sub.name}
                    <span className="text-xs text-muted">{KIND_LABELS[sub.kind]}</span>
                  </Link>
                </li>
              ))}
            </ul>
          ) : (
            <p className="mt-2 text-sm text-muted">None yet.</p>
          )}
        </section>
      )}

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
