import { describe, expect, it } from "vitest";
import { groupCommunities } from "./communities";

const community = (name, kind, parent = null, postCount = 0) => ({ name, kind, parent, postCount });

describe("groupCommunities", () => {
  it("puts each community under its faculty, busiest faculty first, and keeps the open ones apart", () => {
    const { faculties, open } = groupCommunities([
      community("pl", "COURSE", "acs", 2),
      community("fils", "FACULTY"),
      community("etti", "FACULTY"),
      community("acs", "FACULTY"),
      community("anunturi", "GENERAL", null, 5),
      community("lsac", "CLUB", "acs", 1),
    ]);

    expect(faculties.map((group) => group.main.name)).toEqual(["acs", "etti", "fils"]);
    expect(faculties[0].children.map((child) => child.name)).toEqual(["pl", "lsac"]);
    expect(faculties[1].children).toEqual([]);
    expect(open.map((item) => item.name)).toEqual(["anunturi"]);
  });
});
