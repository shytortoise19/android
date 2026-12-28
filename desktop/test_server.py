import http.client
import ipaddress
import json
import ssl
import tempfile
import threading
import unittest
from pathlib import Path
from cryptography.exceptions import InvalidTag
from server import certificate, Conflict, Store, handler, LocalServer


class ServerTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.path = self.root / "vault"
        self.password = b"test local passphrase"
        self.store = Store(self.path, self.password)
        self.book = dict(id="a", title="Private reading", page=1, pages=25,
                         author="", notes="", finished=False)
        self.transfer = dict(data=dict(books=[self.book], goals=[], todos=[]), receipt="")

    def edit(self, page):
        self.store.desktop(dict(rev=self.store.state["rev"], key="books/a",
                                item=dict(self.book, page=page)))

    def test_round_trip(self):
        first = self.store.sync(self.transfer)
        self.edit(7)
        second = self.store.sync(first)
        self.assertEqual(second["data"]["books"][0]["page"], 7)
        second["data"]["books"][0]["page"] = 8
        # Simulate the next independent request with no shared Python objects.
        recovered = Store(self.path, self.password)
        self.assertEqual(recovered.sync(second)["data"]["books"][0]["page"], 8)
        self.assertNotIn(b"Private reading", self.path.read_bytes())
        with self.assertRaises(InvalidTag):
            Store(self.path, b"wrong password")

    def test_conflict_and_resolution(self):
        first = json.loads(json.dumps(self.store.sync(self.transfer)))
        self.edit(5)
        first["data"]["books"][0]["page"] = 10
        with self.assertRaises(Conflict):
            self.store.sync(first)
        self.assertEqual(self.store.state["pc"]["books/a"]["page"], 5)
        self.store.desktop(dict(rev=self.store.state["rev"], key="books/a", revert=True))
        self.assertEqual(self.store.sync(first)["data"]["books"][0]["page"], 10)

    def test_deletion_and_stale_browser(self):
        first = self.store.sync(self.transfer)
        first["data"]["books"] = []
        self.assertEqual(self.store.sync(first)["data"]["books"], [])
        with self.assertRaises(Conflict):
            self.store.desktop(dict(rev=0))

    def test_empty_new_phone_receives_existing_records(self):
        self.store.sync(self.transfer)
        new = self.store.sync(dict(data=dict(books=[], goals=[], todos=[]), receipt=""))
        self.assertEqual(new["data"]["books"], [self.book])

    def test_https(self):
        ip = ipaddress.ip_address("127.0.0.1")
        tls, _ = certificate(ip, self.root, self.password, True)
        with LocalServer((str(ip), 0), handler(self.store, "test", True)) as server:
            server.tls = tls
            thread = threading.Thread(target=server.serve_forever, daemon=True)
            thread.start()
            try:
                for token, status in [("wrong", 403), ("test", 200)]:
                    client = http.client.HTTPSConnection(*server.server_address, timeout=5,
                        context=ssl.create_default_context(cafile=str(self.root / "device.crt")))
                    client.request("POST", "/sync", json.dumps(self.transfer),
                                   {"Authorization":"Bearer "+token})
                    self.assertEqual(client.getresponse().status, status)
                    client.close()
            finally:
                server.shutdown()
