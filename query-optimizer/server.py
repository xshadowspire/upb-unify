"""Serverul local al interfeței optimizatorului (ui/). Dă datele din queries/, suggestions/ și results/ și pornește
optimize.py sau measure.py pentru o singură interogare, câte o rulare odată. Ascultă doar pe 127.0.0.1.

    .venv\\Scripts\\python server.py          apoi http://localhost:8077

Interfața se construiește întâi cu `npm run build` în ui/; în timpul dezvoltării, `npm run dev` trimite /api aici.
"""
import json
import os
import re
import subprocess
import sys
import threading
import urllib.request
from datetime import datetime
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import pandas as pd
import psycopg

from generate import SERVER
from optimize import MODEL, OLLAMA

HERE = Path(__file__).resolve().parent
DIST = HERE / "ui" / "dist"
PORT = 8077
VOLUMES = [10_000, 100_000, 1_000_000]
SCRIPTS = {"optimize": "optimize.py", "measure": "measure.py"}
# Numele scurte din listă; descrierea lungă vine din comentariul de la începutul fiecărui fișier.
TITLES = {
    "01_unread_count": "Notificări necitite",
    "02_notifications_page": "Pagina de notificări",
    "03_community_feed": "Feed-ul unei comunități",
    "04_community_top": "Capul comunității",
    "05_faculty_materials": "Materialele facultății",
    "06_comment_thread": "Comentariile unei postări",
    "07_home_feed_new": "Feed principal, cele mai noi",
    "08_home_feed_hot_faculty": "Feed „Facultatea mea”, HOT",
    "09_home_feed_top_week": "Feed principal, top săptămână",
    "10_home_feed_following": "Feed „Urmărite”",
    "11_communities_list": "Lista comunităților",
    "12_moderation_queue": "Coada de moderare",
}

job = None  # rularea curentă sau ultima: un singur GPU și o singură bază măsurată, deci una odată
lock = threading.Lock()


def measurements():
    """Rândurile din results/measure-<postări>.csv, pe interogare și volum."""
    found = {}
    for posts in VOLUMES:
        path = HERE / "results" / f"measure-{posts}.csv"
        if path.exists():
            table = pd.read_csv(path)
            # Celulele goale devin None: json.dumps ar scrie NaN, pe care browserul nu-l poate citi.
            for row in table.astype(object).where(table.notna(), None).to_dict("records"):
                found.setdefault(row["query"], {})[posts] = row
    return found


def suggestion_for(name, text):
    """Propunerea modelului pentru interogare, dacă e făcută pentru textul ei de acum."""
    path = HERE / "suggestions" / f"{name}.json"
    if not path.exists():
        return None
    suggestion = json.loads(path.read_text(encoding="utf-8"))
    return suggestion if suggestion.get("original_sql") == text else None


def queries():
    measured = measurements()
    result = []
    for path in sorted((HERE / "queries").glob("*.sql")):
        text = path.read_text(encoding="utf-8").strip()
        lines = text.splitlines()
        header = " ".join(line.removeprefix("--").strip() for line in lines if line.startswith("--"))
        complexity = re.search(r"Complexitate: (\w+)", header)
        result.append({
            "name": path.stem,
            "title": TITLES.get(path.stem, path.stem),
            "description": re.sub(r"\s*Complexitate: \w+\.?", "", header),
            "complexity": complexity.group(1) if complexity else None,
            "sql": "\n".join(line for line in lines if not line.startswith("--")).strip(),
            "suggestion": suggestion_for(path.stem, text),
            "measurements": measured.get(path.stem, {}),
        })
    return result


def status():
    try:
        with urllib.request.urlopen(f"{OLLAMA}/api/tags", timeout=2) as response:
            models = [model["name"] for model in json.loads(response.read())["models"]]
        ollama = "ok" if MODEL in models else "no_model"
    except (OSError, ValueError, KeyError):
        ollama = "unreachable"
    try:
        with psycopg.connect(f"{SERVER}/postgres", connect_timeout=2) as conn:
            names = {name for (name,) in conn.execute("SELECT datname FROM pg_database")}
        volumes = [posts for posts in VOLUMES if f"upb_unify_test_{posts}" in names]
        database = True
    except psycopg.Error:
        volumes, database = [], False
    return {"ollama": ollama, "ollama_url": OLLAMA, "model": MODEL, "database": database, "volumes": volumes,
            "job": job}


def start(kind, name, posts):
    """Pornește scriptul pentru o interogare și îi strânge ieșirea în job; None dacă rulează deja altceva."""
    global job
    with lock:
        if job and job["status"] == "running":
            return None
        # Toate cheile există de la început: firul de mai jos schimbă doar valori, deci json.dumps nu dă peste un
        # dicționar care își schimbă mărimea.
        job = {"kind": kind, "query": name, "posts": posts, "status": "running", "log": [],
               "started": datetime.now().isoformat(timespec="seconds"), "finished": None}
        current = job
    process = subprocess.Popen(
        [sys.executable, "-u", str(HERE / SCRIPTS[kind]), "--posts", str(posts), name], cwd=HERE,
        stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace",
        env={**os.environ, "PYTHONIOENCODING": "utf-8"})

    def follow():
        for line in process.stdout:
            current["log"].append(line.rstrip())
        current["status"] = "done" if process.wait() == 0 else "failed"
        current["finished"] = datetime.now().isoformat(timespec="seconds")

    threading.Thread(target=follow, daemon=True).start()
    return current


class Handler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(DIST), **kwargs)

    def local(self):
        # Doar adrese locale: o pagină de pe alt site care ar ajunge aici prin DNS rebinding are alt Host.
        return self.headers.get("Host", "").split(":")[0] in ("localhost", "127.0.0.1")

    def do_GET(self):
        if not self.local():
            return self.send_json({"error": "Doar de pe acest calculator."}, 403)
        if self.path == "/api/queries":
            return self.send_json(queries())
        if self.path == "/api/status":
            return self.send_json(status())
        if self.path.startswith("/api/"):
            return self.send_json({"error": "Nu există."}, 404)
        if not DIST.exists():
            return self.send_json({"error": "Interfața nu e construită: rulează `npm install` și `npm run build` în ui/."}, 404)
        return super().do_GET()

    def do_POST(self):
        # application/json obligă browserul la o cerere de verificare (CORS) pe care n-o aprobăm, deci alt site
        # deschis în browser nu poate porni rulări.
        if not self.local() or self.headers.get("Content-Type") != "application/json":
            return self.send_json({"error": "Doar de pe acest calculator, cu JSON."}, 403)
        if self.path != "/api/run":
            return self.send_json({"error": "Nu există."}, 404)
        try:
            body = json.loads(self.rfile.read(int(self.headers.get("Content-Length", 0))))
            kind, name, posts = body["kind"], body["query"], body["posts"]
        except (ValueError, KeyError, TypeError):
            return self.send_json({"error": "Cererea trebuie să aibă kind, query și posts."}, 400)
        path = HERE / "queries" / f"{name}.sql"
        if kind not in SCRIPTS or name not in TITLES or not path.exists() or posts not in VOLUMES:
            return self.send_json({"error": "Rulare necunoscută."}, 400)
        if kind == "measure" and not suggestion_for(name, path.read_text(encoding="utf-8").strip()):
            return self.send_json({"error": "Interogarea n-are încă o propunere de măsurat: cere întâi una."}, 400)
        started = start(kind, name, posts)
        if started is None:
            return self.send_json({"error": "Rulează deja altceva; așteaptă să se termine."}, 409)
        return self.send_json(started, 202)

    def send_json(self, data, code=200):
        body = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass  # interfața întreabă de stare la fiecare secundă cât rulează ceva; jurnalul ar fi doar zgomot


if __name__ == "__main__":
    print(f"Optimizatorul: http://localhost:{PORT}  (Ctrl+C oprește serverul)")
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
