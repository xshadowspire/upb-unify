// The rules of PermissionService on the server (architecture §6), only to decide which buttons to show.
// The server checks every request anyway. faculty is the community's code (ACS); null means open to everyone.

import { suspensionLabel } from "./format";

export const isAdmin = (user) => user?.role === "ADMIN";

/** A suspended account only reads (userflow §9): no posts, comments, votes, reports or moderation. */
export const isSuspended = (user) => Boolean(user?.suspendedUntil) && new Date(user.suspendedUntil) > new Date();

export function canModerate(user, faculty) {
  return !isSuspended(user) && (isAdmin(user) || Boolean(faculty && user?.moderatorOf?.includes(faculty)));
}

export function canParticipate(user, faculty) {
  return Boolean(user) && !isSuspended(user) && (!faculty || user.faculty?.code === faculty || canModerate(user, faculty));
}

/** Why a logged-in student cannot vote, comment or post here, or null when they can. */
export function participationLock(user, faculty) {
  if (isSuspended(user)) return `Your account is suspended ${suspensionLabel(user.suspendedUntil)}. You can still read.`;
  return user && !canParticipate(user, faculty) ? `Only ${faculty} students can vote, comment and post here. Everyone can read.` : null;
}
