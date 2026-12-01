import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { communitiesApi } from "../api/client";
import { useAuth } from "../context/AuthContext";
import { initials } from "../utils/format";

export default function Communities() {
  const { user } = useAuth();
  const [communities, setCommunities] = useState([]);
  const [error, setError] = useState("");

  useEffect(() => {
    communitiesApi
      .list()
      .then(setCommunities)
      .catch((err) => setError(err.message));
  }, []);

  return (
    <main className="page">
      <div className="community-header">
        <div>
          <h1>Communities</h1>
          <p className="muted">Faculty groups, courses, and campus topics.</p>
        </div>
        {user && (
          <Link className="btn" to="/communities/new">
            New community
          </Link>
        )}
      </div>
      {error && <div className="alert">{error}</div>}
      <div className="stack" style={{ marginTop: 20 }}>
        {communities.map((community) => (
          <Link className="card sidebar-card community-row" key={community.id || community.name} to={`/c/${community.name}`}>
            <span className="icon-circle">
              {community.iconUrl ? <img src={community.iconUrl} alt="" /> : initials(community.displayName || community.name)}
            </span>
            <span>
              <strong>{community.displayName || community.name}</strong>
              <div className="muted">{community.description}</div>
              <div className="muted">c/{community.name} · {community.postCount || 0} posts</div>
            </span>
          </Link>
        ))}
        {!communities.length && <div className="card empty">No communities yet.</div>}
      </div>
    </main>
  );
}
