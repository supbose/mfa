"""本地 Gitee API 模拟服务（用于 Android 模拟器云备份端到端测试）。

启动：npm run mock  (或 python mock/server.py [port]，默认端口 18443)
首次启动会在 mock/.runtime/ 下自动生成自签 CA 与服务证书（api.gitee.com / gitee.com / 127.0.0.1）。
证书 subject_hash_old 会打印出来，供注入 Android 系统 CA 目录使用。

支持的接口：
  GET  /generate_204                       -> 204（WorkManager 网络 VALIDATED 探测）
  GET  /qsc/update/version.json            -> 禁用自动更新的版本信息
  GET  /api/v5/user                        -> {"login": "mockuser"}
  GET  /api/v5/repos/.../branches/{branch} -> {"name": "{branch}"}
  GET  /api/v5/repos/.../contents          -> 列出 .runtime/files 下的备份文件
  GET  /api/v5/repos/.../contents/{path}   -> 读取单个备份文件（base64）
  GET  /api/v5/repos/{owner}/{repo}        -> 私有仓库权限
  POST / PUT /api/v5/repos/.../contents    -> 写入备份文件
  DELETE /api/v5/repos/.../contents/{path} -> 删除备份文件
除 /generate_204 与 /qsc/update/version.json 外，均要求 Authorization: token xxx。
"""

import base64
import hashlib
import json
import os
import ssl
import subprocess
import sys
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

ROOT = os.path.dirname(os.path.abspath(__file__))
RUNTIME = os.path.join(ROOT, ".runtime")
FILES = os.path.join(RUNTIME, "files")
LOG = os.path.join(RUNTIME, "requests.log")
os.makedirs(FILES, exist_ok=True)
lock = threading.Lock()


def log(msg):
    with lock:
        with open(LOG, "a", encoding="utf-8") as f:
            f.write(msg + "\n")
    print(msg, flush=True)


def ensure_certs():
    crt = os.path.join(RUNTIME, "server.crt")
    key = os.path.join(RUNTIME, "server.key")
    if os.path.isfile(crt) and os.path.isfile(key):
        return
    script = os.path.join(ROOT, "gen_certs.sh")
    log("certificates missing, generating via gen_certs.sh ...")
    subprocess.run(["bash", script], check=True)
    log("CA installed on Android 14 needs: /apex/com.android.conscrypt/cacerts/<subject_hash_old>.0")


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def get_request(self):
        sock, addr = super().get_request()
        log(f"TCP CONNECT from {addr}")
        return sock, addr

    def handle_error(self, request, client_address):
        import traceback
        log("HANDLE ERROR " + traceback.format_exc().replace("\n", " | ")[:500])

    def log_message(self, fmt, *args):
        pass

    def send(self, code, obj):
        body = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Connection", "close")
        self.end_headers()
        self.wfile.write(body)

    def read_body(self):
        n = int(self.headers.get("Content-Length", "0") or 0)
        return self.rfile.read(n) if n else b""

    def path_parts(self):
        p = urlparse(self.path).path
        return p, parse_qs(urlparse(self.path).query)

    def do_GET(self):
        p, q = self.path_parts()
        log(f"GET  {p}  ref={q.get('ref')}")
        if p.endswith("/generate_204"):
            self.send_response(204)
            self.send_header("Content-Length", "0")
            self.send_header("Connection", "close")
            self.end_headers()
            return
        if p.endswith("/qsc/update/version.json"):
            self.send(200, {
                "versionCode": 10720,
                "versionName": "1.7.20",
                "downloadUrl": "https://127.0.0.1/no.apk",
                "changelog": "",
                "isForceUpdate": False,
                "autoUpdate": False,
            })
            return
        auth = self.headers.get("Authorization", "")
        if not auth.startswith("token "):
            self.send(401, {"message": "missing token"})
            return
        if p.endswith("/user"):
            self.send(200, {"login": "mockuser"})
            return
        if "/branches/" in p:
            self.send(200, {"name": p.rsplit("/", 1)[-1]})
            return
        if "/contents" in p:
            rel = p.split("/contents", 1)[1].lstrip("/")
            if rel == "":
                entries = []
                for name in sorted(os.listdir(FILES)):
                    fp = os.path.join(FILES, name)
                    if os.path.isfile(fp):
                        entries.append({"name": name, "type": "file", "sha": self.sha(fp)})
                if not entries:
                    self.send(404, {"message": "Not Found"})
                else:
                    self.send(200, entries)
                return
            # path may be "{dir}/{key}" or "{dir}"
            fp = os.path.join(FILES, os.path.basename(rel))
            if not os.path.isfile(fp):
                self.send(404, {"message": "Not Found"})
                return
            with open(fp, "rb") as f:
                content = base64.b64encode(f.read()).decode("ascii")
            self.send(200, {"name": os.path.basename(fp), "type": "file", "sha": self.sha(fp), "content": content})
            return
        if p.count("/") <= 5 and p.startswith("/api/v5/repos/"):
            self.send(200, {"private": True, "permissions": {"push": True}})
            return
        self.send(404, {"message": "Not Found"})

    def do_POST(self):
        p, _ = self.path_parts()
        body = self.read_body()
        log(f"POST {p} len={len(body)}")
        self.write_file(p, body)
        self.send(201, {"content": {"name": os.path.basename(p)}})

    def do_PUT(self):
        p, _ = self.path_parts()
        body = self.read_body()
        log(f"PUT  {p} len={len(body)}")
        self.write_file(p, body)
        self.send(200, {"content": {"name": os.path.basename(p)}})

    def do_DELETE(self):
        p, _ = self.path_parts()
        log(f"DEL  {p}")
        fp = os.path.join(FILES, os.path.basename(p))
        if os.path.isfile(fp):
            os.remove(fp)
        self.send(200, {"commit": {"sha": "deleted"}})

    @staticmethod
    def sha(fp):
        with open(fp, "rb") as f:
            return hashlib.sha1(f.read()).hexdigest()

    def write_file(self, p, body):
        try:
            obj = json.loads(body.decode("utf-8"))
            raw = base64.b64decode(obj.get("content", ""))
            name = os.path.basename(urlparse(p).path)
            fp = os.path.join(FILES, name)
            with open(fp, "wb") as f:
                f.write(raw)
            log(f"  -> saved {name} ({len(raw)} bytes) msg={obj.get('message')}")
        except Exception as e:
            log(f"  -> ERROR {e}")


class TLSServer(ThreadingHTTPServer):
    def get_request(self):
        sock, addr = super().get_request()
        log(f"TCP CONNECT from {addr}")
        try:
            tls = CTX.wrap_socket(sock, server_side=True)
        except Exception as e:
            log(f"TLS FAIL from {addr}: {type(e).__name__}: {e}")
            sock.close()
            raise
        return tls, addr


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 18443
    ensure_certs()
    CTX = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    CTX.load_cert_chain(os.path.join(RUNTIME, "server.crt"), os.path.join(RUNTIME, "server.key"))
    srv = TLSServer(("127.0.0.1", port), Handler)
    log(f"mock server listening on 127.0.0.1:{port}")
    srv.serve_forever()
