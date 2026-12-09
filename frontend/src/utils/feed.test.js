import { describe, expect, it } from "vitest";
import { appendPage, feedFor, feedScopes } from "./feed";

const student = { username: "ana", faculty: { code: "ACS" } };
const admin = { username: "admin", faculty: null };

describe("feedFor", () => {
  it("starts a student on their faculty, newest first, every type", () => {
    expect(feedFor(student, {})).toEqual({ scope: "FACULTY", sort: "NEW", type: "" });
  });

  it("keeps a saved choice the user can still pick", () => {
    expect(feedFor(student, { scope: "FOLLOWING", sort: "TOP", type: "MATERIAL" })).toEqual({
      scope: "FOLLOWING",
      sort: "TOP",
      type: "MATERIAL",
    });
  });

  it("sends a visitor and the admin (no faculty) to everything, and drops unknown values", () => {
    expect(feedFor(null, { scope: "FOLLOWING", sort: "HOT" })).toEqual({ scope: "ALL", sort: "HOT", type: "" });
    expect(feedFor(admin, { scope: "FACULTY", sort: "BEST", type: "POLL" })).toEqual({ scope: "ALL", sort: "NEW", type: "" });
    expect(feedScopes(admin).map(({ value }) => value)).toEqual(["FOLLOWING", "ALL"]);
  });
});

describe("appendPage", () => {
  it("adds the next page without the posts already shown", () => {
    expect(appendPage([{ id: "a" }, { id: "b" }], [{ id: "b" }, { id: "c" }]).map(({ id }) => id)).toEqual(["a", "b", "c"]);
  });
});
