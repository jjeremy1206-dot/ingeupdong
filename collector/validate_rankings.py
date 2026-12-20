#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""rankings.json 스키마·정렬(급상승순=viewsPerHour 내림차순)·기간·건수 검증 CLI.

사용 예:
  python3 collector/validate_rankings.py                 # 번들 assets 검증
  python3 collector/validate_rankings.py public/rankings.json
종료 코드: 0 = 통과, 1 = 문제 있음
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import fetch_rankings as fr  # noqa: E402


def main() -> int:
    paths = [Path(p) for p in sys.argv[1:]] or [
        ROOT / "app" / "src" / "main" / "assets" / "rankings.json",
        ROOT / "public" / "rankings.json",
    ]
    failed = False
    for p in paths:
        if not p.exists():
            print(f"[FAIL] {p}: 파일 없음")
            failed = True
            continue
        doc = json.loads(p.read_text(encoding="utf-8"))
        errors = fr.validate_rankings(doc, min_items=30)
        summary = fr.summarize(doc) if not errors else {}
        if errors:
            failed = True
            print(f"[FAIL] {p}: {len(errors)} issue(s)")
            for e in errors[:30]:
                print("  -", e)
        else:
            print(
                f"[OK] {p.name} ({p.stat().st_size:,} bytes) updatedAt={doc.get('updatedAt')} "
                f"schemaVersion={doc.get('schemaVersion')}"
            )
            for region in ("domestic", "global"):
                for period in fr.PERIOD_HOURS:
                    s = summary[region][period]
                    print(
                        f"  {region:8} {period:7} total={s['total']:3} regular={s['regular']:2} "
                        f"shorts={s['shorts']:2} channels={s['channels']:2} "
                        f"topViews={s['topViews']:,} topVPH={s['topViewsPerHour']:,.1f}"
                    )
            source_counts = {"delta": 0, "avg": 0}
            approx_delta = 0
            delta_min_hours = None
            for region in ("domestic", "global"):
                for period in fr.PERIOD_HOURS:
                    for it in doc["regions"][region]["periods"][period]["items"]:
                        src = it.get("viewsPerHourSource")
                        source_counts[src] = source_counts.get(src, 0) + 1
                        if src == "delta":
                            if it.get("viewsApprox"):
                                approx_delta += 1
                            dh = it.get("deltaHours")
                            if isinstance(dh, (int, float)) and not isinstance(dh, bool):
                                delta_min_hours = dh if delta_min_hours is None else min(delta_min_hours, dh)
            print(
                f"  viewsPerHourSource: delta={source_counts.get('delta', 0)} avg={source_counts.get('avg', 0)} "
                f"| viewsApprox=true & delta={approx_delta} | min deltaHours={delta_min_hours}"
            )
    history_path = ROOT / "collector" / "history.json"
    if history_path.exists():
        history = fr.load_history(history_path)
        ranked_ids = set()
        for p in paths:
            if p.exists():
                doc = json.loads(p.read_text(encoding="utf-8"))
                for region in ("domestic", "global"):
                    for period in fr.PERIOD_HOURS:
                        for it in doc.get("regions", {}).get(region, {}).get("periods", {}).get(period, {}).get("items", []):
                            ranked_ids.add(it.get("videoId"))
        out_of_rank = sum(1 for vid in history if vid not in ranked_ids)
        print(
            f"[history] {history_path.name}: entries={len(history)} "
            f"(순위 밖 후보 {out_of_rank}개 포함) ({history_path.stat().st_size:,} bytes)"
        )
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
