import { count, times } from "../lib/format";
import { LABELS, verdict } from "../lib/verdict";
import { VOLUMES, type Query, type Status, type Volume } from "../types";
import { Mark } from "./Mark";

interface Props {
  queries: Query[];
  status: Status | null | undefined;
  volume: Volume;
  onVolume: (volume: Volume) => void;
  selected: string | null;
}

function Health({ status }: { status: Status | null | undefined }) {
  if (status === undefined) return <p className="health waiting">Se verifică modelul și baza…</p>;
  if (status === null) return <p className="health bad">Serverul nu răspunde.</p>;
  const model = {
    ok: `${status.model} răspunde`,
    no_model: `Ollama n-are modelul ${status.model}`,
    unreachable: `Ollama nu răspunde la ${status.ollama_url}`,
  }[status.ollama];
  return (
    <ul className="health">
      <li className={status.ollama === "ok" ? "good" : "bad"}>{model}</li>
      <li className={status.database ? "good" : "bad"}>{status.database ? "Postgres răspunde" : "Postgres nu răspunde"}</li>
    </ul>
  );
}

export function Sidebar({ queries, status, volume, onVolume, selected }: Props) {
  return (
    <aside className="side">
      <p className="brand">
        <strong>Optimizatorul de interogări</strong>
        <span>UPB Unify</span>
      </p>

      <fieldset className="volumes">
        <legend>Baza de test, în postări</legend>
        <div className="switch">
          {VOLUMES.map((option) => {
            const missing = status != null && !status.volumes.includes(option);
            return (
              <label key={option} className={missing ? "missing" : undefined} title={missing ? "Baza nu există încă: rulează generate.py" : undefined}>
                <input type="radio" name="volume" checked={volume === option} onChange={() => onVolume(option)} />
                <span>{count(option)}</span>
              </label>
            );
          })}
        </div>
      </fieldset>

      <Health status={status} />

      <nav aria-label="Interogări">
        <a className="summary-link" href="#/" aria-current={selected === null ? "page" : undefined}>
          Rezumat
        </a>
        <ul className="toc">
          {queries.map((query) => {
            const result = verdict(query, volume);
            return (
              <li key={query.name}>
                <a href={`#/q/${query.name}`} aria-current={selected === query.name ? "page" : undefined}>
                  <span className="num">{query.name.slice(0, 2)}</span>
                  <span className="title">{query.title}</span>
                  <span className={`state k-${result.kind}`}>
                    {result.real && result.gain != null && <span className="gain">{times(result.gain)}</span>}
                    <Mark kind={result.kind} />
                    <span className="sr">{LABELS[result.kind]}</span>
                  </span>
                </a>
              </li>
            );
          })}
        </ul>
      </nav>
    </aside>
  );
}
