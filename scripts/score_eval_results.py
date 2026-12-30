#!/usr/bin/env python3
"""Aggregate human-reviewed NEXUS model scores; never judges answers itself."""
from __future__ import annotations

import argparse
import json
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATASETS = {
    "validation": ROOT / "evaluation" / "validation.jsonl",
    "held-out": ROOT / "evaluation" / "held-out.jsonl",
}


def read_jsonl(path: Path) -> list[dict]:
    rows = []
    for line_no, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        try:
            rows.append(json.loads(line))
        except json.JSONDecodeError as exc:
            raise ValueError(f"{path.name}:{line_no}: invalid JSON: {exc}") from exc
    return rows


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dataset", choices=DATASETS, default="held-out")
    parser.add_argument("--scores", required=True, type=Path, help="JSONL with id, score (0/1/2), and optional notes")
    parser.add_argument("--output", type=Path, help="Optional JSON report path")
    args = parser.parse_args()

    cases = read_jsonl(DATASETS[args.dataset])
    expected = {case["id"]: case["category"] for case in cases}
    scored = {}
    for line_no, row in enumerate(read_jsonl(args.scores), 1):
        if not isinstance(row, dict) or not isinstance(row.get("id"), str):
            raise ValueError(f"scores:{line_no}: expected an object with string id")
        case_id, score = row["id"], row.get("score")
        if case_id not in expected:
            raise ValueError(f"scores:{line_no}: unknown case id {case_id!r}")
        if case_id in scored:
            raise ValueError(f"scores:{line_no}: duplicate score for {case_id!r}")
        if type(score) is not int or score not in (0, 1, 2):
            raise ValueError(f"scores:{line_no}: score must be integer 0, 1, or 2")
        scored[case_id] = score

    missing = sorted(set(expected) - set(scored))
    if missing:
        raise ValueError(f"missing scores for {len(missing)} cases: {', '.join(missing)}")

    buckets: dict[str, list[int]] = defaultdict(list)
    for case_id, score in scored.items():
        buckets[expected[case_id]].append(score)

    total_points = sum(scored.values())
    max_points = 2 * len(expected)
    report = {
        "dataset": args.dataset,
        "cases": len(expected),
        "score_percent": round(100 * total_points / max_points, 2),
        "categories": {
            category: {
                "cases": len(values),
                "points": sum(values),
                "max_points": 2 * len(values),
                "score_percent": round(100 * sum(values) / (2 * len(values)), 2),
            }
            for category, values in sorted(buckets.items())
        },
        "scoring_method": "human-reviewed 0-2 scores; this script only aggregates",
    }
    rendered = json.dumps(report, ensure_ascii=False, indent=2)
    print(rendered)
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(rendered + "\\n", encoding="utf-8")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, ValueError, KeyError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        raise SystemExit(1)
