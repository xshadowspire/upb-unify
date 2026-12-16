import { count, ms, postsLabel, rowsLabel, times, when } from "../lib/format";
import { bestMs, verdict, type Verdict } from "../lib/verdict";
import { VOLUMES, type Job, type Query, type Status, type Suggestion, type Volume } from "../types";
import { Mark } from "./Mark";
import { SqlSheet } from "./SqlSheet";
import { Timings } from "./Timings";

interface Props {
  query: Query;
  volume: Volume;
  status: Status | null | undefined;
  onRun: (kind: Job["kind"], query: string) => void;
}

function VerdictLine({ result, query, volume }: { result: Verdict; query: Query; volume: Volume }) {
  const m = result.measurement;
  const sameCount = m?.rows != null && m.variant_rows != null && m.rows === m.variant_rows;
  const attempts = query.suggestion?.attempts ?? 1;
  const lastProblem = query.suggestion?.rejected?.at(-1);
  const [headline, detail] = {
    none: ["Modelul n-a propus încă nimic pentru interogarea asta.", "Cere o propunere: durează cam un minut."],
    stale: [`Măsurătoarea de pe ${postsLabel(volume)} e pentru o propunere mai veche.`, "Măsoară din nou propunerea de acum."],
    invalid: ["Propunerea nu e SQL valid.", query.suggestion?.sql_error ?? ""],
    rejected: [
      "Respinsă la verificarea pe 10.000 de postări.",
      [
        attempts === 1 ? "Modelul a răspuns o dată." : `Modelul a încercat de ${attempts} ori, fără să o repare.`,
        lastProblem && `Ultimul mesaj trimis modelului: „${lastProblem}”`,
        `Respingerea rămâne și dacă pe ${postsLabel(volume)} rândurile ies la fel: acolo pot lipsi cazurile limită care o prind.`,
      ]
        .filter(Boolean)
        .join(" "),
    ],
    unmeasured: [
      `Propunerea n-a fost măsurată pe ${postsLabel(volume)}.`,
      "Măsoar-o ca să vezi dacă dă aceleași rânduri și cât de repede.",
    ],
    error: ["Propunerea dă eroare la rulare.", m?.variant_error ?? ""],
    same: [
      `Aceleași rânduri ca originalul: ${rowsLabel(m?.rows ?? 0)}.`,
      "Comparate cu pandas: aceleași coloane, aceleași valori, în aceeași ordine.",
    ],
    different: [
      sameCount
        ? `Rânduri diferite: tot ${rowsLabel(m?.rows ?? 0)}, dar cu alte valori.`
        : `Rânduri diferite: ${rowsLabel(m?.rows ?? 0)} în original, ${rowsLabel(m?.variant_rows ?? 0)} în propunere.`,
      "Propunerea e respinsă, oricât de rapidă ar fi.",
    ],
  }[result.kind];
  return (
    <div className={`verdict k-${result.kind}`}>
      <p className="verdict-head">
        <Mark kind={result.kind} />
        {headline}
      </p>
      {detail && <p className="verdict-detail">{detail}</p>}
    </div>
  );
}

function Volumes({ query }: { query: Query }) {
  return (
    <section className="by-volume" aria-labelledby="volumes-title">
      <h2 id="volumes-title">Pe volume de date</h2>
      <table className="numbers">
        <thead>
          <tr>
            <th scope="col">Postări</th>
            <th scope="col">Original</th>
            <th scope="col">Cea mai bună formă corectă</th>
            <th scope="col">Câștig</th>
          </tr>
        </thead>
        <tbody>
          {VOLUMES.map((option) => {
            const result = verdict(query, option);
            const m = result.measurement;
            return (
              <tr key={option}>
                <th scope="row">{count(option)}</th>
                {m?.original_ms != null ? (
                  <>
                    <td>{ms(m.original_ms)}</td>
                    <td>{ms(bestMs(m) ?? m.original_ms)}</td>
                    <td className={result.real ? "real" : "noise"}>
                      {result.real && result.gain != null ? times(result.gain) : "în zgomot"}
                    </td>
                  </>
                ) : (
                  <td colSpan={3} className="missing">
                    nemăsurată
                  </td>
                )}
              </tr>
            );
          })}
        </tbody>
      </table>
    </section>
  );
}

function ModelNotes({ suggestion }: { suggestion: Suggestion }) {
  const planOn = Number(suggestion.database.replace(/\D/g, ""));
  return (
    <section className="notes" aria-labelledby="notes-title">
      <h2 id="notes-title">Ce a spus modelul</h2>
      <dl>
        <dt>Unde e lent</dt>
        <dd>{suggestion.bottleneck}</dd>
        <dt>Ce a schimbat</dt>
        <dd>{suggestion.explanation}</dd>
      </dl>
      <p className="meta">
        {suggestion.model}, {Math.round(suggestion.seconds)} s de calcul
        {suggestion.attempts && suggestion.attempts > 1 ? ` în ${suggestion.attempts} încercări` : ""}, cu planul măsurat pe{" "}
        {planOn ? postsLabel(planOn) : suggestion.database}
        {suggestion.created ? `, ${when(suggestion.created)}` : ""}.
      </p>
      {suggestion.rejected && suggestion.rejected.length > 0 && (
        <>
          <h3>Ce i s-a răspuns la încercările respinse</h3>
          <p className="note">
            Fiecare răspuns se verifică pe baza de 10.000 de postări. Dacă nu trece, modelul primește problema și
            încearcă din nou, de cel mult două ori.
          </p>
          <ol className="rejected">
            {suggestion.rejected.map((text, i) => (
              <li key={i} lang="en">
                {text}
              </li>
            ))}
          </ol>
        </>
      )}
      {suggestion.indexes.length > 0 && (
        <>
          <h3>Indecși propuși</h3>
          <ul className="indexes">
            {suggestion.indexes.map((index, i) => {
              const error = suggestion.index_errors[i];
              return (
                <li key={i}>
                  <code>{index}</code>
                  <span className={error ? "bad" : "good"}>{error ? `Nu se poate crea: ${error}` : "Se poate crea"}</span>
                </li>
              );
            })}
          </ul>
        </>
      )}
    </section>
  );
}

export function QueryPage({ query, volume, status, onRun }: Props) {
  const result = verdict(query, volume);
  const suggestion = query.suggestion;
  const busy = status?.job?.status === "running";
  const exists = status?.volumes.includes(volume) ?? false;
  const askBlocked = status === undefined
    ? "Se verifică starea…"
    : !status
    ? "Serverul nu răspunde."
    : busy
      ? "Rulează deja ceva."
      : status.ollama !== "ok"
        ? "Modelul nu răspunde: vezi starea din stânga."
        : !exists || !status.volumes.includes(10000)
          ? `Lipsește baza de ${postsLabel(exists ? 10000 : volume)}: rulează generate.py.`
          : null;
  const measureBlocked = status === undefined ? "Se verifică starea…" : !status ? "Serverul nu răspunde." : busy ? "Rulează deja ceva." : !exists ? `Lipsește baza de ${postsLabel(volume)}.` : !suggestion ? "Cere întâi o propunere." : null;

  return (
    <article className="query">
      <header className="q-head">
        <span className="q-num" aria-hidden="true">
          {query.name.slice(0, 2)}
        </span>
        <div className="q-text">
          <h1>{query.title}</h1>
          <p className="desc">{query.description}</p>
          {query.complexity && <p className="complexity">Complexitate {query.complexity}</p>}
        </div>
        <div className="actions">
          <button className="btn" disabled={askBlocked != null} onClick={() => onRun("optimize", query.name)}>
            Cere o propunere nouă
          </button>
          <button className="btn secondary" disabled={measureBlocked != null} onClick={() => onRun("measure", query.name)}>
            Măsoară pe {count(volume)} de postări
          </button>
          {(askBlocked ?? measureBlocked) && <p className="hint">{askBlocked ?? measureBlocked}</p>}
        </div>
      </header>

      <VerdictLine result={result} query={query} volume={volume} />
      <SqlSheet original={query.sql} proposed={suggestion?.optimized_sql ?? null} />
      {result.measurement && <Timings m={result.measurement} volume={volume} gain={result.gain} real={result.real} />}
      <Volumes query={query} />
      {suggestion && <ModelNotes suggestion={suggestion} />}
    </article>
  );
}
