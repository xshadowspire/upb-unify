// The main feed's choices (GET /posts?scope=&sort=&type=), remembered in localStorage like the theme.
export const FEED_SCOPES = [
  { value: "FACULTY", label: "My faculty" },
  { value: "FOLLOWING", label: "Following" },
  { value: "ALL", label: "All" },
];

export const FEED_SORTS = [
  { value: "NEW", label: "New" },
  { value: "HOT", label: "Hot" },
  { value: "TOP", label: "Top this week" },
];

export const FEED_TYPES = [
  { value: "", label: "All types" },
  { value: "ANNOUNCEMENT", label: "Announcements" },
  { value: "MATERIAL", label: "Materials" },
  { value: "DISCUSSION", label: "Discussions" },
];

const FEED_KEY = "upbunify_feed";

/** The scopes this user can pick: a visitor only sees everything, and the admin has no faculty. */
export function feedScopes(user) {
  if (!user) return FEED_SCOPES.filter(({ value }) => value === "ALL");
  return FEED_SCOPES.filter(({ value }) => value !== "FACULTY" || user.faculty);
}

/** The saved choice, with anything this user cannot pick (or an old value) replaced by the default. */
export function feedFor(user, choice) {
  const scopes = feedScopes(user).map(({ value }) => value);
  const known = (options, value) => options.some((option) => option.value === value);
  return {
    scope: scopes.includes(choice?.scope) ? choice.scope : scopes.includes("FACULTY") ? "FACULTY" : "ALL",
    sort: known(FEED_SORTS, choice?.sort) ? choice.sort : "NEW",
    type: known(FEED_TYPES, choice?.type) ? choice.type : "",
  };
}

export function readFeedChoice() {
  try {
    return JSON.parse(localStorage.getItem(FEED_KEY)) || {};
  } catch {
    return {}; // a broken value falls back to the defaults
  }
}

export function saveFeedChoice(feed) {
  localStorage.setItem(FEED_KEY, JSON.stringify(feed));
}

/** The next page after the current posts, without the ones already shown: a vote can move a post to the next page. */
export function appendPage(current, items) {
  const shown = new Set(current.map((post) => post.id));
  return [...current, ...items.filter((post) => !shown.has(post.id))];
}
