// Forma datelor de la server.py: propunerile din suggestions/*.json și măsurătorile din results/measure-*.csv.

export type Volume = 10000 | 100000 | 1000000;
export const VOLUMES: Volume[] = [10000, 100000, 1000000];

export interface Suggestion {
  created?: string;
  database: string;
  model: string;
  seconds: number;
  bottleneck: string;
  optimized_sql: string;
  indexes: string[];
  explanation: string;
  sql_error: string | null;
  index_errors: (string | null)[];
  /** Varianta e SQL valid și dă aceleași rânduri pe baza de 10.000 (lipsește la propunerile mai vechi). */
  passed?: boolean;
  /** Câte răspunsuri a dat modelul până la acesta (lipsește la propunerile de dinainte de bucla de corecție). */
  attempts?: number;
  /** Ce i s-a spus modelului, în engleză, la fiecare răspuns respins. */
  rejected?: string[];
}

export interface Measurement {
  suggestion?: string | null;
  original_ms?: number | null;
  noise?: number | null;
  rows?: number | null;
  variant_ms?: number | null;
  variant_rows?: number | null;
  rows_match?: boolean | null;
  /** Aceleași rânduri aici și la verificarea de pe 10.000; lipsește la măsurătorile mai vechi. */
  accepted?: boolean | null;
  original_idx_ms?: number | null;
  variant_idx_ms?: number | null;
  speedup?: number | null;
  variant_error?: string | null;
  index_error?: string | null;
  stale?: string | null;
}

export interface Query {
  name: string;
  title: string;
  description: string;
  complexity: string | null;
  sql: string;
  suggestion: Suggestion | null;
  measurements: Partial<Record<string, Measurement>>;
}

export interface Job {
  kind: "optimize" | "measure";
  query: string;
  posts: Volume;
  status: "running" | "done" | "failed";
  log: string[];
  started: string;
  finished: string | null;
}

export interface Status {
  ollama: "ok" | "no_model" | "unreachable";
  ollama_url: string;
  model: string;
  database: boolean;
  volumes: Volume[];
  job: Job | null;
}
