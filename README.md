# 인급동 (Ingeupdong) v0.3.0

유튜브 인기 급상승(인급동) 영상을 **국내 | 국외**, **주간 | 월간 | 일간**, **전체 | 일반 영상 | 쇼츠**, **카테고리**로 나눠
**급상승순(직전 수집본 대비 시간당 조회수 증가량)** 또는 **조회수순**으로 보여 주는 안드로이드 앱입니다.
유료 YouTube Data API 키 없이, YouTube가 공개하는 **채널 RSS**와 **공개 채널 페이지**만으로 실제 영상 데이터를 수집했습니다.

- 패키지명: `com.ingeupdong.android`
- 앱 표시 이름: `인급동`
- `minSdk` 26 / `compileSdk`·`targetSdk` 36
- `versionCode` 3 / `versionName` `0.3.0`
- 배포 파일: `downloads/ingeupdong-v0.3.0.apk` / `downloads/ingeupdong-v0.3.0.aab` (업로드 키 `/workspace/.keys/ingeupdong-upload.jks` 로 서명한 정식 릴리스 빌드)
- 개인정보처리방침: https://jjeremy1206-dot.github.io/ingeupdong/privacy.html (`public/privacy.html` → `gh-pages` 루트)
- 광고: 화면 최하단 Google AdMob 띠 배너(`play-services-ads 23.6.0`) — 실 ID 전까지는 Google 공식 테스트 ID
- 스토어 등록 자료: `store/store-listing-ko.md`, `store/icon-512.png`, `store/feature-graphic-1024x500.png`

## 기능 (v0.3.0)

- 상단 고정: 로고 헤더 + `국내` | `국외` 세그먼트
- 컴팩트 필터(목록 머리말에 배치 — 아래로 스크롤하면 접혀 카드가 화면을 넓게 씀, TV맛집노트와 같은 방식)
  - 기간: `주간` | `월간` | `일간` (기본 `주간`)
  - 영상 구분: `전체` | `일반 영상` | `쇼츠`
  - **카테고리 필터 칩**: 데이터에 있는 `category`를 한 줄 가로 스크롤 슬림 칩(`전체`, 각 카테고리)으로 표시. 항목이 많은 순서, 선택한 카테고리를 다시 누르면 `전체`로 복귀
- **정렬 전환**: `급상승순`(기본, 시간당 조회수 내림차순) | `조회수순`(누적 조회수 내림차순)
- 랭킹 카드: 1·2·3위 강조 순위 배지, Coil 썸네일(인터넷 연결 시 로드), 제목, 채널명, 조회수(`184만회` 형식), 업로드 시각(`3일 전` 등), 영상 길이 또는 `쇼츠` 배지,
  그리고 **시간당 증가 속도 배지**(`▲ 시간당 1.5만회`)로 왜 급상승인지 한눈에 보이게 표시
- 카드 탭 → `https://www.youtube.com/watch?v=…` (쇼츠는 `https://www.youtube.com/shorts/…`) `ACTION_VIEW` 인텐트로 유튜브 앱/브라우저 열기
- 데이터 소스: `assets/rankings.json` 번들 내장(첫 실행 즉시 표시) + 원격 피드 `https://jjeremy1206-dot.github.io/ingeupdong/rankings.json` 새로고침 지원. 원격이 실패하면 **조용히 내장/저장 데이터 사용**
- 정보 다이얼로그(우측 상단 ⓘ 또는 목록 하단 탭): 갱신 시각(KST), 수집 채널 수, 데이터 기준(기간·정렬 공식 안내), 원격 피드 주소, 광고·개인정보 안내와 **개인정보처리방침 열기** 버튼, 새로고침 버튼
- **진짜 급상승 속도(v0.3.0)**: 수집기가 기존 `public/rankings.json`(= 직전 수집본)의 `updatedAt`과 모든 영상의 `(videoId, views)`를 읽어,
  경과 시간 `deltaHours >= 0.25` 이고 `views >= prevViews` 인 영상은 `viewsPerHour = round((views - prevViews) / deltaHours, 1)` 로 계산합니다.
  직전 수집본에 없던 신규 영상·초기 실행·너무 짧은 간격·조회수 감소 시에는 기존 `views / max(경과시간 + 2.0, 2.0)` 으로 폴백합니다.
  근거 필드 `viewsPerHourSource`(=`"delta"` | `"avg"`), `deltaViews`, `deltaHours`, `deltaViewsPerHour` 가 항목마다 저장됩니다.
- **Google AdMob 하단 띠 배너(v0.3.0)**: `ui/components/AdBanner.kt`(AdView 320×50, 화면이 사라지면 `destroy()`) · `ads/AdsConfig.kt`(BuildConfig 값·형식 검사) ·
  `AndroidManifest.xml`(`com.google.android.gms.ads.APPLICATION_ID` 메타데이터, `com.google.android.gms.permission.AD_ID`)

## 하루 4번 자동 수집 (GitHub Actions)

`.github/workflows/update-rankings.yml`

- `schedule`: `cron: "0 0,6,12,18 * * *"` — UTC 00·06·12·18시 = **KST 09·15·21·03시**(하루 4번) + `workflow_dispatch` 수동 실행
- `permissions: contents: write`
- Python 3.11 환경에서 `python3 collector/fetch_rankings.py --workers 6` → `python3 collector/validate_rankings.py` 실행 (검증 실패 시 중단·배포 안 함)
- `fetch_rankings.py` 는 워크플로 수정 없이도 기본 경로 `public/rankings.json` 을 직전 수집본으로 자동으로 읽어 증가량(`delta`) 기반 `viewsPerHour` 를 계산합니다. (`--prev` 로 경로 변경, `--no-prev` 로 평균 속도만 사용 가능)
- 변경 사항이 있으면:
  1. `public/rankings.json`과 `app/src/main/assets/rankings.json`을 `main`에 커밋·푸시
  2. `gh-pages` 브랜치 루트에 `rankings.json` + `.nojekyll` 배포 (GitHub Pages가 `https://jjeremy1206-dot.github.io/ingeupdong/rankings.json`로 서빙)

## 폴더 구조

```
ingeupdong-android/
├── .github/workflows/update-rankings.yml  # 하루 4번 자동 수집·main 커밋·gh-pages 배포
├── app/src/main/
│   ├── assets/rankings.json               # 앱 번들 랭킹 데이터 (실제 수집 데이터)
│   ├── java/com/ingeupdong/android/
│   │   ├── MainActivity.kt
│   │   ├── ads/AdsConfig.kt               # AdMob 앱·배너 ID(BuildConfig)와 형식 검사
│   │   ├── data/ (RankingModels, RankingJson, RankingFilters, RankingRepository)
│   │   ├── ui/ (AppViewModel, InguepDongApp, components/RankingCard, components/AdBanner, theme/Theme)
│   │   └── util/ (Formatters, YoutubeLinks, Links=개인정보처리방침 URL)
│   └── res/ (아이콘·테마·문자열)
├── collector/
│   ├── fetch_rankings.py                  # 실제 유튜브 데이터 수집 스크립트 (증가량 기반 viewsPerHour 계산)
│   ├── channels.json                      # 수집 대상 채널 목록 (국내 119 · 국외 169)
│   ├── validate_rankings.py               # rankings.json 스키마·정렬·delta 근거 검증 CLI
│   ├── test_fetch_rankings.py             # 수집기 단위·스키마 테스트 (25개)
│   └── discover.py                        # 채널 ID 찾기 보조 스크립트
├── public/rankings.json                   # 원격 피드(GitHub Pages) 배포용 사본 (다음 수집의 직전 스냅샷)
├── public/privacy.html                    # 한국어 개인정보처리방침 (gh-pages 루트로 배포)
├── store/                                 # Play 스토어 등록 자료 (store-listing-ko.md, icon-512.png, feature-graphic-1024x500.png, make_store_graphics.py)
├── design/make_icon.py                    # 앱 아이콘 생성 스크립트 + icon_preview.png
└── app/src/test/...                       # Android 단위 테스트 21개 (debug·release 변형 각각)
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
4. 각 영상에 **시간당 조회수 증가 속도**를 계산합니다:
   - **직전 수집본이 있는 영상** (기본 경로 `public/rankings.json`, 같은 `videoId` 존재, `deltaHours = now - prev.updatedAt >= 0.25h`, `views >= prevViews`):
     `deltaViews = views - prevViews`, `viewsPerHour = round(deltaViews / deltaHours, 1)`, `viewsPerHourSource = "delta"`
     (증가량이 0이면 `viewsPerHour = 0.0` — 실제로 늘지 않은 영상은 급상승 목록 아래로 내려갑니다)
   - **신규 영상·초기 실행·너무 짧은 간격·조회수 감소(보정)**: `viewsPerHour = round(views / max(ageHours + 2.0, 2.0), 1)`, `viewsPerHourSource = "avg"` (갓 올라온 영상도 분모 최소 2시간)
5. 국내/국외 × 기간마다 **일반 영상 상위 60개 + 쇼츠 상위 60개**(총 120개)를 급상승순(`viewsPerHour` 내림차순, 동률이면 `views`·`videoId` 순)으로 합쳐 저장합니다.
   앱에서 `일반 영상`/`쇼츠` 필터를 고르면 각각 60개씩, 화면 순서대로 1, 2, 3… 순위가 매겨지며,
   `조회수순`으로 바꾸면 함께 저장된 `views`로 다시 정렬합니다.

### 채널 구성 (v0.2.0)

- **국내 119곳**: 예능·토크 36 · 이슈·정보 33 · 먹방·일상 13 · 게임 12 · 스포츠·기타 12 · **음악 13**
  - v0.1.0에서 국내 음악(아이돌 뮤비) 채널이 45곳(38%)으로 쏠려 있던 것을 13곳(11%)으로 줄이고,
    채널십오야·뜬뜬·TEO·빠더너스·크크조이(Joy), 사피엔스 스튜디오·보다 BODA·김작가 TV·KBS/EBS 다큐, 곽튜브·원지의하루·우정잉·만개의레시피,
    동수칸TV·랄로·강지·PAKA, SPOTV·MBC Sports+·KBS N SPORTS·스포타임 등 다양한 인기 채널을 보강했습니다.
  - 결과(2026-12-20 수집 기준) 국내 주간 120개 중 음악은 29개(24%), 월간 33개(28%), 일간 8개(7%)로 v0.1.0(주간 65·월간 74개)보다 크게 낮아졌습니다.
- **국외 169곳**: 기존 구성 유지 (스포츠·뉴스·게임·코미디·크리에이터·테크 등)

### `rankings.json` 스키마 (schemaVersion 1)

```jsonc
{
  "schemaVersion": 1,
  "app": "인급동",
  "updatedAt": "2026-12-20T08:41:27Z",     // UTC, 앱에서 KST로 표시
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
| `rank` | 합친 목록 기준 순위(기본 정렬 = `viewsPerHour` 내림차순, 앱 화면은 필터 적용 후 순서대로 다시 번호를 매김) |
| `videoId` | 유튜브 영상 ID (11자) |
| `title` | 영상 제목 (원문) |
| `channelId` / `channelName` | 채널 |
| `category` | 수집 채널 분류 (국내: 예능·토크, 이슈·정보, 먹방·일상, 게임, 스포츠·기타, 음악 / 국외: 스포츠, 뉴스, 게임, 크리에이터 등) |
| `views` | 누적 조회수(정수) |
| `viewsPerHour` | **시간당 조회수 증가 속도** — 기본 정렬 기준. `delta`면 `deltaViewsPerHour`, `avg`면 `round(views / max(경과시간 + 2.0, 2.0), 1)` |
| `viewsPerHourSource` | `"delta"`(직전 수집본 대비 실제 증가량) 또는 `"avg"`(평균 속도 폴백) |
| `deltaViews` / `deltaHours` / `deltaViewsPerHour` | `delta`일 때의 근거: 증가 조회수(정수), 수집 간 경과 시간(시간, 소수 셋째 자리), `round(deltaViews / deltaHours, 1)`. `avg`면 모두 `null` |
| `viewsApprox` | `true`면 동영상 탭의 반올림 표시값(`55M` 등) 기반 근사치 |
| `publishedAt` | 업로드 시각(UTC ISO-8601) |
| `durationSeconds` / `durationText` | 일반 영상 길이(초 / `3:20`). 쇼츠는 null |
| `isShort` | 쇼츠 여부 |
| `thumbnailUrl` | `https://i.ytimg.com/vi/<id>/hqdefault.jpg` |
| `url` | `https://www.youtube.com/watch?v=<id>` 또는 `https://www.youtube.com/shorts/<id>` |

### 원격 피드 · 개인정보처리방침 배포 (gh-pages)

`gh-pages` 브랜치 루트에는 `rankings.json`, `privacy.html`, `.nojekyll` 이 있습니다.

- 랭킹 피드: https://jjeremy1206-dot.github.io/ingeupdong/rankings.json (**HTTP 200**) — GitHub Actions가 하루 4번 자동 갱신
- 개인정보처리방침: https://jjeremy1206-dot.github.io/ingeupdong/privacy.html (**HTTP 200**) — 앱 정보 다이얼로그의 "개인정보처리방침 열기 ›" 버튼으로 연결
- 원격 피드가 없거나 연결할 수 없으면 앱은 조용히 내장 `assets/rankings.json`(또는 이전에 받아 둔 `filesDir/rankings_remote_cache.json`)을 사용합니다.
- 워크플로는 `rankings.json` 과 `.nojekyll` 만 자동 배포하므로 `privacy.html` 은 `gh-pages` 브랜치에 직접 커밋해 두면 이후 자동 배포에도 유지됩니다.

### 개인정보처리방침 · 광고(AdMob) 설정

- **AdMob ID 주입 구조**(tv-matjip-android 와 동일): `local.properties` 의 `ADMOB_APP_ID` / `ADMOB_BANNER_ID` → `manifestPlaceholders["admobAppId"]`(AndroidManifest `com.google.android.gms.ads.APPLICATION_ID`) + `BuildConfig.ADMOB_APP_ID` / `ADMOB_BANNER_ID`.
  값이 없으면 Google 공식 테스트 ID(`ca-app-pub-3940256099942544~3347511713` / `ca-app-pub-3940256099942544/6300978111`)가 들어갑니다.
- **개인정보처리방침**: `public/privacy.html` (한국어, 광고·ADID·맞춤형 광고 거부 방법, YouTube 이미지·영상 연결, 수집 없음 안내). 앱의 `util/Links.kt` `AppLinks.PRIVACY_POLICY_URL` 와 같습니다.

## 빌드 · 테스트 · 릴리스 서명

```bash
export JAVA_HOME=/workspace/.toolchain/jdk17
export ANDROID_HOME=/workspace/.toolchain/sdk
cd /workspace/ingeupdong-android

# 단위 테스트 (debug·release 변형 각 21개)
./gradlew --no-daemon test

# 릴리스 서명 빌드 (local.properties 에 RELEASE_STORE_FILE/PASSWORD/KEY_ALIAS/KEY_PASSWORD 가 있으면 release 서명)
./gradlew --no-daemon bundleRelease assembleRelease
cp app/build/outputs/bundle/release/app-release.aab /workspace/downloads/ingeupdong-v0.3.0.aab
cp app/build/outputs/apk/release/app-release.apk        /workspace/downloads/ingeupdong-v0.3.0.apk

# 서명 검증
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --verbose --print-certs /workspace/downloads/ingeupdong-v0.3.0.apk
$JAVA_HOME/bin/jarsigner -verify -verbose -certs /workspace/downloads/ingeupdong-v0.3.0.aab
```

- **릴리스 업로드 키**(저장소 밖, git 제외): `/workspace/.keys/ingeupdong-upload.jks` / 비밀번호 `/workspace/.keys/ingeupdong-upload.txt`
  (alias `ingeupdong-upload`, RSA 2048, 유효기간 30년(10950일), SHA-256 `3A:F5:33:5C:…:56:D9`). `local.properties` 에 연결되어 있고 `.gitignore` 로 제외됩니다.
- Android 단위 테스트 21개(변형별): `FormattersTest`, `YoutubeLinksTest`, `AppLinksTest`(개인정보처리방침 URL), `AdsConfigTest`(AdMob ID 형식·테스트 모드), `RankingDataTest`(번들 `rankings.json` 파싱·필터별 개수·급상승순/조회수순 정렬·카테고리 필터·URL 규칙·delta 근거 필드 일관성, JSON 파싱 실패 처리, 최신 문서 선택)
- 수집기 테스트: `collector/test_fetch_rankings.py` (총 25개) — 조회수/길이/상대시각/월 단위 처리 파싱, `viewsPerHour` 공식, RSS·채널 페이지 파싱(영문·국문), 기간 창·급상승순 선택·유형별 상위 선택, 직전 스냅샷 로딩·delta 계산·폴백(신규·짧은 간격·감소)·delta 검증, 스키마 검증(정렬·공식 일치), 채널 구성 균형, 실제 번들 데이터 검증

## 알려진 한계

- 무료 공개 경로(채널 RSS는 최근 15개 업로드)만 사용하므로, 한 채널의 모든 영상을 전수 조사하는 것은 아닙니다. 수집 대상 288개 채널(국내 119·국외 169)의 최근 업로드 기준입니다.
- 동영상 탭에서 보강한 항목은 조회수·업로드 시각이 YouTube 표시값 기반 근사치(`viewsApprox: true`)입니다. `viewsPerHour` 계산과 정렬에는 이 값을 그대로 사용합니다.
- 조회수는 수집 시점 기준이며 이후 변동됩니다. `viewsPerHour`는 수집 시점의 `views`와 `updatedAt` 기준 값입니다.
- `delta` 기반 `viewsPerHour`는 직전 수집본과의 간격이 짧을수록(최소 0.25시간) 반올림 오차가 커집니다. 두 수집본 사이 조회수가 그대로면(특히 `viewsApprox: true` 근사치 영상) `viewsPerHour = 0.0` 으로 계산되어 목록 아래로 내려갑니다.
- GitHub Actions의 예약 실행은 GitHub 사정으로 몇 분~수십 분 지연될 수 있습니다.
- 광고는 현재 Google 공식 테스트 ID로 빌드되어 테스트 광고만 표시됩니다. 실제 수익을 내려면 `local.properties` 에 AdMob 실 ID를 넣고 다시 빌드해야 합니다.
