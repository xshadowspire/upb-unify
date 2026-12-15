"""Modulul LLM al optimizatorului: un model rulat local (Ollama) propune pentru fiecare interogare de test o variantă
mai rapidă și indecșii care ar ajuta.

Modelul primește interogarea, planul ei măsurat cu EXPLAIN ANALYZE pe o bază de test și schema tabelelor pe care
le folosește (coloane, indecși existenți, număr de rânduri). Răspunsul vine ca JSON și se salvează în
suggestions/<interogare>.json, de unde îl ia pasul de măsurare. Nimic nu se aplică pe bază aici.

    python optimize.py --posts 100000                      toate interogările din queries/
    python optimize.py --posts 100000 08_home_feed_hot_faculty
"""
import argparse
import json
import os
import re
import urllib.request
from pathlib import Path

import psycopg

from generate import SERVER

HERE = Path(__file__).resolve().parent
OLLAMA = os.environ.get("OLLAMA_URL", "http://localhost:11434")
MODEL = os.environ.get("OLLAMA_MODEL", "qwen2.5-coder:7b")

SYSTEM = """You are a PostgreSQL 17 performance expert. You get a query sent by a web application, its execution
plan measured with EXPLAIN (ANALYZE, BUFFERS), and the schema of the tables it reads. Propose a faster query that
returns exactly the same rows, with the same columns and column names, in the same order, and the indexes that
would make it faster.

First write the bottleneck: which plan node takes the most time or rows, and why. Then write the query and indexes.

Rules:
- The query is one SELECT statement (it may start with WITH). Use only the tables and columns in the schema.
- Keep the same ORDER BY and LIMIT, so the rows come in the same order.
- Conditions that are always true, such as ('' = '' OR p.type = ''), can be removed. A CASE on a constant can be
  replaced by the branch it always takes.
- A subquery that the plan runs once per row (high "loops") can often become a JOIN with GROUP BY or a LATERAL join.
- Each index is one CREATE INDEX statement on the columns of a single table: no aggregates, no subqueries, no other
  tables, only immutable expressions. A partial index (WHERE ...) helps when the query always filters the same way.
- Do not repeat an index that already exists.
- If the query is already as fast as it can be, return it unchanged and no indexes.
- The explanation is two or three short sentences in Romanian."""

# Ollama cere modelului exact forma asta, deci răspunsul se poate citi mereu cu json.loads. bottleneck e primul:
# modelul scrie întâi ce e lent în plan, apoi propune, și așa propunerea ține cont de ce a găsit.
ANSWER = {
    "type": "object",
    "properties": {
        "bottleneck": {"type": "string"},
        "optimized_sql": {"type": "string"},
        "indexes": {"type": "array", "items": {"type": "string"}},
        "explanation": {"type": "string"},
    },
    "required": ["bottleneck", "optimized_sql", "indexes", "explanation"],
}


QUERY = ("SELECT", "WITH")
INDEX = ("CREATE INDEX", "CREATE UNIQUE INDEX")


def single(statement, starts):
    """Textul fără ';' de la final, dacă e o singură instrucțiune care începe cu una din starts; altfel None.
    Fără parametri, psycopg rulează toate instrucțiunile din text, deci un răspuns cu două ar trece verificarea."""
    text = statement.strip().rstrip(";").strip()
    return text if ";" not in text and text.upper().startswith(starts) else None


assert single("SELECT 1;", QUERY) == "SELECT 1"
assert single("SELECT 1; CREATE INDEX i ON posts (id)", QUERY) is None
assert single("DELETE FROM posts", QUERY) is None
assert single("create index i on posts (id)", INDEX) == "create index i on posts (id)"


def tables_in(conn, query):
    """Tabelele numite în textul interogării. Nu din plan: Postgres scoate din plan ramurile care nu rulează
    (filtrele dezactivate din feed), dar modelul trebuie să vadă tot ce folosește interogarea."""
    names = [name for (name,) in conn.execute(
        "SELECT relname FROM pg_class WHERE relkind = 'r' AND relnamespace = 'public'::regnamespace")]
    return {name for name in names if re.search(rf"\b{name}\b", query)}


def schema(conn, tables):
    lines = []
    for table in sorted(tables):
        rows = conn.execute("SELECT reltuples::bigint FROM pg_class WHERE oid = %s::regclass", (table,)).fetchone()[0]
        lines.append(f"{table} (~{rows} rows)")
        for name, kind, nullable in conn.execute(
                "SELECT column_name, data_type, is_nullable FROM information_schema.columns"
                " WHERE table_schema = 'public' AND table_name = %s ORDER BY ordinal_position", (table,)):
            lines.append(f"  {name} {kind}{'' if nullable == 'YES' else ' not null'}")
        lines.append("  indexes:")
        for (definition,) in conn.execute(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND tablename = %s ORDER BY indexname",
                (table,)):
            lines.append(f"    {definition}")
    return "\n".join(lines)


def ask(prompt):
    body = json.dumps({
        "model": MODEL,
        "messages": [{"role": "system", "content": SYSTEM}, {"role": "user", "content": prompt}],
        "format": ANSWER,
        "stream": False,
        # Temperatura 0: aceeași interogare primește același răspuns. Contextul implicit (4096) taie promptul lung.
        # num_predict: un răspuns bun are 300–500 de tokeni; fără limită, modelul se poate repeta până umple contextul.
        "options": {"temperature": 0, "num_ctx": 8192, "num_predict": 1024},
    }).encode()
    request = urllib.request.Request(f"{OLLAMA}/api/chat", body, {"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=600) as response:
        reply = json.loads(response.read())
    # Duratele vin în nanosecunde. Încărcarea modelului în placa video o plătește doar prima interogare a rulării,
    # deci nu ține de interogare.
    seconds = (reply["total_duration"] - reply.get("load_duration", 0)) / 1e9
    if reply.get("done_reason") == "length":
        raise ValueError("răspunsul a depășit 1024 de tokeni")
    return json.loads(reply["message"]["content"]), seconds


def main():
    parser = argparse.ArgumentParser(description="Cere modelului local variante optimizate pentru interogările de test.")
    parser.add_argument("--posts", type=int, default=100_000, help="baza pe care se măsoară planul (10000, 100000, 1000000)")
    parser.add_argument("names", nargs="*", help="doar aceste interogări (numele fișierului, fără .sql)")
    args = parser.parse_args()
    paths = sorted((HERE / "queries").glob("*.sql"))
    if args.names:
        paths = [path for path in paths if path.stem in args.names]
    out = HERE / "suggestions"
    out.mkdir(exist_ok=True)

    # Verificările rulează pe baza de 10 000: aceeași schemă, iar Postgres nu poate verifica un index fără să-l
    # construiască, ceea ce pe un milion de postări ar dura minute pentru fiecare index.
    with psycopg.connect(f"{SERVER}/upb_unify_test_{args.posts}", autocommit=True) as conn, \
            psycopg.connect(f"{SERVER}/upb_unify_test_10000", autocommit=True) as check:
        for path in paths:
            query = path.read_text(encoding="utf-8").strip()
            plan = "\n".join(row[0] for row in conn.execute("EXPLAIN (ANALYZE, BUFFERS) " + query))
            prompt = (f"Query:\n```sql\n{query}\n```\n\nPlan:\n```\n{plan}\n```\n\n"
                      f"Schema:\n{schema(conn, tables_in(conn, query))}")

            # Fără răspuns valid, interogarea rămâne fără fișier (nici unul vechi), iar rularea trece la următoarea.
            (out / f"{path.stem}.json").unlink(missing_ok=True)
            try:
                answer, seconds = ask(prompt)
            except (OSError, ValueError) as error:  # erori HTTP și timeout (OSError), JSON tăiat (ValueError)
                print(f"{path.stem}: fără răspuns de la model: {error}")
                continue
            # Verificarea minimă: varianta propusă și fiecare index trebuie să fie o singură instrucțiune, SQL valid
            # pe schema asta. Indexul se creează într-o tranzacție anulată, deci baza rămâne neschimbată.
            sql = single(answer["optimized_sql"], QUERY)
            sql_error = error_of(check, "EXPLAIN " + sql) if sql else "not a single SELECT statement"
            # CONCURRENTLY nu poate rula într-o tranzacție; pentru verificare contează doar restul instrucțiunii.
            index_errors = [error_of(check, re.sub(r"(?i)\s+CONCURRENTLY\b", "", index)) if single(index, INDEX)
                            else "not a single CREATE INDEX statement" for index in answer["indexes"]]

            # original_sql: measure.py refuză propunerea dacă fișierul interogării s-a schimbat între timp.
            result = {"query": path.stem, "original_sql": query, "database": f"upb_unify_test_{args.posts}",
                      "model": MODEL, "seconds": round(seconds, 1), **answer, "sql_error": sql_error,
                      "index_errors": index_errors}
            (out / f"{path.stem}.json").write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
            valid = sum(error is None for error in index_errors)
            print(f"{path.stem}: {seconds:5.1f} s, SQL {'valid' if sql_error is None else 'INVALID'}, "
                  f"indecși valizi {valid}/{len(index_errors)}")


def error_of(conn, statement):
    """Mesajul de eroare al lui Postgres pentru statement, sau None; orice a făcut statement se anulează."""
    try:
        with conn.transaction(force_rollback=True):
            conn.execute(statement)
        return None
    except psycopg.Error as error:
        return str(error).splitlines()[0]


if __name__ == "__main__":
    main()
