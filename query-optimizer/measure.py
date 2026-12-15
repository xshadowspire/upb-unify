"""Pasul 4: măsoară propunerile modelului din suggestions/ pe o bază de test.

Pentru fiecare interogare: rândurile variantei se compară cu ale originalului (pandas), iar timpii se măsoară pentru
original și variantă, fără și cu indecșii propuși. O variantă care dă alte rânduri e respinsă, oricât de rapidă ar fi.
Interogările rulează în tranzacții read-only, iar indecșii propuși se șterg după măsurare, deci baza rămâne cum era.
Rezultatul: un tabel în results/measure-<postări>.csv.

    python measure.py --posts 100000
"""
import argparse
import json
import statistics
from pathlib import Path

import pandas as pd
import psycopg
from psycopg import sql

from generate import SERVER
from optimize import QUERY, single

HERE = Path(__file__).resolve().parent
RUNS = 5  # se păstrează mediana: o rulare izolată (cache rece, altă lucrare pe disc) nu strică rezultatul
TIMEOUT = "60s"  # o variantă proastă (de exemplu un produs cartezian) nu blochează rularea


def run(conn, query):
    """Rândurile interogării, timpul ei median în ms (planificare + execuție, din EXPLAIN ANALYZE, cât plătește o
    cerere a aplicației) și împrăștierea celor 5 rulări, (max - min) / mediană: un câștig mai mic e zgomot."""
    with conn.transaction():
        conn.execute("SET TRANSACTION READ ONLY")
        conn.execute(f"SET LOCAL statement_timeout = '{TIMEOUT}'")
        cursor = conn.execute(query)
        rows = pd.DataFrame(cursor.fetchall(), columns=[column.name for column in cursor.description])
        # TIMING OFF: fără ceasul pe fiecare nod al planului, care umflă timpul la planurile cu multe rânduri.
        plans = [conn.execute("EXPLAIN (ANALYZE, TIMING OFF, FORMAT JSON) " + query).fetchone()[0][0]
                 for _ in range(RUNS)]
    times = [plan["Planning Time"] + plan["Execution Time"] for plan in plans]
    median = statistics.median(times)
    return rows, round(median, 2), round((max(times) - min(times)) / median, 2)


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


def index_names(conn):
    return {name for (name,) in conn.execute("SELECT indexname FROM pg_indexes WHERE schemaname = 'public'")}


def measure(conn, name, suggestion):
    text = (HERE / "queries" / f"{name}.sql").read_text(encoding="utf-8").strip()
    if suggestion.get("original_sql") != text:
        return {"query": name, "stale": "propunerea e pentru altă versiune a interogării: rulează din nou optimize.py"}
    # Fișierele noastre încep cu un comentariu, deci nu trec prin single(); sunt de încredere, nu vin de la model.
    original = text.rstrip(";")
    variant = single(suggestion["optimized_sql"], QUERY) if suggestion["sql_error"] is None else None
    indexes = [index for index, error in zip(suggestion["indexes"], suggestion["index_errors"]) if error is None]
    row = {"query": name}
    expected, row["original_ms"], row["noise"] = run(conn, original)
    row["rows"] = len(expected)
    if variant:
        try:
            rows, row["variant_ms"], _ = run(conn, variant)
            row["rows_match"] = same(expected, rows)
        except psycopg.Error as error:  # de exemplu timeout sau o scriere oprită de READ ONLY
            row["variant_error"] = str(error).splitlines()[0]
    if indexes:
        # Indecșii se creează în afara tranzacției de măsurare: un index creat în aceeași tranzacție poate rămâne
        # nefolosit de planificator (indcheckxmin), iar măsurarea ar arăta greșit că nu ajută.
        before = index_names(conn)
        try:
            for index in indexes:
                conn.execute(index)
            _, row["original_idx_ms"], _ = run(conn, original)
            if row.get("rows_match"):
                _, row["variant_idx_ms"], _ = run(conn, variant)
        except psycopg.Error as error:
            row["index_error"] = str(error).splitlines()[0]
        finally:
            for added in index_names(conn) - before:
                conn.execute(sql.SQL("DROP INDEX {}").format(sql.Identifier(added)))
    # Câștigul: cea mai rapidă formă care dă aceleași rânduri (originalul cu indecși le dă mereu pe aceleași).
    valid = [row.get("original_idx_ms")] + ([row.get("variant_ms"), row.get("variant_idx_ms")] if row.get("rows_match") else [])
    best = min((ms for ms in valid if ms is not None), default=None)
    row["speedup"] = round(row["original_ms"] / best, 1) if best else None
    return row


def main():
    parser = argparse.ArgumentParser(description="Măsoară propunerile modelului din suggestions/.")
    parser.add_argument("--posts", type=int, default=100_000, help="baza pe care se măsoară (10000, 100000, 1000000)")
    args = parser.parse_args()
    results = []
    with psycopg.connect(f"{SERVER}/upb_unify_test_{args.posts}", autocommit=True) as conn:
        indexes_before = index_names(conn)
        for path in sorted((HERE / "suggestions").glob("*.json")):
            row = measure(conn, path.stem, json.loads(path.read_text(encoding="utf-8")))
            print(f"{path.stem}: {row}")
            results.append(row)
        assert index_names(conn) == indexes_before, "au rămas indecși de la măsurare"

    table = pd.DataFrame(results)
    out = HERE / "results"
    out.mkdir(exist_ok=True)
    table.to_csv(out / f"measure-{args.posts}.csv", index=False)
    print()
    print(table.to_string(index=False))


if __name__ == "__main__":
    main()
