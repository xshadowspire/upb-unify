import { suspensionLabel } from "./format";

// Sent when notifications were marked read, so the bell recounts without waiting for its 30 s poll.
export const NOTIFICATIONS_CHANGED = "upbunify:notifications-changed";

// The sentence and the link of one notification (userflow §7). actor is null when that account was deleted.
export function describeNotification(n) {
  const who = n.actor || "Someone";
  const toPost = `/post/${n.postId}`;
  const toComment = n.commentId ? `${toPost}#comment-${n.commentId}` : toPost;
  switch (n.type) {
    case "POST_COMMENT":
      return { text: `${who} commented on “${n.postTitle}”`, to: toComment };
    case "COMMENT_REPLY":
      return { text: `${who} replied to you in “${n.postTitle}”`, to: toComment };
    case "NEW_ANNOUNCEMENT":
      return { text: `New announcement in ${n.community}: ${n.postTitle}`, to: toPost };
    case "MOD_APPOINTED":
      return { text: `You are now a moderator of ${n.faculty.code}`, to: `/c/${n.faculty.slug}` };
    case "CONTENT_MODERATED": {
      // The moderator stays anonymous; a hide after 10 reports comes with the reason "Reported by 10 students".
      const what = n.commentId ? `your comment on “${n.postTitle}”` : `your post “${n.postTitle}”`;
      const Your = what.charAt(0).toUpperCase() + what.slice(1);
      const text = {
        HIDE: `${Your} was hidden`,
        REMOVE: `A moderator removed ${what}`,
        RESTORE: `${Your} is visible again`,
      }[n.action] ?? `A moderator reviewed ${what}`;
      return { text: n.reason ? `${text}. Reason: ${n.reason}` : text, to: toComment };
    }
    case "REPORT_RESOLVED": {
      // The reporter learns that a moderator looked, not what they decided.
      const what = n.commentId ? `a comment on “${n.postTitle}”` : `“${n.postTitle}”`;
      return { text: `A moderator reviewed your report on ${what}. Thanks!`, to: toComment };
    }
    case "ACCOUNT_SUSPENDED":
      // Still true after the suspension ends or is lifted, unlike "is suspended".
      return { text: `An admin suspended your account ${suspensionLabel(n.until)}. Reason: ${n.reason}`, to: "/notifications" };
    default:
      return { text: "New notification", to: "/notifications" };
  }
}

// The bell's badge: 9+ above nine.
export function unreadLabel(count) {
  return count > 9 ? "9+" : String(count);
}
