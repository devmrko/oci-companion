#!/usr/bin/env python3
"""Inventory every server-rendered table/value block and enforce the shared display contract."""
import argparse
from collections import Counter
from html.parser import HTMLParser
import json
from pathlib import Path


class Audit(HTMLParser):
    VOID = {"meta", "link", "input", "br", "hr", "img", "source", "wbr"}

    def __init__(self):
        super().__init__(convert_charrefs=False)
        self.stack, self.tables, self.values, self.errors = [], [], [], []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        line = self.getpos()[0]
        if tag == "table":
            wrapped = any("table-scroll" in a.get("class", "").split() for _, a in self.stack)
            self.tables.append({"line": line, "class": attrs.get("class", ""), "scroll": wrapped})
            if not wrapped or "data-table" not in attrs.get("class", "").split():
                self.errors.append(f"{line}: table needs data-table + table-scroll")
        if tag == "th" and attrs.get("scope") not in {"row", "col", "rowgroup", "colgroup"}:
            self.errors.append(f"{line}: header scope missing")
        if tag in {"pre", "textarea"} or (tag == "input" and "application/json" in attrs.get("accept", "")):
            kind = attrs.get("data-value-format", "editable-text" if tag == "textarea" else "json-file")
            self.values.append({"line": line, "tag": tag, "format": kind,
                                "id": attrs.get("id", attrs.get("name", attrs.get("th:field", ""))),
                                "binding": attrs.get("th:text", "")})
            if tag == "pre" and attrs.get("data-value-format") not in {"plain", "auto", "json", "log"}:
                self.errors.append(f"{line}: pre needs an explicit value format")
        if tag not in self.VOID:
            self.stack.append((tag, attrs))

    def handle_endtag(self, tag):
        for i in range(len(self.stack) - 1, -1, -1):
            if self.stack[i][0] == tag:
                self.stack = self.stack[:i]
                break


def inventory(root):
    result = []
    for path in sorted(root.rglob("*.html")):
        audit = Audit()
        audit.feed(path.read_text())
        if audit.tables or audit.values:
            result.append({"template": str(path.relative_to(root)), "tables": audit.tables,
                           "values": audit.values, "errors": audit.errors})
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--json", action="store_true")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1] / "src/main/resources/templates")
    args = parser.parse_args()
    items = inventory(args.root)
    summary = {"templates_scanned": len(list(args.root.rglob('*.html'))),
               "templates_with_values": len(items), "tables": sum(len(x["tables"]) for x in items),
               "value_blocks": sum(len(x["values"]) for x in items),
               "formats": dict(Counter(v["format"] for x in items for v in x["values"])),
               "errors": [x["template"] + ":" + e for x in items for e in x["errors"]]}
    print(json.dumps({"summary": summary, "items": items} if args.json else summary, ensure_ascii=False, indent=2))
    raise SystemExit(bool(summary["errors"]))
