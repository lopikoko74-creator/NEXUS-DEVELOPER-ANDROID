#!/usr/bin/env python3
"""Validate NEXUS evaluation JSONL integrity without scoring model responses."""
from __future__ import annotations

import json
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATASETS = {
    "validation": ROOT / "evaluation" / "validation.jsonl",
    "held-out": ROOT / "evaluation" / "held-out.jsonl",
}
REQUIRED = {"id", "category", "prompt", "checks"}
MIN_CASES = {"validation": 30, "held-out": 20}


def load_dataset(name: str, path: Path) -> list[dict]:
    if not path.is_file():
        raise ValueError(f"{name}: missing file: {path.relative_to(ROOT)}")
    records: list[dict] = []
    for line_no, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip():
            raise ValueError(f"{name}:{line_no}: blank lines are not allowed")
        try:
            item = json.loads(line)
        except json.JSONDecodeError as exc:
            raise ValueError(f"{name}:{line_no}: invalid JSON: {exc}") from exc
        if not isinstance(item, dict):
            raise ValueError(f"{name}:{line_no}: record must be an object")
        missing = REQUIRED - item.keys()
        if missing:
            raise ValueError(f"{name}:{line_no}: missing fields: {sorted(missing)}")
        if not all(isinstance(item[key], str) and item[key].strip() for key in ("id", "category", "prompt")):
            raise ValueError(f"{name}:{line_no}: id/category/prompt must be non-empty strings")
        if not isinstance(item["checks"], list) or not item["checks"] or not all(
            isinstance(check, str) and check.strip() for check in item["checks"]
        ):
            raise ValueError(f"{name}:{line_no}: checks must be a non-empty list of strings")
        records.append(item)
    if len(records) < MIN_CASES[name]:
        raise ValueError(f"{name}: expected at least {MIN_CASES[name]} cases, got {len(records)}")
    return records


def main() -> int:
    seen: dict[str, str] = {}
    total = 0
    for name, path in DATASETS.items():
        records = load_dataset(name, path)
        counts = Counter(item["category"] for item in records)
        for item in records:
            if item["id"] in seen:
                raise ValueError(f"duplicate id {item['id']!r} in {name} and {seen[item['id']]}")
            seen[item["id"]] = name
        total += len(records)
        print(f"{name}: {len(records)} cases; categories={dict(sorted(counts.items()))}")
    print(f"PASS: {total} cases, {len(seen)} unique IDs. Dataset integrity only; no model score computed.")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, ValueError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        raise SystemExit(1)
