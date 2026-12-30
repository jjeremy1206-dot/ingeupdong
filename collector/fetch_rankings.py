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
from typing import Any, Dict, Iterable, List, Optional, Tuple

from category_rules import classify_category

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
TOP_PER_TYPE = 200

# 카테고리별 최소 할당: 상위 TOP_PER_TYPE 밖이라도 카테고리별로 최소 이 개수만큼은
# 급상승순으로 채워 넣는다(소수 카테고리가 랭킹·앱 필터 칩에서 누락되지 않도록).
MIN_PER_CATEGORY = 10

# 기준 관측(anchor)과 현재 관측 사이의 최소 간격(시간).
# 간격이 이보다 짧으면 새로 계산하지 않고 직전에 측정한 증가 속도를 재사용한다.
DELTA_MIN_HOURS = 1.0

# 기준 관측(anchorSeenAt)이 이 기간(일)보다 오래된 히스토리 항목은 삭제한다.
HISTORY_MAX_AGE_DAYS = 35

# 전체 후보 히스토리 파일 (기본 경로: collector/history.json)
DEFAULT_HISTORY_PATH = Path(__file__).resolve().parent / "history.json"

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
                    views = parse_count_text(label)
                    if views is None:
                        views = parse_count_text(content)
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
        # 0 조회수(비공개·라이브 예정·집계 전 등)는 랭킹 후보로 쓰지 않는다.
        # 그대로 넣으면 viewsPerHour 가 0.0 이 되어 검증에서 실패한다.
        if views is None or int(views) <= 0:
            continue
        pub = e.get("publishedAt") or pub_map.get(vid)
        if not pub:
            continue
        category, category_source = classify_category(e["title"], ch_name, channel.get("category", ""))
        items.append(
            {
                "videoId": vid,
                "title": e["title"],
                "channelId": cid,
                "channelName": ch_name,
                "category": category,
                "categorySource": category_source,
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
        if e.get("views") is None or int(e["views"]) <= 0 or not e.get("publishedAt"):
            continue
        seen.add(vid)
        category, category_source = classify_category(e["title"], ch_name, channel.get("category", ""))
        items.append(
            {
                "videoId": vid,
                "title": e["title"],
                "channelId": cid,
                "channelName": ch_name,
                "category": category,
                "categorySource": category_source,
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


def _has_positive_views(item: Dict[str, Any]) -> bool:
    """랭킹 후보로 쓸 수 있는 항목인지: 조회수가 양의 정수여야 한다(0·음수·비정수 제외)."""
    views = item.get("views")
    return _is_int(views) and views > 0


def _is_int(value: Any) -> bool:
    return isinstance(value, int) and not isinstance(value, bool)


def _is_number(value: Any) -> bool:
    return isinstance(value, (int, float)) and not isinstance(value, bool)


def _history_entry(
    anchor_views: int,
    anchor_seen_at: str,
    last_delta_views_per_hour: Optional[float] = None,
    last_delta_hours: Optional[float] = None,
) -> Dict[str, Any]:
    return {
        "anchorViews": int(anchor_views),
        "anchorSeenAt": anchor_seen_at,
        "lastDeltaViewsPerHour": last_delta_views_per_hour,
        "lastDeltaHours": last_delta_hours,
    }


def load_history(path: Optional[Path]) -> Dict[str, Dict[str, Any]]:
    """전체 후보 히스토리(collector/history.json)를 읽는다.

    형식: { "<videoId>": { "anchorViews": int, "anchorSeenAt": ISO-8601 UTC,
                            "lastDeltaViewsPerHour": float|null, "lastDeltaHours": float|null } }
    파일이 없거나 깨져 있으면 빈 히스토리로 시작한다.
    """
    if path is None:
        return {}
    try:
        raw = json.loads(Path(path).read_text(encoding="utf-8"))
    except Exception:  # noqa: BLE001
        return {}
    if not isinstance(raw, dict):
        return {}
    history: Dict[str, Dict[str, Any]] = {}
    for vid, entry in raw.items():
        if not isinstance(vid, str) or not vid or not isinstance(entry, dict):
            continue
        anchor_views = entry.get("anchorViews")
        anchor_seen_at = entry.get("anchorSeenAt")
        if not _is_int(anchor_views) or anchor_views < 0 or not isinstance(anchor_seen_at, str):
            continue
        try:
            parse_iso(anchor_seen_at)
        except Exception:  # noqa: BLE001
            continue
        last_vph = entry.get("lastDeltaViewsPerHour")
        last_hours = entry.get("lastDeltaHours")
        if last_vph is not None and not _is_number(last_vph):
            last_vph = None
        if last_hours is not None and not _is_number(last_hours):
            last_hours = None
        history[vid] = _history_entry(anchor_views, anchor_seen_at, last_vph, last_hours)
    return history


def save_history(path: Path, history: Dict[str, Dict[str, Any]]) -> None:
    """히스토리를 videoId 로 정렬된 JSON으로 저장한다."""
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    payload = {vid: history[vid] for vid in sorted(history)}
    path.write_text(json.dumps(payload, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


def prune_history(
    history: Dict[str, Dict[str, Any]],
    now: dt.datetime,
    max_age_days: float = HISTORY_MAX_AGE_DAYS,
) -> int:
    """기준 관측이 max_age_days(기본 35일)보다 오래된 항목을 삭제한다. 삭제한 개수를 반환."""
    cutoff = now - dt.timedelta(days=max_age_days)
    removed = 0
    for vid in list(history.keys()):
        entry = history.get(vid)
        try:
            seen_at = parse_iso(entry["anchorSeenAt"]) if isinstance(entry, dict) else None
        except Exception:  # noqa: BLE001
            seen_at = None
        if seen_at is None or seen_at < cutoff:
            history.pop(vid, None)
            removed += 1
    return removed


def _avg_metrics(
    item: Dict[str, Any], now: dt.datetime
) -> Tuple[float, str, Optional[int], Optional[float], Optional[float]]:
    pub = parse_iso(item["publishedAt"])
    return views_per_hour(int(item["views"]), pub, now), "avg", None, None, None


def _consistent_delta_views(delta_views_per_hour: float, delta_hours: float) -> int:
    """저장된 lastDeltaViewsPerHour·lastDeltaHours 로 deltaViews 를 복원한다.

    deltaViews / deltaHours 를 소수 첫째 자리로 반올림하면 deltaViewsPerHour 가 되도록 정수를 고른다.
    """
    base = int(round(float(delta_views_per_hour) * float(delta_hours)))
    target = round(float(delta_views_per_hour), 1)
    for candidate in (base, base + 1, base - 1, base + 2, base - 2):
        if candidate >= 0 and round(candidate / float(delta_hours), 1) == target:
            return candidate
    return max(0, base)


def rising_metrics(
    item: Dict[str, Any],
    now: dt.datetime,
    history: Optional[Dict[str, Dict[str, Any]]] = None,
) -> Tuple[float, str, Optional[int], Optional[float], Optional[float]]:
    """영상 하나의 급상승 지표를 계산한다(필요하면 history 기준점을 갱신).

    반환: (viewsPerHour, viewsPerHourSource, deltaViews, deltaHours, deltaViewsPerHour)

    - 근사 조회수(viewsApprox=True): 증가량 계산에서 완전 제외. 평균 속도(avg)만 사용하고
      history 기준점(anchor)을 절대 건드리지 않는다.
    - 정확 조회수(viewsApprox=False)이고 기준점(anchor)이 있을 때:
      · 경과 시간 >= 1시간: deltaViewsPerHour = (views - anchorViews) / 경과 시간.
        증가 조회수가 음수면 delta 를 만들지 않고 avg 로 폴백한다(기준점 유지).
        계산에 성공하면 기준점을 현재 관측으로 옮기고 lastDeltaViewsPerHour·lastDeltaHours 를 갱신한다.
      · 경과 시간 < 1시간: 새로 계산하지 않고 직전 delta(lastDeltaViewsPerHour/lastDeltaHours,
        lastDeltaHours >= 1.0)를 그대로 사용한다. 기준점은 옮기지 않는다.
        직전 delta 가 없거나 lastDeltaHours < 1.0 이면 avg.
    - 기준점이 없으면 현재 관측을 기준점으로 저장하고 이번에는 avg.
    """
    is_approx = bool(item.get("viewsApprox", False))
    if is_approx or history is None:
        return _avg_metrics(item, now)

    vid = item.get("videoId")
    views = int(item["views"])
    if not isinstance(vid, str) or not vid:
        return _avg_metrics(item, now)

    entry = history.get(vid)
    if not isinstance(entry, dict) or not _is_int(entry.get("anchorViews")):
        history[vid] = _history_entry(views, to_iso_utc(now))
        return _avg_metrics(item, now)

    try:
        anchor_seen = parse_iso(entry["anchorSeenAt"])
    except Exception:  # noqa: BLE001
        history[vid] = _history_entry(views, to_iso_utc(now))
        return _avg_metrics(item, now)

    anchor_views = int(entry["anchorViews"])
    hours_between = (now - anchor_seen).total_seconds() / 3600.0

    if hours_between >= DELTA_MIN_HOURS:
        delta_views = views - anchor_views
        if delta_views >= 0:
            delta_hours = round(hours_between, 4)
            delta_vph = round(delta_views / delta_hours, 1)
            history[vid] = _history_entry(views, to_iso_utc(now), delta_vph, delta_hours)
            return delta_vph, "delta", delta_views, delta_hours, delta_vph
        # 조회수 보정 등으로 줄어든 경우: 증가량이 음수가 되지 않게 평균 속도로 폴백하고 기준점은 유지
        return _avg_metrics(item, now)

    # 간격이 1시간 미만: 직전에 측정한 증가 속도를 재사용한다. (기준점은 옮기지 않는다)
    last_vph = entry.get("lastDeltaViewsPerHour")
    last_hours = entry.get("lastDeltaHours")
    if _is_number(last_vph) and _is_number(last_hours) and float(last_hours) >= DELTA_MIN_HOURS:
        last_vph_f = float(last_vph)
        last_hours_f = float(last_hours)
        delta_views = _consistent_delta_views(last_vph_f, last_hours_f)
        return last_vph_f, "delta", delta_views, last_hours_f, last_vph_f
    return _avg_metrics(item, now)


def apply_history(
    region_results: Dict[str, List[Dict[str, Any]]],
    now: dt.datetime,
    history: Dict[str, Dict[str, Any]],
    max_age_days: float = HISTORY_MAX_AGE_DAYS,
) -> Dict[str, Tuple[float, str, Optional[int], Optional[float], Optional[float]]]:
    """순위 400개(형식당 200개)로 자르기 전 전체 후보에 대해 history 기준점을 갱신하고 videoId별 지표를 돌려준다.

    후보는 수집된 모든 채널 결과 중 가장 넓은 기간 창(월간 30일, 미래 2시간 허용) 안의 항목이다.
    같은 videoId 가 여러 번 보이면 정확 조회수 관측을 우선하고, 같은 종류면 더 큰 조회수를 쓴다.
    기준 관측이 35일 넘게 갱신되지 않은 히스토리 항목은 삭제한다.
    """
    window_start = now - dt.timedelta(hours=max(PERIOD_HOURS.values()))
    future_limit = now + dt.timedelta(hours=2)
    best: Dict[str, Dict[str, Any]] = {}
    for results in region_results.values():
        for result in results:
            for it in result.get("items") or []:
                vid = it.get("videoId")
                if not isinstance(vid, str) or not vid:
                    continue
                try:
                    pub = parse_iso(it["publishedAt"])
                except Exception:  # noqa: BLE001
                    continue
                if not (window_start <= pub <= future_limit):
                    continue
                if not _has_positive_views(it):
                    continue
                current = best.get(vid)
                if current is None:
                    best[vid] = it
                    continue
                current_exact = not bool(current.get("viewsApprox", False))
                item_exact = not bool(it.get("viewsApprox", False))
                if (item_exact and not current_exact) or (
                    item_exact == current_exact
                    and int(it.get("views", 0)) > int(current.get("views", 0))
                ):
                    best[vid] = it

    metrics: Dict[str, Tuple[float, str, Optional[int], Optional[float], Optional[float]]] = {}
    for vid, it in best.items():
        metrics[vid] = rising_metrics(it, now, history)
    prune_history(history, now, max_age_days)
    return metrics


def load_previous_rankings(path: Optional[Path]) -> Optional[Dict[str, Any]]:
    """직전 수집본 rankings.json 을 읽는다. 파일이 없거나 깨졌으면 None."""
    if path is None:
        return None
    try:
        raw = json.loads(Path(path).read_text(encoding="utf-8"))
    except Exception:  # noqa: BLE001
        return None
    if not isinstance(raw, dict) or not isinstance(raw.get("regions"), dict):
        return None
    return raw


def previous_rank_tables(
    doc: Optional[Dict[str, Any]],
) -> Optional[Dict[Tuple[str, str], Dict[bool, Dict[str, int]]]]:
    """직전 rankings.json 에서 지역·기간·형식별 순위표를 만든다.

    반환: (region, period) -> {isShort(False=일반/True=쇼츠): {videoId: 직전 rank}}
    직전 문서가 없거나 쓸 수 없으면 None(모든 항목을 신규 진입으로 처리).
    """
    if not isinstance(doc, dict):
        return None
    regions = doc.get("regions")
    if not isinstance(regions, dict):
        return None
    tables: Dict[Tuple[str, str], Dict[bool, Dict[str, int]]] = {}
    for region in ("domestic", "global"):
        r = regions.get(region)
        if not isinstance(r, dict):
            continue
        periods = r.get("periods")
        if not isinstance(periods, dict):
            continue
        for period in PERIOD_HOURS:
            p = periods.get(period)
            if not isinstance(p, dict):
                continue
            items = p.get("items")
            if not isinstance(items, list):
                continue
            by_type: Dict[bool, Dict[str, int]] = {False: {}, True: {}}
            for it in items:
                if not isinstance(it, dict):
                    continue
                vid = it.get("videoId")
                rank = it.get("rank")
                if isinstance(vid, str) and vid and _is_int(rank) and rank >= 1:
                    by_type[bool(it.get("isShort", False))].setdefault(vid, int(rank))
            tables[(region, period)] = by_type
    return tables


def select_period(
    all_items: Iterable[Dict[str, Any]],
    now: dt.datetime,
    hours: int,
    top_per_type: int = TOP_PER_TYPE,
    metrics_by_id: Optional[
        Dict[str, Tuple[float, str, Optional[int], Optional[float], Optional[float]]]
    ] = None,
    previous_ranks_by_type: Optional[Dict[bool, Dict[str, int]]] = None,
    min_per_category: int = MIN_PER_CATEGORY,
) -> List[Dict[str, Any]]:
    """기간 창 안의 영상 중 일반/쇼츠 각각 급상승순(시간당 조회수) 상위 N개를 뽑아 합친다.

    상위 top_per_type 밖이라도 카테고리별 개수가 min_per_category 미만인 카테고리는
    같은 형식·기간 창 안의 남은 영상 중 급상승순으로 최소 개수까지 채워 넣는다.
    metrics_by_id 가 주어지면 전체 후보 히스토리로 미리 계산해 둔 지표를 사용한다.
    없으면 모든 영상을 평균 속도(avg)로 계산한다. 근사 조회수(viewsApprox=True)는 항상 avg다.
    previous_ranks_by_type 은 직전 수집본의 같은 지역·기간·형식 목록 순위표이며,
    없으면 모든 항목을 신규 진입(previousRank=null, rankDelta=null, isNewEntry=true)으로 기록한다.
    """
    window_start = now - dt.timedelta(hours=hours)
    future_limit = now + dt.timedelta(hours=2)
    in_window: List[Tuple[Dict[str, Any], Tuple[float, str, Optional[int], Optional[float], Optional[float]]]] = []
    for it in all_items:
        # 조회수 0(비공개·라이브 예정·집계 전)은 상위 랭킹에도 카테고리 보강에도 넣지 않는다.
        if not _has_positive_views(it):
            continue
        try:
            pub = parse_iso(it["publishedAt"])
        except Exception:  # noqa: BLE001
            continue
        if window_start <= pub <= future_limit:
            metrics = None
            if metrics_by_id is not None and not bool(it.get("viewsApprox", False)):
                metrics = metrics_by_id.get(it.get("videoId"))
            if metrics is None:
                metrics = rising_metrics(it, now, None)
            # 조회수 1~2회처럼 극저조회라 평균 속도가 0.0으로 반올림되는 영상도 랭킹에서 제외한다.
            # (avg 항목은 viewsPerHour > 0 이어야 한다는 검증 규칙에 걸린다.)
            if metrics[1] == "avg" and not (metrics[0] > 0):
                continue
            in_window.append((it, metrics))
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
        if min_per_category and min_per_category > 0:
            # 상위 top_per_type 안의 카테고리별 개수가 min_per_category 미만인 카테고리만
            # 남은 후보에서 급상승순으로 채운다(이미 충분한 카테고리는 건드리지 않는다).
            counts: Dict[str, int] = {}
            for it, _ in out:
                cat = it.get("category") or ""
                counts[cat] = counts.get(cat, 0) + 1
            for it, metrics in in_window:
                if bool(it.get("isShort")) != is_short or it["videoId"] in seen:
                    continue
                cat = it.get("category") or ""
                if counts.get(cat, 0) >= min_per_category:
                    continue
                seen.add(it["videoId"])
                out.append((it, metrics))
                counts[cat] = counts.get(cat, 0) + 1
        return out

    merged = pick(False) + pick(True)
    merged.sort(key=lambda pair: (-pair[1][0], -int(pair[0]["views"]), pair[0]["videoId"]))
    # 리스트용 필드 정리 및 순위 부여 (기본 정렬: 급상승순 = viewsPerHour 내림차순)
    out = []
    for i, (it, metrics) in enumerate(merged, start=1):
        vph, source, delta_views, delta_hours, delta_vph = metrics
        is_short = bool(it.get("isShort"))
        previous_rank: Optional[int] = None
        if previous_ranks_by_type is not None:
            previous_rank = previous_ranks_by_type.get(is_short, {}).get(it["videoId"])
        if previous_rank is None:
            rank_delta: Optional[int] = None
            is_new_entry = True
        else:
            rank_delta = previous_rank - i
            is_new_entry = False
        out.append(
            {
                "rank": i,
                "previousRank": previous_rank,
                "rankDelta": rank_delta,
                "isNewEntry": is_new_entry,
                "videoId": it["videoId"],
                "title": it["title"],
                "channelId": it["channelId"],
                "channelName": it["channelName"],
                "category": it.get("category", ""),
                "categorySource": it.get("categorySource", "channel"),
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
    history: Optional[Dict[str, Dict[str, Any]]] = None,
    history_max_age_days: float = HISTORY_MAX_AGE_DAYS,
    previous: Optional[Dict[str, Any]] = None,
    min_per_category: int = MIN_PER_CATEGORY,
) -> Dict[str, Any]:
    """랭킹 문서를 만든다. history 가 주어지면 전체 후보 기준점을 갱신(in-place)한다.

    previous 에 직전 수집본 rankings.json 문서를 주면 지역·기간·형식별 직전 순위와
    비교해 previousRank·rankDelta·isNewEntry 를 채운다(없거나 깨졌으면 모두 신규 진입).
    """
    if history is None:
        history = {}
    metrics_by_id = apply_history(region_results, now, history, history_max_age_days)
    prev_tables = previous_rank_tables(previous)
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
            prev_by_type = prev_tables.get((region, period)) if prev_tables is not None else None
            regions[region]["periods"][period] = {
                "label": PERIOD_LABELS[period],
                "windowHours": hours,
                "items": select_period(
                    all_items,
                    now,
                    hours,
                    top_per_type,
                    metrics_by_id=metrics_by_id,
                    previous_ranks_by_type=prev_by_type,
                    min_per_category=min_per_category,
                ),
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
            "시간당 조회수 = 정확한 조회수의 직전 기준 관측 대비 실제 증가량(증가 조회수 ÷ 경과 시간, 최소 1시간 간격)이며, "
            "간격이 1시간 미만이면 직전에 측정한 증가 속도를 그대로 사용하고, 기준 관측이 없거나 신규 영상이거나 조회수가 줄어들면 "
            "조회수 ÷ (업로드 후 경과시간 + 2시간)으로 계산합니다. "
            "채널 동영상 탭의 반올림 표시값(근사 조회수) 영상은 증가량 계산에서 제외하고 항상 이 평균 방식으로 계산합니다. "
            "앱에서 조회수순으로도 바꿔 볼 수 있습니다. "
            "일간은 최근 48시간, 주간은 최근 7일, 월간은 최근 30일 안에 업로드된 영상이 대상이며, "
            "조회수는 수집 시점 기준이라 이후 달라질 수 있습니다. "
            "유료 API 없이 채널 RSS와 공개 채널 페이지에서 수집했습니다."
        ),
        "regions": regions,
    }


def validate_rankings(
    doc: Dict[str, Any],
    min_items: int = 30,
    max_per_type: int = TOP_PER_TYPE,
    min_per_category: int = 0,
) -> List[str]:
    """rankings.json 스키마·정렬 검증.

    min_per_category 가 0 이면 형식별 개수 상한은 max_per_type 그대로다.
    0 보다 크면 카테고리 최소 할당 보강분(카테고리 수 × min_per_category)까지 허용한다.
    """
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
            regular_items = [it for it in items if not it.get("isShort")]
            shorts_items = [it for it in items if it.get("isShort")]
            regular_count = len(regular_items)
            shorts_count = len(shorts_items)

            def _type_cap(type_items: List[Dict[str, Any]]) -> int:
                if min_per_category and min_per_category > 0:
                    cats = {it.get("category") or "" for it in type_items}
                    return max_per_type + len(cats) * min_per_category
                return max_per_type

            regular_cap = _type_cap(regular_items)
            shorts_cap = _type_cap(shorts_items)
            if regular_count > regular_cap:
                errors.append(
                    f"{region}.{period}: {regular_count} regular items (> {regular_cap} per type)"
                )
            if shorts_count > shorts_cap:
                errors.append(
                    f"{region}.{period}: {shorts_count} shorts items (> {shorts_cap} per type)"
                )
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
                views_approx = it.get("viewsApprox")
                if not isinstance(views_approx, bool):
                    errors.append(f"{tag}: viewsApprox not bool")
                if source == "delta" and bool(views_approx):
                    errors.append(f"{tag}: viewsApprox=true must not have delta (viewsApprox & delta)")
                if source not in ("delta", "avg"):
                    delta_fields_ok = False
                    errors.append(f"{tag}: bad viewsPerHourSource {source!r}")
                elif source == "delta":
                    # 기준 관측(anchor) 대비 증가량 기반: deltaViews / deltaHours == viewsPerHour, deltaHours >= 1시간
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
                # 순위 변동 필드 검증 (v0.5.0)
                is_new_entry = it.get("isNewEntry")
                prev_rank = it.get("previousRank")
                r_delta = it.get("rankDelta")
                stored_rank = it.get("rank")
                if not isinstance(is_new_entry, bool):
                    errors.append(f"{tag}: isNewEntry not bool")
                else:
                    if is_new_entry:
                        if prev_rank is not None:
                            errors.append(f"{tag}: isNewEntry=true with previousRank {prev_rank!r}")
                        if r_delta is not None:
                            errors.append(f"{tag}: isNewEntry=true with rankDelta {r_delta!r}")
                    else:
                        if not (_is_int(prev_rank) and prev_rank >= 1):
                            errors.append(f"{tag}: isNewEntry=false with bad previousRank {prev_rank!r}")
                        elif not _is_int(r_delta):
                            errors.append(f"{tag}: bad rankDelta {r_delta!r}")
                        elif _is_int(stored_rank) and r_delta != prev_rank - stored_rank:
                            errors.append(
                                f"{tag}: rankDelta {r_delta!r} != previousRank - rank ({prev_rank - stored_rank})"
                            )
                if prev_rank is not None and not (_is_int(prev_rank) and prev_rank >= 1):
                    errors.append(f"{tag}: bad previousRank {prev_rank!r}")
                if r_delta is not None and not _is_int(r_delta):
                    errors.append(f"{tag}: bad rankDelta {r_delta!r}")
                # 카테고리 보정 출처
                if it.get("categorySource") not in ("rule", "channel"):
                    errors.append(f"{tag}: bad categorySource {it.get('categorySource')!r}")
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
    ap.add_argument(
        "--min-per-category",
        type=int,
        default=MIN_PER_CATEGORY,
        help="형식별 상위 N 밖이라도 카테고리별로 최소 이 개수까지 채워 넣음 (0 이면 비활성)",
    )
    ap.add_argument("--min-items", type=int, default=30, help="검증 최소 항목 수(기간별)")
    ap.add_argument("--allow-warn", action="store_true", help="검증 경고가 있어도 저장")
    ap.add_argument(
        "--history",
        default=str(DEFAULT_HISTORY_PATH),
        help="전체 후보 히스토리 JSON 경로 (기준 관측 저장, 기본 collector/history.json)",
    )
    ap.add_argument(
        "--history-max-age-days",
        type=float,
        default=HISTORY_MAX_AGE_DAYS,
        help="이 기간(일)보다 오래된 기준 관측은 삭제 (기본 35일)",
    )
    ap.add_argument(
        "--previous",
        default=str(ROOT / "public" / "rankings.json"),
        help="직전 수집본 rankings.json 경로 (순위 변동 비교 기준, 기본 public/rankings.json)",
    )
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

    history_path = Path(args.history) if args.history else None
    history = load_history(history_path)
    print(f"history: {history_path} entries={len(history)}")

    # 순위 변동 비교용 직전 수집본은 새 순위를 만들기 전에 읽어 둔다.
    previous_path = Path(args.previous) if args.previous else None
    previous = load_previous_rankings(previous_path)
    print(
        f"previous rankings: {previous_path} "
        f"({'ok' if previous is not None else 'missing/broken → all new entries'})"
    )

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
        history=history,
        history_max_age_days=args.history_max_age_days,
        previous=previous,
        min_per_category=args.min_per_category,
    )
    summary = summarize(doc)
    print(json.dumps(summary, ensure_ascii=False, indent=1))

    basis_counts: Dict[str, int] = {}
    approx_delta = 0
    delta_items = 0
    delta_hours_min: Optional[float] = None
    rank_change_counts = {"new": 0, "up": 0, "down": 0, "same": 0}
    category_source_counts = {"rule": 0, "channel": 0}
    for region in ("domestic", "global"):
        for period in PERIOD_HOURS:
            for it in doc["regions"][region]["periods"][period]["items"]:
                key = str(it.get("viewsPerHourSource"))
                basis_counts[key] = basis_counts.get(key, 0) + 1
                if it.get("viewsPerHourSource") == "delta":
                    delta_items += 1
                    dh = it.get("deltaHours")
                    if isinstance(dh, (int, float)) and not isinstance(dh, bool):
                        delta_hours_min = dh if delta_hours_min is None else min(delta_hours_min, float(dh))
                    if it.get("viewsApprox"):
                        approx_delta += 1
                cs = it.get("categorySource", "channel")
                category_source_counts[cs] = category_source_counts.get(cs, 0) + 1
                if it.get("isNewEntry"):
                    rank_change_counts["new"] += 1
                else:
                    rd = it.get("rankDelta") or 0
                    if rd > 0:
                        rank_change_counts["up"] += 1
                    elif rd < 0:
                        rank_change_counts["down"] += 1
                    else:
                        rank_change_counts["same"] += 1
    print("viewsPerHourSource:", json.dumps(basis_counts, ensure_ascii=False))
    print(
        f"viewsApprox+delta: {approx_delta}, delta items: {delta_items}, "
        f"min deltaHours: {delta_hours_min}"
    )
    print("rankChange:", json.dumps(rank_change_counts, ensure_ascii=False))
    print("categorySource:", json.dumps(category_source_counts, ensure_ascii=False))

    errors = validate_rankings(doc, min_items=args.min_items, min_per_category=args.min_per_category)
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
    if history_path is not None:
        save_history(history_path, history)
        print(f"wrote {history_path} ({history_path.stat().st_size:,} bytes, entries={len(history)})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
