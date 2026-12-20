#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""collector/fetch_rankings.py 단위·스키마 테스트.

실행:  python3 -m unittest collector/test_fetch_rankings.py -v
"""
from __future__ import annotations

import datetime as dt
import json
import sys
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import fetch_rankings as fr  # noqa: E402

NOW = dt.datetime(2026, 12, 20, 8, 0, 0, tzinfo=dt.timezone.utc)

RSS_SAMPLE = """<?xml version="1.0" encoding="UTF-8"?>
<feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/" xmlns="http://www.w3.org/2005/Atom">
 <title>테스트 채널</title>
 <entry>
  <id>yt:video:AAAAAAAAAAA</id>
  <yt:videoId>AAAAAAAAAAA</yt:videoId>
  <title>숏츠 영상 제목</title>
  <link rel="alternate" href="https://www.youtube.com/shorts/AAAAAAAAAAA"/>
  <author><name>테스트 채널</name></author>
  <published>2026-12-19T17:00:17+00:00</published>
  <media:group>
   <media:thumbnail url="https://i4.ytimg.com/vi/AAAAAAAAAAA/hqdefault.jpg"/>
   <media:community><media:statistics views="40872659"/></media:community>
  </media:group>
 </entry>
 <entry>
  <id>yt:video:BBBBBBBBBBB</id>
  <yt:videoId>BBBBBBBBBBB</yt:videoId>
  <title>일반 영상 제목</title>
  <link rel="alternate" href="https://www.youtube.com/watch?v=BBBBBBBBBBB"/>
  <author><name>테스트 채널</name></author>
  <published>2026-12-16T17:00:07+00:00</published>
  <media:group>
   <media:thumbnail url="https://i2.ytimg.com/vi/BBBBBBBBBBB/hqdefault.jpg"/>
   <media:community><media:statistics views="55668492"/></media:community>
  </media:group>
 </entry>
</feed>
"""


def _page_html(title_en: str, views_label: str, rel_label: str, duration_text: str) -> str:
    data = {
        "contents": {
            "items": [
                {
                    "lockupViewModel": {
                        "contentId": "CCCCCCCCCCC",
                        "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                        "metadata": {
                            "lockupMetadataViewModel": {
                                "title": {"content": title_en},
                                "metadata": {
                                    "contentMetadataViewModel": {
                                        "metadataRows": [
                                            {
                                                "metadataParts": [
                                                    {"text": {"content": "55M"}, "accessibilityLabel": views_label},
                                                    {"text": {"content": "3d ago"}, "accessibilityLabel": rel_label},
                                                ]
                                            }
                                        ]
                                    }
                                },
                            }
                        },
                        "contentImage": {
                            "thumbnailViewModel": {
                                "overlays": [
                                    {
                                        "thumbnailBottomOverlayViewModel": {
                                            "badges": [
                                                {"thumbnailBadgeViewModel": {"text": duration_text}},
                                            ]
                                        }
                                    }
                                ]
                            }
                        },
                    }
                }
            ]
        }
    }
    return "<html><script>var ytInitialData = " + json.dumps(data, ensure_ascii=False) + ";</script></html>"


class ParseHelpersTest(unittest.TestCase):
    def test_parse_count_text(self):
        self.assertEqual(fr.parse_count_text("55M"), 55_000_000)
        self.assertEqual(fr.parse_count_text("1.2K"), 1_200)
        self.assertEqual(fr.parse_count_text("184만회"), 1_840_000)
        self.assertEqual(fr.parse_count_text("55 million views"), 55_000_000)
        self.assertEqual(fr.parse_count_text("1,234"), 1_234)
        self.assertEqual(fr.parse_count_text("조회수 4.4천회"), 4_400)
        self.assertEqual(fr.parse_count_text("조회수 1.1만회"), 11_000)
        self.assertEqual(fr.parse_count_text("1.5B"), 1_500_000_000)
        self.assertIsNone(fr.parse_count_text(""))
        self.assertIsNone(fr.parse_count_text("조회수 없음"))

    def test_parse_duration_text(self):
        self.assertEqual(fr.parse_duration_text("3:20"), 200)
        self.assertEqual(fr.parse_duration_text("1:02:03"), 3723)
        self.assertEqual(fr.parse_duration_text("0:42"), 42)
        self.assertIsNone(fr.parse_duration_text("LIVE"))
        self.assertIsNone(fr.parse_duration_text("55M"))
        self.assertEqual(fr.format_duration(200), "3:20")
        self.assertEqual(fr.format_duration(3723), "1:02:03")
        self.assertIsNone(fr.format_duration(None))

    def test_parse_relative_time_english_and_korean(self):
        self.assertEqual(fr.parse_relative_time("3 days ago", NOW), NOW - dt.timedelta(days=3))
        self.assertEqual(fr.parse_relative_time("Streamed 2 days ago", NOW), NOW - dt.timedelta(days=2))
        self.assertEqual(fr.parse_relative_time("Premiered 1 day ago", NOW), NOW - dt.timedelta(days=1))
        self.assertEqual(fr.parse_relative_time("12 hours ago", NOW), NOW - dt.timedelta(hours=12))
        self.assertEqual(fr.parse_relative_time("15 minutes ago", NOW), NOW - dt.timedelta(minutes=15))
        self.assertEqual(fr.parse_relative_time("3일 전", NOW), NOW - dt.timedelta(days=3))
        self.assertEqual(fr.parse_relative_time("48분 전", NOW), NOW - dt.timedelta(minutes=48))
        self.assertEqual(fr.parse_relative_time("스트리밍 2일 전", NOW), NOW - dt.timedelta(days=2))
        self.assertIsNone(fr.parse_relative_time("live now", NOW))

    def test_month_ago_is_outside_monthly_window(self):
        # '1 month ago' 는 30~59일 전일 수 있으므로 30일 창 밖으로 보수 처리
        pub = fr.parse_relative_time("1 month ago", NOW)
        self.assertIsNotNone(pub)
        self.assertGreater((NOW - pub).total_seconds(), 30 * 24 * 3600)


class RssAndPageParseTest(unittest.TestCase):
    def test_parse_rss(self):
        entries = fr.parse_rss(RSS_SAMPLE.encode("utf-8"), "fallback")
        self.assertEqual(len(entries), 2)
        short, video = entries
        self.assertEqual(short["videoId"], "AAAAAAAAAAA")
        self.assertEqual(short["title"], "숏츠 영상 제목")
        self.assertTrue(short["isShort"])
        self.assertEqual(short["url"], "https://www.youtube.com/shorts/AAAAAAAAAAA")
        self.assertEqual(short["views"], 40_872_659)
        self.assertEqual(short["channelName"], "테스트 채널")
        self.assertEqual(short["publishedAt"], "2026-12-19T17:00:17+00:00")
        self.assertFalse(video["isShort"])
        self.assertEqual(video["url"], "https://www.youtube.com/watch?v=BBBBBBBBBBB")
        self.assertEqual(video["views"], 55_668_492)

    def test_parse_videos_page_english(self):
        html = _page_html("Test Title", "55 million views", "3 days ago", "23:06")
        items = fr.parse_videos_page(html, NOW)
        self.assertEqual(len(items), 1)
        it = items[0]
        self.assertEqual(it["videoId"], "CCCCCCCCCCC")
        self.assertEqual(it["title"], "Test Title")
        self.assertEqual(it["views"], 55_000_000)
        self.assertEqual(it["durationSeconds"], 23 * 60 + 6)
        self.assertEqual(fr.parse_iso(it["publishedAt"]), NOW - dt.timedelta(days=3))

    def test_parse_videos_page_korean(self):
        html = _page_html("한국어 제목", "조회수 4.4천회", "48분 전", "2:16")
        items = fr.parse_videos_page(html, NOW)
        self.assertEqual(items[0]["title"], "한국어 제목")
        self.assertEqual(items[0]["views"], 4_400)
        self.assertEqual(items[0]["durationSeconds"], 136)
        self.assertEqual(fr.parse_iso(items[0]["publishedAt"]), NOW - dt.timedelta(minutes=48))


def _mk(vid: str, views: int, hours_ago: float, is_short: bool = False, channel: str = "UC1234567890") -> dict:
    return {
        "videoId": vid,
        "title": f"title {vid}",
        "channelId": channel,
        "channelName": "채널",
        "category": "테스트",
        "views": views,
        "publishedAt": fr.to_iso_utc(NOW - dt.timedelta(hours=hours_ago)),
        "durationSeconds": None if is_short else 120,
        "isShort": is_short,
        "thumbnailUrl": f"https://i.ytimg.com/vi/{vid}/hqdefault.jpg",
        "url": f"https://www.youtube.com/shorts/{vid}" if is_short else f"https://www.youtube.com/watch?v={vid}",
        "viewsApprox": False,
    }


class RankingLogicTest(unittest.TestCase):
    def test_select_period_filters_window_and_sorts(self):
        items = [
            _mk("AAAAAAAAAAA", 1000, 10),               # daily/weekly/monthly
            _mk("BBBBBBBBBBB", 5000, 30),               # weekly/monthly
            _mk("CCCCCCCCCCC", 3000, 200),              # monthly only
            _mk("DDDDDDDDDDD", 9999, 24 * 40),          # too old for all
            _mk("EEEEEEEEEEE", 2000, 5, is_short=True),
        ]
        daily = fr.select_period(items, NOW, fr.PERIOD_HOURS["daily"], top_per_type=10)
        self.assertEqual([x["videoId"] for x in daily], ["BBBBBBBBBBB", "EEEEEEEEEEE", "AAAAAAAAAAA"])
        weekly = fr.select_period(items, NOW, fr.PERIOD_HOURS["weekly"], top_per_type=10)
        self.assertEqual([x["videoId"] for x in weekly], ["BBBBBBBBBBB", "EEEEEEEEEEE", "AAAAAAAAAAA"])
        monthly = fr.select_period(items, NOW, fr.PERIOD_HOURS["monthly"], top_per_type=10)
        self.assertEqual(
            [x["videoId"] for x in monthly],
            ["BBBBBBBBBBB", "CCCCCCCCCCC", "EEEEEEEEEEE", "AAAAAAAAAAA"],
        )
        self.assertEqual([x["rank"] for x in monthly], [1, 2, 3, 4])
        # URL / durationText 생성 확인
        short = next(x for x in monthly if x["isShort"])
        self.assertEqual(short["url"], "https://www.youtube.com/shorts/EEEEEEEEEEE")
        self.assertIsNone(short["durationText"])
        video = next(x for x in monthly if x["videoId"] == "BBBBBBBBBBB")
        self.assertEqual(video["url"], "https://www.youtube.com/watch?v=BBBBBBBBBBB")
        self.assertEqual(video["durationText"], "2:00")

    def test_select_period_top_per_type(self):
        items = []
        for i in range(8):
            items.append(_mk(f"V{i:010d}", 100 + i, 2))
            items.append(_mk(f"S{i:010d}", 200 + i, 2, is_short=True))
        out = fr.select_period(items, NOW, 48, top_per_type=3)
        self.assertEqual(len(out), 6)
        shorts = [x for x in out if x["isShort"]]
        regular = [x for x in out if not x["isShort"]]
        self.assertEqual(len(shorts), 3)
        self.assertEqual(len(regular), 3)
        # 조회수 내림차순
        views = [x["views"] for x in out]
        self.assertEqual(views, sorted(views, reverse=True))

    def test_build_and_validate_synthetic(self):
        results = {
            "domestic": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                          "items": [_mk(f"DY{i:09d}", 10_000 - i, 1) for i in range(35)] +
                                   [_mk(f"DS{i:09d}", 9_000 - i, 1, is_short=True) for i in range(35)]}],
            "global": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                        "items": [_mk(f"GY{i:09d}", 10_000 - i, 1) for i in range(35)] +
                                 [_mk(f"GS{i:09d}", 9_000 - i, 1, is_short=True) for i in range(35)]}],
        }
        doc = fr.build_rankings(results, NOW, top_per_type=60)
        self.assertEqual(fr.validate_rankings(doc, min_items=30), [])
        summary = fr.summarize(doc)
        self.assertEqual(summary["domestic"]["daily"]["total"], 70)
        self.assertEqual(summary["domestic"]["daily"]["regular"], 35)
        self.assertEqual(summary["domestic"]["daily"]["shorts"], 35)

        # 잘못된 항목 검출
        broken = json.loads(json.dumps(doc))
        broken["regions"]["domestic"]["periods"]["daily"]["items"][0]["views"] = -1
        broken["regions"]["domestic"]["periods"]["daily"]["items"][1]["url"] = "https://example.com"
        errs = fr.validate_rankings(broken, min_items=30)
        self.assertTrue(any("bad views" in e for e in errs))
        self.assertTrue(any("bad watch url" in e or "bad shorts url" in e for e in errs))


class BundledDataTest(unittest.TestCase):
    """앱에 번들되는 실제 rankings.json 스키마 검증."""

    def test_assets_rankings_valid(self):
        path = ROOT / "app" / "src" / "main" / "assets" / "rankings.json"
        self.assertTrue(path.exists(), f"missing {path}")
        doc = json.loads(path.read_text(encoding="utf-8"))
        errors = fr.validate_rankings(doc, min_items=30)
        self.assertEqual(errors, [])
        summary = fr.summarize(doc)
        for region in ("domestic", "global"):
            for period in fr.PERIOD_HOURS:
                s = summary[region][period]
                self.assertGreaterEqual(s["total"], 50, f"{region}.{period} total")
                self.assertGreaterEqual(s["regular"], 30, f"{region}.{period} regular")
                self.assertGreaterEqual(s["shorts"], 30, f"{region}.{period} shorts")
        self.assertTrue((ROOT / "public" / "rankings.json").exists())


if __name__ == "__main__":
    unittest.main(verbosity=2)
