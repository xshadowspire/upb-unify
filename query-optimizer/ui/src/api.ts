import type { Job, Query, Status, Volume } from "./types";

async function read<T>(response: Response): Promise<T> {
  const body = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(body.error ?? `Serverul a răspuns cu ${response.status}.`);
  return body as T;
}

export const getQueries = () => fetch("/api/queries").then((r) => read<Query[]>(r));

export const getStatus = () => fetch("/api/status").then((r) => read<Status>(r));

export const startRun = (kind: Job["kind"], query: string, posts: Volume) =>
  fetch("/api/run", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ kind, query, posts }),
  }).then((r) => read<Job>(r));
