// Community kinds from the server (V11). GENERAL, open to every faculty, gets no label.
export const KIND_LABELS = { FACULTY: "Faculty", YEAR: "Year", COURSE: "Course", CLUB: "Club" };

const totalPosts = ({ main, children }) => children.reduce((sum, child) => sum + child.postCount, main.postCount);

/**
 * Splits the flat list from GET /communities into one group per faculty (its main community and the ones
 * under it) and the communities open to everyone. Busiest faculties first; quiet ones in alphabetical order.
 */
export function groupCommunities(communities) {
  const children = new Map();
  for (const community of communities) {
    if (community.parent) children.set(community.parent, [...(children.get(community.parent) || []), community]);
  }
  const faculties = communities
    .filter((community) => community.kind === "FACULTY")
    .map((main) => ({ main, children: children.get(main.name) || [] }))
    .sort((a, b) => totalPosts(b) - totalPosts(a) || b.children.length - a.children.length || a.main.name.localeCompare(b.main.name));
  const open = communities.filter((community) => community.kind !== "FACULTY" && !community.parent);
  return { faculties, open };
}
