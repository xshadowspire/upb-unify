"""Verificările de acces din server.py: doar cereri locale, iar rulările doar cu JSON.

    .venv\\Scripts\\python -m unittest test_server

Cererile de aici se opresc înainte de bază, de Ollama sau de scripturi, deci testul nu cere nimic pornit.
"""
import http.client
import threading
import unittest
from http.server import ThreadingHTTPServer

from server import Handler


class AccessTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        threading.Thread(target=cls.server.serve_forever, daemon=True).start()

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()

    def status(self, method, host, body=None, content_type=None):
        conn = http.client.HTTPConnection("127.0.0.1", self.server.server_port, timeout=5)
        headers = {"Host": host, **({"Content-Type": content_type} if content_type else {})}
        conn.request(method, "/api/run" if method == "POST" else "/api/queries", body, headers)
        status = conn.getresponse().status
        conn.close()
        return status

    def test_page_of_another_site_is_refused(self):
        # DNS rebinding: pagina altui site ajunge la 127.0.0.1, dar cu Host-ul ei.
        self.assertEqual(self.status("GET", "evil.example:8077"), 403)
        self.assertEqual(self.status("POST", "evil.example", "{}", "application/json"), 403)

    def test_run_needs_json(self):
        # Un formular sau un fetch fără preflight de pe alt site poate trimite doar tipuri simple, ca text/plain.
        body = '{"kind": "optimize", "query": "01_unread_count", "posts": 10000}'
        self.assertEqual(self.status("POST", "localhost:8077", body, "text/plain"), 403)

    def test_unknown_run_is_refused(self):
        body = '{"kind": "generate", "query": "../server", "posts": 10000}'
        self.assertEqual(self.status("POST", "localhost:8077", body, "application/json"), 400)


if __name__ == "__main__":
    unittest.main()
