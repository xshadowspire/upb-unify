// The rules of PermissionService on the server (architecture §6), only to decide which buttons to show.
// The server checks every request anyway. faculty is the community's code (ACS); null means open to everyone.

export const isAdmin = (user) => user?.role === "ADMIN";

export function canModerate(user, faculty) {
  return isAdmin(user) || Boolean(faculty && user?.moderatorOf?.includes(faculty));
}

export function canParticipate(user, faculty) {
  return Boolean(user) && (!faculty || user.faculty?.code === faculty || canModerate(user, faculty));
}

/** Why a logged-in student cannot vote, comment or post here, or null when they can. */
export function participationLock(user, faculty) {
  return user && !canParticipate(user, faculty) ? `Only ${faculty} students can vote, comment and post here` : null;
}
