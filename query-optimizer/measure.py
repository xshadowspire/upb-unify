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
from optimize import QUERY, one_run_at_a_time, read_only, rows, same, single

HERE = Path(__file__).resolve().parent
RUNS = 5  # se păstrează mediana: o rulare izolată (cache rece, altă lucrare pe disc) nu strică rezultatul


def run(conn, query):
    """Rândurile interogării, timpul ei median în ms (planificare + execuție, din EXPLAIN ANALYZE, cât plătește o
    cerere a aplicației) și împrăștierea celor 5 rulări, (max - min) / mediană: un câștig mai mic e zgomot."""
    table = rows(conn, query)
    with conn.transaction():
        read_only(conn)
        # TIMING OFF: fără ceasul pe fiecare nod al planului, care umflă timpul la planurile cu multe rânduri.
        plans = [conn.execute("EXPLAIN (ANALYZE, TIMING OFF, FORMAT JSON) " + query).fetchone()[0][0]
                 for _ in range(RUNS)]
    times = [plan["Planning Time"] + plan["Execution Time"] for plan in plans]
    median = statistics.median(times)
    return table, round(median, 2), round((max(times) - min(times)) / median, 2)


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
    # suggestion: data propunerii măsurate; interfața vede așa când măsurătoarea e pentru o propunere mai veche.
    row = {"query": name, "suggestion": suggestion.get("created")}
    expected, row["original_ms"], row["noise"] = run(conn, original)
    row["rows"] = len(expected)
    if variant:
        try:
            rows, row["variant_ms"], _ = run(conn, variant)
            row["variant_rows"] = len(rows)
            row["rows_match"] = same(expected, rows)
        except psycopg.Error as error:  # de exemplu timeout sau o scriere oprită de READ ONLY
            row["variant_error"] = str(error).splitlines()[0]
    # Acceptată: aceleași rânduri aici și la verificarea din optimize.py, pe baza de 10 000, care are cazurile limită.
    # Propunerile de dinainte de verificare (fără "passed") se judecă doar după baza de aici.
    row["accepted"] = bool(row.get("rows_match")) and suggestion.get("passed", True)
    if indexes:
        # Indecșii se creează în afara tranzacției de măsurare: un index creat în aceeași tranzacție poate rămâne
        # nefolosit de planificator (indcheckxmin), iar măsurarea ar arăta greșit că nu ajută.
        before = index_names(conn)
        try:
            for index in indexes:
                conn.execute(index)
            _, row["original_idx_ms"], _ = run(conn, original)
            if row["accepted"]:
                _, row["variant_idx_ms"], _ = run(conn, variant)
        except psycopg.Error as error:
            row["index_error"] = str(error).splitlines()[0]
        finally:
            for added in index_names(conn) - before:
                conn.execute(sql.SQL("DROP INDEX {}").format(sql.Identifier(added)))
    # Câștigul: cea mai rapidă formă acceptată (originalul cu indecși dă mereu aceleași rânduri).
    valid = [row.get("original_idx_ms")] + ([row.get("variant_ms"), row.get("variant_idx_ms")] if row["accepted"] else [])
    best = min((ms for ms in valid if ms is not None), default=None)
    # Două zecimale: comparat cu noise, rotunjirea la una putea trece un câștig din zgomot peste prag (1,15 -> 1,2).
    row["speedup"] = round(row["original_ms"] / best, 2) if best else None
    return row


def main():
    parser = argparse.ArgumentParser(description="Măsoară propunerile modelului din suggestions/.")
    parser.add_argument("--posts", type=int, default=100_000, help="baza pe care se măsoară (10000, 100000, 1000000)")
    parser.add_argument("names", nargs="*", help="doar aceste interogări (numele fișierului, fără .sql)")
    args = parser.parse_args()
    paths = sorted((HERE / "suggestions").glob("*.json"))
    if args.names:
        paths = [path for path in paths if path.stem in args.names]
    results = []
    with one_run_at_a_time(), psycopg.connect(f"{SERVER}/upb_unify_test_{args.posts}", autocommit=True) as conn:
        indexes_before = index_names(conn)
        for path in paths:
            row = measure(conn, path.stem, json.loads(path.read_text(encoding="utf-8")))
            print(f"{path.stem}: {row}")
            results.append(row)
        assert index_names(conn) == indexes_before, "au rămas indecși de la măsurare"
    if not results:
        raise SystemExit("Nicio propunere de măsurat: rulează întâi optimize.py.")

    table = pd.DataFrame(results)
    out = HERE / "results"
    out.mkdir(exist_ok=True)
    path = out / f"measure-{args.posts}.csv"
    if args.names and path.exists():  # doar unele interogări: celelalte rânduri rămân din rularea de dinainte
        old = pd.read_csv(path)
        table = pd.concat([old[~old["query"].isin(table["query"])], table]).sort_values("query")
    table.to_csv(path, index=False)
    print()
    print(table.to_string(index=False))


if __name__ == "__main__":
    main()
