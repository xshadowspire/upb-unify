import type { VerdictKind } from "../lib/verdict";

const SHAPES: Record<VerdictKind, "check" | "cross" | "dash" | "ring"> = {
  same: "check",
  different: "cross",
  invalid: "cross",
  rejected: "cross",
  error: "cross",
  none: "dash",
  unmeasured: "ring",
  stale: "ring",
};

/** Semnul verdictului; culoarea vine din clasa k-<verdict> a părintelui, textul pentru cititoare e lângă el. */
export function Mark({ kind }: { kind: VerdictKind }) {
  const shape = SHAPES[kind];
  return (
    <svg className="mark" viewBox="0 0 20 20" width="1em" height="1em" aria-hidden="true">
      {shape === "check" && <path d="M4 10.5l4 4 8-9" />}
      {shape === "cross" && <path d="M5 5l10 10M15 5L5 15" />}
      {shape === "dash" && <path d="M5 10h10" />}
      {shape === "ring" && <circle cx="10" cy="10" r="5" />}
    </svg>
  );
}
