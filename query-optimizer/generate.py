"""Generatorul de date sintetice al optimizatorului de interogări.

Creează baza upb_unify_test_<postări> cu schema aplicației, rulând în ordine aceleași migrări ca Flyway,
și o umple cu date care seamănă cu un forum real: puțini studenți scriu mult, fiecare doar unde îl lasă aplicația,
comunitățile mari strâng cele mai multe postări și voturi, iar majoritatea comentariilor vin în prima zi după postare.
Seed-ul fix, id-urile derivate din număr și momentul fix T0 fac ca același --posts să dea aceleași date
la fiecare rulare, ca măsurătorile să se poată repeta.

    python generate.py --posts 10000
"""
import argparse
import os
import re
import time
from pathlib import Path

import psycopg
from psycopg import sql

MIGRATIONS = Path(__file__).resolve().parent.parent / "backend" / "src" / "main" / "resources" / "db" / "migration"
# Postgres-ul din docker-compose.yml, cu parola lui locală.
# 127.0.0.1, nu localhost: pe Windows, localhost încearcă întâi IPv6 și pierde 2 s la fiecare conexiune.
SERVER = os.environ.get("TEST_DB_SERVER", "postgresql://postgres:postgres@127.0.0.1:5433")
# „Acum” pentru date. Interogările de test îl folosesc și ele, ca rezultatele să nu depindă de ziua rulării.
T0 = "2026-12-01 00:00:00+00"

WORDS = {
    "subjects": ["Examen", "Laborator", "Temă", "Curs", "Proiect", "Colocviu", "Seminar"],
    "courses": ["Programarea calculatoarelor", "Structuri de date", "Baze de date", "Rețele de calculatoare",
                "Semnale și sisteme", "Electronică digitală", "Analiză matematică", "Fizică",
                "Sisteme de operare", "Inteligență artificială"],
    "whats": ["întrebare", "notițe", "sfaturi", "rezolvări", "resurse"],
    "sentences": [
        "Are cineva notițele de la ultimul curs?",
        "Am încărcat rezolvările pentru problemele de la laborator.",
        "Examenul a fost mutat în sala de la etajul doi.",
        "Cât contează tema în nota finală?",
        "Recomand capitolul trei din cartea de la bibliografie.",
        "Profesorul a spus că subiectele seamănă cu cele de anul trecut.",
        "Mă poate ajuta cineva cu exercițiul de recursivitate?",
        "Laboratorul de joi se recuperează săptămâna viitoare.",
        "Am făcut un rezumat cu formulele importante.",
        "Proiectul se predă pe platformă până duminică seara.",
        "Termenul pentru colocviu e în a doua săptămână din sesiune.",
        "Mulțumesc, m-a ajutat mult explicația.",
    ],
    "kinds": ["LECTURE", "LAB", "SEMINAR", "EXAM", "OTHER"],
    "reasons": ["SPAM", "HARASSMENT", "INAPPROPRIATE", "OFF_TOPIC", "OTHER"],
}

# Un text de `len` propoziții alese la întâmplare; `len` e o coloană a rândului curent, deci se alege pe fiecare rând.
TEXT = ("array_to_string(ARRAY(SELECT (%(sentences)s::text[])[1 + floor(random() * cardinality(%(sentences)s::text[]))::int]"
        " FROM generate_series(1, len)), ' ')")


# O alegere din lista de conturi a comunității: `pick` e un random() al rândului, `alias` tabelul cu coloana pool.
def member(alias):
    return (f"JOIN a_n an ON an.pool = {alias}.pool "
            f"JOIN a_idx a ON a.pool = {alias}.pool AND a.rn = 1 + floor(an.n * pick)::int")


# Alegerile la întâmplare stau în CTE-uri MATERIALIZED: altfel random() dintr-o condiție de join s-ar evalua
# pentru fiecare pereche de rânduri. Popularitatea vine din power(random(), k): valorile mici ies mai des, iar
# tabelele temporare *_idx numerotează rândurile ca „mic” să însemne „popular”.
STEPS = [
    ("accounts", """
WITH f AS (SELECT array_agg(id ORDER BY id) AS ids FROM faculties),
d AS (SELECT faculty_id, min(domain) AS domain FROM faculty_email_domains GROUP BY faculty_id),
x AS MATERIALIZED (
    SELECT g, f.ids[1 + floor(random() * cardinality(f.ids))::int] AS faculty,
           %(t0)s::timestamptz - random() * interval '400 days' AS created, random() AS r
    FROM generate_series(1, %(accounts)s) g, f
)
INSERT INTO accounts (username, email, password, role, deleted, created_at, faculty_id, email_verified_at)
SELECT 'student' || g, 'student' || g || '@' || coalesce(d.domain, 'upb.ro'), 'not-a-real-hash',
       CASE WHEN g = 1 THEN 'ADMIN' ELSE 'USER' END, g > 1 AND r < 0.01,
       created, CASE WHEN g > 1 THEN faculty END, created + interval '5 minutes'
FROM x LEFT JOIN d ON d.faculty_id = x.faculty
ORDER BY g""", {}),
    ("communities", """
WITH f AS (SELECT array_agg(id ORDER BY id) AS ids FROM faculties),
x AS MATERIALIZED (
    SELECT g, (ARRAY['YEAR', 'COURSE', 'CLUB', 'GENERAL'])[1 + floor(random() * 4)::int] AS kind,
           f.ids[1 + floor(random() * cardinality(f.ids))::int] AS faculty,
           %(t0)s::timestamptz - random() * interval '380 days' AS created,
           1 + floor(random() * %(accounts)s)::int AS creator
    FROM generate_series(1, %(communities)s) g, f
)
INSERT INTO subreddits (id, name, display_name, description, post_count, creator_id, created_at, faculty_id,
                        parent_id, kind)
SELECT md5('s' || g)::uuid, lower(x.kind) || '_' || g, initcap(lower(x.kind)) || ' ' || g,
       'Comunitate generată pentru teste', 0, creator, created,
       CASE WHEN x.kind <> 'GENERAL' THEN faculty END,
       CASE WHEN x.kind IN ('YEAR', 'COURSE') THEN m.id END, x.kind
FROM x LEFT JOIN subreddits m ON m.kind = 'FACULTY' AND m.faculty_id = x.faculty
ORDER BY g""", {}),
    # Comunitățile facultăților (din migrarea V11, cu id-uri aleatoare) sunt cele mai populare, în ordinea facultății.
    ("community order", """
CREATE TEMP TABLE s_idx AS
SELECT row_number() OVER (ORDER BY kind <> 'FACULTY', CASE WHEN kind = 'FACULTY' THEN faculty_id END, md5(name)) AS rn, id,
       coalesce(faculty_id, 0) AS pool
FROM subreddits""", {}),
    # Ca în aplicație (PermissionService.canParticipate), un student scrie și votează doar în comunitățile facultății
    # lui și în cele fără facultate. Fiecare facultate are lista ei de conturi, numerotată ca „mic” să însemne „activ”;
    # lista 0 îi are pe toți, pentru comunitățile fără facultate. Adminul și conturile șterse nu scriu și nu votează.
    ("account pools", """
CREATE TEMP TABLE a_idx AS
SELECT faculty_id AS pool, row_number() OVER (PARTITION BY faculty_id ORDER BY id) AS rn, id
FROM accounts WHERE role = 'USER' AND NOT deleted
UNION ALL
SELECT 0, row_number() OVER (ORDER BY id), id FROM accounts WHERE role = 'USER' AND NOT deleted;
CREATE TEMP TABLE a_n AS SELECT pool, count(*) AS n FROM a_idx GROUP BY pool;
ANALYZE a_idx;
ANALYZE a_n""", {}),
    ("follows", """
WITH n AS (SELECT count(*) AS n FROM s_idx),
x AS MATERIALIZED (
    SELECT 1 + floor(random() * %(accounts)s)::int AS account, 1 + floor(n.n * power(random(), 2))::int AS rn,
           %(t0)s::timestamptz - random() * interval '300 days' AS created
    FROM generate_series(1, %(accounts)s * 3), n
)
INSERT INTO community_follows (community_id, account_id, created_at)
SELECT s.id, x.account, x.created FROM x JOIN s_idx s USING (rn)
ON CONFLICT DO NOTHING""", {}),
    # O comunitate din 50 rămâne fără urmăritori (nouă sau părăsită, cu unfollow): fără cazul ăsta, o variantă care
    # întoarce NULL în loc de 0 urmăritori trece verificarea rândurilor. Fără random(), deci postările nu se schimbă.
    ("empty communities", """
DELETE FROM community_follows f USING s_idx s WHERE s.id = f.community_id AND mod(s.rn, 50) = 0""", {}),
    ("posts", f"""
WITH n AS (SELECT count(*) AS n FROM s_idx),
x AS MATERIALIZED (
    SELECT g, power(random(), 3) AS pick,
           1 + floor(n.n * power(random(), 2))::int AS rn,
           %(t0)s::timestamptz - power(random(), 2) * interval '365 days' AS created,
           random() AS t, random() AS st, random() AS d, random() AS img, 1 + floor(random() * 6)::int AS len,
           1 + floor(random() * 7)::int AS subject, 1 + floor(random() * 10)::int AS course,
           1 + floor(random() * 5)::int AS what
    FROM generate_series(1, %(posts)s) g, n
),
y AS (
    SELECT x.*, CASE WHEN t < 0.05 THEN 'ANNOUNCEMENT' WHEN t < 0.15 THEN 'MATERIAL' ELSE 'DISCUSSION' END AS type
    FROM x
)
INSERT INTO posts (id, title, content, author_id, subreddit_id, image_url, created_at, updated_at, deleted_at,
                   type, status, material_course, material_year, material_semester, material_kind)
SELECT md5('p' || g)::uuid,
       (%(subjects)s::text[])[subject] || ' la ' || (%(courses)s::text[])[course] || ': ' || (%(whats)s::text[])[what],
       {TEXT},
       a.id, s.id, CASE WHEN img < 0.2 THEN 'https://example.invalid/images/' || g || '.jpg' END,
       created, created, CASE WHEN d < 0.02 THEN created + (%(t0)s::timestamptz - created) / 2 END,
       type, CASE WHEN st < 0.01 THEN 'HIDDEN' WHEN st < 0.015 THEN 'REMOVED' ELSE 'PUBLISHED' END,
       CASE WHEN type = 'MATERIAL' THEN (%(courses)s::text[])[course] END,
       CASE WHEN type = 'MATERIAL' THEN 1 + mod(g, 4) END,
       CASE WHEN type = 'MATERIAL' THEN 1 + mod(g, 2) END,
       CASE WHEN type = 'MATERIAL' THEN (%(kinds)s::text[])[1 + mod(g, 5)] END
FROM y JOIN s_idx s USING (rn) {member('s')}
ORDER BY created""", {}),
    ("post order", """
CREATE TEMP TABLE p_idx AS
SELECT row_number() OVER (ORDER BY md5(p.id::text)) AS rn, p.id, p.created_at, s.pool
FROM posts p JOIN s_idx s ON s.id = p.subreddit_id""", {}),
    ("post votes", f"""
WITH n AS (SELECT count(*) AS n FROM p_idx),
x AS MATERIALIZED (
    SELECT 1 + floor(n.n * power(random(), 2.5))::int AS rn, random() AS pick,
           CASE WHEN random() < 0.85 THEN 1 ELSE -1 END AS vote
    FROM generate_series(1, %(posts)s * 4), n
)
INSERT INTO post_votes (account_id, post_id, vote_type)
SELECT a.id, p.id, x.vote FROM x JOIN p_idx p USING (rn) {member('p')}
ON CONFLICT DO NOTHING""", {}),
    ("comments", f"""
WITH n AS (SELECT count(*) AS n FROM p_idx),
x AS MATERIALIZED (
    SELECT g, 1 + floor(n.n * power(random(), 2))::int AS rn, power(random(), 2) AS pick,
           60 * power(10, random() * 5) AS gap, random() AS st, random() AS d, 1 + floor(random() * 3)::int AS len
    FROM generate_series(1, %(posts)s * 3 / 2) g, n
)
INSERT INTO comments (id, content, author_id, post_id, created_at, updated_at, deleted_at, status)
SELECT md5('c' || g)::uuid, {TEXT}, a.id, p.id, t.created, t.created,
       CASE WHEN d < 0.02 THEN t.created + interval '1 day' END,
       CASE WHEN st < 0.005 THEN 'HIDDEN' WHEN st < 0.008 THEN 'REMOVED' ELSE 'PUBLISHED' END
FROM x JOIN p_idx p USING (rn) {member('p')}
CROSS JOIN LATERAL (SELECT p.created_at + make_interval(secs => gap) AS created) t
WHERE t.created < %(t0)s::timestamptz
ORDER BY t.created""", {}),
]

COMMENT_ORDER = [
    ("comment order (drop)", "DROP TABLE IF EXISTS c_idx", {}),
    ("comment order", """
CREATE TEMP TABLE c_idx AS
SELECT row_number() OVER (ORDER BY md5(c.id::text)) AS rn, c.id, c.post_id, c.created_at, p.pool
FROM comments c JOIN p_idx p ON p.id = c.post_id""", {}),
]

# Pauza până la comentariu sau răspuns e log-uniformă între un minut și ~70 de zile: mediana e de vreo 5 ore,
# iar cam 60% vin în prima zi. Cele care ar veni după T0 nu există încă, deci nu se inserează.
REPLIES = f"""
WITH n AS (SELECT count(*) AS n FROM c_idx),
x AS MATERIALIZED (
    SELECT g, 1 + floor(n.n * random())::int AS rn, power(random(), 2) AS pick,
           60 * power(10, random() * 5) AS gap, random() AS st, random() AS d, 1 + floor(random() * 2)::int AS len
    FROM generate_series(1, %(replies)s) g, n
)
INSERT INTO comments (id, content, author_id, post_id, parent_comment_id, created_at, updated_at, deleted_at, status)
SELECT md5('r' || %(round)s || '_' || g)::uuid, {TEXT}, a.id, c.post_id, c.id, t.created, t.created,
       CASE WHEN d < 0.02 THEN t.created + interval '1 day' END,
       CASE WHEN st < 0.005 THEN 'HIDDEN' WHEN st < 0.008 THEN 'REMOVED' ELSE 'PUBLISHED' END
FROM x JOIN c_idx c USING (rn) {member('c')}
CROSS JOIN LATERAL (SELECT c.created_at + make_interval(secs => gap) AS created) t
WHERE t.created < %(t0)s::timestamptz
ORDER BY t.created"""

STEPS += COMMENT_ORDER + [("replies, round 1", REPLIES, {"round": 1, "share": 0.6})]
STEPS += COMMENT_ORDER + [("replies, round 2", REPLIES, {"round": 2, "share": 0.4})]
STEPS += COMMENT_ORDER + [
    ("comment votes", f"""
WITH n AS (SELECT count(*) AS n FROM c_idx),
x AS MATERIALIZED (
    SELECT 1 + floor(n.n * power(random(), 2))::int AS rn, random() AS pick,
           CASE WHEN random() < 0.8 THEN 1 ELSE -1 END AS vote
    FROM generate_series(1, %(posts)s * 2), n
)
INSERT INTO comment_votes (account_id, comment_id, vote_type)
SELECT a.id, c.id, x.vote FROM x JOIN c_idx c USING (rn) {member('c')}
ON CONFLICT DO NOTHING""", {}),
    ("attachments", """
WITH p AS MATERIALIZED (
    SELECT id, author_id, created_at, CASE WHEN random() < 0.4 THEN 2 ELSE 1 END AS files
    FROM posts WHERE type = 'MATERIAL'
)
INSERT INTO attachments (id, post_id, owner_id, object_key, original_name, mime_type, size_bytes, created_at)
SELECT md5('a' || p.id || '_' || k)::uuid, p.id, p.author_id, 'materials/' || md5('a' || p.id || '_' || k) || '.pdf',
       'Curs ' || k || '.pdf', 'application/pdf', 50000 + floor(random() * 5000000)::bigint, p.created_at
FROM p CROSS JOIN LATERAL generate_series(1, p.files) k
ORDER BY p.created_at, k""", {}),
    # Cam 1 postare din 200 e raportată, de până la 6 studenți.
    ("reports", """
WITH x AS MATERIALIZED (
    SELECT p.id AS post_id, p.author_id, p.status, s.faculty_id, p.created_at,
           1 + floor(random() * %(accounts)s)::int AS reporter,
           (%(reasons)s::text[])[1 + floor(random() * 5)::int] AS reason
    FROM posts p JOIN subreddits s ON s.id = p.subreddit_id CROSS JOIN generate_series(1, 6)
    WHERE mod(hashtext(p.id::text), 200) = 0
)
INSERT INTO reports (reporter_id, post_id, faculty_id, reason, status, created_at)
SELECT reporter, post_id, faculty_id, reason, CASE WHEN status = 'PUBLISHED' THEN 'OPEN' ELSE 'RESOLVED' END,
       created_at + interval '1 day'
FROM x WHERE reporter <> author_id
ORDER BY created_at
ON CONFLICT (reporter_id, post_id) WHERE post_id IS NOT NULL DO NOTHING""", {}),
    ("moderation actions", """
INSERT INTO moderation_actions (actor_id, action, post_id, comment_id, faculty_id, reason, created_at)
SELECT CASE WHEN status = 'REMOVED' THEN 1 END, CASE WHEN status = 'HIDDEN' THEN 'HIDE' ELSE 'REMOVE' END,
       post_id, comment_id, faculty_id,
       CASE WHEN status = 'HIDDEN' THEN 'Reported by 10 students' ELSE 'Off topic' END, created + interval '1 day'
FROM (
    SELECT p.status, p.id AS post_id, NULL::uuid AS comment_id, s.faculty_id, p.created_at AS created
    FROM posts p JOIN subreddits s ON s.id = p.subreddit_id WHERE p.status <> 'PUBLISHED'
    UNION ALL
    SELECT c.status, NULL, c.id, s.faculty_id, c.created_at
    FROM comments c JOIN posts p ON p.id = c.post_id JOIN subreddits s ON s.id = p.subreddit_id
    WHERE c.status <> 'PUBLISHED'
) m
ORDER BY created""", {}),
    ("faculty moderators", """
INSERT INTO faculty_moderators (faculty_id, account_id, appointed_by, created_at)
SELECT faculty_id, id, 1, %(t0)s::timestamptz - interval '30 days'
FROM (SELECT faculty_id, id, row_number() OVER (PARTITION BY faculty_id ORDER BY id) AS k
      FROM accounts WHERE faculty_id IS NOT NULL AND NOT deleted) a
WHERE k <= 2""", {}),
    # Toate tipurile pe care le creează aplicația, ca interogările de test să vadă și notificările fără comentariu sau
    # fără postare. Fără NEW_ANNOUNCEMENT: un anunț ajunge la toată facultatea, deci la 1 milion de postări ar fi sute
    # de milioane de rânduri. Numirea ca moderator rămâne necitită. Pasul vine după moderare și numiri, de care are
    # nevoie; ordinea după created dă id-uri crescătoare în timp, ca în aplicație.
    ("notifications", """
INSERT INTO notifications (recipient_id, type, actor_id, post_id, comment_id, faculty_id, moderation_action_id,
                           read_at, created_at)
SELECT recipient, type, actor, post_id, comment_id, faculty_id, action_id,
       CASE WHEN type <> 'MOD_APPOINTED' AND random() < 0.7 THEN created + interval '1 hour' END, created
FROM (
    SELECT p.author_id AS recipient, 'POST_COMMENT' AS type, c.author_id AS actor, c.post_id, c.id AS comment_id,
           NULL::smallint AS faculty_id, NULL::bigint AS action_id, c.created_at AS created
    FROM comments c JOIN posts p ON p.id = c.post_id
    WHERE c.parent_comment_id IS NULL AND p.author_id <> c.author_id
    UNION ALL
    SELECT parent.author_id, 'COMMENT_REPLY', c.author_id, c.post_id, c.id, NULL, NULL, c.created_at
    FROM comments c JOIN comments parent ON parent.id = c.parent_comment_id
    WHERE parent.author_id <> c.author_id
    UNION ALL
    SELECT account_id, 'MOD_APPOINTED', appointed_by, NULL, NULL, faculty_id, NULL, created_at
    FROM faculty_moderators
    UNION ALL
    -- Moderatorul rămâne anonim (fără actor); la un comentariu, post_id e postarea lui, pentru link.
    SELECT coalesce(p.author_id, c.author_id), 'CONTENT_MODERATED', NULL, coalesce(m.post_id, c.post_id), m.comment_id,
           NULL, m.id, m.created_at
    FROM moderation_actions m LEFT JOIN posts p ON p.id = m.post_id LEFT JOIN comments c ON c.id = m.comment_id
) n
ORDER BY created, comment_id, recipient, post_id""", {}),
    # O comunitate din cinci are fixate cele mai noi 2 postări publice.
    ("pins", """
UPDATE posts p SET pinned_at = p.created_at + interval '1 hour'
FROM (SELECT id, subreddit_id, row_number() OVER (PARTITION BY subreddit_id ORDER BY created_at DESC) AS k
      FROM posts WHERE status = 'PUBLISHED' AND deleted_at IS NULL) r
JOIN subreddits s ON s.id = r.subreddit_id
WHERE r.id = p.id AND r.k <= 2 AND mod(hashtext(s.name), 5) = 0""", {}),
    ("post counts", """
UPDATE subreddits s SET post_count = (SELECT count(*) FROM posts p
                                      WHERE p.subreddit_id = s.id AND p.deleted_at IS NULL AND p.status = 'PUBLISHED')""", {}),
    # Pe lângă statistici, VACUUM marchează paginile ca vizibile: fiecare bază pornește în aceeași stare, nu în funcție
    # de când ajunge autovacuum la ea (o interogare de test a durat 17 ms înainte și 4 ms după, pe aceleași date).
    ("vacuum analyze", "VACUUM ANALYZE", {}),
]

CHECKS = {
    "fiecare comunitate are post_count corect": """
SELECT NOT EXISTS (SELECT 1 FROM subreddits s WHERE s.post_count <> (
    SELECT count(*) FROM posts p WHERE p.subreddit_id = s.id AND p.deleted_at IS NULL AND p.status = 'PUBLISHED'))""",
    "răspunsurile stau pe postarea părintelui, după el": """
SELECT NOT EXISTS (SELECT 1 FROM comments c JOIN comments p ON p.id = c.parent_comment_id
                   WHERE p.post_id <> c.post_id OR c.created_at < p.created_at)""",
    "cel mult 3 postări fixate pe comunitate": """
SELECT coalesce(max(n), 0) <= 3 FROM (SELECT count(*) AS n FROM posts WHERE pinned_at IS NOT NULL GROUP BY subreddit_id) t""",
    "fiecare material are cel puțin un fișier": """
SELECT NOT EXISTS (SELECT 1 FROM posts p WHERE p.type = 'MATERIAL'
                   AND NOT EXISTS (SELECT 1 FROM attachments a WHERE a.post_id = p.id))""",
    # Prinde alegerea făcută o singură dată pentru toate materialele în loc de una pe material.
    "unele materiale au 1 fișier, altele 2": """
SELECT count(DISTINCT n) = 2 FROM (SELECT count(*) AS n FROM attachments GROUP BY post_id) t""",
    "fiecare scrie și votează doar unde îl lasă aplicația": """
SELECT NOT EXISTS (
    SELECT 1 FROM (SELECT author_id AS account, subreddit_id FROM posts
                   UNION ALL SELECT c.author_id, p.subreddit_id FROM comments c JOIN posts p ON p.id = c.post_id
                   UNION ALL SELECT v.account_id, p.subreddit_id FROM post_votes v JOIN posts p ON p.id = v.post_id
                   UNION ALL SELECT v.account_id, p.subreddit_id
                   FROM comment_votes v JOIN comments c ON c.id = v.comment_id JOIN posts p ON p.id = c.post_id) x
    JOIN subreddits s ON s.id = x.subreddit_id JOIN accounts a ON a.id = x.account
    WHERE a.role <> 'USER' OR a.deleted OR (s.faculty_id IS NOT NULL AND a.faculty_id IS DISTINCT FROM s.faculty_id))""",
    "jumătate din comentarii vin în prima zi, niciunul după T0": f"""
SELECT (SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY extract(epoch FROM c.created_at - p.created_at))
        FROM comments c JOIN posts p ON p.id = c.post_id WHERE c.parent_comment_id IS NULL) < 86400
   AND (SELECT max(created_at) FROM comments) <= '{T0}'""",
    # Cazurile rare de care depinde verificarea rândurilor din measure.py.
    "există comunități fără urmăritori și toate cele 4 tipuri de notificări": """
SELECT EXISTS (SELECT 1 FROM subreddits s WHERE NOT EXISTS (SELECT 1 FROM community_follows f WHERE f.community_id = s.id))
   AND (SELECT count(DISTINCT type) FROM notifications) = 4""",
}

TABLES = ["accounts", "subreddits", "community_follows", "posts", "post_votes", "comments", "comment_votes",
          "notifications", "attachments", "reports", "moderation_actions", "faculty_moderators"]

# Amprenta postărilor: două rulări cu același --posts trebuie să dea aceeași valoare. Numele comunității, nu id-ul ei:
# comunitățile facultăților primesc id-uri aleatoare în migrarea V11.
FINGERPRINT = """
SELECT md5(string_agg(p.id::text || s.name || p.author_id || p.created_at || p.status, ',' ORDER BY p.id))
FROM posts p JOIN subreddits s ON s.id = p.subreddit_id"""


def version(path):
    return int(re.match(r"V(\d+)__", path.name).group(1))


def main():
    parser = argparse.ArgumentParser(description="Creează și umple baza de test upb_unify_test_<postări>.")
    parser.add_argument("--posts", type=int, default=10_000, help="numărul de postări (ex. 10000, 100000, 1000000)")
    posts = parser.parse_args().posts
    if posts < 1000:
        parser.error("--posts trebuie să fie cel puțin 1000")
    params = {"posts": posts, "accounts": max(200, posts // 10), "communities": max(30, posts // 250), "t0": T0, **WORDS}
    db = f"upb_unify_test_{posts}"

    with psycopg.connect(f"{SERVER}/postgres", autocommit=True) as server:
        server.execute(sql.SQL("DROP DATABASE IF EXISTS {} WITH (FORCE)").format(sql.Identifier(db)))
        server.execute(sql.SQL("CREATE DATABASE {}").format(sql.Identifier(db)))

    started = time.perf_counter()
    with psycopg.connect(f"{SERVER}/{db}") as conn:
        migrations = sorted(MIGRATIONS.glob("V*__*.sql"), key=version)
        for path in migrations:
            conn.execute(path.read_text(encoding="utf-8"))
        conn.commit()
        print(f"{db}: schema din {len(migrations)} migrări")

        # Fiecare pas se salvează singur: VACUUM, ultimul pas, nu poate rula într-o tranzacție.
        conn.autocommit = True
        conn.execute("SET TIME ZONE 'UTC'")
        conn.execute("SELECT setseed(0.42)")
        for name, statement, extra in STEPS:
            step = {**params, **extra}
            if "share" in extra:
                step["replies"] = int(posts * extra["share"])
            start = time.perf_counter()
            cursor = conn.execute(statement, step if "%(" in statement else None)
            rows =f"{cursor.rowcount:>10,}" if cursor.rowcount >= 0 else " " * 10
            print(f"  {name:<22}{rows} rânduri  {time.perf_counter() - start:6.1f} s")

        print("Verificări:")
        for name, query in CHECKS.items():
            ok = conn.execute(query).fetchone()[0]
            print(f"  {'ok ' if ok else 'NU '} {name}")
            assert ok, name
        print("Rânduri:")
        for table in TABLES:
            count = conn.execute(sql.SQL("SELECT count(*) FROM {}").format(sql.Identifier(table))).fetchone()[0]
            print(f"  {table:<22}{count:>10,}")
        print(f"Amprenta postărilor: {conn.execute(FINGERPRINT).fetchone()[0][:12]}")
    print(f"Gata în {time.perf_counter() - started:.1f} s")


if __name__ == "__main__":
    main()
