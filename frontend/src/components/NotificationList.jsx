import { Link } from "react-router-dom";
import { notificationsApi } from "../api/client";
import { NOTIFICATIONS_CHANGED, describeNotification } from "../utils/notifications";
import { TimeAgo } from "./ui";

// Opening an unread notification marks it read; a failed mark only leaves it unread, so it is not reported.
function markOpened(n) {
  if (n.read) return;
  notificationsApi
    .read({ ids: [n.id] })
    .then(() => window.dispatchEvent(new Event(NOTIFICATIONS_CHANGED)))
    .catch(() => {});
}

export default function NotificationList({ items, onOpen }) {
  return (
    <ul className="notification-list">
      {items.map((n) => {
        const { text, to } = describeNotification(n);
        return (
          <li key={n.id}>
            <Link
              to={to}
              className={`notification${n.read ? "" : " is-unread"}`}
              onClick={() => {
                markOpened(n);
                onOpen(n);
              }}
            >
              <span className="notification-dot" aria-hidden="true" />
              <span className="min-w-0">
                <span className="notification-text">{text}</span>
                <span className="notification-meta">
                  <TimeAgo value={n.createdAt} />
                  {!n.read && <span className="sr-only">, unread</span>}
                </span>
              </span>
            </Link>
          </li>
        );
      })}
    </ul>
  );
}
