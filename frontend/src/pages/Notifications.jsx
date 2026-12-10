import { useEffect, useState } from "react";
import { Navigate } from "react-router-dom";
import { Bell } from "lucide-react";
import { notificationsApi } from "../api/client";
import NotificationList from "../components/NotificationList";
import { Alert, EmptyState } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { NOTIFICATIONS_CHANGED } from "../utils/notifications";
import { appendPage } from "../utils/feed";
import useTitle from "../components/useTitle";

export default function Notifications() {
  const { user, loading } = useAuth();
  useTitle("Notifications");
  const [items, setItems] = useState(null);
  const [nextCursor, setNextCursor] = useState(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    if (!user) return;
    notificationsApi
      .list()
      .then((page) => {
        setItems(page.items);
        setNextCursor(page.nextCursor);
      })
      .catch((err) => setError(err.message));
  }, [user]);

  // "Mark all as read", from this page or from the bell, also reaches this list.
  useEffect(() => {
    function onChange(event) {
      if (event.detail?.all) setItems((list) => list && list.map((n) => ({ ...n, read: true })));
    }
    window.addEventListener(NOTIFICATIONS_CHANGED, onChange);
    return () => window.removeEventListener(NOTIFICATIONS_CHANGED, onChange);
  }, []);

  if (!user) return loading ? null : <Navigate to="/login" replace />;

  async function loadMore() {
    setLoadingMore(true);
    setError("");
    try {
      const page = await notificationsApi.list(nextCursor);
      setItems((current) => appendPage(current, page.items));
      setNextCursor(page.nextCursor);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoadingMore(false);
    }
  }

  async function readAll() {
    setError("");
    try {
      await notificationsApi.read({ all: true });
      window.dispatchEvent(new CustomEvent(NOTIFICATIONS_CHANGED, { detail: { all: true } }));
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <main id="main" className="shell page page-narrow">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1>Notifications</h1>
        {items?.some((n) => !n.read) && (
          <button type="button" className="btn btn-secondary" onClick={readAll}>
            Mark all as read
          </button>
        )}
      </div>
      {error && <Alert className="mt-4">{error}</Alert>}
      {items === null ? (
        !error && <p className="mt-6 text-muted">Loading…</p>
      ) : items.length === 0 ? (
        <div className="mt-6">
          <EmptyState icon={Bell}>
            No notifications yet. Comments on your posts, replies to your comments and announcements show up here.
          </EmptyState>
        </div>
      ) : (
        <div className="panel mt-6 p-1.5">
          <NotificationList
            items={items}
            onOpen={(opened) => setItems((list) => list.map((n) => (n.id === opened.id ? { ...n, read: true } : n)))}
          />
        </div>
      )}
      {nextCursor && (
        <div className="mt-4 flex justify-center">
          <button type="button" className="btn btn-secondary" onClick={loadMore} disabled={loadingMore}>
            {loadingMore ? "Loading…" : "Load more"}
          </button>
        </div>
      )}
    </main>
  );
}
