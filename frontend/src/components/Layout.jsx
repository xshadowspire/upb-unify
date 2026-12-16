import { useRef, useState } from "react";
import { Link, NavLink, Outlet, useNavigate, useSearchParams } from "react-router-dom";
import { ChevronDown, Flag, House, LogIn, LogOut, Plus, Search, ShieldCheck, User, UserPlus, Users } from "lucide-react";
import { useAuth } from "../context/AuthContext";
import NotificationBell from "./NotificationBell";
import ThemeToggle from "./ThemeToggle";
import useDismiss from "./useDismiss";
import { Alert, Avatar } from "./ui";
import { isAdmin, isSuspended } from "../utils/permissions";
import { suspensionLabel } from "../utils/format";

const icon = { size: 22, strokeWidth: 1.75, "aria-hidden": true };

export default function Layout() {
  const { user, loading } = useAuth();

  return (
    <>
      <a href="#main" className="btn btn-secondary sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-3 focus:z-50">
        Skip to content
      </a>
      <header className="topbar">
        <div className="shell topbar-inner">
          <Link to="/" className="wordmark" aria-label="UPB Unify, feed">
            <span className="wordmark-code" aria-hidden="true">UPB</span>
            <span aria-hidden="true">Unify</span>
          </Link>
          <SearchForm />
          <nav className="hidden items-center gap-1 md:flex" aria-label="Main">
            <NavLink to="/" end className="nav-link">
              Feed
            </NavLink>
            <NavLink to="/communities" className="nav-link">
              Communities
            </NavLink>
            {user?.faculty && (
              <NavLink to={`/materials/${user.faculty.slug}`} className="nav-link">
                Materials
              </NavLink>
            )}
          </nav>
          <div className="ml-auto flex items-center gap-2">
            <ThemeToggle />
            {/* Show no auth controls until the saved session loads, so a logged-in reload never flashes "Log in". */}
            {loading ? null : user ? (
              <>
                <NotificationBell />
                <Link to="/submit" className="btn btn-primary hidden md:inline-flex">
                  <Plus size={18} strokeWidth={1.75} aria-hidden="true" />
                  New post
                </Link>
                <AccountMenu user={user} />
              </>
            ) : (
              <>
                <Link to="/login" className="btn btn-ghost hidden md:inline-flex">
                  Log in
                </Link>
                <Link to="/register" className="btn btn-primary hidden md:inline-flex">
                  Create account
                </Link>
              </>
            )}
          </div>
        </div>
      </header>

      {isSuspended(user) && (
        <div className="shell pt-4">
          <Alert>
            Your account is suspended {suspensionLabel(user.suspendedUntil)}. You can read, but not post, comment, vote or
            report.
          </Alert>
        </div>
      )}

      <Outlet />

      <footer className="shell site-footer">
        <p className="disclaimer">Student project, not officially affiliated with Universitatea Politehnica din București.</p>
      </footer>

      <nav className="bottom-nav" aria-label="Main">
        <NavLink to="/" end>
          <House {...icon} />
          Feed
        </NavLink>
        <NavLink to="/communities">
          <Users {...icon} />
          Communities
        </NavLink>
        {loading ? null : user ? (
          <>
            <NavLink to="/submit">
              <Plus {...icon} />
              New post
            </NavLink>
            <NavLink to="/profile">
              <User {...icon} />
              Profile
            </NavLink>
          </>
        ) : (
          <>
            <NavLink to="/login">
              <LogIn {...icon} />
              Log in
            </NavLink>
            <NavLink to="/register">
              <UserPlus {...icon} />
              Create account
            </NavLink>
          </>
        )}
      </nav>
    </>
  );
}

function SearchForm() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const current = params.get("q") || "";

  return (
    <form
      className="search"
      role="search"
      onSubmit={(e) => {
        e.preventDefault();
        const q = String(new FormData(e.currentTarget).get("q") || "").trim();
        navigate(q ? `/?q=${encodeURIComponent(q)}` : "/");
      }}
    >
      <Search size={17} strokeWidth={1.75} aria-hidden="true" />
      <input key={current} name="q" type="search" defaultValue={current} placeholder="Search posts" aria-label="Search posts" />
    </form>
  );
}

function AccountMenu({ user }) {
  const { logout } = useAuth();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const root = useRef(null);
  const button = useRef(null);

  const onBlur = useDismiss(open, setOpen, root, button);

  return (
    <div
      className="relative hidden md:block"
      ref={root}
      onBlur={onBlur}
    >
      <button
        ref={button}
        type="button"
        className="flex h-[38px] items-center gap-1.5 rounded-md px-1 text-muted hover:bg-surface-muted"
        aria-expanded={open}
        aria-controls="account-menu"
        aria-label={`Account menu for ${user.displayName || user.username}`}
        onClick={() => setOpen((v) => !v)}
      >
        <Avatar user={user} />
        <ChevronDown size={16} strokeWidth={1.75} aria-hidden="true" />
      </button>
      {open && (
        // tabIndex -1: a click on the name inside the panel keeps focus within it, so onBlur does not close it.
        <div className="menu" id="account-menu" tabIndex={-1}>
          <div className="px-2.5 pb-2 pt-1.5">
            <div className="truncate font-semibold">{user.displayName || user.username}</div>
            <div className="truncate text-sm text-muted">{user.username}</div>
          </div>
          <Link className="menu-item" to="/profile" onClick={() => setOpen(false)}>
            <User size={18} strokeWidth={1.75} aria-hidden="true" />
            Profile
          </Link>
          {(isAdmin(user) || user.moderatorOf?.length > 0) && (
            <Link className="menu-item" to="/mod" onClick={() => setOpen(false)}>
              <Flag size={18} strokeWidth={1.75} aria-hidden="true" />
              Moderation
            </Link>
          )}
          {isAdmin(user) && (
            <Link className="menu-item" to="/admin" onClick={() => setOpen(false)}>
              <ShieldCheck size={18} strokeWidth={1.75} aria-hidden="true" />
              Admin
            </Link>
          )}
          <button
            type="button"
            className="menu-item"
            onClick={() => {
              setOpen(false);
              logout();
              navigate("/");
            }}
          >
            <LogOut size={18} strokeWidth={1.75} aria-hidden="true" />
            Log out
          </button>
        </div>
      )}
    </div>
  );
}
