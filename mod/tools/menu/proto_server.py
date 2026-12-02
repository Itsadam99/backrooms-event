# Serveur local de la maquette : sert le dossier proto et enregistre les images calculées (POST /save/<nom>).
import http.server
import os
import re
import sys

PORT, ROOT, OUT = int(sys.argv[1]), sys.argv[2], sys.argv[3]
NAME = re.compile(r'/save/([a-z0-9_]{1,40}\.(?:jpg|png))')


class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *a, **k):
        super().__init__(*a, directory=ROOT, **k)

    def do_POST(self):
        m = NAME.fullmatch(self.path)
        n = int(self.headers.get('Content-Length', 0) or 0)
        if not m or n <= 0 or n > 30_000_000:
            self.send_error(400)
            return
        data = self.rfile.read(n)
        os.makedirs(OUT, exist_ok=True)
        with open(os.path.join(OUT, m.group(1)), 'wb') as f:
            f.write(data)
        self.send_response(204)
        self.end_headers()

    def end_headers(self):
        self.send_header('Cache-Control', 'no-store')
        super().end_headers()

    def log_message(self, *a):
        pass


http.server.ThreadingHTTPServer(('127.0.0.1', PORT), Handler).serve_forever()
