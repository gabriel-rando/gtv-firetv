"""Servidor Xtream de mentira, só para o teste automático."""
import json, struct, zlib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

BASE = "http://10.0.2.2:8000"

def png(n):
    color = bytes(((n * 67) % 200 + 40, (n * 131) % 200 + 40, (n * 29) % 200 + 40))
    raw = b"".join(b"\0" + color * 120 for _ in range(180))
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 120, 180, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b"")

def api(q):
    action = q.get("action", [""])[0]
    if not action:
        return {"user_info": {"auth": 1}}
    if action.endswith("categories"):
        return [{"category_id": str(i), "category_name": f"Categoria | Nome comprido {i}"} for i in range(1, 15)]
    if action in ("get_vod_streams", "get_live_streams"):
        return [{"stream_id": i, "name": f"Titulo {i}", "stream_icon": f"{BASE}/img/{i}.png",
                 "rating": str(i % 10), "added": str(1000 + i), "container_extension": "mp4"} for i in range(1, 33)]
    if action == "get_series":
        return [{"series_id": i, "name": f"Serie {i}", "cover": f"{BASE}/img/{i + 40}.png",
                 "last_modified": str(1000 + i)} for i in range(1, 33)]
    if action == "get_series_info":
        eps = [{"id": str(100 + i), "episode_num": i, "season": 1, "title": f"Capitulo {i}",
                "container_extension": "mp4", "info": {"plot": "Resumo do episodio."}} for i in range(1, 4)]
        return {"info": {"plot": "Sinopse da serie de teste.", "genre": "Drama", "rating": "8"}, "episodes": {"1": eps}}
    return {"info": {"plot": "Sinopse do filme."}, "movie_data": {"container_extension": "mp4"}}

class H(BaseHTTPRequestHandler):
    def do_GET(self):
        u = urlparse(self.path)
        if u.path.startswith("/img/"):
            body, kind = png(int(u.path[5:-4])), "image/png"
        elif u.path.endswith(".mp4") or u.path.endswith(".ts"):
            body, kind = open("video.mp4", "rb").read(), "video/mp4"
        else:
            body, kind = json.dumps(api(parse_qs(u.query))).encode(), "application/json"
        self.send_response(200)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        try:
            self.wfile.write(body)
        except OSError:
            pass

ThreadingHTTPServer(("0.0.0.0", 8000), H).serve_forever()
