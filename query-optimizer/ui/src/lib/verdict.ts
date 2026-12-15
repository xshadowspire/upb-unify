import type { Measurement, Query, Volume } from "../types";

export type VerdictKind = "none" | "stale" | "invalid" | "rejected" | "unmeasured" | "error" | "same" | "different";

export interface Verdict {
  kind: VerdictKind;
  /** Măsurătoarea propunerii de acum pe volumul ales; lipsește dacă e veche sau nu există. */
  measurement?: Measurement;
  gain?: number;
  /** Câștigul trece de zgomotul măsurării originalului. */
  real: boolean;
}

/** Un singur loc care decide ce se spune despre o interogare pe un volum: lista, rezumatul și pagina îl folosesc. */
export function verdict(query: Query, volume: Volume): Verdict {
  const suggestion = query.suggestion;
  if (!suggestion) return { kind: "none", real: false };
  const found = query.measurements[String(volume)];
  const current =
    found && !found.stale && found.original_ms != null && (found.suggestion ?? null) === (suggestion.created ?? null)
      ? found
      : undefined;
  const gain = current?.speedup ?? undefined;
  const base = { measurement: current, gain, real: gain != null && gain > 1 + (current?.noise ?? 0) };
  if (found && !current) return { kind: "stale", ...base };
  if (suggestion.sql_error) return { kind: "invalid", ...base };
  // Respinsă pe baza de 10.000, care are cazurile limită: rămâne respinsă și dacă pe alt volum dă aceleași rânduri.
  if (suggestion.passed === false) return { kind: "rejected", ...base };
  if (!current) return { kind: "unmeasured", ...base };
  if (current.variant_error) return { kind: "error", ...base };
  return { kind: current.rows_match ? "same" : "different", ...base };
}

export const LABELS: Record<VerdictKind, string> = {
  none: "fără propunere",
  stale: "de măsurat din nou",
  invalid: "SQL invalid",
  rejected: "respinsă la verificare",
  unmeasured: "nemăsurată",
  error: "eroare la rulare",
  same: "aceleași rânduri",
  different: "rânduri diferite",
};

/** Care formă corectă e cea mai rapidă: așa știm de unde vine câștigul. */
export function bestForm(m: Measurement): "index" | "rewrite" | "both" | null {
  const forms: [number | null | undefined, "index" | "rewrite" | "both"][] = [[m.original_idx_ms, "index"]];
  if (m.accepted ?? m.rows_match) forms.push([m.variant_ms, "rewrite"], [m.variant_idx_ms, "both"]);
  const valid = forms.filter((form): form is [number, "index" | "rewrite" | "both"] => form[0] != null);
  if (!valid.length) return null;
  return valid.reduce((a, b) => (b[0] < a[0] ? b : a))[1];
}

/** Timpul celei mai rapide forme care dă aceleași rânduri ca originalul; originalul însuși intră în comparație. */
export function bestMs(m: Measurement): number | undefined {
  const form = bestForm(m);
  const value = form === "index" ? m.original_idx_ms : form === "rewrite" ? m.variant_ms : form === "both" ? m.variant_idx_ms : null;
  if (m.original_ms == null) return value ?? undefined;
  return value != null ? Math.min(value, m.original_ms) : m.original_ms;
}
