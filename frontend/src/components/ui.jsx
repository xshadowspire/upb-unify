import { Link } from "react-router-dom";
import { CircleAlert, CircleCheck } from "lucide-react";
import { formatRelative, initials } from "../utils/format";

// Community name in a narrow bold chip, like the code on a lab door.
export function CommunityCode({ name, large = false, link = true }) {
  const className = `code-chip${large ? " code-chip-lg" : ""}`;
  if (!link) return <span className={className}>{name}</span>;
  return (
    <Link className={className} to={`/c/${name}`} aria-label={`Community ${name}`}>
      {name}
    </Link>
  );
}

export function Avatar({ user, size = 32 }) {
  const label = user?.displayName || user?.username || "";
  return (
    <span className="avatar" style={size === 32 ? undefined : { width: size, height: size, fontSize: size * 0.38 }}>
      {user?.avatarUrl ? <img src={user.avatarUrl} alt="" /> : initials(label)}
    </span>
  );
}

// tone: danger (an error, announced at once), success or info (a note, announced politely). The class names are
// written out whole: Tailwind keeps only the classes it finds in the source.
const TONES = { danger: "", success: " alert-success", info: " alert-info" };

export function Alert({ children, tone = "danger", className = "" }) {
  const Icon = tone === "success" ? CircleCheck : CircleAlert;
  return (
    <div className={`alert${TONES[tone]} ${className}`} role={tone === "danger" ? "alert" : "status"}>
      <Icon size={18} strokeWidth={1.75} aria-hidden="true" />
      <span>{children}</span>
    </div>
  );
}

export function EmptyState({ icon: Icon, children, action }) {
  return (
    <div className="empty">
      {Icon && <Icon size={32} strokeWidth={1.75} aria-hidden="true" />}
      <p>{children}</p>
      {action}
    </div>
  );
}

export function TimeAgo({ value }) {
  if (!value) return null;
  return (
    <time dateTime={value} title={new Date(value).toLocaleString()}>
      {formatRelative(value)}
    </time>
  );
}

export function commentsLabel(count) {
  const n = Number(count) || 0;
  return `${n} ${n === 1 ? "comment" : "comments"}`;
}
