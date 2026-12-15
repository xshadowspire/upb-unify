"""Modulul LLM al optimizatorului: un model rulat local (Ollama) propune pentru fiecare interogare de test o variantă
mai rapidă și indecșii care ar ajuta.

Modelul primește interogarea, planul ei măsurat cu EXPLAIN ANALYZE pe o bază de test și schema tabelelor pe care
le folosește (coloane, indecși existenți, număr de rânduri). Răspunsul vine ca JSON și se verifică pe baza de 10 000
de postări: SQL valid, aceleași rânduri ca originalul, indecși care se pot crea. Dacă nu trece, modelul primește
problema și mai încearcă (bucla de corecție). Ultimul răspuns se salvează în suggestions/<interogare>.json, de unde
îl ia pasul de măsurare. Nimic nu se aplică pe bază aici.

    python optimize.py --posts 100000                      toate interogările din queries/
    python optimize.py --posts 100000 08_home_feed_hot_faculty
"""
import argparse
import json
import os
import re
import urllib.request
from datetime import datetime
from pathlib import Path

import pandas as pd
import psycopg

from generate import SERVER

HERE = Path(__file__).resolve().parent
OLLAMA = os.environ.get("OLLAMA_URL", "http://127.0.0.1:11434")  # 127.0.0.1: vezi SERVER în generate.py
MODEL = os.environ.get("OLLAMA_MODEL", "qwen2.5-coder:7b")
TRIES = 3  # primul răspuns plus două corecturi; o interogare care tot nu trece costă cel mult ~5 minute
TIMEOUT = "60s"  # o variantă proastă (de exemplu un produs cartezian) nu blochează rularea

SYSTEM = """You are a PostgreSQL 17 performance expert. You get a query sent by a web application, its execution
plan measured with EXPLAIN (ANALYZE, BUFFERS), and the schema of the tables it reads. Propose a faster query that
returns exactly the same rows, with the same columns and column names, in the same order, and the indexes that
would make it faster.

First write the bottleneck: which plan node takes the most time or rows, and why. Then write the query and indexes.

Rules:
- The query is one SELECT statement (it may start with WITH). Use only the tables and columns in the schema.
- Keep the same ORDER BY and LIMIT, so the rows come in the same order.
- The application turns optional filters on and off with constants: (A = B OR condition), where A and B are both
  constants. If A equals B, the parenthesis is always true: remove all of it, the condition too. If A differs from
  B, the parenthesis is just the condition: keep the condition. For example ('' = '' OR t.kind = '') and
  (0 = 0 OR EXISTS (...)) are removed, (5 = 0 OR t.group_id = 5) becomes t.group_id = 5, and (5 = 0 OR EXISTS (...))
  becomes EXISTS (...).
- A CASE on a constant can be replaced by the branch it always takes.
- Keep every LEFT JOIN a LEFT JOIN: rows without a match must stay in the result. Their columns are NULL, so a WHERE
  condition such as p.status = 'X' is not true for them: keep checks like (p.id IS NULL OR p.status = 'X').
- When a count or a sum moves from a subquery into a JOIN with GROUP BY, use a LEFT JOIN and COALESCE(..., 0), so
  rows without matches still get 0 and not NULL.
- If you are not sure that a change keeps exactly the same rows, do not make it.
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


def one_run_at_a_time():
    """Un singur optimize.py sau measure.py odată, din linia de comandă sau din interfață: două măsurări își șterg
    una alteia indecșii de probă, iar modelul care rulează alături strică timpii. Lacătul (advisory lock în Postgres)
    ține cât e deschisă conexiunea întoarsă."""
    conn = psycopg.connect(f"{SERVER}/postgres", autocommit=True)
    if not conn.execute("SELECT pg_try_advisory_lock(8077)").fetchone()[0]:
        conn.close()
        raise SystemExit("Rulează deja optimize.py sau measure.py (din linia de comandă sau din interfață): "
                         "așteaptă să se termine.")
    return conn


def read_only(conn):
    """Pentru tranzacția curentă: fără scrieri și cu limită de timp, ca o variantă a modelului să nu schimbe baza
    și să nu blocheze rularea."""
    conn.execute("SET TRANSACTION READ ONLY")
    conn.execute(f"SET LOCAL statement_timeout = '{TIMEOUT}'")


def rows(conn, query):
    with conn.transaction():
        read_only(conn)
        cursor = conn.execute(query)
        return pd.DataFrame(cursor.fetchall(), columns=[column.name for column in cursor.description])


def same(a, b):
    """Aceleași coloane și aceleași rânduri, în aceeași ordine (interogările au ORDER BY până la o cheie unică)."""
    try:
        pd.testing.assert_frame_equal(a, b, check_dtype=False)
        return True
    except AssertionError:
        return False


assert same(pd.DataFrame({"id": [1, 2]}), pd.DataFrame({"id": [1, 2]}))
assert not same(pd.DataFrame({"id": [1, 2]}), pd.DataFrame({"id": [2, 1]}))
assert not same(pd.DataFrame({"id": [1, 2]}), pd.DataFrame({"post_id": [1, 2]}))


def difference(expected, got):
    """Pentru model, când same() a spus că rândurile diferă: prima diferență, în cuvinte."""
    if list(got.columns) != list(expected.columns):
        return f"Your query returns the columns {list(got.columns)}, but the original returns {list(expected.columns)}."
    if len(got) != len(expected):
        return f"Your query returns {len(got)} rows, but the original returns {len(expected)}."
    equal = lambda x, y: pd.isna(x) and pd.isna(y) if pd.isna(x) or pd.isna(y) else x == y
    for i, (a, b) in enumerate(zip(expected.itertuples(index=False), got.itertuples(index=False)), 1):
        if not all(equal(x, y) for x, y in zip(a, b)):
            return f"Row {i} differs: the original returns {list(a)}, your query returns {list(b)}."
    return "Your query returns the same number of rows, but not the same values."


assert difference(pd.DataFrame({"n": [1, 0]}), pd.DataFrame({"n": [1, None]})).startswith("Row 2 differs")
assert difference(pd.DataFrame({"n": [1, 2]}), pd.DataFrame({"n": [1]})).endswith("returns 2.")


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


def ask(messages, temperature):
    body = json.dumps({
        "model": MODEL,
        "messages": messages,
        "format": ANSWER,
        "stream": False,
        # Seed fix: aceeași conversație primește același răspuns, și la temperatură peste 0. Contextul implicit (4096)
        # taie promptul lung. num_predict: un răspuns bun are 300–500 de tokeni; fără limită, modelul se poate repeta
        # până umple contextul.
        "options": {"temperature": temperature, "seed": 42, "num_ctx": 8192, "num_predict": 1024},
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
    with one_run_at_a_time(), psycopg.connect(f"{SERVER}/upb_unify_test_{args.posts}", autocommit=True) as conn, \
            psycopg.connect(f"{SERVER}/upb_unify_test_10000", autocommit=True) as check:
        for path in paths:
            query = path.read_text(encoding="utf-8").strip()
            plan = "\n".join(row[0] for row in conn.execute("EXPLAIN (ANALYZE, BUFFERS) " + query))
            prompt = (f"Query:\n```sql\n{query}\n```\n\nPlan:\n```\n{plan}\n```\n\n"
                      f"Schema:\n{schema(conn, tables_in(conn, query))}")

            # Rândurile originalului pe baza de verificare, cu care se compară fiecare răspuns al modelului.
            expected = rows(check, query.rstrip(";"))
            messages = [{"role": "system", "content": SYSTEM}, {"role": "user", "content": prompt}]
            answer, seconds, rejected = None, 0.0, []

            # Fără niciun răspuns, interogarea rămâne fără fișier (nici unul vechi), iar rularea trece la următoarea.
            (out / f"{path.stem}.json").unlink(missing_ok=True)
            for attempt in range(1, TRIES + 1):
                try:
                    # Primul răspuns la temperatura 0 (cel mai probabil); la temperatura 0, corecturile repetau
                    # același răspuns greșit, deci ele primesc 0,5 ca modelul să încerce altceva.
                    reply, spent = ask(messages, 0 if attempt == 1 else 0.5)
                except (OSError, ValueError) as error:  # erori HTTP și timeout (OSError), JSON tăiat (ValueError)
                    print(f"{path.stem}: fără răspuns de la model la încercarea {attempt}: {error}")
                    break
                answer, seconds = reply, seconds + spent
                sql_error, index_errors, query_problem, index_problems = check_answer(check, answer, expected)
                problems = ([query_problem] if query_problem else []) + index_problems
                if not problems:
                    break
                rejected.append(" ".join(problems))
                print(f"{path.stem}: încercarea {attempt} respinsă: {rejected[-1]}")
                # Modelul își vede răspunsul și problema, ca la o corectură: nu o ia de la capăt.
                messages += [{"role": "assistant", "content": json.dumps(reply, ensure_ascii=False)},
                             {"role": "user", "content": rejected[-1] + " Fix this and answer again in the same form."}]
            if answer is None:
                continue

            # original_sql: measure.py refuză propunerea dacă fișierul interogării s-a schimbat între timp.
            # rejected: ce i s-a spus modelului la încercările respinse (ultima, dacă tot n-a trecut, rămâne și ea aici).
            # passed: varianta e SQL valid și dă aceleași rânduri pe baza de 10 000, care are cazurile limită; un index
            # greșit nu o respinge, doar nu se măsoară. measure.py nu acceptă o variantă care n-a trecut, chiar dacă
            # pe baza măsurată dă din întâmplare aceleași rânduri.
            result = {"query": path.stem, "created": datetime.now().isoformat(timespec="seconds"),
                      "original_sql": query, "database": f"upb_unify_test_{args.posts}",
                      "model": MODEL, "seconds": round(seconds, 1), "attempts": len(rejected) + (not problems),
                      **answer, "sql_error": sql_error, "index_errors": index_errors, "passed": query_problem is None,
                      "rejected": rejected}
            (out / f"{path.stem}.json").write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
            valid = sum(error is None for error in index_errors)
            print(f"{path.stem}: {seconds:5.1f} s, {result['attempts']} încercări, "
                  f"varianta {'trece verificarea' if query_problem is None else 'respinsă'}, "
                  f"SQL {'valid' if sql_error is None else 'INVALID'}, indecși valizi {valid}/{len(index_errors)}")


def check_answer(check, answer, expected):
    """Verificarea pe baza de 10 000: varianta e un singur SELECT valid care dă aceleași rânduri ca originalul, iar
    fiecare index e un singur CREATE INDEX care se poate crea (într-o tranzacție anulată, deci baza nu se schimbă).
    Întoarce erorile pentru fișier și problemele, în engleză, pentru model: a variantei (sau None) și ale indecșilor."""
    query_problem = None
    sql = single(answer["optimized_sql"], QUERY)
    sql_error = error_of(check, "EXPLAIN " + sql) if sql else "not a single SELECT statement"
    if sql_error:
        query_problem = f"Your query is not valid: {sql_error}."
    else:
        try:
            got = rows(check, sql)
            if not same(expected, got):
                query_problem = difference(expected, got) + " It must return exactly the same rows as the original."
        except psycopg.Error as error:  # de exemplu timeout
            query_problem = f"Your query fails when it runs: {str(error).splitlines()[0]}."
    # CONCURRENTLY nu poate rula într-o tranzacție; pentru verificare contează doar restul instrucțiunii.
    index_errors = [error_of(check, re.sub(r"(?i)\s+CONCURRENTLY\b", "", index)) if single(index, INDEX)
                    else "not a single CREATE INDEX statement" for index in answer["indexes"]]
    index_problems = [f"The index `{index}` cannot be created: {error}."
                      for index, error in zip(answer["indexes"], index_errors) if error]
    return sql_error, index_errors, query_problem, index_problems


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
