import { describe, expect, it } from "vitest";
import { describeNotification, unreadLabel } from "./notifications";

const base = { id: 1, read: false, createdAt: "2026-12-09T10:00:00Z", postId: "p1", postTitle: "Exam tips", community: "acs" };

describe("describeNotification", () => {
  it("links a comment to its place in the thread", () => {
    expect(describeNotification({ ...base, type: "POST_COMMENT", actor: "bob", commentId: "c1" })).toEqual({
      text: "bob commented on “Exam tips”",
      to: "/post/p1#comment-c1",
    });
    expect(describeNotification({ ...base, type: "COMMENT_REPLY", actor: null, commentId: "c2" })).toEqual({
      text: "Someone replied to you in “Exam tips”",
      to: "/post/p1#comment-c2",
    });
  });

  it("links an announcement to the post and an appointment to the faculty", () => {
    expect(describeNotification({ ...base, type: "NEW_ANNOUNCEMENT", actor: "ana" })).toEqual({
      text: "New announcement in acs: Exam tips",
      to: "/post/p1",
    });
    const appointed = { id: 2, type: "MOD_APPOINTED", actor: "admin", faculty: { code: "ACS", slug: "acs" } };
    expect(describeNotification(appointed)).toEqual({ text: "You are now a moderator of ACS", to: "/c/acs" });
  });

  it("tells the author what a moderator did, with the reason", () => {
    const moderated = { ...base, type: "CONTENT_MODERATED", actor: null };
    expect(describeNotification({ ...moderated, action: "HIDE", reason: "Reported by 10 students" })).toEqual({
      text: "Your post “Exam tips” was hidden. Reason: Reported by 10 students",
      to: "/post/p1",
    });
    expect(describeNotification({ ...moderated, action: "REMOVE", reason: "Spam", commentId: "c3" })).toEqual({
      text: "A moderator removed your comment on “Exam tips”. Reason: Spam",
      to: "/post/p1#comment-c3",
    });
    expect(describeNotification({ ...moderated, action: "RESTORE", reason: null }).text).toBe(
      "Your post “Exam tips” is visible again",
    );
  });

  it("thanks the reporter without saying what the moderator decided", () => {
    const resolved = { ...base, type: "REPORT_RESOLVED", actor: null };
    expect(describeNotification(resolved)).toEqual({
      text: "A moderator reviewed your report on “Exam tips”. Thanks!",
      to: "/post/p1",
    });
    expect(describeNotification({ ...resolved, commentId: "c4" })).toEqual({
      text: "A moderator reviewed your report on a comment on “Exam tips”. Thanks!",
      to: "/post/p1#comment-c4",
    });
  });

  it("tells a suspended student until when and why", () => {
    const suspended = { id: 4, type: "ACCOUNT_SUSPENDED", until: "9999-12-31T00:00:00Z", reason: "Spam" };
    expect(describeNotification(suspended)).toEqual({
      text: "An admin suspended your account permanently. Reason: Spam",
      to: "/notifications",
    });
    expect(describeNotification({ ...suspended, until: "2026-12-23T16:30:00Z" }).text).toMatch(/^An admin suspended your account until .*2026/);
  });

  it("still shows a type it does not know yet", () => {
    expect(describeNotification({ id: 3, type: "SOMETHING_NEW" }).to).toBe("/notifications");
  });
});

describe("unreadLabel", () => {
  it("caps the badge at 9+", () => {
    expect(unreadLabel(3)).toBe("3");
    expect(unreadLabel(9)).toBe("9");
    expect(unreadLabel(10)).toBe("9+");
  });
});
