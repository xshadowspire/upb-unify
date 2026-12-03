import { useEffect, useRef } from "react";
import { Link } from "react-router-dom";
import { ArrowBigDown, ArrowBigUp } from "lucide-react";
import { scoreLabel } from "../utils/format";

// layout: "column" (feed row), "row" (post page), "inline" (comments).
// disabled means logged out: the arrows then link to /login, so keyboard, touch and screen-reader users learn why.
export default function VoteBar({ score, userVote, onVote, disabled, layout = "column" }) {
  const previous = useRef(score);
  const direction = score > previous.current ? "up" : score < previous.current ? "down" : null;
  useEffect(() => {
    previous.current = score;
  }, [score]);

  const state = userVote === "up" ? "is-up" : userVote === "down" ? "is-down" : "";

  function arrow(type, Icon, label) {
    const active = userVote === type;
    const className = `vote-btn${active ? ` is-${type}` : ""}`;
    const icon = <Icon size={20} strokeWidth={1.75} fill={active ? "currentColor" : "none"} aria-hidden="true" />;
    if (disabled) {
      return (
        <Link className={className} to="/login" aria-label={`Log in to ${label.toLowerCase()}`} title="Log in to vote">
          {icon}
        </Link>
      );
    }
    return (
      <button
        type="button"
        className={className}
        aria-pressed={active}
        aria-label={label}
        onClick={() => onVote(active ? "none" : type)}
      >
        {icon}
      </button>
    );
  }

  return (
    <div className={`vote${layout === "row" ? " vote-row" : ""}${layout === "inline" ? " flex-row" : ""}`}>
      {arrow("up", ArrowBigUp, "Upvote")}
      {/* The live region stays mounted so screen readers announce the new score; key remounts only the
          inner number, which rolls in from the direction the score moved. */}
      <span className={`vote-score ${state}`} aria-live="polite">
        <span key={score} className={direction ? `tick tick-${direction}` : undefined}>
          {scoreLabel(score)}
        </span>
      </span>
      {arrow("down", ArrowBigDown, "Downvote")}
    </div>
  );
}
