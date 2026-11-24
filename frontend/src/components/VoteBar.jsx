import { scoreLabel } from "../utils/format";

export default function VoteBar({ score, userVote, onVote, disabled }) {
  return (
    <div className="vote-bar">
      <button
        className={`vote-btn up ${userVote === "up" ? "active" : ""}`}
        disabled={disabled}
        onClick={() => onVote(userVote === "up" ? "none" : "up")}
        aria-label="Upvote"
        type="button"
      >
        ▲
      </button>
      <span>{scoreLabel(score)}</span>
      <button
        className={`vote-btn down ${userVote === "down" ? "active" : ""}`}
        disabled={disabled}
        onClick={() => onVote(userVote === "down" ? "none" : "down")}
        aria-label="Downvote"
        type="button"
      >
        ▼
      </button>
    </div>
  );
}
