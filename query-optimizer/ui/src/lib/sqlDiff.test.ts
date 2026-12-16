import { describe, expect, it } from "vitest";
import { sideBySide } from "./sqlDiff";

const changed = (rows: ReturnType<typeof sideBySide>) => rows.filter((row) => row.left.kind !== "same");

describe("sideBySide", () => {
  it("nu vede nicio diferență când doar așezarea e alta", () => {
    const rows = sideBySide(
      "SELECT p.id\nFROM posts p\nWHERE p.deleted_at IS NULL\nORDER BY p.id",
      "select p.id from posts p where p.deleted_at is null order by p.id",
    );
    expect(changed(rows)).toEqual([]);
  });

  it("marchează doar cuvântul schimbat, în dreptul liniei originale", () => {
    const rows = changed(
      sideBySide(
        "SELECT s.name FROM subreddits s LEFT JOIN community_follows cf ON cf.community_id = s.id",
        "SELECT s.name FROM subreddits s JOIN community_follows cf ON cf.community_id = s.id",
      ),
    );
    expect(rows).toHaveLength(1);
    expect(rows[0].left.parts.filter((p) => p.changed).map((p) => p.text.trim())).toContain("LEFT");
    expect(rows[0].right.parts.some((p) => p.changed && p.text.trim() !== "")).toBe(false);
  });

  it("lasă gol în stânga o linie pe care o adaugă doar modelul", () => {
    const rows = changed(sideBySide("SELECT id FROM posts", "SELECT id FROM posts LIMIT 20"));
    expect(rows.some((row) => row.left.kind === "empty" && row.right.parts.some((p) => p.text.includes("20")))).toBe(true);
  });
});
