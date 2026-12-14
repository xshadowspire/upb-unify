import { describe, expect, it } from "vitest";
import { formatSize } from "./format";
import { contentStatus, courseNames, filterMaterials } from "./posts";

const material = (id, courseName, studyYear, semester, kind) => ({ id, material: { courseName, studyYear, semester, kind } });

const library = [
  material("a", "Proiectare Logică", 1, 1, "EXAM"),
  material("b", "Analiză", 1, 2, "LECTURE"),
  material("c", "Proiectare Logică", 1, 1, "LAB"),
  material("d", "Baze de date", 3, 1, "LECTURE"),
];

describe("filterMaterials", () => {
  it("keeps everything when no filter is set", () => {
    expect(filterMaterials(library, {}).map((post) => post.id)).toEqual(["a", "b", "c", "d"]);
  });

  it("needs every set filter to match; the selects give year and semester as text", () => {
    expect(filterMaterials(library, { year: "1", semester: "1" }).map((post) => post.id)).toEqual(["a", "c"]);
    expect(filterMaterials(library, { course: "Proiectare Logică", kind: "LAB" }).map((post) => post.id)).toEqual(["c"]);
    expect(filterMaterials(library, { year: "2" })).toEqual([]);
  });
});

describe("courseNames", () => {
  it("lists each course once, in alphabetical order", () => {
    expect(courseNames(library)).toEqual(["Analiză", "Baze de date", "Proiectare Logică"]);
  });
});

describe("formatSize", () => {
  it("shows small files in KB and the rest in MB, with one decimal at most", () => {
    expect(formatSize(14)).toBe("1 KB");
    expect(formatSize(820 * 1024)).toBe("820 KB");
    expect(formatSize(10 * 1024 * 1024)).toBe("10 MB");
    expect(formatSize(3.45 * 1024 * 1024)).toBe("3.5 MB");
  });
});

describe("contentStatus", () => {
  it("puts the author's delete first and reads an old answer as published", () => {
    expect(contentStatus({ deleted: true, status: "HIDDEN" })).toBe("DELETED");
    expect(contentStatus({ deleted: false, status: "HIDDEN" })).toBe("HIDDEN");
    expect(contentStatus({ deleted: false })).toBe("PUBLISHED");
  });
});
