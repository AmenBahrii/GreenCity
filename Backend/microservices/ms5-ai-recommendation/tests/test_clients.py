"""The real call to another service; only the Eureka address book is replaced."""
import asyncio
import importlib
import json
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer

import py_eureka_client.eureka_client as eureka_client
import pytest

from app import clients


class Ms3(BaseHTTPRequestHandler):
    status, seen = 200, []

    def do_GET(self):
        Ms3.seen.append((self.path, self.headers["Authorization"]))
        self.send_response(Ms3.status)
        self.end_headers()
        self.wfile.write(json.dumps([{"employeeId": 7, "activeTasks": 2, "dueSoon": 1}]).encode())

    def log_message(self, *args):
        pass


@pytest.fixture
def real_client(monkeypatch):
    server = HTTPServer(("127.0.0.1", 0), Ms3)
    threading.Thread(target=server.serve_forever, daemon=True).start()

    class AddressBook:
        async def walk_nodes(self, app_name, service, prefer_ip, prefer_https, walker):
            return await walker(f"http://127.0.0.1:{server.server_port}{service}")

    # Undoes the fake get_json that conftest.py installs for the other tests
    monkeypatch.undo()
    module = importlib.reload(clients)
    monkeypatch.setattr(eureka_client, "get_client", lambda: AddressBook())
    Ms3.status, Ms3.seen = 200, []
    yield module
    server.shutdown()


def test_answer_is_read_and_the_token_passed_on(real_client):
    assert asyncio.run(real_client.workload("abc")) == {7: {"employeeId": 7, "activeTasks": 2, "dueSoon": 1}}
    assert Ms3.seen == [("/api/v1/tasks/workload", "Bearer abc")]


def test_error_answer_means_service_down(real_client):
    Ms3.status = 500
    with pytest.raises(real_client.ServiceDown):
        asyncio.run(real_client.workload("abc"))
