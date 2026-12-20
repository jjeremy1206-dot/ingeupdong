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
from collections import Counter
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

    def test_views_per_hour_formula(self):
        # views / max(ageHours + 2.0, 2.0), 소수 첫째 자리 반올림
        self.assertEqual(fr.views_per_hour(100_000, NOW - dt.timedelta(hours=8), NOW), 10_000.0)
        self.assertEqual(fr.views_per_hour(1_000, NOW - dt.timedelta(hours=10), NOW), 83.3)
        # 업로드 직후·미래 표시라도 분모는 최소 2시간
        self.assertEqual(fr.views_per_hour(100_000, NOW, NOW), 50_000.0)
        self.assertEqual(fr.views_per_hour(100_000, NOW + dt.timedelta(hours=1), NOW), 50_000.0)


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
        # 기본 정렬: 급상승순(viewsPerHour 내림차순)
        #   E 2000/(5+2)=285.7 · B 5000/(30+2)=156.2 · A 1000/(10+2)=83.3 · C 3000/(200+2)=14.9
        self.assertEqual([x["videoId"] for x in daily], ["EEEEEEEEEEE", "BBBBBBBBBBB", "AAAAAAAAAAA"])
        self.assertEqual([x["viewsPerHour"] for x in daily], [285.7, 156.2, 83.3])
        self.assertEqual(daily[1]["views"], 5000)
        weekly = fr.select_period(items, NOW, fr.PERIOD_HOURS["weekly"], top_per_type=10)
        self.assertEqual([x["videoId"] for x in weekly], ["EEEEEEEEEEE", "BBBBBBBBBBB", "AAAAAAAAAAA"])
        monthly = fr.select_period(items, NOW, fr.PERIOD_HOURS["monthly"], top_per_type=10)
        self.assertEqual(
            [x["videoId"] for x in monthly],
            ["EEEEEEEEEEE", "BBBBBBBBBBB", "AAAAAAAAAAA", "CCCCCCCCCCC"],
        )
        self.assertEqual([x["viewsPerHour"] for x in monthly], [285.7, 156.2, 83.3, 14.9])
        self.assertEqual([x["rank"] for x in monthly], [1, 2, 3, 4])
        # URL / durationText 생성 확인
        short = next(x for x in monthly if x["isShort"])
        self.assertEqual(short["url"], "https://www.youtube.com/shorts/EEEEEEEEEEE")
        self.assertIsNone(short["durationText"])
        video = next(x for x in monthly if x["videoId"] == "BBBBBBBBBBB")
        self.assertEqual(video["url"], "https://www.youtube.com/watch?v=BBBBBBBBBBB")
        self.assertEqual(video["durationText"], "2:00")
        # 조회수순으로 다시 세우면 총 조회수 내림차순
        by_views = sorted(monthly, key=lambda x: -x["views"])
        self.assertEqual([x["videoId"] for x in by_views], ["BBBBBBBBBBB", "CCCCCCCCCCC", "EEEEEEEEEEE", "AAAAAAAAAAA"])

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
        # 급상승순(시간당 조회수) 내림차순
        vph = [x["viewsPerHour"] for x in out]
        self.assertEqual(vph, sorted(vph, reverse=True))
        self.assertTrue(all(v > 0 for v in vph))

    def test_select_period_prefers_rising_over_total_views(self):
        items = [
            _mk("HHHHHHHHHHH", 1_000_000, 40),  # 오래됐지만 총 조회수는 높음: 1,000,000/42 = 23,809.5
            _mk("RRRRRRRRRRR", 200_000, 3),     # 최근에 빠르게 오름: 200,000/5 = 40,000.0
        ]
        out = fr.select_period(items, NOW, 24 * 7, top_per_type=10)
        self.assertEqual([x["videoId"] for x in out], ["RRRRRRRRRRR", "HHHHHHHHHHH"])
        self.assertEqual([x["viewsPerHour"] for x in out], [40_000.0, 23_809.5])
        # 총 조회수는 그대로 유지되어 조회수순 전환 가능
        self.assertEqual(sorted(x["views"] for x in out), [200_000, 1_000_000])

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

        # viewsPerHour 누락·음수 검출
        no_vph = json.loads(json.dumps(doc))
        no_vph["regions"]["domestic"]["periods"]["daily"]["items"][0].pop("viewsPerHour")
        errs_vph = fr.validate_rankings(no_vph, min_items=30)
        self.assertTrue(any("bad viewsPerHour" in e for e in errs_vph))

        # 급상승순 정렬이 깨진 경우 검출
        unsorted = json.loads(json.dumps(doc))
        d_items = unsorted["regions"]["domestic"]["periods"]["daily"]["items"]
        d_items[3], d_items[4] = d_items[4], d_items[3]
        errs_sort = fr.validate_rankings(unsorted, min_items=30)
        self.assertTrue(any("not sorted by viewsPerHour desc" in e for e in errs_sort))

        # viewsPerHour 값이 공식과 다른 경우 검출
        mismatch = json.loads(json.dumps(doc))
        mismatch["regions"]["domestic"]["periods"]["daily"]["items"][0]["viewsPerHour"] = 999_999.0
        errs_mismatch = fr.validate_rankings(mismatch, min_items=30)
        self.assertTrue(any("expected" in e for e in errs_mismatch))


def _entry(anchor_views: int, anchor_seen_at: dt.datetime, last_vph=None, last_hours=None) -> dict:
    return {
        "anchorViews": anchor_views,
        "anchorSeenAt": fr.to_iso_utc(anchor_seen_at),
        "lastDeltaViewsPerHour": last_vph,
        "lastDeltaHours": last_hours,
    }


class HistoryDeltaTest(unittest.TestCase):
    """collector/history.json 기준 관측(anchor) 기반 delta 규칙."""

    def test_no_anchor_saves_current_as_anchor_and_uses_avg(self):
        item = _mk("AAAAAAAAAAA", 1000, 10)
        history = {}
        vph, source, dv, dh, dvph = fr.rising_metrics(item, NOW, history)
        self.assertEqual(source, "avg")
        self.assertIsNone(dv)
        self.assertIsNone(dh)
        self.assertIsNone(dvph)
        self.assertEqual(vph, fr.views_per_hour(1000, NOW - dt.timedelta(hours=10), NOW))
        anchor = history["AAAAAAAAAAA"]
        self.assertEqual(anchor["anchorViews"], 1000)
        self.assertEqual(anchor["anchorSeenAt"], fr.to_iso_utc(NOW))
        self.assertIsNone(anchor["lastDeltaViewsPerHour"])
        self.assertIsNone(anchor["lastDeltaHours"])
        # 30분 뒤 다시 봐도 기준점 유지, 직전 delta 도 없어 avg
        later = NOW + dt.timedelta(minutes=30)
        item2 = _mk("AAAAAAAAAAA", 1100, 10)
        item2["publishedAt"] = fr.to_iso_utc(NOW - dt.timedelta(hours=10))
        vph2, source2, *_ = fr.rising_metrics(item2, later, history)
        self.assertEqual(source2, "avg")
        self.assertEqual(history["AAAAAAAAAAA"]["anchorViews"], 1000)
        self.assertEqual(history["AAAAAAAAAAA"]["anchorSeenAt"], fr.to_iso_utc(NOW))
        # 그 뒤 2시간 경과 시점(기준점 NOW)과 비교: 1,000 → 2,000 이면 시간당 500.0
        item3 = _mk("AAAAAAAAAAA", 2000, 10)
        item3["publishedAt"] = fr.to_iso_utc(NOW - dt.timedelta(hours=10))
        vph3, source3, dv3, dh3, dvph3 = fr.rising_metrics(item3, NOW + dt.timedelta(hours=2), history)
        self.assertEqual(source3, "delta")
        self.assertEqual(dv3, 1000)
        self.assertEqual(dh3, 2.0)
        self.assertEqual(dvph3, 500.0)
        self.assertEqual(history["AAAAAAAAAAA"]["anchorViews"], 2000)
        self.assertEqual(history["AAAAAAAAAAA"]["anchorSeenAt"], fr.to_iso_utc(NOW + dt.timedelta(hours=2)))
        self.assertEqual(history["AAAAAAAAAAA"]["lastDeltaViewsPerHour"], 500.0)
        self.assertEqual(history["AAAAAAAAAAA"]["lastDeltaHours"], 2.0)

    def test_delta_when_interval_at_least_one_hour(self):
        item = _mk("DDDDDDDDDDD", 1500, 10)
        history = {"DDDDDDDDDDD": _entry(1000, NOW - dt.timedelta(hours=2))}
        vph, source, dv, dh, dvph = fr.rising_metrics(item, NOW, history)
        self.assertEqual(source, "delta")
        self.assertEqual(vph, 250.0)
        self.assertEqual(dv, 500)
        self.assertAlmostEqual(dh, 2.0, places=3)
        self.assertEqual(dvph, 250.0)
        # 정확히 1시간 간격도 delta 대상
        history2 = {"DDDDDDDDDDD": _entry(1000, NOW - dt.timedelta(hours=1))}
        vph2, source2, dv2, dh2, dvph2 = fr.rising_metrics(item, NOW, history2)
        self.assertEqual(source2, "delta")
        self.assertEqual(dv2, 500)
        self.assertEqual(dh2, 1.0)
        self.assertEqual(dvph2, 500.0)

    def test_approx_is_never_delta_and_keeps_anchor(self):
        item = _mk("AAAAAAAAAAA", 1500, 10)
        item["viewsApprox"] = True
        history = {"AAAAAAAAAAA": _entry(1000, NOW - dt.timedelta(hours=2))}
        vph, source, dv, dh, dvph = fr.rising_metrics(item, NOW, history)
        self.assertEqual(source, "avg")
        self.assertIsNone(dv)
        self.assertIsNone(dh)
        self.assertIsNone(dvph)
        self.assertEqual(vph, fr.views_per_hour(1500, NOW - dt.timedelta(hours=10), NOW))
        # 근사 관측은 기준점을 덮어쓰지 않는다
        self.assertEqual(history["AAAAAAAAAAA"]["anchorViews"], 1000)
        self.assertEqual(history["AAAAAAAAAAA"]["anchorSeenAt"], fr.to_iso_utc(NOW - dt.timedelta(hours=2)))
        # 다음 정확 관측은 근사 관측 전의 정확 기준점(1,000, 2시간 전)과 비교한다
        exact = _mk("AAAAAAAAAAA", 1600, 10)
        vph2, source2, dv2, dh2, dvph2 = fr.rising_metrics(exact, NOW, history)
        self.assertEqual(source2, "delta")
        self.assertEqual(dv2, 600)
        self.assertEqual(dh2, 2.0)
        self.assertEqual(vph2, 300.0)
        self.assertEqual(history["AAAAAAAAAAA"]["anchorViews"], 1600)
        self.assertEqual(history["AAAAAAAAAAA"]["anchorSeenAt"], fr.to_iso_utc(NOW))
        self.assertEqual(history["AAAAAAAAAAA"]["lastDeltaViewsPerHour"], 300.0)
        self.assertEqual(history["AAAAAAAAAAA"]["lastDeltaHours"], 2.0)

    def test_approx_observation_does_not_create_anchor(self):
        item = _mk("PPPPPPPPPPP", 5000, 10)
        item["viewsApprox"] = True
        history = {}
        vph, source, *_ = fr.rising_metrics(item, NOW, history)
        self.assertEqual(source, "avg")
        self.assertNotIn("PPPPPPPPPPP", history)
        # 이후 정확 관측이 와도 기준점이 없으므로 기준점만 저장하고 avg
        exact = _mk("PPPPPPPPPPP", 5100, 10)
        vph2, source2, *_ = fr.rising_metrics(exact, NOW, history)
        self.assertEqual(source2, "avg")
        self.assertEqual(history["PPPPPPPPPPP"]["anchorViews"], 5100)
        self.assertEqual(history["PPPPPPPPPPP"]["anchorSeenAt"], fr.to_iso_utc(NOW))

    def test_interval_under_one_hour_reuses_last_delta_and_keeps_anchor(self):
        # 기준 관측은 30분 전이지만 직전 측정 delta(시간당 250.0, 2.0시간 간격)를 그대로 사용
        history = {"DDDDDDDDDDD": _entry(1000, NOW - dt.timedelta(minutes=30), 250.0, 2.0)}
        item = _mk("DDDDDDDDDDD", 1100, 10)
        vph, source, dv, dh, dvph = fr.rising_metrics(item, NOW, history)
        self.assertEqual(source, "delta")
        self.assertEqual(vph, 250.0)
        self.assertEqual(dvph, 250.0)
        self.assertEqual(dh, 2.0)
        self.assertEqual(dv, 500)  # round(250.0 * 2.0)
        self.assertEqual(round(dv / dh, 1), dvph)
        # 기준점은 옮기지 않는다
        self.assertEqual(history["DDDDDDDDDDD"]["anchorViews"], 1000)
        self.assertEqual(history["DDDDDDDDDDD"]["anchorSeenAt"], fr.to_iso_utc(NOW - dt.timedelta(minutes=30)))
        self.assertEqual(history["DDDDDDDDDDD"]["lastDeltaViewsPerHour"], 250.0)
        self.assertEqual(history["DDDDDDDDDDD"]["lastDeltaHours"], 2.0)

    def test_interval_under_one_hour_without_previous_delta_uses_avg(self):
        item = _mk("DDDDDDDDDDD", 1100, 10)
        # 직전 delta 없음
        history = {"DDDDDDDDDDD": _entry(1000, NOW - dt.timedelta(minutes=30))}
        vph, source, dv, dh, dvph = fr.rising_metrics(item, NOW, history)
        self.assertEqual(source, "avg")
        self.assertIsNone(dv)
        self.assertEqual(vph, fr.views_per_hour(1100, NOW - dt.timedelta(hours=10), NOW))
        self.assertEqual(history["DDDDDDDDDDD"]["anchorViews"], 1000)
        self.assertEqual(history["DDDDDDDDDDD"]["anchorSeenAt"], fr.to_iso_utc(NOW - dt.timedelta(minutes=30)))
        # lastDeltaHours < 1.0 도 재사용하지 않는다
        history2 = {"DDDDDDDDDDD": _entry(1000, NOW - dt.timedelta(minutes=30), 300.0, 0.5)}
        vph2, source2, *_ = fr.rising_metrics(item, NOW, history2)
        self.assertEqual(source2, "avg")
        self.assertEqual(history2["DDDDDDDDDDD"]["anchorViews"], 1000)

    def test_negative_delta_falls_back_to_avg_without_moving_anchor(self):
        history = {"DDDDDDDDDDD": _entry(1000, NOW - dt.timedelta(hours=2), 250.0, 2.0)}
        item = _mk("DDDDDDDDDDD", 900, 10)
        vph, source, dv, dh, dvph = fr.rising_metrics(item, NOW, history)
        self.assertEqual(source, "avg")
        self.assertIsNone(dv)
        self.assertIsNone(dh)
        self.assertIsNone(dvph)
        self.assertGreater(vph, 0.0)
        self.assertEqual(history["DDDDDDDDDDD"]["anchorViews"], 1000)
        self.assertEqual(history["DDDDDDDDDDD"]["anchorSeenAt"], fr.to_iso_utc(NOW - dt.timedelta(hours=2)))
        self.assertEqual(history["DDDDDDDDDDD"]["lastDeltaViewsPerHour"], 250.0)

    def test_zero_delta_is_valid_delta(self):
        history = {"DDDDDDDDDDD": _entry(1000, NOW - dt.timedelta(hours=1))}
        item = _mk("DDDDDDDDDDD", 1000, 10)
        vph, source, dv, dh, dvph = fr.rising_metrics(item, NOW, history)
        self.assertEqual(source, "delta")
        self.assertEqual(vph, 0.0)
        self.assertEqual(dv, 0)
        self.assertEqual(dh, 1.0)
        self.assertEqual(history["DDDDDDDDDDD"]["anchorViews"], 1000)

    def test_load_and_save_history_roundtrip_and_validation(self):
        import tempfile

        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / "history.json"
            history = {
                "AAAAAAAAAAA": _entry(1200, NOW - dt.timedelta(hours=2), 100.0, 2.0),
                "BBBBBBBBBBB": _entry(300, NOW - dt.timedelta(hours=1)),
            }
            fr.save_history(path, history)
            loaded = fr.load_history(path)
            self.assertEqual(set(loaded), {"AAAAAAAAAAA", "BBBBBBBBBBB"})
            self.assertEqual(loaded["AAAAAAAAAAA"]["anchorViews"], 1200)
            self.assertEqual(loaded["AAAAAAAAAAA"]["lastDeltaViewsPerHour"], 100.0)
            self.assertIsNone(loaded["BBBBBBBBBBB"]["lastDeltaViewsPerHour"])
            self.assertIsNone(loaded["BBBBBBBBBBB"]["lastDeltaHours"])
            # 깨진 파일 / 잘못된 항목은 무시
            path.write_text("{broken", encoding="utf-8")
            self.assertEqual(fr.load_history(path), {})
            path.write_text(json.dumps({
                "AAAAAAAAAAA": {"anchorViews": 100, "anchorSeenAt": fr.to_iso_utc(NOW)},
                "BAD00000000": {"anchorViews": "x", "anchorSeenAt": fr.to_iso_utc(NOW)},
                "BAD00000001": {"anchorViews": 100, "anchorSeenAt": "not-a-date"},
            }), encoding="utf-8")
            loaded2 = fr.load_history(path)
            self.assertEqual(set(loaded2), {"AAAAAAAAAAA"})
            self.assertIsNone(loaded2["AAAAAAAAAAA"]["lastDeltaViewsPerHour"])
        self.assertEqual(fr.load_history(None), {})
        self.assertEqual(fr.load_history(Path("/nonexistent/history.json")), {})

    def test_build_rankings_uses_history_and_saves_out_of_ranking_candidates(self):
        # 국내 200개(일반 130 + 쇼츠 70), 국외 2개. top_per_type=10 이면 대부분 순위 밖 후보.
        domestic_items = []
        for i in range(130):
            domestic_items.append(_mk(f"DR{i:09d}", 100_000 + i, 2))
        for i in range(70):
            domestic_items.append(_mk(f"DS{i:09d}", 90_000 + i, 2, is_short=True))
        # 근사 조회수 후보도 섞어 둔다
        approx = _mk("AP000000000", 500_000, 2)
        approx["viewsApprox"] = True
        domestic_items.append(approx)
        results = {
            "domestic": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                          "items": domestic_items}],
            "global": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                        "items": [_mk("GGGGGGGGGGG", 10_000, 3), _mk("GS000000000", 9_000, 3, is_short=True)]}],
        }
        history = {}
        doc = fr.build_rankings(results, NOW, top_per_type=10, history=history)
        self.assertEqual(fr.validate_rankings(doc, min_items=1), [])
        selected = set()
        for region in ("domestic", "global"):
            for period in ("daily", "weekly", "monthly"):
                selected.update(x["videoId"] for x in doc["regions"][region]["periods"][period]["items"])
        out_of_ranking = "DR000000100"   # 일반 130개 중 하위권 → 상위 10 밖
        self.assertNotIn(out_of_ranking, selected)
        self.assertIn(out_of_ranking, history)
        self.assertEqual(history[out_of_ranking]["anchorViews"], 100_100)
        self.assertEqual(history[out_of_ranking]["anchorSeenAt"], fr.to_iso_utc(NOW))
        self.assertIsNone(history[out_of_ranking]["lastDeltaViewsPerHour"])
        self.assertIsNone(history[out_of_ranking]["lastDeltaHours"])
        # 모든 순위 밖 정확 조회수 후보가 히스토리에 저장된다
        self.assertIn("DR000000000", history)
        self.assertIn("DS000000069", history)
        self.assertIn("GGGGGGGGGGG", history)
        self.assertEqual(len(history), 202)  # 국내 정확 200 + 국외 2 (근사 1개 제외)
        # 근사 조회수는 히스토리에 anchor 를 만들지 않는다
        self.assertNotIn("AP000000000", history)
        # 첫 실행은 전부 avg (delta 0개)
        for region in ("domestic", "global"):
            for period in fr.PERIOD_HOURS:
                for it in doc["regions"][region]["periods"][period]["items"]:
                    self.assertEqual(it["viewsPerHourSource"], "avg")
                    self.assertIsNone(it["deltaViews"])
        # 근사 항목은 항상 avg
        approx_items = [x for x in doc["regions"]["domestic"]["periods"]["daily"]["items"]
                        if x["videoId"] == "AP000000000"]
        self.assertEqual(len(approx_items), 1)
        self.assertTrue(approx_items[0]["viewsApprox"])
        self.assertEqual(approx_items[0]["viewsPerHourSource"], "avg")

        # 2시간 뒤 같은 후보들로 다시 만들면(순위 밖 후보 포함) 직전 기준점과 비교해 delta 계산
        later = NOW + dt.timedelta(hours=2)
        later_domestic = []
        for i in range(130):
            vid = f"DR{i:09d}"
            jump = 500_000 if i == 100 else 2000   # DR000000100 은 급상승
            it = _mk(vid, 100_000 + i + jump, 4)
            it["publishedAt"] = fr.to_iso_utc(NOW - dt.timedelta(hours=2))
            later_domestic.append(it)
        for i in range(70):
            vid = f"DS{i:09d}"
            it = _mk(vid, 90_000 + i + 2000, 4, is_short=True)
            it["publishedAt"] = fr.to_iso_utc(NOW - dt.timedelta(hours=2))
            later_domestic.append(it)
        approx2 = _mk("AP000000000", 600_000, 4)
        approx2["viewsApprox"] = True
        approx2["publishedAt"] = fr.to_iso_utc(NOW - dt.timedelta(hours=2))
        later_domestic.append(approx2)
        results2 = {
            "domestic": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                          "items": later_domestic}],
            "global": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                        "items": [_mk("GGGGGGGGGGG", 11_000, 5)]}],
        }
        doc2 = fr.build_rankings(results2, later, top_per_type=10, history=history)
        self.assertEqual(fr.validate_rankings(doc2, min_items=1), [])
        items2 = doc2["regions"]["domestic"]["periods"]["weekly"]["items"]
        by_id = {x["videoId"]: x for x in items2}
        # 순위 밖이었던 후보도 이번엔 delta 로 계산된다 (기준점 100,100 → 600,100, 2시간 = 250,000.0)
        self.assertEqual(by_id[out_of_ranking]["viewsPerHourSource"], "delta")
        self.assertEqual(by_id[out_of_ranking]["deltaViews"], 500_000)
        self.assertEqual(by_id[out_of_ranking]["deltaHours"], 2.0)
        self.assertEqual(by_id[out_of_ranking]["viewsPerHour"], 250_000.0)
        # 근사 항목은 계속 avg, anchor 없음
        self.assertEqual(by_id["AP000000000"]["viewsPerHourSource"], "avg")
        self.assertNotIn("AP000000000", history)
        self.assertEqual(history[out_of_ranking]["anchorViews"], 600_100)
        self.assertEqual(history[out_of_ranking]["lastDeltaViewsPerHour"], 250_000.0)
        self.assertEqual(history[out_of_ranking]["lastDeltaHours"], 2.0)

    def test_history_prunes_entries_older_than_35_days(self):
        history = {
            "OLD00000000": _entry(100, NOW - dt.timedelta(days=36)),
            "EDGE0000000": _entry(100, NOW - dt.timedelta(days=35)),
            "RECENT00000": _entry(100, NOW - dt.timedelta(days=34)),
        }
        removed = fr.prune_history(history, NOW, max_age_days=fr.HISTORY_MAX_AGE_DAYS)
        self.assertEqual(removed, 1)
        self.assertNotIn("OLD00000000", history)
        self.assertIn("EDGE0000000", history)
        self.assertIn("RECENT00000", history)

        # build_rankings 실행 중에도 35일 초과 항목이 정리된다
        results = {
            "domestic": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                          "items": [_mk("NNNNNNNNNNN", 1000, 1)]}],
            "global": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                        "items": [_mk("GGGGGGGGGGG", 1000, 1)]}],
        }
        updated = {
            "OLD00000000": _entry(100, NOW - dt.timedelta(days=36)),
            "RECENT00000": _entry(100, NOW - dt.timedelta(days=34)),
        }
        fr.build_rankings(results, NOW, top_per_type=10, history=updated)
        self.assertNotIn("OLD00000000", updated)
        self.assertIn("RECENT00000", updated)
        self.assertIn("NNNNNNNNNNN", updated)

    def test_validate_rejects_approx_with_delta_and_short_delta_hours(self):
        history = {"DDDDDDDDDDD": _entry(1000, NOW - dt.timedelta(hours=2))}
        results = {
            "domestic": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                          "items": [_mk("DDDDDDDDDDD", 20_000, 10)]}],
            "global": [{"channelId": "UC1234567890", "name": "테스트", "category": "테스트",
                        "items": [_mk("GGGGGGGGGGG", 10_000, 3)]}],
        }
        doc = fr.build_rankings(results, NOW, top_per_type=10, history=history)
        self.assertEqual(fr.validate_rankings(doc, min_items=1), [])
        delta_item = doc["regions"]["domestic"]["periods"]["daily"]["items"][0]
        self.assertEqual(delta_item["viewsPerHourSource"], "delta")
        self.assertEqual(delta_item["deltaHours"], 2.0)
        self.assertEqual(delta_item["viewsPerHour"], 9500.0)

        bad_dv = json.loads(json.dumps(doc))
        bad_dv["regions"]["domestic"]["periods"]["daily"]["items"][0]["deltaViews"] = 1
        self.assertTrue(any("deltaViewsPerHour" in e for e in fr.validate_rankings(bad_dv, min_items=1)))

        approx_delta = json.loads(json.dumps(doc))
        approx_delta["regions"]["domestic"]["periods"]["daily"]["items"][0]["viewsApprox"] = True
        errs = fr.validate_rankings(approx_delta, min_items=1)
        self.assertTrue(any("viewsApprox" in e for e in errs), errs)

        short_dh = json.loads(json.dumps(doc))
        item = short_dh["regions"]["domestic"]["periods"]["daily"]["items"][0]
        item["deltaHours"] = 0.5
        item["deltaViews"] = 4750
        item["deltaViewsPerHour"] = 9500.0
        item["viewsPerHour"] = 9500.0
        self.assertTrue(any("deltaHours" in e for e in fr.validate_rankings(short_dh, min_items=1)))

        bad_src = json.loads(json.dumps(doc))
        bad_src["regions"]["domestic"]["periods"]["daily"]["items"][0]["viewsPerHourSource"] = "weird"
        self.assertTrue(any("viewsPerHourSource" in e for e in fr.validate_rankings(bad_src, min_items=1)))

        avg_with_delta = json.loads(json.dumps(doc))
        g = avg_with_delta["regions"]["global"]["periods"]["daily"]["items"][0]
        g["deltaViews"] = 10
        self.assertTrue(any("avg item has delta fields" in e for e in fr.validate_rankings(avg_with_delta, min_items=1)))

        missing_source = json.loads(json.dumps(doc))
        del missing_source["regions"]["domestic"]["periods"]["daily"]["items"][0]["viewsPerHourSource"]
        self.assertTrue(any("viewsPerHourSource" in e for e in fr.validate_rankings(missing_source, min_items=1)))


class ChannelsConfigTest(unittest.TestCase):
    """collector/channels.json 국내 채널이 음악에 쏠리지 않고 장르별로 균형 잡혔는지."""

    def test_domestic_channels_balanced(self):
        doc = json.loads((HERE / "channels.json").read_text(encoding="utf-8"))
        domestic = doc["domestic"]
        self.assertGreaterEqual(len(domestic), 110)
        ids = [c["id"] for c in domestic]
        self.assertEqual(len(ids), len(set(ids)))
        cats = Counter(c["category"] for c in domestic)
        # 음악(아이돌 뮤비) 비중은 15% 이하로 제한
        self.assertLessEqual(cats["음악"] / len(domestic), 0.15, f"music channels: {cats['음악']}/{len(domestic)}")
        for cat in ("음악", "예능·토크", "이슈·정보", "먹방·일상", "게임", "스포츠·기타", "여행"):
            self.assertIn(cat, cats)
        for cat in ("예능·토크", "이슈·정보", "먹방·일상", "게임", "스포츠·기타"):
            self.assertGreaterEqual(cats[cat], 10, f"{cat}: {cats[cat]}")
        # v0.4.0: 여행 카테고리 분리 (기존 먹방·일상에서 이동 + 여행 인기 채널 추가)
        self.assertGreaterEqual(cats["여행"], 2, f"여행: {cats['여행']}")
        travel_names = {c["name"] for c in domestic if c["category"] == "여행"}
        self.assertIn("곽튜브", travel_names)
        self.assertIn("원지의하루", travel_names)
        self.assertIn("빠니보틀 Pani Bottle", travel_names)
        # 국내/국외 채널 ID 중복 없음
        global_ids = {c["id"] for c in doc["global"]}
        self.assertFalse(set(ids) & global_ids)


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
                # 기본 정렬: 급상승순(viewsPerHour 내림차순)
                items = doc["regions"][region]["periods"][period]["items"]
                vphs = [x["viewsPerHour"] for x in items]
                self.assertEqual(vphs, sorted(vphs, reverse=True), f"{region}.{period} viewsPerHour sort")
                self.assertTrue(all(v > 0 for v in vphs), f"{region}.{period} viewsPerHour > 0")
        self.assertTrue((ROOT / "public" / "rankings.json").exists())

    def test_domestic_music_share_is_moderate(self):
        """국내 랭킹이 음악(아이돌 뮤비)에 과도하게 쏠리지 않았는지."""
        path = ROOT / "app" / "src" / "main" / "assets" / "rankings.json"
        doc = json.loads(path.read_text(encoding="utf-8"))
        for period in ("weekly", "monthly"):
            items = doc["regions"]["domestic"]["periods"][period]["items"]
            music = sum(1 for x in items if x["category"] == "음악")
            self.assertLessEqual(music / len(items), 0.4, f"domestic.{period} music items {music}/{len(items)}")
        # 국내 상위권에 여러 카테고리가 고르게 보이는지
        weekly = doc["regions"]["domestic"]["periods"]["weekly"]["items"]
        cats = {x["category"] for x in weekly}
        self.assertGreaterEqual(len(cats), 4, f"domestic.weekly categories: {sorted(cats)}")


if __name__ == "__main__":
    unittest.main(verbosity=2)
