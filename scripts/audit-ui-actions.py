#!/usr/bin/env python3
"""Reject adjacent button/link actions without a shared spacing container."""
from html.parser import HTMLParser
from pathlib import Path
import json


class Actions(HTMLParser):
    VOID = {"area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr"}
    LAYOUTS = {"ui-actions", "form-toolbar", "ui-filter", "ui-page-header", "section-title", "page-title", "cache-bar", "scope-bar", "list-filters", "actions", "build-tabs", "build-flow", "dialog-actions", "ui-form", "section-stack", "ui-form-grid", "build-field-grid", "ui-page"}

    def __init__(self):
        super().__init__()
        self.stack, self.errors = [], []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        node = {"tag": tag, "attrs": attrs, "line": self.getpos()[0], "previous": None}
        if self.stack:
            parent = self.stack[-1]
            previous = parent["previous"]
            if previous and tag in {"a", "button"} and previous["tag"] in {"a", "button"}:
                button = any("ui-button" in n["attrs"].get("class", "").split() for n in (node, previous))
                layout = self.LAYOUTS.intersection(parent["attrs"].get("class", "").split())
                if button and not layout:
                    self.errors.append(f'{node["line"]}: adjacent actions need ui-actions or another shared layout')
            parent["previous"] = node
        if tag not in self.VOID:
            self.stack.append(node)

    def handle_endtag(self, tag):
        for index in range(len(self.stack) - 1, -1, -1):
            if self.stack[index]["tag"] == tag:
                self.stack = self.stack[:index]
                break

    def handle_data(self, data):
        if self.stack and data.strip():
            self.stack[-1]["previous"] = None


if __name__ == "__main__":
    files = sorted((Path(__file__).resolve().parents[1] / "src/main/resources/templates").rglob("*.html"))
    errors = []
    for file in files:
        audit = Actions()
        audit.feed(file.read_text())
        errors.extend(f"{file.name}:{error}" for error in audit.errors)
    print(json.dumps({"templates_scanned": len(files), "errors": errors}, indent=2))
    raise SystemExit(bool(errors))
