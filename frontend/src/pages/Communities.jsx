import { Fragment, useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { Plus, Users } from "lucide-react";
import { communitiesApi } from "../api/client";
import { Alert, CommunityCode, EmptyState } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { groupCommunities, KIND_LABELS } from "../utils/communities";
import useTitle from "../components/useTitle";

export default function Communities() {
  const { user } = useAuth();
  useTitle("Communities");
  const [communities, setCommunities] = useState(null);
  const [error, setError] = useState("");
  const groups = useMemo(() => groupCommunities(communities || []), [communities]);

  useEffect(() => {
    communitiesApi
      .list()
      .then(setCommunities)
      .catch((err) => {
        setError(err.message);
        setCommunities([]);
      });
  }, []);

  return (
    <main id="main" className="shell page page-narrow">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1>Communities</h1>
          <p className="mt-1 text-muted">Faculties, years, courses and clubs. Anyone can read every community.</p>
        </div>
        {user && (
          <Link className="btn btn-secondary" to="/communities/new">
            <Plus size={16} strokeWidth={1.75} aria-hidden="true" />
            New community
          </Link>
        )}
      </div>
      {error && <Alert className="mb-4">{error}</Alert>}
      {communities === null ? (
        <div className="panel rows" aria-busy="true" aria-label="Loading communities">
          {[0, 1, 2, 3].map((i) => (
            <div className="flex gap-4 px-5 py-4" key={i}>
              <span className="skeleton h-5 w-14" />
              <div className="flex-1">
                <span className="skeleton h-4 w-1/2" />
                <span className="skeleton mt-2 h-4 w-4/5" />
              </div>
            </div>
          ))}
        </div>
      ) : communities.length === 0 ? (
        // After a failed load the alert above speaks; "no communities yet" would be false.
        !error && (
          <div className="panel">
            <EmptyState
              icon={Users}
              action={
                user && (
                  <Link className="btn btn-secondary" to="/communities/new">
                    Create the first community
                  </Link>
                )
              }
            >
              There are no communities yet.
            </EmptyState>
          </div>
        )
      ) : (
        <>
          {/* Each faculty's main community, with its years, courses and clubs indented under it. */}
          <ul className="panel rows overflow-hidden" aria-label="Faculties">
            {groups.faculties.map(({ main, children }) => (
              <Fragment key={main.id}>
                <CommunityRow community={main} />
                {children.map((child) => (
                  <CommunityRow key={child.id} community={child} nested />
                ))}
              </Fragment>
            ))}
          </ul>
          {groups.open.length > 0 && (
            <section className="mt-8" aria-labelledby="open-heading">
              <h2 id="open-heading" className="mb-3">
                Open to all faculties
              </h2>
              <ul className="panel rows overflow-hidden">
                {groups.open.map((community) => (
                  <CommunityRow key={community.id} community={community} />
                ))}
              </ul>
            </section>
          )}
        </>
      )}
    </main>
  );
}

function CommunityRow({ community, nested = false }) {
  const kind = nested && KIND_LABELS[community.kind];
  return (
    <li>
      {/* Phones: code and count share the first line and the text gets the full width; wider: three columns. */}
      <Link
        className={`grid grid-cols-[minmax(0,1fr)_auto] items-start gap-x-4 gap-y-1.5 py-4 pr-5 hover:bg-surface-muted sm:grid-cols-[72px_minmax(0,1fr)_auto] ${nested ? "pl-10 sm:pl-14" : "pl-5"}`}
        to={`/c/${community.name}`}
      >
        <span className="flex min-w-0 sm:mt-0.5">
          <CommunityCode name={community.name} link={false} />
        </span>
        <span className="num whitespace-nowrap text-sm text-muted sm:order-last">
          {kind && `${kind} · `}
          {community.postCount || 0} {community.postCount === 1 ? "post" : "posts"}
        </span>
        <span className="col-span-2 min-w-0 sm:col-span-1">
          <span className="block font-semibold">{community.displayName || community.name}</span>
          {community.description && <span className="mt-0.5 line-clamp-2 block text-[15px] text-muted">{community.description}</span>}
        </span>
      </Link>
    </li>
  );
}
