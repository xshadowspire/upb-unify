import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { Bell } from "lucide-react";
import { notificationsApi } from "../api/client";
import { NOTIFICATIONS_CHANGED, unreadLabel } from "../utils/notifications";
import NotificationList from "./NotificationList";
import useDismiss from "./useDismiss";
import { Alert } from "./ui";

const POLL_MS = 30000;
const SHOWN = 10;

// The header bell: the unread count, polled every 30 s while the tab is visible, and the last 10 notifications.
export default function NotificationBell() {
  const [count, setCount] = useState(0);
  const [open, setOpen] = useState(false);
  const [items, setItems] = useState(null);
  const [error, setError] = useState("");
  const root = useRef(null);
  const button = useRef(null);
  const onBlur = useDismiss(open, setOpen, root, button);

  useEffect(() => {
    function refresh() {
      if (document.hidden) return;
      notificationsApi
        .unreadCount()
        .then((data) => setCount(data.count))
        .catch(() => {}); // the next poll tries again
    }
    refresh();
    const timer = setInterval(refresh, POLL_MS);
    document.addEventListener("visibilitychange", refresh);
    window.addEventListener(NOTIFICATIONS_CHANGED, refresh);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", refresh);
      window.removeEventListener(NOTIFICATIONS_CHANGED, refresh);
    };
  }, []);

  async function toggle() {
    if (open) {
      setOpen(false);
      return;
    }
    setOpen(true);
    setItems(null);
    setError("");
    try {
      const page = await notificationsApi.list();
      setItems(page.items.slice(0, SHOWN));
    } catch (err) {
      setError(err.message);
    }
  }

  async function readAll() {
    setError("");
    try {
      await notificationsApi.read({ all: true });
      setItems((list) => list.map((n) => ({ ...n, read: true })));
      setCount(0);
      // The notifications page, if open, marks its own list read too.
      window.dispatchEvent(new CustomEvent(NOTIFICATIONS_CHANGED, { detail: { all: true } }));
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="relative" ref={root} onBlur={onBlur}>
      <button
        ref={button}
        type="button"
        className="icon-btn relative"
        aria-expanded={open}
        aria-controls="notification-menu"
        aria-label={count ? `Notifications, ${count} unread` : "Notifications"}
        title="Notifications"
        onClick={toggle}
      >
        <Bell size={20} strokeWidth={1.75} aria-hidden="true" />
        {count > 0 && (
          <span className="bell-count" aria-hidden="true">
            {unreadLabel(count)}
          </span>
        )}
      </button>
      {open && (
        // tabIndex -1: a click inside the panel keeps focus within it, so onBlur does not close it.
        <div className="menu notification-menu" id="notification-menu" tabIndex={-1}>
          <div className="notification-menu-head">
            <h2>Notifications</h2>
            {items?.some((n) => !n.read) && (
              <button type="button" className="text-link text-sm" onClick={readAll}>
                Mark all as read
              </button>
            )}
          </div>
          {error && <Alert className="mx-1 mb-2">{error}</Alert>}
          {items === null ? (
            !error && <p className="notification-empty">Loading…</p>
          ) : items.length === 0 ? (
            <p className="notification-empty">No notifications yet.</p>
          ) : (
            <NotificationList items={items} onOpen={() => setOpen(false)} />
          )}
          <Link className="menu-item notification-all" to="/notifications" onClick={() => setOpen(false)}>
            See all notifications
          </Link>
        </div>
      )}
    </div>
  );
}
