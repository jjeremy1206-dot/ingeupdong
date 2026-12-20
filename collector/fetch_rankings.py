#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
인급동(Ingeupdong) 랭킹 데이터 수집기
====================================

유료 YouTube Data API 키 없이, YouTube 가 공개하는
  - 채널 RSS 피드  (https://www.youtube.com/feeds/videos.xml?channel_id=...)
  - 채널 동영상 탭 (https://www.youtube.com/channel/<id>/videos)
만을 사용해 실제 조회수·업로드 시각·길이·쇼츠 여부를 수집하고,
국내/국외 × 일간/주간/월간 랭킹 JSON 을 만든다.

산출물:
  app/src/main/assets/rankings.json   (앱 번들 내장용)
  public/rankings.json                (GitHub Pages 등 원격 피드 배포용)

사용 예:
  python3 collector/fetch_rankings.py
  python3 collector/fetch_rankings.py --workers 8 --cache-dir /tmp/yd_cache
  python3 collector/fetch_rankings.py --now 2026-12-20T08:00:00+00:00
"""
from __future__ import annotations

import argparse
import concurrent.futures as cf
import datetime as dt
import hashlib
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_CHANNELS = Path(__file__).resolve().parent / "channels.json"

UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
)

SCHEMA_VERSION = 1
SOURCE_URL = "https://www.youtube.com"
REMOTE_FEED_HINT = "https://jjeremy1206-dot.github.io/ingeupdong/rankings.json"

# 기간 정의(시간). brief: 일간 = 최근 1~2일, 주간 = 최근 7일, 월간 = 최근 30일
PERIOD_HOURS = {
    "daily": 48,          # 최근 2일
    "weekly": 24 * 7,     # 최근 7일
    "monthly": 24 * 30,   # 최근 30일
}
PERIOD_LABELS = {"daily": "일간", "weekly": "주간", "monthly": "월간"}
REGION_LABELS = {"domestic": "국내", "global": "국외"}

# 랭킹 리스트 크기: 영상 유형별 상위 N 개를 합쳐 조회수 순으로 정렬
TOP_PER_TYPE = 60

# 직전 수집본 대비 증가량(delta)으로 시간당 속도를 계산하기 위한 최소 경과 시간(시간).
# 두 수집본 간격이 이보다 짧으면 증가량이 흔들리기 쉬워 평균 속도로 폴백한다.
DELTA_MIN_HOURS = 0.25

# ---------------------------------------------------------------------------
# 파싱 유틸 (단위 테스트 대상)
# ---------------------------------------------------------------------------

_NUM_UNITS = {
    "k": 1_000,
    "thousand": 1_000,
    "천": 1_000,
    "m": 1_000_000,
    "mn": 1_000_000,
    "million": 1_000_000,
    "백만": 1_000_000,
    "만": 10_000,
    "b": 1_000_000_000,
    "billion": 1_000_000_000,
    "억": 100_000_000,
}


def parse_count_text(text: Optional[str]) -> Optional[int]:
    """'55M', '1.2K', '184만회', '55 million views', '1,234' 같은 표기를 정수로 변환."""
    if not text:
        return None
    s = text.strip().replace(",", "")
    m = re.search(r"([\d]+(?:\.[\d]+)?)\s*(billion|million|thousand|[kmbKMB]|억|만|천|백만)?", s)
    if not m:
        return None
    try:
        num = float(m.group(1))
    except ValueError:
        return None
    unit = (m.group(2) or "").lower()
    mult = _NUM_UNITS.get(unit, 1)
    return int(round(num * mult))


def parse_duration_text(text: Optional[str]) -> Optional[int]:
    """'3:20' -> 200, '1:02:03' -> 3723. 길이 배지가 아니면 None."""
    if not text:
        return None
    t = text.strip()
    if not re.fullmatch(r"\d{1,2}(?::\d{2}){1,2}", t):
        return None
    parts = [int(p) for p in t.split(":")]
    if len(parts) == 2:
        return parts[0] * 60 + parts[1]
    if len(parts) == 3:
        return parts[0] * 3600 + parts[1] * 60 + parts[2]
    return None


def format_duration(seconds: Optional[int]) -> Optional[str]:
    if seconds is None:
        return None
    seconds = int(seconds)
    h, rem = divmod(seconds, 3600)
    m, s = divmod(rem, 60)
    if h:
        return f"{h}:{m:02d}:{s:02d}"
    return f"{m}:{s:02d}"


# 채널 동영상 탭은 '3 days ago', '1 month ago' 같은 반올림 표시만 준다.
# '1 month ago' 는 실제 30~59일 전일 수 있어, 30일(월간) 창에 잘못 들어오지 않도록
# 보수적으로 45일로 계산한다. (년 단위도 동일하게 400일)
_REL_UNITS = [
    (r"years?|년", 400 * 24 * 3600),
    (r"months?|개월", 45 * 24 * 3600),
    (r"weeks?|주", 7 * 24 * 3600),
    (r"days?|일", 24 * 3600),
    (r"hours?|hrs?|시간", 3600),
    (r"minutes?|mins?|분", 60),
    (r"seconds?|secs?|초", 1),
]


def parse_relative_time(text: Optional[str], now: dt.datetime) -> Optional[dt.datetime]:
    """'3 days ago', 'Streamed 2 days ago', 'Premiered 1 day ago', '12 hours ago', '3일 전' -> datetime."""
    if not text:
        return None
    s = text.strip().lower()
    s = re.sub(r"^(streamed|premiered|started streaming)\s+", "", s)
    s = s.replace("스트리밍", "").replace("프리미어", "").strip()
    if "just now" in s or "방금" in s:
        return now
    m = re.search(r"(\d+(?:\.\d+)?)\s*([a-z가-힣]+)", s)
    if not m:
        return None
    num = float(m.group(1))
    unit_word = m.group(2)
    for pattern, secs in _REL_UNITS:
        if re.match(pattern, unit_word):
            return now - dt.timedelta(seconds=num * secs)
    return None


def _nested_find_all(obj: Any, key: str, out: List[Any]) -> None:
    if isinstance(obj, dict):
        for k, v in obj.items():
            if k == key:
                out.append(v)
            _nested_find_all(v, key, out)
    elif isinstance(obj, list):
        for v in obj:
            _nested_find_all(v, key, out)


def extract_yt_initial_data(html: str) -> Optional[dict]:
    m = re.search(r"var ytInitialData\s*=\s*(\{.*?\});</script>", html, re.S)
    if not m:
        m = re.search(r'ytInitialData"\]\s*=\s*(\{.*?\});', html, re.S)
    if not m:
        return None
    try:
        return json.loads(m.group(1))
    except json.JSONDecodeError:
        return None


def parse_feed_title(xml_bytes: bytes) -> str:
    try:
        root = ET.fromstring(xml_bytes)
        ns = {"a": "http://www.w3.org/2005/Atom"}
        return (root.findtext("a:title", default="", namespaces=ns) or "").strip()
    except ET.ParseError:
        return ""


def parse_rss(xml_bytes: bytes, channel_fallback: str = "") -> List[Dict[str, Any]]:
    """채널 RSS(Atom)에서 최근 업로드(최대 15개)를 추출한다."""
    ns = {
        "a": "http://www.w3.org/2005/Atom",
        "yt": "http://www.youtube.com/xml/schemas/2015",
        "media": "http://search.yahoo.com/mrss/",
    }
    root = ET.fromstring(xml_bytes)
    feed_title = (root.findtext("a:title", default="", namespaces=ns) or "").strip()
    entries: List[Dict[str, Any]] = []
    for e in root.findall("a:entry", ns):
        vid = (e.findtext("yt:videoId", default="", namespaces=ns) or "").strip()
        if not vid:
            continue
        title = (e.findtext("a:title", default="", namespaces=ns) or "").strip()
        link_el = e.find("a:link[@rel='alternate']", ns)
        href = link_el.get("href", "") if link_el is not None else ""
        published = (e.findtext("a:published", default="", namespaces=ns) or "").strip()
        author = (e.findtext("a:author/a:name", default="", namespaces=ns) or "").strip()
        stats_el = e.find("media:group/media:community/media:statistics", ns)
        views_attr = stats_el.get("views") if stats_el is not None else None
        thumb_el = e.find("media:group/media:thumbnail", ns)
        thumb = thumb_el.get("url") if thumb_el is not None else None
        is_short = "/shorts/" in href
        if not href:
            href = (
                f"https://www.youtube.com/shorts/{vid}"
                if is_short
                else f"https://www.youtube.com/watch?v={vid}"
            )
        entries.append(
            {
                "videoId": vid,
                "title": title,
                "channelName": feed_title or author or channel_fallback,
                "url": href,
                "publishedAt": published,
                "views": int(views_attr) if views_attr and views_attr.isdigit() else None,
                "isShort": is_short,
                "thumbnailUrl": thumb or f"https://i.ytimg.com/vi/{vid}/hqdefault.jpg",
            }
        )
    return entries


def parse_videos_page(html: str, now: dt.datetime) -> List[Dict[str, Any]]:
    """채널 /videos 탭의 ytInitialData 에서 lockupViewModel 목록(최대 30개)을 추출한다."""
    data = extract_yt_initial_data(html)
    if not data:
        return []
    lockups: List[Any] = []
    _nested_find_all(data, "lockupViewModel", lockups)
    out: List[Dict[str, Any]] = []
    for lk in lockups:
        if not isinstance(lk, dict):
            continue
        vid = lk.get("contentId")
        if not vid:
            continue
        ctype = lk.get("contentType")
        if ctype and ctype not in ("LOCKUP_CONTENT_TYPE_VIDEO",):
            continue
        meta = (lk.get("metadata") or {}).get("lockupMetadataViewModel") or {}
        title = ((meta.get("title") or {}).get("content") or "").strip()
        rows = (((meta.get("metadata") or {}).get("contentMetadataViewModel") or {}).get("metadataRows")) or []
        views: Optional[int] = None
        published: Optional[dt.datetime] = None
        for row in rows:
            for part in row.get("metadataParts") or []:
                content = ((part.get("text") or {}).get("content") or "").strip()
                label = (part.get("accessibilityLabel") or "").strip()
                if views is None and ("view" in label.lower() or "조회수" in label):
                    views = parse_count_text(label) or parse_count_text(content)
                elif published is None:
                    published = parse_relative_time(label or content, now)
                elif views is None:
                    views = parse_count_text(label or content)
        duration: Optional[int] = None
        try:
            overlays = lk["contentImage"]["thumbnailViewModel"].get("overlays") or []
            for ov in overlays:
                bottom = ov.get("thumbnailBottomOverlayViewModel") or {}
                for badge in bottom.get("badges") or []:
                    tb = badge.get("thumbnailBadgeViewModel") or {}
                    d = parse_duration_text(tb.get("text"))
                    if d is not None:
                        duration = d
                        break
                if duration is not None:
                    break
        except (KeyError, TypeError):
            pass
        out.append(
            {
                "videoId": vid,
                "title": title,
                "views": views,
                "publishedAt": published.isoformat() if published else None,
                "durationSeconds": duration,
                "isShort": False,
            }
        )
    return out


# ---------------------------------------------------------------------------
# HTTP
# ---------------------------------------------------------------------------

def _cache_path(cache_dir: Optional[str], url: str) -> Optional[Path]:
    if not cache_dir:
        return None
    h = hashlib.sha1(url.encode("utf-8")).hexdigest()
    return Path(cache_dir) / h[:2] / f"{h}.bin"


def http_get(
    url: str,
    cache_dir: Optional[str] = None,
    tries: int = 3,
    timeout: int = 30,
    accept_language: str = "en-US,en;q=0.9,ko;q=0.8",
) -> Optional[bytes]:
    cp = _cache_path(cache_dir, url)
    if cp and cp.exists():
        try:
            return cp.read_bytes()
        except OSError:
            pass
    last_err: Optional[Exception] = None
    for i in range(tries):
        try:
            req = urllib.request.Request(
                url,
                headers={
                    "User-Agent": UA,
                    "Accept-Language": accept_language,
                },
            )
            with urllib.request.urlopen(req, timeout=timeout) as r:
                data = r.read()
            if cp:
                cp.parent.mkdir(parents=True, exist_ok=True)
                cp.write_bytes(data)
            return data
        except urllib.error.HTTPError as e:
            if e.code in (404, 410):
                return None
            last_err = e
        except Exception as e:  # noqa: BLE001
            last_err = e
        time.sleep(1.2 * (i + 1))
    if os.environ.get("INGEUP_DEBUG"):
        print(f"[warn] {url}: {last_err}", file=sys.stderr)
    return None


def fetch_channel(channel: Dict[str, Any], now: dt.datetime, cache_dir: Optional[str]) -> Dict[str, Any]:
    cid = channel["id"]
    # 국내 채널은 hl=ko&gl=KR 로 요청해야 영상 제목이 원문(한국어) 그대로 온다.
    # (hl=en 으로 요청하면 YouTube 가 한국어 제목을 영어로 자동 번역해 보여 준다.)
    lang = channel.get("lang", "en")
    page_params = "hl=ko&gl=KR" if lang == "ko" else "hl=en&gl=US"
    rss_url = f"https://www.youtube.com/feeds/videos.xml?channel_id={urllib.parse.quote(cid)}"
    videos_url = f"https://www.youtube.com/channel/{urllib.parse.quote(cid)}/videos?{page_params}"

    accept_lang = "ko-KR,ko;q=0.9,en;q=0.5" if lang == "ko" else "en-US,en;q=0.9"
    rss_raw = http_get(rss_url, cache_dir, accept_language=accept_lang)
    page_raw = http_get(videos_url, cache_dir, accept_language=accept_lang) if rss_raw is not None else None

    rss_entries: List[Dict[str, Any]] = []
    page_entries: List[Dict[str, Any]] = []
    feed_title = ""
    if rss_raw:
        try:
            rss_entries = parse_rss(rss_raw, channel.get("name", ""))
            feed_title = parse_feed_title(rss_raw)
        except ET.ParseError:
            rss_entries = []
    if page_raw:
        try:
            page_entries = parse_videos_page(page_raw.decode("utf-8", "ignore"), now)
        except Exception:  # noqa: BLE001
            page_entries = []

    ch_name = feed_title or channel.get("name") or ""
    dur_map = {e["videoId"]: e.get("durationSeconds") for e in page_entries if e.get("durationSeconds") is not None}
    views_map = {e["videoId"]: e.get("views") for e in page_entries if e.get("views") is not None}
    pub_map = {e["videoId"]: e.get("publishedAt") for e in page_entries if e.get("publishedAt")}

    items: List[Dict[str, Any]] = []
    seen = set()
    for e in rss_entries:
        vid = e["videoId"]
        if vid in seen:
            continue
        seen.add(vid)
        views = e.get("views")
        if views is None:
            views = views_map.get(vid)
        if views is None:
            continue
        pub = e.get("publishedAt") or pub_map.get(vid)
        if not pub:
            continue
        items.append(
            {
                "videoId": vid,
                "title": e["title"],
                "channelId": cid,
                "channelName": ch_name,
                "category": channel.get("category", ""),
                "views": int(views),
                "publishedAt": pub,
                "durationSeconds": None if e["isShort"] else dur_map.get(vid),
                "isShort": bool(e["isShort"]),
                "thumbnailUrl": f"https://i.ytimg.com/vi/{vid}/hqdefault.jpg",
                "url": e["url"],
                "viewsApprox": False,
            }
        )

    # RSS 에 없는(더 오래된) 채널 동영상 탭 항목 보강 — 조회수·시각은 YouTube 표시값 기반 근사치
    for e in page_entries:
        vid = e["videoId"]
        if vid in seen:
            continue
        if e.get("views") is None or not e.get("publishedAt"):
            continue
        seen.add(vid)
        items.append(
            {
                "videoId": vid,
                "title": e["title"],
                "channelId": cid,
                "channelName": ch_name,
                "category": channel.get("category", ""),
                "views": int(e["views"]),
                "publishedAt": e["publishedAt"],
                "durationSeconds": e.get("durationSeconds"),
                "isShort": False,
                "thumbnailUrl": f"https://i.ytimg.com/vi/{vid}/hqdefault.jpg",
                "url": f"https://www.youtube.com/watch?v={vid}",
                "viewsApprox": True,
            }
        )

    return {
        "channelId": cid,
        "name": ch_name,
        "category": channel.get("category", ""),
        "ok": bool(rss_entries or page_entries),
        "rssCount": len(rss_entries),
        "pageCount": len(page_entries),
        "items": items,
    }


# ---------------------------------------------------------------------------
# 랭킹 생성 / 검증
# ---------------------------------------------------------------------------

def parse_iso(ts: str) -> dt.datetime:
    if ts.endswith("Z"):
        ts = ts[:-1] + "+00:00"
    d = dt.datetime.fromisoformat(ts)
    if d.tzinfo is None:
        d = d.replace(tzinfo=dt.timezone.utc)
    return d.astimezone(dt.timezone.utc)


def to_iso_utc(ts: dt.datetime) -> str:
    return ts.astimezone(dt.timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")


def views_per_hour(views: int, published_at: dt.datetime, now: dt.datetime) -> float:
    """시간당 조회수 증가 속도(급상승 지표): views / max(경과시간 + 2.0, 2.0), 소수 첫째 자리 반올림.

    갓 올라온 영상의 분모가 0에 가까워 과도하게 커지지 않도록 최소 2시간을 더한다.
    직전 수집본이 없는 신규 영상·초기 실행의 폴백 계산이다.
    """
    age_hours = (now - published_at).total_seconds() / 3600.0
    return round(int(views) / max(age_hours + 2.0, 2.0), 1)


def load_previous_snapshot(path: Optional[Path]) -> Tuple[Optional[dt.datetime], Dict[str, int]]:
    """직전 수집본(rankings.json)에서 updatedAt 과 모든 영상의 (videoId → views) 를 읽는다.

    파일이 없거나 깨져 있으면 (None, {}) → 초기 실행으로 보고 전부 평균 속도로 계산한다.
    """
    if path is None:
        return None, {}
    try:
        doc = json.loads(Path(path).read_text(encoding="utf-8"))
        prev_updated = parse_iso(doc["updatedAt"])
    except Exception:  # noqa: BLE001
        return None, {}
    prev_views: Dict[str, int] = {}
    regions = doc.get("regions")
    if isinstance(regions, dict):
        for region in regions.values():
            if not isinstance(region, dict):
                continue
            for period in (region.get("periods") or {}).values():
                if not isinstance(period, dict):
                    continue
                for it in period.get("items") or []:
                    if not isinstance(it, dict):
                        continue
                    vid = it.get("videoId")
                    views = it.get("views")
                    if (
                        isinstance(vid, str)
                        and vid
                        and isinstance(views, int)
                        and not isinstance(views, bool)
                        and views >= 0
                    ):
                        prev_views[vid] = max(prev_views.get(vid, -1), views)
    return prev_updated, prev_views


def rising_metrics(
    item: Dict[str, Any],
    now: dt.datetime,
    prev_updated_at: Optional[dt.datetime] = None,
    prev_views: Optional[Dict[str, int]] = None,
) -> Tuple[float, str, Optional[int], Optional[float], Optional[float]]:
    """영상의 급상승 지표를 계산한다.

    반환: (viewsPerHour, viewsPerHourSource, deltaViews, deltaHours, deltaViewsPerHour)

    - 직전 스냅샷에 있고 경과 시간(deltaHours) >= DELTA_MIN_HOURS 이며 views >= prevViews 이면
      실제 증가량 기반 속도: deltaViewsPerHour = round((views - prevViews) / deltaHours, 1), source = "delta"
    - 스냅샷에 없는 신규 영상·초기 실행·너무 짧은 간격·조회수 감소(보정) 시에는
      평균 속도 views / max(ageHours + 2.0, 2.0), source = "avg"
    """
    views = int(item["views"])
    vid = item.get("videoId")
    if prev_updated_at is not None and prev_views and vid in prev_views:
        prev = int(prev_views[vid])
        delta_hours = (now - prev_updated_at).total_seconds() / 3600.0
        if delta_hours >= DELTA_MIN_HOURS and views >= prev:
            # 저장하는 deltaHours(소수 넷째 자리)와 deltaViewsPerHour 가 서로 정확히 맞도록
            # 반올림한 deltaHours 로 속도를 계산한다.
            delta_hours = round(delta_hours, 4)
            delta_views = views - prev
            delta_vph = round(delta_views / delta_hours, 1)
            return delta_vph, "delta", delta_views, delta_hours, delta_vph
    pub = parse_iso(item["publishedAt"])
    return views_per_hour(views, pub, now), "avg", None, None, None


def select_period(
    all_items: Iterable[Dict[str, Any]],
    now: dt.datetime,
    hours: int,
    top_per_type: int = TOP_PER_TYPE,
    prev_updated_at: Optional[dt.datetime] = None,
    prev_views: Optional[Dict[str, int]] = None,
) -> List[Dict[str, Any]]:
    """기간 창 안의 영상 중 일반/쇼츠 각각 급상승순(시간당 조회수) 상위 N개를 뽑아 합친다.

    직전 수집본(prev_updated_at, prev_views)이 주어지면 실제 증가량 기반 속도를 우선 사용한다.
    """
    window_start = now - dt.timedelta(hours=hours)
    future_limit = now + dt.timedelta(hours=2)
    in_window: List[Tuple[Dict[str, Any], Tuple[float, str, Optional[int], Optional[float], Optional[float]]]] = []
    for it in all_items:
        try:
            pub = parse_iso(it["publishedAt"])
        except Exception:  # noqa: BLE001
            continue
        if window_start <= pub <= future_limit:
            in_window.append((it, rising_metrics(it, now, prev_updated_at, prev_views)))
    in_window.sort(key=lambda pair: (-pair[1][0], -int(pair[0]["views"]), pair[0]["videoId"]))

    def pick(is_short: bool):
        seen = set()
        out = []
        for it, metrics in in_window:
            if bool(it.get("isShort")) != is_short or it["videoId"] in seen:
                continue
            seen.add(it["videoId"])
            out.append((it, metrics))
            if len(out) >= top_per_type:
                break
        return out

    merged = pick(False) + pick(True)
    merged.sort(key=lambda pair: (-pair[1][0], -int(pair[0]["views"]), pair[0]["videoId"]))
    # 리스트용 필드 정리 및 순위 부여 (기본 정렬: 급상승순 = viewsPerHour 내림차순)
    out = []
    for i, (it, metrics) in enumerate(merged, start=1):
        vph, source, delta_views, delta_hours, delta_vph = metrics
        out.append(
            {
                "rank": i,
                "videoId": it["videoId"],
                "title": it["title"],
                "channelId": it["channelId"],
                "channelName": it["channelName"],
                "category": it.get("category", ""),
                "views": int(it["views"]),
                "viewsPerHour": vph,
                "viewsPerHourSource": source,
                "deltaViews": delta_views,
                "deltaHours": delta_hours,
                "deltaViewsPerHour": delta_vph,
                "viewsApprox": bool(it.get("viewsApprox", False)),
                "publishedAt": to_iso_utc(parse_iso(it["publishedAt"])),
                "durationSeconds": it.get("durationSeconds"),
                "durationText": format_duration(it.get("durationSeconds")) if not it.get("isShort") else None,
                "isShort": bool(it.get("isShort")),
                "thumbnailUrl": it.get("thumbnailUrl") or f"https://i.ytimg.com/vi/{it['videoId']}/hqdefault.jpg",
                "url": it.get("url")
                or (
                    f"https://www.youtube.com/shorts/{it['videoId']}"
                    if it.get("isShort")
                    else f"https://www.youtube.com/watch?v={it['videoId']}"
                ),
            }
        )
    return out


def build_rankings(
    region_results: Dict[str, List[Dict[str, Any]]],
    now: dt.datetime,
    top_per_type: int = TOP_PER_TYPE,
    prev_updated_at: Optional[dt.datetime] = None,
    prev_views: Optional[Dict[str, int]] = None,
) -> Dict[str, Any]:
    regions: Dict[str, Any] = {}
    for region, results in region_results.items():
        all_items: List[Dict[str, Any]] = []
        for r in results:
            all_items.extend(r["items"])
        regions[region] = {
            "label": REGION_LABELS.get(region, region),
            "channels": [
                {"channelId": r["channelId"], "name": r["name"], "category": r["category"]}
                for r in results
            ],
            "periods": {},
        }
        for period, hours in PERIOD_HOURS.items():
            regions[region]["periods"][period] = {
                "label": PERIOD_LABELS[period],
                "windowHours": hours,
                "items": select_period(all_items, now, hours, top_per_type, prev_updated_at, prev_views),
            }
    return {
        "schemaVersion": SCHEMA_VERSION,
        "app": "인급동",
        "updatedAt": to_iso_utc(now),
        "timezone": "Asia/Seoul",
        "source": "YouTube 공개 채널 RSS·채널 페이지(공식 API 키 미사용)",
        "sourceUrl": SOURCE_URL,
        "remoteFeedUrl": REMOTE_FEED_HINT,
        "basisNote": (
            "국내·국외 주요 공개 채널이 최근 30일 안에 올린 실제 유튜브 영상을 수집해 시간당 조회수 증가 속도(급상승순) 순으로 정렬한 것입니다. "
            "시간당 조회수 = 직전 수집본 대비 실제 증가량(증가 조회수 ÷ 경과 시간)이며, 직전 수집본에 없던 신규 영상은 조회수 ÷ (업로드 후 경과시간 + 2시간)으로 계산합니다. "
            "앱에서 조회수순으로도 바꿔 볼 수 있습니다. "
            "일간은 최근 48시간, 주간은 최근 7일, 월간은 최근 30일 안에 업로드된 영상이 대상이며, "
            "조회수는 수집 시점 기준이라 이후 달라질 수 있습니다. "
            "유료 API 없이 채널 RSS와 공개 채널 페이지에서 수집했습니다."
        ),
        "regions": regions,
    }


def validate_rankings(doc: Dict[str, Any], min_items: int = 30) -> List[str]:
    errors: List[str] = []
    if doc.get("schemaVersion") != SCHEMA_VERSION:
        errors.append("schemaVersion mismatch")
    try:
        parse_iso(doc.get("updatedAt", ""))
    except Exception:  # noqa: BLE001
        errors.append("updatedAt invalid")
    regions = doc.get("regions")
    if not isinstance(regions, dict):
        return errors + ["regions missing"]
    for region in ("domestic", "global"):
        r = regions.get(region)
        if not r:
            errors.append(f"missing region {region}")
            continue
        periods = r.get("periods") or {}
        for period in PERIOD_HOURS:
            p = periods.get(period)
            if not p:
                errors.append(f"{region}.{period} missing")
                continue
            items = p.get("items") or []
            if len(items) < min_items:
                errors.append(f"{region}.{period}: only {len(items)} items (< {min_items})")
            prev_vph = None
            seen = set()
            for i, it in enumerate(items, start=1):
                tag = f"{region}.{period}[{i}]"
                vid = it.get("videoId", "")
                if not re.fullmatch(r"[A-Za-z0-9_-]{11}", vid):
                    errors.append(f"{tag}: bad videoId {vid!r}")
                if vid in seen:
                    errors.append(f"{tag}: duplicate videoId {vid}")
                seen.add(vid)
                if it.get("rank") != i:
                    errors.append(f"{tag}: rank {it.get('rank')} != {i}")
                if not isinstance(it.get("title"), str) or not it["title"].strip():
                    errors.append(f"{tag}: empty title")
                if not isinstance(it.get("channelName"), str) or not it["channelName"].strip():
                    errors.append(f"{tag}: empty channelName")
                if not isinstance(it.get("views"), int) or it["views"] <= 0:
                    errors.append(f"{tag}: bad views {it.get('views')!r}")
                vph = it.get("viewsPerHour")
                source = it.get("viewsPerHourSource")
                vph_ok = not isinstance(vph, bool) and isinstance(vph, (int, float)) and vph >= 0
                if not isinstance(vph, bool) and isinstance(vph, (int, float)) and vph < 0:
                    vph_ok = False
                if not vph_ok:
                    errors.append(f"{tag}: bad viewsPerHour {vph!r}")
                elif prev_vph is not None and vph > prev_vph + 1e-9:
                    errors.append(f"{tag}: not sorted by viewsPerHour desc")
                if vph_ok:
                    prev_vph = vph
                delta_fields_ok = True
                if source not in ("delta", "avg"):
                    delta_fields_ok = False
                    errors.append(f"{tag}: bad viewsPerHourSource {source!r}")
                elif source == "delta":
                    # 직전 수집본 대비 증가량 기반: deltaViews / deltaHours == viewsPerHour
                    dv = it.get("deltaViews")
                    dh = it.get("deltaHours")
                    dvph = it.get("deltaViewsPerHour")
                    dv_ok = isinstance(dv, int) and not isinstance(dv, bool) and dv >= 0
                    dh_ok = (
                        not isinstance(dh, bool)
                        and isinstance(dh, (int, float))
                        and dh >= DELTA_MIN_HOURS
                    )
                    if not dv_ok:
                        delta_fields_ok = False
                        errors.append(f"{tag}: bad deltaViews {dv!r}")
                    if not dh_ok:
                        delta_fields_ok = False
                        errors.append(f"{tag}: bad deltaHours {dh!r}")
                    if not (dv_ok and dh_ok):
                        pass
                    else:
                        expected_delta = round(dv / float(dh), 1)
                        if abs(float(dvph if dvph is not None else -1) - expected_delta) > max(0.15, expected_delta * 0.01):
                            errors.append(f"{tag}: deltaViewsPerHour {dvph!r} != expected {expected_delta}")
                        if vph_ok and abs(float(vph) - expected_delta) > max(0.15, expected_delta * 0.01):
                            errors.append(f"{tag}: viewsPerHour {vph} != expected delta {expected_delta}")
                else:  # avg
                    if any(it.get(k) is not None for k in ("deltaViews", "deltaHours", "deltaViewsPerHour")):
                        delta_fields_ok = False
                        errors.append(f"{tag}: avg item has delta fields")
                    if vph_ok and not vph > 0:
                        errors.append(f"{tag}: bad viewsPerHour {vph!r}")
                try:
                    pub = parse_iso(it.get("publishedAt", ""))
                    now = parse_iso(doc["updatedAt"])
                    delta_h = (now - pub).total_seconds() / 3600
                    if delta_h < -2 or delta_h > PERIOD_HOURS[period] + 0.01:
                        errors.append(f"{tag}: publishedAt outside window ({delta_h:.1f}h)")
                    if source == "avg" and vph_ok and isinstance(it.get("views"), int) and it["views"] > 0:
                        expected = views_per_hour(it["views"], pub, now)
                        if abs(float(vph) - expected) > max(0.15, expected * 0.01):
                            errors.append(f"{tag}: viewsPerHour {vph} != expected {expected}")
                except Exception:  # noqa: BLE001
                    errors.append(f"{tag}: bad publishedAt {it.get('publishedAt')!r}")
                if not isinstance(it.get("isShort"), bool):
                    errors.append(f"{tag}: isShort not bool")
                url = it.get("url", "")
                if it.get("isShort"):
                    if url != f"https://www.youtube.com/shorts/{vid}":
                        errors.append(f"{tag}: bad shorts url {url}")
                else:
                    if url != f"https://www.youtube.com/watch?v={vid}":
                        errors.append(f"{tag}: bad watch url {url}")
                    if it.get("durationSeconds") is not None and (
                        not isinstance(it["durationSeconds"], int) or it["durationSeconds"] < 0
                    ):
                        errors.append(f"{tag}: bad durationSeconds")
                if not str(it.get("thumbnailUrl", "")).startswith("https://i.ytimg.com/vi/"):
                    errors.append(f"{tag}: bad thumbnailUrl")
    return errors


def summarize(doc: Dict[str, Any]) -> Dict[str, Dict[str, Dict[str, Any]]]:
    summary: Dict[str, Dict[str, Dict[str, Any]]] = {}
    for region in ("domestic", "global"):
        summary[region] = {}
        for period in PERIOD_HOURS:
            items = doc["regions"][region]["periods"][period]["items"]
            regular = [x for x in items if not x["isShort"]]
            shorts = [x for x in items if x["isShort"]]
            channels = {x["channelId"] for x in items}
            summary[region][period] = {
                "total": len(items),
                "regular": len(regular),
                "shorts": len(shorts),
                "channels": len(channels),
                "topViews": items[0]["views"] if items else 0,
                "topViewsPerHour": items[0].get("viewsPerHour", 0) if items else 0,
            }
    return summary


# ---------------------------------------------------------------------------
# main
# ---------------------------------------------------------------------------

def main(argv: Optional[List[str]] = None) -> int:
    ap = argparse.ArgumentParser(description="인급동 유튜브 랭킹 수집기")
    ap.add_argument("--channels", default=str(DEFAULT_CHANNELS), help="채널 목록 JSON")
    ap.add_argument("--out", action="append", default=None, help="출력 JSON 경로(여러 번 지정 가능)")
    ap.add_argument("--workers", type=int, default=6)
    ap.add_argument("--cache-dir", default=None)
    ap.add_argument("--now", default=None, help="기준 시각 ISO8601 (기본: 현재 UTC)")
    ap.add_argument("--top-per-type", type=int, default=TOP_PER_TYPE)
    ap.add_argument("--min-items", type=int, default=30, help="검증 최소 항목 수(기간별)")
    ap.add_argument("--allow-warn", action="store_true", help="검증 경고가 있어도 저장")
    ap.add_argument(
        "--prev",
        default=str(ROOT / "public" / "rankings.json"),
        help="직전 수집본 JSON 경로 (잠금 파일 아님, 증가량 계산용. 없으면 평균 속도로 계산)",
    )
    ap.add_argument("--no-prev", action="store_true", help="직전 수집본을 무시하고 평균 속도만 사용")
    args = ap.parse_args(argv)

    if args.now:
        now = parse_iso(args.now).astimezone(dt.timezone.utc)
    else:
        now = dt.datetime.now(dt.timezone.utc).replace(microsecond=0)

    channels_doc = json.loads(Path(args.channels).read_text(encoding="utf-8"))
    outs = (
        [Path(p) for p in args.out]
        if args.out
        else [
            ROOT / "app" / "src" / "main" / "assets" / "rankings.json",
            ROOT / "public" / "rankings.json",
        ]
    )

    prev_updated_at: Optional[dt.datetime] = None
    prev_views: Dict[str, int] = {}
    if not args.no_prev:
        prev_path = Path(args.prev) if args.prev else None
        prev_updated_at, prev_views = load_previous_snapshot(prev_path)
        if prev_updated_at is not None:
            print(
                f"previous snapshot: {prev_path} updatedAt={to_iso_utc(prev_updated_at)} "
                f"videos={len(prev_views)} ({(now - prev_updated_at).total_seconds() / 3600.0:.2f}h ago)"
            )
        else:
            print("previous snapshot: none (평균 속도로 계산)")

    region_results: Dict[str, List[Dict[str, Any]]] = {}
    for region in ("domestic", "global"):
        chans = channels_doc.get(region, [])
        results: List[Dict[str, Any]] = []
        t0 = time.time()
        for ch in chans:
            ch.setdefault("lang", "ko" if region == "domestic" else "en")
        with cf.ThreadPoolExecutor(max_workers=args.workers) as ex:
            futs = {ex.submit(fetch_channel, ch, now, args.cache_dir): ch for ch in chans}
            for fut in cf.as_completed(futs):
                ch = futs[fut]
                try:
                    r = fut.result()
                except Exception as e:  # noqa: BLE001
                    print(f"[{region}] FAIL {ch.get('name')} ({ch.get('id')}): {e}", file=sys.stderr)
                    continue
                results.append(r)
                if not r["ok"]:
                    print(f"[{region}] empty {ch.get('name')} ({ch.get('id')})", file=sys.stderr)
        order = {c["id"]: i for i, c in enumerate(chans)}
        results.sort(key=lambda r: order.get(r["channelId"], 9999))
        ok_count = sum(1 for r in results if r["ok"])
        n_items = sum(len(r["items"]) for r in results)
        print(
            f"[{region}] channels ok {ok_count}/{len(chans)}, collected items {n_items} "
            f"({time.time() - t0:.1f}s)"
        )
        region_results[region] = results

    doc = build_rankings(
        region_results,
        now,
        top_per_type=args.top_per_type,
        prev_updated_at=prev_updated_at,
        prev_views=prev_views,
    )
    summary = summarize(doc)
    print(json.dumps(summary, ensure_ascii=False, indent=1))

    basis_counts: Dict[str, int] = {}
    for region in ("domestic", "global"):
        for period in PERIOD_HOURS:
            for it in doc["regions"][region]["periods"][period]["items"]:
                key = str(it.get("viewsPerHourSource"))
                basis_counts[key] = basis_counts.get(key, 0) + 1
    print("viewsPerHourSource:", json.dumps(basis_counts, ensure_ascii=False))

    errors = validate_rankings(doc, min_items=args.min_items)
    if errors:
        print(f"validation: {len(errors)} issue(s)", file=sys.stderr)
        for e in errors[:40]:
            print("  -", e, file=sys.stderr)
        if not args.allow_warn:
            print("저장을 중단합니다. (--allow-warn 으로 무시 가능)", file=sys.stderr)
            return 2
    else:
        print("validation: OK")

    payload = json.dumps(doc, ensure_ascii=False, separators=(",", ":"))
    for out in outs:
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(payload, encoding="utf-8")
        print(f"wrote {out} ({out.stat().st_size:,} bytes)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
