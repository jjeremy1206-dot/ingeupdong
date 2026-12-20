#!/usr/bin/env python3
"""YouTube 공개 채널 검색으로 채널 ID를 찾는 보조 스크립트 (초기 채널 목록 구축용)."""
import urllib.request, urllib.parse, re, json, sys, time, random
import concurrent.futures as cf

UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

def _get(url, tries=3):
    last = None
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept-Language": "ko-KR,ko;q=0.9,en;q=0.8"})
            with urllib.request.urlopen(req, timeout=25) as r:
                return r.read().decode("utf-8", "ignore")
        except Exception as e:
            last = e
            time.sleep(1.5 * (i + 1))
    raise last

def _find_all(o, key, res):
    if isinstance(o, dict):
        for k, v in o.items():
            if k == key:
                res.append(v)
            _find_all(v, key, res)
    elif isinstance(o, list):
        for v in o:
            _find_all(v, key, res)

def _subs(text):
    if not text:
        return 0
    m = re.search(r"([\d.]+)\s*(억|만|천)?\s*명", text)
    if m:
        n = float(m.group(1))
        unit = m.group(2)
        return int(n * {"억": 1e8, "만": 1e4, "천": 1e3, None: 1}[unit])
    m = re.search(r"([\d.]+)\s*([KMB])", text.upper())
    if m:
        return int(float(m.group(1)) * {"K": 1e3, "M": 1e6, "B": 1e9}[m.group(2)])
    return 0

def search_channels(query, limit=5):
    url = "https://www.youtube.com/results?search_query=" + urllib.parse.quote(query) + "&sp=EgIQAg%3D%3D&hl=ko&gl=KR"
    html = _get(url)
    m = re.search(r"var ytInitialData\s*=\s*(\{.*?\});</script>", html, re.S)
    if not m:
        return []
    d = json.loads(m.group(1))
    res = []
    _find_all(d, "channelRenderer", res)
    out = []
    for c in res[:limit]:
        title = c.get("title", {}).get("simpleText")
        cid = c.get("channelId")
        sub = c.get("videoCountText", {}).get("simpleText") or c.get("subscriberCountText", {}).get("simpleText") or ""
        handle = c.get("navigationEndpoint", {}).get("browseEndpoint", {}).get("canonicalBaseUrl")
        if cid and cid.startswith("UC"):
            out.append({"title": title, "channelId": cid, "subs": _subs(sub), "subsText": sub, "handle": handle})
    return out

def main():
    queries = json.load(open(sys.argv[1], encoding="utf-8"))
    out = {}
    def work(q):
        try:
            return q, search_channels(q)
        except Exception as e:
            return q, [{"error": str(e)}]
    with cf.ThreadPoolExecutor(6) as ex:
        for q, res in ex.map(work, queries):
            out[q] = res
            top = res[0] if res and "channelId" in res[0] else None
            print(f"{q!r:40} -> {top['title'] if top else 'NONE'} | {top['subsText'] if top else ''} | {top['channelId'] if top else ''} | {top['handle'] if top else ''}")
    json.dump(out, open(sys.argv[2], "w", encoding="utf-8"), ensure_ascii=False, indent=1)

if __name__ == "__main__":
    main()
