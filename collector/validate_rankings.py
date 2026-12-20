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
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
