# 인급동 (Ingeupdong) v0.1.0

유튜브 인기 급상승(인급동) 영상을 **국내 | 국외**, **주간 | 월간 | 일간**, **전체 | 일반 영상 | 쇼츠**로 나눠 조회수 순위로 보여 주는 안드로이드 앱입니다.
유료 YouTube Data API 키 없이, YouTube가 공개하는 **채널 RSS**와 **공개 채널 페이지**만으로 실제 영상 데이터를 수집했습니다.

- 패키지명: `com.ingeupdong.android`
- 앱 표시 이름: `인급동`
- `minSdk` 26 / `compileSdk`·`targetSdk` 36
- `versionCode` 1 / `versionName` `0.1.0`
- 설치 파일: `downloads/ingeupdong-v0.1.0.apk` (debug APK, 공용 디버그 키 서명)

## 기능 (v0.1.0)

- 상단 세그먼트: `국내` | `국외`
- 기간 필터: `주간` | `월간` | `일간` (기본 `주간`)
- 영상 구분 필터: `전체` | `일반 영상` | `쇼츠`
- 랭킹 카드: 1·2·3위 강조 순위 배지, Coil 썸네일(인터넷 연결 시 로드), 제목, 채널명, 조회수(`184만회` 형식), 업로드 시각(`3일 전` 등), 영상 길이 또는 `쇼츠` 배지
- 카드 탭 → `https://www.youtube.com/watch?v=…` (쇼츠는 `https://www.youtube.com/shorts/…`) `ACTION_VIEW` 인텐트로 유튜브 앱/브라우저 열기
- 데이터 소스: `assets/rankings.json` 번들 내장(첫 실행 즉시 표시) + 원격 피드 `https://jjeremy1206-dot.github.io/ingeupdong/rankings.json` 새로고침 지원. 원격이 404이거나 실패하면 **조용히 내장/저장 데이터 사용**
- 정보 다이얼로그(우측 상단 ⓘ 또는 목록 하단 탭): 갱신 시각(KST), 수집 채널 수, 데이터 기준 안내, 원격 피드 주소, 새로고침 버튼

## 폴더 구조

```
ingeupdong-android/
├── app/src/main/
│   ├── assets/rankings.json               # 앱 번들 랭킹 데이터 (실제 수집 데이터)
│   ├── java/com/ingeupdong/android/
│   │   ├── MainActivity.kt
│   │   ├── data/ (RankingModels, RankingJson, RankingFilters, RankingRepository)
│   │   ├── ui/ (AppViewModel, InguepDongApp, components/RankingCard, theme/Theme)
│   │   └── util/ (Formatters, YoutubeLinks)
│   └── res/ (아이콘·테마·문자열)
├── collector/
│   ├── fetch_rankings.py                  # 실제 유튜브 데이터 수집 스크립트
│   ├── channels.json                      # 수집 대상 채널 목록 (국내 119 · 국외 169)
│   ├── validate_rankings.py               # rankings.json 스키마 검증 CLI
│   ├── test_fetch_rankings.py             # 수집기 단위·스키마 테스트 (11개)
│   └── discover.py                        # 채널 ID 찾기 보조 스크립트
├── public/rankings.json                   # 원격 피드(GitHub Pages) 배포용 사본
├── design/make_icon.py                    # 앱 아이콘 생성 스크립트 + icon_preview.png
└── app/src/test/...                       # Android 단위 테스트 13개
```

## 데이터 수집

```bash
# 전체 수집 → app/src/main/assets/rankings.json, public/rankings.json 갱신
python3 collector/fetch_rankings.py --workers 8

# 캐시 사용 (디버깅·재실행)
python3 collector/fetch_rankings.py --workers 8 --cache-dir /tmp/ingeup_cache

# 스키마 검증
python3 collector/validate_rankings.py

# 수집기 테스트
python3 -m unittest collector/test_fetch_rankings.py -v
```

### 수집 방식

1. `collector/channels.json`의 채널마다 **채널 RSS**(`https://www.youtube.com/feeds/videos.xml?channel_id=…`)를 받아 최근 업로드 15개의
   제목·정확한 업로드 시각·정확한 조회수·쇼츠 여부(RSS 링크가 `/shorts/…`인지)를 얻습니다.
2. 같은 채널의 **동영상 탭**(`/channel/<id>/videos`)을 받아 최근 일반 영상 30개의 길이 배지(`3:20`)·조회수·업로드 표시를 얻습니다.
   - 국내 채널은 `hl=ko&gl=KR`로 요청해 제목·표시가 한국어 원문 그대로 오게 합니다. (영어 로케일로 요청하면 YouTube가 한국어 제목을 영어로 자동 번역함)
   - RSS 15개 이후의 일반 영상도 동영상 탭에서 보강하며, 이때 조회수·시각은 YouTube 화면 표시값(`55M`, `3 days ago`)을 파싱한 **근사치**이고 JSON에 `"viewsApprox": true`로 표시됩니다.
3. 기간별로 거릅니다: **일간 = 최근 48시간**, **주간 = 최근 7일**, **월간 = 최근 30일** (`updatedAt` 기준).
   - 동영상 탭의 `1 month ago` 표시는 실제 30~59일 전일 수 있어 보수적으로 45일 전으로 계산해 월간 창(30일)에서 제외합니다.
4. 국내/국외 × 기간마다 **일반 영상 상위 60개 + 쇼츠 상위 60개**(총 120개)를 조회수 내림차순으로 합쳐 저장합니다.
   앱에서 `일반 영상`/`쇼츠` 필터를 고르면 각각 60개씩, 화면 순서대로 1, 2, 3… 순위가 매겨집니다.

### `rankings.json` 스키마 (schemaVersion 1)

```jsonc
{
  "schemaVersion": 1,
  "app": "인급동",
  "updatedAt": "2026-12-20T08:10:06Z",     // UTC, 앱에서 KST로 표시
  "timezone": "Asia/Seoul",
  "source": "YouTube 공개 채널 RSS·채널 페이지(공식 API 키 미사용)",
  "sourceUrl": "https://www.youtube.com",
  "remoteFeedUrl": "https://jjeremy1206-dot.github.io/ingeupdong/rankings.json",
  "basisNote": "…데이터 기준 안내…",
  "regions": {
    "domestic": {   // 국내
      "label": "국내",
      "channels": [{ "channelId": "UC…", "name": "…", "category": "…" }],
      "periods": {
        "daily":   { "label": "일간", "windowHours": 48, "items": [ /* RankingItem */ ] },
        "weekly":  { "label": "주간", "windowHours": 168, "items": [ … ] },
        "monthly": { "label": "월간", "windowHours": 720, "items": [ … ] }
      }
    },
    "global": { … }  // 국외
  }
}
```

**RankingItem**

| 필드 | 설명 |
| --- | --- |
| `rank` | 합친 목록 기준 순위(앱 화면은 필터 적용 후 순서대로 다시 번호를 매김) |
| `videoId` | 유튜브 영상 ID (11자) |
| `title` | 영상 제목 (원문) |
| `channelId` / `channelName` | 채널 |
| `category` | 수집 채널 분류 (예: 뉴스, 음악, 게임·스포츠) |
| `views` | 조회수(정수) |
| `viewsApprox` | `true`면 동영상 탭의 반올림 표시값(`55M` 등) 기반 근사치 |
| `publishedAt` | 업로드 시각(UTC ISO-8601) |
| `durationSeconds` / `durationText` | 일반 영상 길이(초 / `3:20`). 쇼츠는 null |
| `isShort` | 쇼츠 여부 |
| `thumbnailUrl` | `https://i.ytimg.com/vi/<id>/hqdefault.jpg` |
| `url` | `https://www.youtube.com/watch?v=<id>` 또는 `https://www.youtube.com/shorts/<id>` |

### 원격 피드 배포 (선택)

`public/rankings.json`을 GitHub `ingeupdong` 저장소의 GitHub Pages에 올리면 앱의 원격 새로고침이 그대로 동작합니다.
현재 `https://jjeremy1206-dot.github.io/ingeupdong/rankings.json`은 **404**이며, 앱은 404/네트워크 실패 시 조용히 내장 `assets/rankings.json`을 사용합니다.
이전에 원격 새로고침에 성공했다면 `filesDir/rankings_remote_cache.json`에 저장해 오프라인에서도 최신본을 유지합니다.

## 빌드 · 테스트

```bash
export JAVA_HOME=/workspace/.toolchain/jdk17
export ANDROID_HOME=/workspace/.toolchain/sdk
cd /workspace/ingeupdong-android
./gradlew --no-daemon test          # 단위 테스트 (debug·release 변형 모두 13개)
./gradlew --no-daemon assembleDebug # debug APK
cp app/build/outputs/apk/debug/app-debug.apk /workspace/downloads/ingeupdong-v0.1.0.apk
```

- Android 단위 테스트: `FormattersTest`, `YoutubeLinksTest`, `RankingDataTest` (총 13개) — 조회수/날짜/길이 포맷, 유튜브 URL, 번들 `rankings.json` 파싱·필터별 개수·정렬·URL 규칙, JSON 파싱 실패 처리, 최신 문서 선택
- 수집기 테스트: `collector/test_fetch_rankings.py` (총 11개) — 조회수/길이/상대시각/월 단위 처리 파싱, RSS·채널 페이지 파싱(영문·국문), 기간 창·유형별 상위 선택, 스키마 검증, 실제 번들 데이터 검증

## 알려진 한계

- 무료 공개 경로(채널 RSS는 최근 15개 업로드)만 사용하므로, 한 채널의 모든 영상을 전수 조사하는 것은 아닙니다. 수집 대상 288개 채널(국내 119·국외 169)의 최근 업로드 기준입니다.
- 동영상 탭에서 보강한 항목은 조회수·업로드 시각이 YouTube 표시값 기반 근사치(`viewsApprox: true`)입니다. 기간 필터와 정렬에는 이 값을 그대로 사용합니다.
- 조회수는 수집 시점 기준이며 이후 변동됩니다. 앱의 새로고침은 원격 피드가 배포된 뒤에 최신 데이터를 받아옵니다.
