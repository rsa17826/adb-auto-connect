import subprocess
from http.server import BaseHTTPRequestHandler, HTTPServer

class Handler(BaseHTTPRequestHandler):
    def do_POST(self):
        port = int(self.rfile.read(int(self.headers["Content-Length"])))
        target = f"{self.client_address[0]}:{port}"
        result = subprocess.run(["adb", "connect", target], capture_output=True, text=True, check=True)
        # adb connect can exit 0 even when it fails, so check the output
        ok = result.stdout.startswith(("connected to", "already connected"))
        self.send_response(200 if ok else 502)
        self.end_headers()
        self.wfile.write(result.stdout.encode())

HTTPServer(("0.0.0.0", 8765), Handler).serve_forever()
