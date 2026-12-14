import { useEffect, useRef, useState } from "react";
import { Ban, Eye, EyeOff } from "lucide-react";
import { moderationApi } from "../api/client";
import { Alert } from "./ui";

const small = { size: 16, strokeWidth: 1.75, "aria-hidden": true };

// userflow §8.1: the reasons a student picks from; the server knows the same five.
const REASONS = [
  ["SPAM", "Spam or advertising"],
  ["HARASSMENT", "Harassment or hate"],
  ["INAPPROPRIATE", "Inappropriate content"],
  ["OFF_TOPIC", "Off topic"],
  ["OTHER", "Something else"],
];

/** The report dialog. target is { type: "POST" | "COMMENT", id } while it is open, null when closed. */
export function ReportDialog({ target, onClose }) {
  const dialog = useRef(null);
  const [reason, setReason] = useState("");
  const [details, setDetails] = useState("");
  const [error, setError] = useState("");
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    const node = dialog.current;
    if (target) {
      setReason("");
      setDetails("");
      setError("");
      setSent(false);
      if (!node.open) node.showModal();
    } else if (node.open) {
      node.close();
    }
  }, [target]);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      await moderationApi.report(target.type, target.id, reason, details.trim());
      setSent(true);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  const noun = target?.type === "COMMENT" ? "comment" : "post";
  // Esc and both buttons close the dialog the same way: its close event tells the page.
  const close = () => dialog.current.close();
  return (
    <dialog ref={dialog} className="dialog" aria-labelledby="report-title" onClose={onClose}>
      {target && sent && (
        <div className="panel panel-pad">
          <Alert tone="success">Thanks, a moderator will check it.</Alert>
          <div className="form-actions">
            <button className="btn btn-primary" type="button" onClick={close} autoFocus>
              Close
            </button>
          </div>
        </div>
      )}
      {target && !sent && (
        <form className="panel panel-pad" onSubmit={submit}>
          <h2 id="report-title">Report this {noun}</h2>
          <p className="mt-1 text-muted">Moderators of its faculty will see your report. The author will not see who sent it.</p>
          {error && <Alert className="mt-4">{error}</Alert>}
          <fieldset className="field mt-4">
            <legend>Why?</legend>
            <div className="choices">
              {REASONS.map(([value, label]) => (
                <label key={value}>
                  <input type="radio" name="report-reason" value={value} checked={reason === value} onChange={() => setReason(value)} required />
                  {label}
                </label>
              ))}
            </div>
          </fieldset>
          <div className="field">
            <label htmlFor="report-details">Details (optional)</label>
            <textarea id="report-details" className="input" value={details} onChange={(e) => setDetails(e.target.value)} maxLength={500} />
          </div>
          <div className="form-actions">
            <button className="btn btn-primary" type="submit" disabled={!reason || busy}>
              Send report
            </button>
            <button className="btn btn-ghost" type="button" onClick={close}>
              Cancel
            </button>
          </div>
        </form>
      )}
    </dialog>
  );
}

/**
 * The faculty's moderators (userflow §11.2): hide what is public, restore what is hidden, remove either.
 * status comes from contentStatus; a deleted or removed item gets no buttons.
 */
export function ModerationButtons({ status, onModerate }) {
  return (
    <>
      {status === "PUBLISHED" && (
        <button className="btn btn-ghost btn-sm" type="button" onClick={() => onModerate("hide")}>
          <EyeOff {...small} />
          Hide
        </button>
      )}
      {status === "HIDDEN" && (
        <button className="btn btn-ghost btn-sm" type="button" onClick={() => onModerate("restore")}>
          <Eye {...small} />
          Restore
        </button>
      )}
      {(status === "PUBLISHED" || status === "HIDDEN") && (
        <button className="btn btn-ghost btn-sm" type="button" onClick={() => onModerate("remove")}>
          <Ban {...small} />
          Remove
        </button>
      )}
    </>
  );
}

/** Asks the moderator for the note the author will read; null when they cancel. Remove needs one. */
export function askReason(action, noun) {
  const note = window.prompt(
    action === "remove"
      ? `Why remove this ${noun}? The author will see the reason. A removed ${noun} cannot be restored.`
      : `${action === "hide" ? "Hide" : "Restore"} this ${noun}? You can add a note for the author.`,
  );
  if (note === null) return null;
  if (action === "remove" && !note.trim()) throw new Error("Removing needs a reason. The author will see it.");
  return note.trim();
}
