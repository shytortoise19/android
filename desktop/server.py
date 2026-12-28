"""ZenFlow single-PC, single-phone local server. Run with Python 3.11+."""
import argparse
import base64
import datetime as dt
import getpass
import ipaddress
import json
import os
from pathlib import Path
import secrets
import ssl
import threading
import webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization as ser
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.kdf.scrypt import Scrypt

ROOT = Path(__file__).resolve().parent
HOME = Path.home() / ".zenflow-desk"
ORIGIN = "http://127.0.0.1:8742"
LIMIT = 8388608
KINDS = ("books", "goals", "todos")


def encode(obj):
    return json.dumps(obj, ensure_ascii=False, separators=(",", ":")).encode()


def rows(data):
    result = {}
    if set(data) != set(KINDS):
        raise ValueError
    for kind in KINDS:
        for row in data[kind]:
            key = kind + "/" + row["id"]
            if key in result or not row["id"] or not row["title" if kind == "books" else "text"].strip():
                raise ValueError
            result[key] = row
    return result


def groups(index):
    return {kind: [v for k, v in index.items() if k.startswith(kind + "/")] for kind in KINDS}


class Conflict(Exception):
    pass


def merge(base, pc, phone):
    """Only the phone deletes. Detect divergent edits before writing either copy."""
    result = dict(phone)
    for key, value in pc.items():
        if base.get(key) == value:
            continue
        if phone.get(key) not in (base.get(key), value):
            raise Conflict(key)
        result[key] = value
    return result


class Store:
    def __init__(self, path, password):
        self.path = path
        self.lock = threading.Lock()
        raw = path.read_bytes() if path.exists() else None
        self.salt = raw[:16] if raw is not None else os.urandom(16)
        self.cipher = AESGCM(Scrypt(salt=self.salt, length=32, n=2**16, r=8, p=1).derive(password))
        self.state = json.loads(self.cipher.decrypt(raw[16:28], raw[28:], None)) if raw is not None else {
            "base": {}, "pc": {}, "rev": 0, "token": secrets.token_hex(32)}
        self.conflict = None

    def write(self, **changes):
        state = dict(self.state, **changes)
        state["rev"] += 1
        nonce = os.urandom(12)
        data = self.salt + nonce + self.cipher.encrypt(nonce, encode(state), None)
        temp = self.path.with_suffix(".tmp")
        with temp.open("wb") as out:
            out.write(data)
            out.flush()
            os.fsync(out.fileno())
        os.replace(temp, self.path)
        self.state = state
        self.conflict = None

    def sync(self, transfer):
        phone = rows(transfer["data"])
        # An unpaired empty installation must never erase the PC library.
        if not phone and not transfer["receipt"] and self.state["pc"]:
            phone = self.state["pc"].copy()
        if transfer["receipt"] and transfer["receipt"] == self.state.get("receipt"):
            self.write(base=self.state["sent"], receipt="", sent={})
        try:
            merged = merge(self.state["base"], self.state["pc"], phone)
        except Conflict as error:
            self.conflict = str(error)
            raise
        # Keep the last actually received phone state until it acknowledges PC edits.
        response = dict(data=groups(merged), receipt=secrets.token_hex(16))
        if len(encode(response)) > LIMIT:
            raise ValueError
        self.write(base=phone, pc=merged, receipt=response["receipt"], sent=merged)
        return response

    def desktop(self, body):
        state = self.state
        if body:
            if body["rev"] != state["rev"]:
                raise Conflict
            pc = state["pc"].copy()
            key = body["key"]
            if body.get("revert"):
                if key in state["base"]:
                    pc[key] = state["base"][key]
                else:
                    pc.pop(key, None)
            else:
                kind, identifier = key.split("/", 1)
                item = body["item"]
                if not identifier or kind not in KINDS:
                    raise ValueError
                row = pc.get(key, {"id": identifier}).copy()
                if kind == "books":
                    for name in ("title", "author", "notes", "page", "pages", "finished"):
                        row[name] = item[name]
                    if min(row["page"], row["pages"]) < 0 or (row["pages"] and row["page"] > row["pages"]):
                        raise ValueError
                else:
                    row.update(text=item["text"], completed=item["completed"], note=item["note"])
                    row.setdefault("priority", "medium")
                    if kind == "goals":
                        row.setdefault("deadlineIso", None)
                        row.setdefault("createdAtMillis", int(dt.datetime.now().timestamp()*1000))
                        row["dateIso"] = dt.date.fromisoformat(item["dateIso"]).isoformat()
                    else:
                        row.setdefault("createdAtIso", dt.date.today().isoformat())
                        row.setdefault("dueDateIso", "")
                        row.setdefault("category", "")
                        row.setdefault("schedule", "once")
                pc[key] = row
            result = groups(pc)
            rows(result)
            if len(encode(result)) > LIMIT:
                raise ValueError
            self.write(pc=pc)
        return dict(data=groups(self.state["pc"]), rev=self.state["rev"], conflict=self.conflict)


def certificate(ip, folder, password, rotate):
    keyfile = folder / "device.pem"
    certfile = folder / "device.crt"
    if rotate or not certfile.exists():
        key = ec.generate_private_key(ec.SECP256R1())
        name = x509.Name([x509.NameAttribute(x509.NameOID.COMMON_NAME, str(ip))])
        now = dt.datetime.now(dt.timezone.utc)
        cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name)
                .public_key(key.public_key()).serial_number(x509.random_serial_number())
                .not_valid_before(now-dt.timedelta(minutes=5)).not_valid_after(now+dt.timedelta(days=365))
                .add_extension(x509.SubjectAlternativeName([x509.IPAddress(ip)]), False)
                .sign(key, hashes.SHA256()))
        keyfile.write_bytes(key.private_bytes(ser.Encoding.PEM, ser.PrivateFormat.PKCS8,
                                             ser.BestAvailableEncryption(password)))
        certfile.write_bytes(cert.public_bytes(ser.Encoding.PEM))
    cert = x509.load_pem_x509_certificate(certfile.read_bytes())
    if ip not in cert.extensions.get_extension_for_class(x509.SubjectAlternativeName).value.get_values_for_type(x509.IPAddress):
        raise SystemExit("Address changed. Run again with --pair and reload the new file.")
    tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    tls.minimum_version = ssl.TLSVersion.TLSv1_2
    tls.load_cert_chain(certfile, keyfile, password)
    return tls, base64.b64encode(cert.public_bytes(ser.Encoding.DER)).decode()


def handler(store, token, lan):
    class Handler(BaseHTTPRequestHandler):
        def log_message(self, *args):
            pass

        def reply(self, code, data=b"", mime="application/json"):
            self.send_response(code)
            self.send_header("Content-Type", mime)
            self.send_header("Content-Length", str(len(data)))
            self.send_header("Cache-Control", "no-store")
            self.send_header("X-Content-Type-Options", "nosniff")
            self.send_header("Referrer-Policy", "no-referrer")
            self.send_header("Content-Security-Policy", "default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; frame-ancestors 'none'")
            self.end_headers()
            self.wfile.write(data)

        def do_GET(self):
            files = {"/": ("index.html","text/html"), "/desk.js": ("desk.js","text/javascript"),
                     "/desk.css": ("desk.css","text/css")}
            if lan or self.path not in files or self.headers.get("Host") != ORIGIN[7:]:
                return self.reply(404)
            name, mime = files[self.path]
            self.reply(200, (ROOT / name).read_bytes(), mime+"; charset=utf-8")

        def do_POST(self):
            try:
                n = int(self.headers.get("Content-Length", "0"))
            except ValueError:
                return self.reply(400)
            if not 0 < n <= LIMIT:
                return self.reply(413)
            if self.path != ("/sync" if lan else "/desk") or not secrets.compare_digest(
                    self.headers.get("Authorization", "").encode(), ("Bearer "+token).encode()):
                if n <= 65536:
                    self.rfile.read(n)
                return self.reply(403)
            if not lan and (self.headers.get("Origin") != ORIGIN or self.headers.get("Host") != ORIGIN[7:]):
                return self.reply(403)
            try:
                data = json.loads(self.rfile.read(n))
                with store.lock:
                    result = store.sync(data) if lan else store.desktop(data)
            except Conflict:
                return self.reply(409)
            except (ValueError, KeyError, TypeError, AttributeError, OverflowError):
                return self.reply(400)
            self.reply(200, encode(result))
    return Handler


class LocalServer(ThreadingHTTPServer):
    def get_request(self):
        sock, addr = super().get_request()
        sock.settimeout(12)
        return sock, addr

    def finish_request(self, request, client_address):
        if hasattr(self, "tls"):
            with self.tls.wrap_socket(request, server_side=True) as secure:
                super().finish_request(secure, client_address)
        else:
            super().finish_request(request, client_address)


def main():
    args = argparse.ArgumentParser()
    args.add_argument("address", type=ipaddress.IPv4Address)
    args.add_argument("--pair", action="store_true", help="Rotate credentials and create a phone pairing file")
    opts = args.parse_args()
    if not any(opts.address in ipaddress.ip_network(net) for net in ("10.0.0.0/8","172.16.0.0/12","192.168.0.0/16")):
        args.error("Use the PC's private Wi-Fi IPv4 address.")
    os.umask(0o077)
    HOME.mkdir(exist_ok=True)
    password = getpass.getpass("Local vault password (12+ characters): ").encode()
    if len(password) < 12:
        raise SystemExit("Password too short")
    path = HOME / "desk.bin"
    if not path.exists() and getpass.getpass("Repeat password: ").encode() != password:
        raise SystemExit("Passwords differ")
    store = Store(path, password)
    pair = opts.pair or not path.exists()
    ui = secrets.token_hex(32)
    with LocalServer((str(opts.address), 8743), handler(store, "", True)) as lan, LocalServer(
            ("127.0.0.1", 8742), handler(store, ui, False)) as web:
        lan.tls, cert = certificate(opts.address, HOME, password, pair)
        if pair:
            store.write(token=secrets.token_hex(32))
            config = HOME / "pair.json"
            config.write_bytes(encode(dict(host=str(opts.address), certificate=cert, token=store.state["token"])))
            print("Transfer privately by USB, then delete:", config)
        lan.RequestHandlerClass = handler(store, store.state["token"], True)
        threading.Thread(target=lan.serve_forever, daemon=True).start()
        url = ORIGIN + "/#" + ui
        print("Private desktop link:", url)
        webbrowser.open(url)
        try:
            web.serve_forever()
        except KeyboardInterrupt:
            lan.shutdown()


if __name__ == "__main__":
    main()
