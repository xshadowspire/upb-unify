import { describe, expect, it } from "vitest";
import type { Measurement, Query, Suggestion } from "../types";
import { verdict } from "./verdict";

const suggestion: Suggestion = {
  created: "2026-12-16T01:00:00",
  database: "upb_unify_test_100000",
  model: "qwen2.5-coder:7b",
  seconds: 30,
  bottleneck: "",
  optimized_sql: "SELECT 1",
  indexes: [],
  explanation: "",
  sql_error: null,
  index_errors: [],
  passed: true,
};

const measured: Measurement = {
  suggestion: "2026-12-16T01:00:00",
  original_ms: 10,
  noise: 0.2,
  rows: 20,
  variant_ms: 8,
  variant_rows: 20,
  rows_match: true,
  accepted: true,
  speedup: 1.25,
};

const query = (s: Partial<Suggestion>, m: Partial<Measurement>): Query => ({
  name: "01_unread_count",
  title: "",
  description: "",
  complexity: null,
  sql: "SELECT 1",
  suggestion: { ...suggestion, ...s },
  measurements: { "100000": { ...measured, ...m } },
});

describe("verdict", () => {
  it("keeps a suggestion rejected on 10.000 rejected, even when its rows match on this volume", () => {
    expect(verdict(query({ passed: false }, { accepted: false }), 100000).kind).toBe("rejected");
  });

  it("calls a measurement of an older suggestion stale", () => {
    const result = verdict(query({ created: "2026-12-16T02:00:00" }, {}), 100000);
    expect(result.kind).toBe("stale");
    expect(result.measurement).toBeUndefined();
  });

  it("counts a gain as real only above 1 + noise", () => {
    expect(verdict(query({}, { speedup: 1.25 }), 100000)).toMatchObject({ kind: "same", real: true });
    expect(verdict(query({}, { speedup: 1.2 }), 100000)).toMatchObject({ kind: "same", real: false });
  });
});
