import { useMemo } from "react";
import { pretty, sideBySide, type Cell, type Row } from "../lib/sqlDiff";

function Line({ cell, side }: { cell: Cell; side: "left" | "right" }) {
  return (
    <td className={`${side} ${cell.kind}`}>
      {cell.parts.map((part, i) =>
        part.changed && part.text.trim() ? (
          side === "left" ? (
            <del key={i}>{part.text}</del>
          ) : (
            <ins key={i}>{part.text}</ins>
          )
        ) : (
          part.text
        ),
      )}
    </td>
  );
}

/** Foaia: originalul și propunerea modelului rând în rând, cu ce scoate și ce aduce modelul marcate. */
export function SqlSheet({ original, proposed }: { original: string; proposed: string | null }) {
  const rows: Row[] = useMemo(
    () =>
      proposed
        ? sideBySide(original, proposed)
        : pretty(original).map((line) => ({ left: { kind: "same", parts: [{ text: line, changed: false }] }, right: { kind: "empty", parts: [] } })),
    [original, proposed],
  );
  return (
    <figure className="sheet-wrap">
      <table className="sheet">
        <thead>
          <tr>
            <th scope="col">Original</th>
            <th scope="col">{proposed ? "Propunerea modelului" : "Încă nicio propunere"}</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row, i) => (
            <tr key={i}>
              <Line cell={row.left} side="left" />
              <Line cell={row.right} side="right" />
            </tr>
          ))}
        </tbody>
      </table>
      {proposed && (
        <figcaption className="legend">
          <span>
            <del>tăiat</del> în stânga: scos sau schimbat de model
          </span>
          <span>
            <ins>marcat</ins> în dreapta: adus de model
          </span>
          <span>SQL-urile sunt formatate la fel, ca să se vadă doar ce diferă.</span>
        </figcaption>
      )}
    </figure>
  );
}
