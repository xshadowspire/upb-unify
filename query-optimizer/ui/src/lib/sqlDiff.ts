import { diffArrays, diffWordsWithSpace } from "diff";
import { formatDialect, postgresql } from "sql-formatter";

export interface Part {
  text: string;
  changed: boolean;
}

/** O celulă din foaia de diferențe: o linie la fel în ambele, una schimbată sau un loc gol. */
export interface Cell {
  kind: "same" | "changed" | "empty";
  parts: Part[];
}

export interface Row {
  left: Cell;
  right: Cell;
}

/**
 * Ambele SQL-uri trec prin același formatator, ca diferența să compare conținutul, nu așezarea: modelul scrie des
 * totul pe un rând. Dacă formatatorul nu înțelege textul, rămân liniile lui.
 */
export function pretty(sql: string): string[] {
  try {
    // Doar dialectul PostgreSQL: cu toate dialectele, pachetul ar fi de câteva ori mai mare.
    return formatDialect(sql, { dialect: postgresql, keywordCase: "upper", tabWidth: 2 }).split("\n");
  } catch {
    return sql.trim().split("\n");
  }
}

const same = (line: string): Cell => ({ kind: "same", parts: [{ text: line, changed: false }] });
const empty: Cell = { kind: "empty", parts: [] };

/** Rândurile foii: liniile scoase stau în dreptul celor adăugate, iar în ele se marchează doar cuvintele schimbate. */
export function sideBySide(original: string, proposed: string): Row[] {
  const rows: Row[] = [];
  let removed: string[] = [];
  let added: string[] = [];
  const flush = () => {
    for (let i = 0; i < Math.max(removed.length, added.length); i++) {
      const left = removed[i];
      const right = added[i];
      if (left !== undefined && right !== undefined) {
        const words = diffWordsWithSpace(left, right);
        rows.push({
          left: { kind: "changed", parts: words.filter((w) => !w.added).map((w) => ({ text: w.value, changed: w.removed })) },
          right: { kind: "changed", parts: words.filter((w) => !w.removed).map((w) => ({ text: w.value, changed: w.added })) },
        });
      } else if (left !== undefined) {
        rows.push({ left: { kind: "changed", parts: [{ text: left, changed: true }] }, right: empty });
      } else {
        rows.push({ left: empty, right: { kind: "changed", parts: [{ text: right, changed: true }] } });
      }
    }
    removed = [];
    added = [];
  };
  for (const part of diffArrays(pretty(original), pretty(proposed))) {
    if (part.removed) removed.push(...part.value);
    else if (part.added) added.push(...part.value);
    else {
      flush();
      for (const line of part.value) rows.push({ left: same(line), right: same(line) });
    }
  }
  flush();
  return rows;
}
