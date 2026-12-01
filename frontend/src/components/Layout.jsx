import { Link, NavLink, Outlet, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { initials } from "../utils/format";

export default function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  return (
    <>
      <header className="navbar">
        <div className="navbar-inner">
          <Link className="brand shrink-0" to="/" aria-label="UPB Unify home">
            <span className="brand-mark shadow-sm">UH</span>
            <span>UPB <span className="text-blue-700">Unify</span></span>
          </Link>
          <form
            className="search relative"
            onSubmit={(e) => {
              e.preventDefault();
              const q = new FormData(e.currentTarget).get("q");
              navigate(q ? `/?q=${encodeURIComponent(q)}` : "/");
            }}
          >
            <svg className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <circle cx="11" cy="11" r="7" />
              <path d="m20 20-4-4" />
            </svg>
            <input name="q" aria-label="Search campus discussions" placeholder="Search campus discussions" className="!pl-10" />
          </form>
          <nav className="nav-actions" aria-label="Main navigation">
            <NavLink className={({ isActive }) => `btn ghost ${isActive ? "border-blue-200 bg-blue-50 text-blue-800" : ""}`} to="/communities">
              Communities
            </NavLink>
            {user ? (
              <>
                <Link className="btn" to="/submit">
                  New post
                </Link>
                <Link className="user-chip" to="/profile">
                  <span className="avatar">
                    {user.avatarUrl ? <img src={user.avatarUrl} alt="" /> : initials(user.displayName || user.username)}
                  </span>
                  <span className="hidden sm:inline">{user.displayName || user.username}</span>
                </Link>
                <button className="btn ghost" type="button" onClick={logout}>
                  Log out
                </button>
              </>
            ) : (
              <>
                <Link className="btn ghost" to="/login">
                  Log in
                </Link>
                <Link className="btn" to="/register">
                  Join
                </Link>
              </>
            )}
          </nav>
        </div>
      </header>
      <Outlet />
    </>
  );
}
