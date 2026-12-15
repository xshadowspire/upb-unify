import { postsLabel } from "../lib/format";
import type { Job, Query } from "../types";

interface Props {
  job: Job;
  queries: Query[];
  onClose: () => void;
}

const seconds = (from: string, to?: string | null) =>
  Math.max(0, Math.round(((to ? new Date(to) : new Date()).getTime() - new Date(from).getTime()) / 1000));

/** Rularea pornită din pagină: ce face, de cât timp și ce a scris scriptul până acum. */
export function JobLog({ job, queries, onClose }: Props) {
  const title = queries.find((query) => query.name === job.query)?.title ?? job.query;
  const what =
    job.kind === "optimize"
      ? `Modelul caută o propunere pentru ${title}`
      : `Se măsoară ${title} pe ${postsLabel(job.posts)}`;
  const state = {
    running: `rulează de ${seconds(job.started)} s`,
    done: `gata în ${seconds(job.started, job.finished)} s`,
    failed: "a eșuat",
  }[job.status];
  const empty = job.kind === "optimize" ? "Modelul răspunde de obicei în 30–60 de secunde." : "Încă nimic de afișat.";
  return (
    <section className={`job ${job.status}`} aria-live="polite">
      <p className="job-title">
        <strong>{what}</strong>
        <span>{state}</span>
      </p>
      <pre className="job-log">{job.log.slice(-12).join("\n") || empty}</pre>
      {job.status !== "running" && (
        <button className="btn secondary small" onClick={onClose}>
          Închide
        </button>
      )}
    </section>
  );
}
