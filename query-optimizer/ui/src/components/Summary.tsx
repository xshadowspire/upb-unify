import { ms, postsLabel, times } from "../lib/format";
import { LABELS, bestMs, verdict } from "../lib/verdict";
import type { Query, Volume } from "../types";
import { Mark } from "./Mark";

/** Acordul românesc pentru numerele mici din propoziția de rezumat: niciuna / una / N. */
const some = (n: number, none: string, one: string, many: string) => (n === 0 ? none : n === 1 ? one : `${n} ${many}`);

/** Toate interogările pe volumul ales: ce a propus modelul, dacă e corect și cât se câștigă. */
export function Summary({ queries, volume }: { queries: Query[]; volume: Volume }) {
  const results = queries.map((query) => ({ query, result: verdict(query, volume) }));
  const valid = results.filter(({ query }) => query.suggestion && !query.suggestion.sql_error).length;
  const measured = results.filter(({ result }) => result.measurement).length;
  const same = results.filter(({ result }) => result.kind === "same").length;
  const real = results.filter(({ result }) => result.real).length;

  return (
    <article className="summary">
      <h1>Rezumat pe {postsLabel(volume)}</h1>
      <p className="lead">
        Modelul a dat {some(valid, "nicio propunere SQL validă", "o propunere SQL validă", "propuneri SQL valide")} pentru{" "}
        {queries.length} interogări.
        {measured > 0
          ? ` Din ${some(measured, "", "cea măsurată", "măsurate")}, ${some(same, "niciuna nu dă", "una dă", "dau")} aceleași rânduri ca originalul, iar ${some(real, "niciuna nu devine mai rapidă", "una devine mai rapidă", "devin mai rapide")} peste zgomotul măsurării.`
          : ` Niciuna nu e măsurată încă pe ${postsLabel(volume)}.`}
      </p>
      <table className="numbers wide">
        <thead>
          <tr>
            <th scope="col">Interogarea</th>
            <th scope="col">Propunerea modelului</th>
            <th scope="col">Original</th>
            <th scope="col">Cea mai bună formă corectă</th>
            <th scope="col">Câștig</th>
          </tr>
        </thead>
        <tbody>
          {results.map(({ query, result }) => {
            const m = result.measurement;
            return (
              <tr key={query.name}>
                <th scope="row">
                  <a href={`#/q/${query.name}`}>
                    <span className="num">{query.name.slice(0, 2)}</span> {query.title}
                  </a>
                </th>
                <td className={`state-cell k-${result.kind}`}>
                  <Mark kind={result.kind} /> {LABELS[result.kind]}
                </td>
                <td>{m?.original_ms != null ? ms(m.original_ms) : ""}</td>
                <td>{m?.original_ms != null ? ms(bestMs(m) ?? m.original_ms) : ""}</td>
                <td className={result.real ? "real" : "noise"}>
                  {m ? (result.real && result.gain != null ? times(result.gain) : "în zgomot") : ""}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </article>
  );
}
