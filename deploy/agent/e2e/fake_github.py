#!/usr/bin/env python3
"""A stand-in for the deployments API of GitHub, for the end-to-end test of the deployment agent.

State lives in a JSON file: {"deployments": [...], "statuses": {"<id>": [...]}, "main": [shas],
"tags": [{"name": ..., "commit": {"sha": ...}}]}.
Usage: fake_github.py <port> <state file>
"""

import json
import re
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

STATE = Path(sys.argv[2])


def load():
    return json.loads(STATE.read_text())


class Handler(BaseHTTPRequestHandler):
    def _send(self, code, body):
        data = json.dumps(body).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        state = load()
        path = self.path.split("?")[0]
        query = dict(p.split("=", 1) for p in self.path.partition("?")[2].split("&") if "=" in p)
        if path.endswith("/deployments"):
            found = [d for d in state["deployments"] if d["environment"] == query.get("environment")]
            return self._send(200, sorted(found, key=lambda d: d["id"], reverse=True))
        match = re.search(r"/deployments/(\d+)/statuses$", path)
        if match:
            return self._send(200, list(reversed(state["statuses"].get(match[1], []))))
        match = re.search(r"/compare/main\.\.\.(\w+)$", path)
        if match:
            return self._send(200, {"status": "behind" if match[1] in state["main"] else "diverged"})
        if path.endswith("/tags"):
            return self._send(200, state["tags"])
        self._send(404, {"message": "Not Found"})

    def do_POST(self):
        match = re.search(r"/deployments/(\d+)/statuses$", self.path)
        if not match:
            return self._send(404, {"message": "Not Found"})
        body = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        state = load()
        state["statuses"].setdefault(match[1], []).append(body)
        STATE.write_text(json.dumps(state))
        self._send(201, body)

    def log_message(self, *args):
        pass


ThreadingHTTPServer(("127.0.0.1", int(sys.argv[1])), Handler).serve_forever()
