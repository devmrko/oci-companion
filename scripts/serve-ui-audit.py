#!/usr/bin/env python3
"""Read-only viewer for HTML exported by UiAuditCapture; binds loopback only."""
import argparse
import html
import json
import pathlib
import re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlsplit

parser = argparse.ArgumentParser()
parser.add_argument("directory", type=pathlib.Path)
parser.add_argument("--port", type=int, default=59103)
args = parser.parse_args()
assets = pathlib.Path(__file__).resolve().parents[1] / "src/main/resources/static"
items = []
for file in sorted(args.directory.glob("*.html")):
    text = file.read_text()
    info = file.with_suffix(".txt").read_text().splitlines()
    items.append(dict(id=len(items), view=info[0], request=info[1], file=file.name, size=len(text)))
representatives = [max((i for i in items if i["view"] == view), key=lambda i: i["size"]) for view in sorted({i["view"] for i in items})]
(args.directory / "manifest.json").write_text(json.dumps(dict(states=items, representatives=representatives), indent=2))


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        url = urlsplit(self.path)
        query = parse_qs(url.query)
        if "audit" in query:
            try:
                item = items[int(query["audit"][0])]
                body = (args.directory / item["file"]).read_text()
                # Anchors allow inspecting long pages without executing application actions.
                if query.get("expand") == ["true"]:
                    body = re.sub(r"<details\b([^>]*)>", lambda m: m[0] if re.search(r"\bopen\b|nav-section|field-help", m[1]) else "<details open" + m[1] + ">", body)
                start, end = body.find("<main"), body.rfind("</main>")
                sections = [m for m in re.finditer(r"<(?:section|form|h2)\b", body) if start < m.start() < end]
                if sections:
                    offset = sections[len(sections) // 2].start()
                    body = body[:offset] + '<span id="audit-middle" style="position:absolute;width:0;height:0;pointer-events:none"></span>' + body[offset:]
                body = body.replace("</body>", '<div id="audit-end"></div></body>')
                return self.send(body)
            except (ValueError, IndexError):
                return self.send_error(404)
        if url.path.startswith("/compare/"):
            try:
                key = url.path.split("/")[2]
                item = representatives[int(key)] if key.isdigit() else next(i for i in representatives if i["view"] == key)
                if "state" in query:
                    candidate = items[int(query["state"][0])]
                    if candidate["view"] != item["view"]:
                        return self.send_error(404)
                    item = candidate
            except (ValueError, IndexError, StopIteration):
                return self.send_error(404)
            anchor = query.get("at", [""])[0]
            anchor = "#audit-" + anchor if anchor in {"middle", "end"} else ""
            path = item["request"].split(" ", 1)[1]
            src = html.escape(path + "?audit=" + str(item["id"]) + ("&expand=true" if query.get("expand") == ["true"] else "") + anchor, quote=True)
            title = html.escape(item["view"] + " · " + item["request"])
            return self.send(f'''<!doctype html><html lang="ko"><meta charset="utf-8"><title>{title}</title>
<style>body{{margin:0;font:14px system-ui;background:#dfe6ec;color:#172b3a}}header{{height:44px;padding:8px 12px;box-sizing:border-box}}main{{display:flex;gap:12px;padding:0 12px}}section{{background:white}}h2{{font-size:12px;margin:0;height:24px}}.desktop{{width:768px;height:660px;overflow:hidden}}.desktop iframe{{width:1280px;height:1100px;transform:scale(.6);transform-origin:top left}}.mobile{{width:312px;height:660px;overflow:hidden}}.mobile iframe{{width:390px;height:825px;transform:scale(.8);transform-origin:top left}}iframe{{border:0}}</style>
<header>{title} · fixture HTML · <a href="/">목록</a> · <a href="?at=middle">중간</a> · <a href="?at=end">하단</a></header><main><section><h2>Desktop 1280px</h2><div class="desktop"><iframe src="{src}" title="desktop"></iframe></div></section><section><h2>Mobile 390px</h2><div class="mobile"><iframe src="{src}" title="mobile"></iframe></div></section></main></html>''')
        if url.path == "/":
            rows = "".join(f'<li><a href="/compare/{n}">{html.escape(i["view"])}</a> · {html.escape(i["request"])}</li>' for n, i in enumerate(representatives))
            return self.send(f'<!doctype html><meta charset="utf-8"><title>UI audit</title><h1>샘플 화면 {len(representatives)}개 · 응답 {len(items)}개</h1><ul>{rows}</ul>')
        relative = url.path.lstrip("/")
        file = assets / relative
        if relative and file.resolve().is_relative_to(assets.resolve()) and file.is_file():
            kind = "text/css" if file.suffix == ".css" else "text/javascript" if file.suffix == ".js" else "application/octet-stream"
            return self.send(file.read_bytes(), kind)
        self.send_error(404)

    def send(self, body, kind="text/html; charset=utf-8"):
        data = body.encode() if isinstance(body, str) else body
        self.send_response(200)
        self.send_header("Content-Type", kind)
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Security-Policy", "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; connect-src 'none'; form-action 'none'; img-src 'self' data:")
        self.end_headers()
        self.wfile.write(data)


print(f"http://127.0.0.1:{args.port} · {len(representatives)} views, {len(items)} fixture responses", flush=True)
ThreadingHTTPServer(("127.0.0.1", args.port), Handler).serve_forever()
