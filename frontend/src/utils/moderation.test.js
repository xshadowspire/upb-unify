import { describe, expect, it } from "vitest";
import { reportSummary } from "./moderation";

describe("reportSummary", () => {
  it("counts the reasons, most frequent first", () => {
    expect(reportSummary({ OTHER: 1, SPAM: 3, HARASSMENT: 2 })).toBe(
      "3× Spam or advertising, 2× Harassment or hate, 1× Something else",
    );
  });

  it("keeps a reason it has no label for", () => {
    expect(reportSummary({ NEW_REASON: 1 })).toBe("1× NEW_REASON");
  });
});
