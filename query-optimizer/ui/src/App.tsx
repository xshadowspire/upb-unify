import { useCallback, useEffect, useRef, useState } from "react";
import { getQueries, getStatus, startRun } from "./api";
import { JobLog } from "./components/JobLog";
import { QueryPage } from "./components/QueryPage";
import { Sidebar } from "./components/Sidebar";
import { Summary } from "./components/Summary";
import { VOLUMES, type Job, type Query, type Status, type Volume } from "./types";

function useHash() {
  const [hash, setHash] = useState(window.location.hash);
  useEffect(() => {
    const update = () => setHash(window.location.hash);
    window.addEventListener("hashchange", update);
    return () => window.removeEventListener("hashchange", update);
  }, []);
  return hash;
}

function savedVolume(): Volume {
  const saved = Number(localStorage.getItem("volume"));
  return (VOLUMES as number[]).includes(saved) ? (saved as Volume) : 100000;
}

export function App() {
  const hash = useHash();
  // Numele interogărilor sunt litere, cifre și _, deci nu se decodează: o adresă scrisă greșit (#/q/%) nu mai
  // aruncă o eroare care golea pagina.
  const selected = hash.startsWith("#/q/") ? hash.slice(4) : null;
  const [queries, setQueries] = useState<Query[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  // undefined: încă nu știm; null: serverul n-a răspuns.
  const [status, setStatus] = useState<Status | null | undefined>(undefined);
  const [volume, setVolume] = useState<Volume>(savedVolume);
  const [runError, setRunError] = useState<string | null>(null);
  const [closedJob, setClosedJob] = useState<string | null>(null);

  const load = useCallback(
    () =>
      getQueries()
        .then((data) => {
          setQueries(data);
          setLoadError(null);
        })
        .catch((error: Error) => setLoadError(error.message)),
    [],
  );
  useEffect(() => {
    load();
  }, [load]);

  // Starea (modelul, baza, rularea curentă): des cât rulează ceva, rar în rest.
  const running = status?.job?.status === "running";
  useEffect(() => {
    let alive = true;
    const tick = () =>
      getStatus()
        .then((next) => alive && setStatus(next))
        .catch(() => alive && setStatus(null));
    tick();
    const timer = setInterval(tick, running ? 1000 : 5000);
    return () => {
      alive = false;
      clearInterval(timer);
    };
  }, [running]);

  // Când o rulare se termină, rezultatele ei sunt deja în fișiere: le citim din nou.
  const wasRunning = useRef(false);
  useEffect(() => {
    if (wasRunning.current && !running) load();
    wasRunning.current = running;
  }, [running, load]);

  const chooseVolume = (next: Volume) => {
    setVolume(next);
    localStorage.setItem("volume", String(next));
  };

  const run = async (kind: Job["kind"], query: string) => {
    setRunError(null);
    try {
      await startRun(kind, query, volume);
      setStatus(await getStatus());
    } catch (error) {
      setRunError((error as Error).message);
    }
  };

  if (!queries) {
    return (
      <main className="down">
        {loadError ? (
          <>
            <h1>Serverul optimizatorului nu răspunde</h1>
            <p>
              Pornește-l din folderul query-optimizer cu <code>.venv\Scripts\python server.py</code>, apoi reîncarcă
              pagina.
            </p>
            <p className="error">{loadError}</p>
          </>
        ) : (
          <p>Se încarcă interogările…</p>
        )}
      </main>
    );
  }

  const query = queries.find((candidate) => candidate.name === selected);
  const job = status?.job;
  return (
    <div className="app">
      <Sidebar queries={queries} status={status} volume={volume} onVolume={chooseVolume} selected={selected} />
      <main className="main">
        {job && job.started !== closedJob && (
          <JobLog job={job} queries={queries} onClose={() => setClosedJob(job.started)} />
        )}
        {runError && (
          <p className="error" role="alert">
            {runError}
          </p>
        )}
        {query ? (
          <QueryPage key={query.name} query={query} volume={volume} status={status} onRun={run} />
        ) : selected ? (
          <p>Nu există interogarea {selected}.</p>
        ) : (
          <Summary queries={queries} volume={volume} />
        )}
      </main>
    </div>
  );
}
