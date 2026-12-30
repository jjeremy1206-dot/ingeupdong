# 인급동 (Ingeupdong) v0.6.3

유튜브 인기 급상승(인급동) 영상을 **국내 | 국외**, **주간 | 월간 | 일간**, **전체 | 일반 영상 | 쇼츠**, **카테고리**로 나눠
**급상승순(직전 기준 관측 대비 시간당 조회수 증가량)** 또는 **조회수순**으로 보여 주는 안드로이드 앱입니다.
유료 YouTube Data API 키 없이, YouTube가 공개하는 **채널 RSS**와 **공개 채널 페이지**만으로 실제 영상 데이터를 수집했습니다.

- 패키지명: `com.ingeupdong.android`
- 앱 표시 이름: `인급동`
- `minSdk` 26 / `compileSdk`·`targetSdk` 36
- `versionCode` 9 / `versionName` `0.6.3`
- 배포 파일 (GitHub Release **`v0.6.3`** 자산, 둘 다 업로드 키 `CN=Ingeupdong` 서명):
  - [`ingeupdong-v0.6.3.apk`](https://github.com/jjeremy1206-dot/ingeupdong/releases/download/v0.6.3/ingeupdong-v0.6.3.apk) — 직접 설치용 (로컬 사본 `downloads/ingeupdong-v0.6.3.apk`)
  - [`ingeupdong-v0.6.3.aab`](https://github.com/jjeremy1206-dot/ingeupdong/releases/download/v0.6.3/ingeupdong-v0.6.3.aab) — Play Console 업로드용 (로컬 사본 `downloads/ingeupdong-v0.6.3.aab`)
  - Release 페이지: https://github.com/jjeremy1206-dot/ingeupdong/releases/tag/v0.6.3
- 개인정보처리방침: https://jjeremy1206-dot.github.io/ingeupdong/privacy.html (`public/privacy.html` → `gh-pages` 루트)
- 광고: 화면 최하단 Google AdMob 띠 배너(`play-services-ads 23.6.0`) — v0.6.2부터 실 AdMob ID 적용 (앱 ID `ca-app-pub-4102758359140001~3792896888` · 배너 단위 ID `ca-app-pub-4102758359140001/6794464749`, git 제외 `local.properties` 에서 주입)
- 스토어 등록 자료: `store/store-listing-ko.md`, `store/icon-512.png`, `store/feature-graphic-1024x500.png`, `store/screenshots/` 6장

## 기능 (v0.6.3)

- **영상·채널 즐겨찾기(2026-12-30 구현, 기기 저장 · 회원가입 없음)**:
  - **영상 즐겨찾기(☆/★)**: 랭킹 카드(목록·검색 결과) 썸네일 **왼쪽 위 ☆**를 누르면 즉시 저장되고 ★로 바뀝니다. 저장할 때 `videoId · 제목 · 채널명 · 채널ID · 썸네일 URL · 유튜브 URL · 쇼츠 여부 · 길이 · 조회수 · 시간당 조회수 · 업로드 시각 · 카테고리 · 저장 시각`을 스냅샷으로 남기므로 **랭킹이 갱신되어 목록에서 사라진 영상도 ★ 즐겨찾기에서 다시 보고 유튜브로 열 수 있습니다**.
  - **채널 즐겨찾기(☆/★)**: 랭킹 카드의 **채널명 옆 ☆**를 누르면 그 영상의 채널이 저장됩니다(채널ID 우선, 없으면 채널명). ★ 즐겨찾기 > **채널** 탭에서 즐겨찾기한 채널마다 **지금 랭킹 데이터(국내/국외 × 일간/주간/월간)에 올라 있는 급상승 영상**을 시간당 조회수 순으로 모아 보여 주고(채널당 최대 10개 + "외 N개" 안내, 목록·순위 뱃지 포함), 그 영상 카드에서도 영상 ☆ 저장/해제와 유튜브 열기가 됩니다. 지금 랭킹에 영상이 없는 채널도 목록에는 그대로 남고 "지금 랭킹에 영상 없음"으로 표시됩니다.
  - **★ 즐겨찾기 탭**: 상단 세그먼트를 `국내 | 국외 | ★ 즐겨찾기` 3단으로 늘려 ★ 즐겨찾기를 누르면 즐겨찾기 화면이 열립니다(기기 뒤로 가기·국내/국외 탭으로 랭킹 복귀). 화면 안의 `[영상 N] | [채널 M]` 서브 탭으로 전환하고, 저장 항목이 없으면 빈 상태 안내를 보여 줍니다. 영상 탭은 최근 저장 순으로 "12월 30일 저장" 뱃지와 함께 스냅샷 카드를 그리며, ★를 다시 누르면 즉시 해제됩니다.
  - 저장: `SharedPreferences`(`ingeupdong_favorites_prefs` 의 `favorite_videos`·`favorite_channels`, JSON) — 기기에만 보관. 구현: `favorites/FavoritesModels.kt`(`FavoriteVideo`·`FavoriteChannel`·`FavoriteTab`), `favorites/FavoritesLogic.kt`(토글·`FavoritesCodec`·`risingVideosForChannel`), `favorites/FavoritesStore.kt`, `ui/FavoritesScreen.kt`(`FavoritesContent`), `ui/components/RankingCard.kt`(별표 2종·`showRank`), `ui/AppViewModel.kt`(즐겨찾기 상태·토글), `ui/InguepDongApp.kt`(`TopSegment`), `util/Formatters.kt`(`formatSavedAtKr`). 단위 테스트: `FavoritesStoreTest`(14).
- **앱 내 통합 검색(v0.6.3)**:
  - 상단 헤더의 **돋보기 버튼**을 누르면 검색 입력창이 열립니다(기기 뒤로 가기·뒤로 화살표로 닫기, 닫으면 검색어가 비워집니다).
  - 검색어는 앞뒤 공백을 제거하고 대소문자를 무시하며, **영상 제목(`title`)**과 **채널명(`channelName`)**으로 찾습니다.
  - 지금 보고 있는 탭과 무관하게 **수집된 전체 랭킹 데이터**(국내/국외 × 주간/월간/일간 × 일반/쇼츠)에서 찾고, 같은 `videoId` 가 여러 목록에 있어도 한 건으로 합칩니다. 각 카드에는 `국내 일간 2위`, `국내 주간 2위 · 쇼츠` 같은 뱃지로 어느 목록·순위·구분인지 표시합니다(정렬: 제목 일치 → 가장 높은 순위 → 조회수).
  - 결과가 없으면 안내 문구와 **"유튜브에서 바로 검색하기"** 버튼을 보여 주고, 누르면 `https://www.youtube.com/results?search_query={URL 인코딩된 검색어}` 를 외부 유튜브 앱/브라우저로 엽니다(공백은 `%20`, UTF-8 인코딩).
  - 구현: `data/RankingFilters.kt`(`SearchOccurrence`·`RankingSearchHit`·`searchRankings`), `ui/AppViewModel.kt`(`searchVisible`·`searchQuery` 상태와 `openedSearch`·`closedSearch`·`withSearchQuery`·`isSearching`·`searchResults`, `openSearch`·`closeSearch`·`setSearchQuery`), `util/YoutubeLinks.kt`(`youtubeSearchUrl`·`encodeYoutubeQuery`), `ui/InguepDongApp.kt`(`SearchInputBar`·`SearchContent`·`SearchNoResult`), `ui/components/RankingCard.kt`(뱃지 문구·순위 변동 숨김 옵션).
  - 단위 테스트: `RankingSearchTest`(8), `AppViewModelSearchTest`(7), `YoutubeLinksTest`(5 — 검색 주소 인코딩 포함).
- **`요리` 카테고리 추가(2026-12-21, 데이터 갱신)**: 앱 버전은 v0.6.3 그대로이며, 앱이 `rankings.json`의 `category`를 동적으로 읽으므로 APK/AAB 재빌드·재설치 없이 바로 반영됩니다.
  - 기존 국내 채널 중 요리·레시피·셰프·베이킹 중심 61곳을 `요리`로 재분류했습니다(백종원 PAIK JONG WON·승우아빠·육식맨 YOOXICMAN·1분요리 뚝딱이형·취미로 요리하는 남자 Yonam·정호영의 오늘도 요리 Kitchen Caden·이연복의 복주머니·수빙수tv sooBingsoo 등). 단순 먹방·일상 채널은 `먹방·일상`을 유지했습니다.
  - YouTube 공개 검색 + 채널 RSS 검증(실제 `UC…` ID·최근 30일 내 업로드·ID/이름 중복 없음)으로 한국 인기 요리·베이킹·셰프·레시피 채널 61곳을 추가했습니다(김대석 셰프TV·아하부장_JOHNCOOK·임성근 임짱TV·여경옥의 옥사부tv·셰프이원일·빅마마 이혜정·강레오 걍레오·알토란 - 집밥 레시피·진영 Jinyeong·J'adore자도르·Benny Cake베니 케이크·쿡톡 (빛 & 소금)·추추의 한끼식사 등). 최근 30일 내 업로드가 없는 후보(예: 쿠킹하루 Cooking Haru, 최근 업로드 64일 전)는 제외했습니다.
  - 국외는 기존 `음식` 카테고리 5곳(Nick DiGiovanni·Gordon Ramsay·Joshua Weissman·Jamie Oliver·Tasty)을 `요리`로 바꾸고, Binging with Babish·Maangchi·kennysong·NYT Cooking·Allrecipes 5곳을 추가했습니다.
  - 결과: 국내 `요리` 122곳 · 국외 `요리` 10곳, 전체 국내 3,223곳 · 국외 174곳 · 총 3,397곳. 닉네임은 채널 RSS 피드 제목 기준입니다.
  - 보수적 영상 단위 보정 규칙 `recipe_title`을 추가했습니다(요리 계열 채널명 + 제목의 조리법 신호 + 음식 신호가 모두 있을 때만 `요리`로 보정).
  - `public/rankings.json` 국내 `요리` 영상: 일간 5 · 주간 3 · 월간 5 (예: 빵실베이킹 BBangsil, NamCook 남쿡, 라꼰즈 | Rakkonz, 만원요리 최씨남매, 고기남자). 국외 `요리`: 일간 10 · 주간 10 · 월간 15.
- **국내 채널 대폭 확장 · 직캠·반려동물 보강(2026-12-21, 데이터 갱신)**: 앱 버전은 v0.6.3 그대로(서버 데이터 `channels.json`·`rankings.json`·`history.json` 만 갱신, APK/AAB 재빌드는 없음).
  - **국내 348곳 → 3,162곳(+2,814곳)**, 국외 169곳 유지 — 총 **3,331곳**.
  - 필수 추가: **서재로** (`서재로36`, `UCf-k_BU6RbS42L7MJXzovaA`, `여행`), **채코제** (`채코제 Channel Korean Jay`, `UCaoqDZPllYXLAH_5OBRLLrw`, `여행`), **찰스엔터** (`UCCZ-gBdN59pF39tbm16xvdQ`, `예능·토크`).
  - 반려동물: **강형욱의 보듬TV**(`UCee1MvXr6E8qC_d2WEYTU5g`, `먹방·일상`), SBS TV동물농장x애니멀봐, KBS동물티비 애니멀포유, 베니패밀리, 언더월드, MochaMilk, 크집사, 집나간햄지, 냥이아빠, 홍설 HONG SNOW, 고양이산책, 윤샘의 마이펫상담소, 고양이탐정, 사모예드 티코, 보더로운생활, 올웨이즈 럭키, 빵지언니, 동물구조119, 24시 예은동물의료센터, 고양아치네, 이상한 동물농장 등.
  - 직캠·퍼포먼스: **M2** (`UCTQVIXvcHrR9jYoJ6qaBAow`), **STUDIO CHOOM [스튜디오 춤]** (`UCEIi7zFR_wE23jFncVtd6-A`), SBSKPOP X INKIGAYO, SBSKPOP ZOOM, ALL THE K-POP, KBS 레전드 케이팝, K-POP 날것이 좋아, 1MILLION Dance Studio·1MILLION Class Videos, JustJerk Dance Academy, Fancam Bot, K-PLANET, 모두의직캠, Cam ECU, 짜가 JJa Ga, chulwoo철우·chulwoo 2018철우, Bamp VIDEO 8K, mang2goon, [직캠/FANCAM]수원촌놈, VZ FANCAM, KPOP Studio Fancams, WINDFALL FANCAM, 직캠연구소, DodongFancam도동직캠, ChaeCam, 사악키, Luz Liz, chrono, alan_0317, Spinel CAM, connect, w3nd4y, FCam, 야치동 등.
  - 분야별 국내 채널(2026-12-21 기준): 예능·토크 327 · 이슈·정보 599 · 먹방·일상 724 · 여행 145 · 게임 275 · 스포츠·기타 295 · **음악 318(전체의 10.1%)** · IT·과학 268 · 영화 107 · 드라마 42 · 키즈 62.
  - 채널 선정: 공개 한국 유튜브 랭킹·크리에이터 목록(toptube365·channelmoa·noxinfluencer 등)과 YouTube 공개 채널·영상 검색으로 후보를 모은 뒤, 채널 RSS로 실제 `UC…` ID·채널명과 **최근 30일 내 업로드**를 확인한 활성 채널만 추가했습니다(구독자 5만 이상 + 직캠·반려동물·요청 채널 소수 보강, 외국 전용 채널 제외). 기존·신규 ID·이름 중복 0.
  - 수집 시간: `python3 collector/fetch_rankings.py --workers 10` 전체 실행 **189초**(국내 3162/3162곳 179.0초 · 국외 169/169곳 9.0초, 2026-12-21 00:37 KST 실행). 워크플로 기본 `--workers 6` 도 GitHub Actions(6시간 주기, timeout 20분) 한도 안에서 충분합니다.
  - **랭킹 상한 확대(2026-12-21)**: 기간별 형식당 60위(120개) → **형식당 200위(일반 200 + 쇼츠 200 = 기간별 400개)**. `collector/fetch_rankings.py --workers 10` 재수집 기준 `rankings.json` 1,873,824 bytes(gzip 386,699 bytes), `updatedAt` `2026-12-20T15:49:58Z`, `collector/history.json` 37,517항목. 앱 버전은 v0.6.3 그대로(서버 데이터만 갱신).
- **채널 대폭 확장(v0.6.3)**:
  - **국내 120곳 → 348곳(+228곳)**, 국외 169곳 유지 — 총 **517곳**.
  - 필수 추가: **안녕하세요원이입니다잘부탁드립니다**(`UCWpY0eSJtyO-qNAPbKFRSSg`, `@helloiamwoninicetomeetyou`, 카테고리 `예능·토크`).
  - 분야별 국내 채널: 예능·토크 58 · 이슈·정보 74(시사·경제 포함) · 먹방·일상 39 · 스포츠·기타 32 · 게임 31 · 여행 30 · 음악 23(전체의 6.6%) · IT·과학 18 · 드라마 16 · 키즈 14 · 영화 13.
  - 국내 신규 카테고리로 `IT·과학`, `영화`, `드라마`, `키즈` 를 추가했습니다(기존 `이슈·정보` 는 시사·경제, `스포츠·기타` 는 스포츠를 포함).
  - 모든 추가 채널은 YouTube 공개 검색·채널 RSS/채널 페이지로 실제 `UC…` ID·채널명을 확인하고 최근 30일 안에 업로드가 있는 활발한 채널만 넣었으며, 기존·신규 채널 사이 ID·이름 중복을 제거했습니다.
  - 수집 시간: `python3 collector/fetch_rankings.py --workers 6` 전체 실행 **43초**(국내 348/348곳 29.3초 · 국외 169/169곳 12.9초, 2026-12-20 23:59 KST 실행).
  - `안녕하세요원이입니다잘부탁드립니다` 의 6시간 전 업로드 영상(`AGNx3m1KJOQ`, `안녕하세요원이입니다잘부탁드립니다`, 조회수 1,059,266회)이 국내 일간·주간·월간 모두 **2위**로 수집·반영된 것을 확인했습니다.
- **실 AdMob 광고 전환 · 피처 그래픽 부제목 통일(v0.6.2)**:
  - `local.properties` 의 `ADMOB_APP_ID`·`ADMOB_BANNER_ID` 에 실 AdMob ID(앱 `ca-app-pub-4102758359140001~3792896888`, 배너 `ca-app-pub-4102758359140001/6794464749`)를 넣어 릴리스 AAB/APK 에 적용했습니다. 빌드된 AAB·APK 의 `com.google.android.gms.ads.APPLICATION_ID` 메타데이터가 실 ID이고 테스트 ID가 아닌 것을 확인했습니다(`BuildConfig.ADMOB_APP_ID`·`ADMOB_BANNER_ID` 도 실 ID). `app-ads.txt`(https://jjeremy1206-dot.github.io/app-ads.txt)는 HTTP 200 · `pub-4102758359140001` 포함을 재확인했습니다.
  - `store/make_store_graphics.py` 의 `SUBTITLE` 을 `유튜브 인기 급상승 랭킹` → `인기 급상승 랭킹`으로 수정해 `store/feature-graphic-1024x500.png`(1024×500 PNG)를 재생성했습니다.
  - 정보 다이얼로그 스토어 스크린샷 `06-info-dialog.png` 도 `인급동 v0.6.2` 표기에 맞춰 다시 캡처했습니다.
- **마무리 폴리싱(v0.6.1)**:
  - **앱 부제목 통일**: 헤더와 정보 다이얼로그의 부제목을 스토어 이름과 맞춰 `인기 급상승 랭킹`으로 변경했습니다(기존 `유튜브 인기 급상승 랭킹`). 데이터 출처 표시(`데이터 기준: YouTube 공개 채널 RSS·채널 페이지에서 수집한 실제 조회수`)와 비공식 고지는 그대로 유지합니다.
  - **360dp 좁은 화면 카드 레이아웃 수정**: 360dp 폭에서 카드의 `조회수 · 업로드 시각 · 영상 길이` 메타 줄이 한 줄에 다 들어가지 않아 영상 길이 텍스트(`12:34` 등)가 0폭으로 세로 꺾이던 문제를 `ui/components/RankingCard.kt`에서 `FlowRow`(`ExperimentalLayoutApi`)로 바꿔 해결했습니다. 각 항목은 `maxLines = 1, softWrap = false` 토큰(`CardMetaText`)으로 두어 찌그러지지 않게 하고, 폭이 모자라면 자연스럽게 다음 줄로 흐릅니다. 360dp(1080×1920@480dpi) JVM 렌더로 세로 꺾임이 사라진 것을 확인했습니다(임시 확인 파일은 커밋하지 않음).
  - **스토어 스크린샷 6장 재생성**: 첫 번째 `01-domestic-daily.png`를 스크롤하지 않은 맨 위 상태(상단 `국내|국외` · 기간/영상/카테고리 필터 · 정렬 · 1위부터)로 다시 캡처하고, 부제목 변경이 반영되도록 6장 전체를 다시 렌더했습니다(모두 1080×1920, 광고 미노출).
- **오래된 데이터 안내 배너(v0.6.0)**: 화면에 표시 중인 문서의 `updatedAt`(ISO-8601 UTC)이 기기 현재 시각보다 **12시간 이상** 오래됐으면 목록 맨 위에 얇은 안내 배너를 표시합니다:
  `데이터 갱신이 늦어지고 있어요 · 마지막 갱신 {M월 d일 HH:mm}` (Asia/Seoul 24시간제, 예: `12월 20일 21:00`). **12시간 미만**이면 아무것도 표시하지 않습니다.
  원격 피드를 표시할 때뿐 아니라 **내장 데이터(`assets/rankings.json`)만 표시 중일 때도 같은 규칙**을 적용합니다(현재 표시 중인 `document.updatedAt` 기준).
  배너는 눌러도 아무 동작이 없고(클릭 처리 없음), 헤더의 새로고침 버튼은 기존 위치 그대로입니다. `updatedAt` 누락·파싱 실패·미래 시각이면 배너를 표시하지 않습니다.
  구현: `util/StaleData.kt`(`isDataStale`·`staleDataBannerText`·`formatLastUpdatedNoticeKr`), `ui/InguepDongApp.kt` 의 `InguepDongScreen` → `StaleDataBanner`.
  화면 본체를 `InguepDongScreen(state, ...)` 로 분리해 ViewModel 없이도 같은 화면을 렌더할 수 있게 했고, 스토어 스크린샷 캡처에서는 `showAd = false` 로 하단 AdMob 배너 영역을 그리지 않습니다.
- **순위 변동 표시(v0.5.0)**: 수집기가 새 순위를 만들기 전에 기존 `public/rankings.json`의 **지역 × 기간 × 형식(일반/쇼츠)**별 직전 순위표를 읽어 각 항목에
  `rank`, `previousRank`(직전 같은 지역·기간·형식 목록 순위, 없으면 null), `rankDelta`(`previousRank - rank`, 없으면 null), `isNewEntry`(직전 목록에 없으면 true)를 기록합니다.
  파일이 없거나 깨졌으면 변동 없이 `previousRank=null, rankDelta=null, isNewEntry=true`로 진행하며, 수집 간격이 짧아도 순위 변동은 직전 수집본 기준으로 그대로 기록합니다.
  카드의 순위 숫자 옆(아래)에 상승 `▲3`(빨강 계열), 하락 `▼2`(파랑 계열), 동일 `–`, 신규 진입 `NEW` 배지를 표시하며,
  이 변동 표시는 **조회수순 전환이나 카테고리 필터에서도 급상승순 전체 순위 기준 값 고정**입니다(필터 안 순위 재계산 없음).
- **카테고리 오분류 보정(v0.5.0)**: 기본은 채널 카테고리(`channels.json`)를 유지하고, 그 위에 제목·채널 기반의 보수적인 영상 단위 규칙표 `collector/category_rules.py`를 적용합니다.
  - `movie_review` → `영화`: 영화 키워드(마블·어벤져스·둠스데이·영화 등)와 리뷰·예고편·티저·해석 같은 신호가 함께 있을 때만 (예: 우정잉의 《어벤져스: 둠스데이》 리뷰가 `먹방·일상` → `영화`)
  - `broadcast_drama` → `드라마`: KBS Drama·MBCdrama·SBS Drama·tvN DRAMA 채널의 제목에 드라마·선공개·회차(`41화` 등)·예고가 있을 때만 (예: KBS Drama `[41화 선공개]`가 `예능·토크` → `드라마`)
  - `kids_channel` → `키즈`: 핑크퐁·뽀로로 채널이 `스포츠·기타`로 묶여 있으면 `키즈`
  - 애매하면 보정하지 않고 채널 카테고리를 유지하며, 각 항목에 `categorySource`(`"rule"` | `"channel"`)를 기록합니다.
- **관심 카테고리 알림(v0.5.0)**: 정보 다이얼로그의 **"관심 카테고리 알림"** 섹션에서 국내 카테고리를 복수 선택(기본 모두 꺼짐)합니다.
  `새 1위 알림` 토글과 독립 동작하며, Android 13+(API 33+) `POST_NOTIFICATIONS` 권한은 처음 켤 때만 요청하고 거부 시 꺼진 상태로 되돌리고 한 줄로 안내합니다.
  기존 `NewTopCheckWorker`(WorkManager 6시간 주기)에 얹어(새 작업 없음) 선택한 카테고리마다 **국내 일간** 목록의 해당 카테고리 1위 `videoId`를 저장값과 비교합니다.
  바뀌면 로컬 알림 1건(제목 `{카테고리} 카테고리 새 1위`, 본문 `영상 제목 · 채널명`)을 띄우고, 처음 켰을 때는 기준만 저장하며 알림은 보내지 않습니다. `updatedAt`이 같으면 스킵합니다.
  스팸 방지로 **카테고리당 24시간 최대 1건**, 여러 카테고리가 동시에 바뀌어도 **전체 합쳐 최대 3건**이며, 알림을 탭하면 앱이 열려 **국내 일간 + 해당 카테고리 필터**로 이동합니다. 국외 카테고리는 제외합니다.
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
- 정보 다이얼로그(우측 상단 ⓘ 또는 목록 하단 탭): 갱신 시각(KST), 수집 채널 수, 데이터 기준(기간·정렬 공식 안내), **알림(새 1위 알림·관심 카테고리 알림)**, 원격 피드 주소, 광고·개인정보 안내와 **개인정보처리방침 열기** 버튼, 새로고침 버튼
- **정확 조회수만 증가량 계산(v0.4.0)**: 근사 조회수(`viewsApprox: true`, 채널 동영상 탭의 반올림 표시값)는 증가량 계산에서 **완전 제외**합니다.
  현재 관측이나 기준 관측 중 하나라도 근사치면 `viewsPerHourSource = "avg"`, `deltaViews/deltaHours/deltaViewsPerHour = null` 이며, 근사 관측은 `collector/history.json` 의 기준점(anchor)을 절대 덮어쓰지 않습니다.
- **전체 후보 히스토리 + 최소 1시간 간격(v0.4.0)**: `collector/history.json` 에 순위 400개(형식당 200개)로 자르기 **전** 전체 후보(정확 조회수)의 기준 관측을 `videoId` 별로 저장합니다
  (`{ "<videoId>": { "anchorViews", "anchorSeenAt", "lastDeltaViewsPerHour", "lastDeltaHours" } }`, 35일 넘게 갱신되지 않은 항목은 삭제).
  경과 시간이 **1시간 이상(`>= 1.0`)** 이면 `round((views - anchorViews) / 경과 시간, 1)` 로 계산하고 기준점을 현재 관측으로 옮깁니다(증가량이 음수면 `avg` 폴백, 기준점 유지).
  **1시간 미만**이면 새로 계산하지 않고 직전에 측정한 증가 속도(`lastDeltaViewsPerHour`·`lastDeltaHours`, `lastDeltaHours >= 1.0`)를 그대로 쓰며 기준점은 옮기지 않습니다.
  기준점이 없으면 현재 관측을 기준점으로 저장하고 이번엔 `avg` 입니다. 근거 필드 `viewsPerHourSource`(=`"delta"` | `"avg"`), `deltaViews`, `deltaHours`, `deltaViewsPerHour` 가 항목마다 저장됩니다.
- **새 1위 로컬 알림(v0.4.0)**: 정보 다이얼로그의 **알림** 영역에서 **"새 1위 알림"** 토글(기본 꺼짐)을 켜면,
  `WorkManager` 주기 작업(`NewTopCheckWorker`, **6시간**, `NetworkType.CONNECTED`, exact alarm 미사용)이 원격 `rankings.json` 을 받아 **국내 일간 1위**와 **국외 일간 1위**의 `videoId` 를 기기에 저장된 기준과 비교합니다.
  처음 켤 때는 기준(`updatedAt`, 국내/국외 일간 1위 `videoId`)만 저장하고 알림을 보내지 않으며, `updatedAt` 이 같으면 건너뜁니다. 1위가 바뀌면 제목 `국내 인급동 새 1위` / `국외 인급동 새 1위`, 본문에 영상 제목·채널명으로 로컬 알림을 띄웁니다(동시 변경 시 각각 1건, 최대 2건).
  알림을 탭하면 앱이 열려 해당 영상이 있는 탭(**국내/국외 · 일간**)으로 이동합니다(유튜브로 바로 보내지 않음).
  Android 13+(API 33+)의 `POST_NOTIFICATIONS` 권한은 **토글을 켤 때만** 요청하고, 거부하면 토글을 꺼진 상태로 되돌리고 이유를 한 줄로 안내합니다.
- **진짜 급상승 속도(v0.3.0)**: 수집기가 `collector/history.json` 의 기준 관측과 비교해 급상승 속도를 계산합니다(위 v0.4.0 규칙 적용).
  근거 필드 `viewsPerHourSource`(=`"delta"` | `"avg"`), `deltaViews`, `deltaHours`, `deltaViewsPerHour` 가 항목마다 저장됩니다.
- **Google AdMob 하단 띠 배너(v0.3.0)**: `ui/components/AdBanner.kt`(AdView 320×50, 화면이 사라지면 `destroy()`) · `ads/AdsConfig.kt`(BuildConfig 값·형식 검사) ·
  `AndroidManifest.xml`(`com.google.android.gms.ads.APPLICATION_ID` 메타데이터, `com.google.android.gms.permission.AD_ID`)

## 하루 4번 자동 수집 (GitHub Actions)

`.github/workflows/update-rankings.yml`

- `schedule`: **하루 4회 자동 수집** — `cron: "47 17,23,5,11 * * *"`(UTC 17:47·23:47·05:47·11:47 = KST 02:47·08:47·14:47·20:47, 정각 고부하 회피) + `workflow_dispatch` 수동 실행
- `permissions: contents: write`
- Python 3.11 환경에서 `python3 collector/fetch_rankings.py --workers 6` → `python3 collector/validate_rankings.py` 실행 (검증 실패 시 중단·배포 안 함)
- `fetch_rankings.py` 는 기본 경로 `collector/history.json` 을 전체 후보 히스토리로 읽고 갱신합니다. (`--history` 로 경로 변경, `--history-max-age-days` 기본 35일)
  순위 변동 비교에는 기본 경로 `public/rankings.json` 을 새 순위를 쓰기 전에 읽습니다(`--previous` 로 변경).
  워크플로(`.github/workflows/update-rankings.yml`)의 커밋 단계는 `collector/history.json` 도 `git diff` 확인·`git add` 대상에 포함합니다(v0.4.0에서 반영됨).
- 변경 사항이 있으면:
  1. `public/rankings.json`, `app/src/main/assets/rankings.json`, `collector/history.json` 을 `main`에 커밋·푸시
  2. `gh-pages` 브랜치 루트에 `rankings.json` + `.nojekyll` 배포 (GitHub Pages가 `https://jjeremy1206-dot.github.io/ingeupdong/rankings.json`로 서빙)

## 폴더 구조

```
ingeupdong-android/
├── .github/workflows/update-rankings.yml  # 하루 4번 자동 수집·main 커밋·gh-pages 배포
├── app/src/main/
│   ├── assets/rankings.json               # 앱 번들 랭킹 데이터 (실제 수집 데이터)
│   ├── java/com/ingeupdong/android/
│   │   ├── MainActivity.kt               # 알림 탭 인텐트(국내/국외 · 일간 · 카테고리) 수신
│   │   ├── ads/AdsConfig.kt               # AdMob 앱·배너 ID(BuildConfig)와 형식 검사
│   │   ├── data/ (RankingModels, RankingJson, RankingFilters, RankingRepository, RankChange)
│   │   ├── notifications/ (NewTopLogic, NewTopStore, NewTopNotifier, NewTopCheckWorker=6시간 WorkManager, NotificationTarget,
│   │   │                   InterestCategoryLogic, InterestCategoryStore, InterestCategoryNotifier=관심 카테고리 알림)
│   │   ├── ui/ (AppViewModel, InguepDongApp, components/RankingCard, components/AdBanner, theme/Theme)
│   │   └── util/ (Formatters, StaleData=오래된 데이터 배너 판정·문구, YoutubeLinks, Links=개인정보처리방침 URL)
│   └── res/ (아이콘·테마·문자열, ic_stat_new_top.xml=알림 아이콘)
├── collector/
│   ├── fetch_rankings.py                  # 실제 유튜브 데이터 수집 스크립트 (history.json 기준 관측으로 viewsPerHour 계산)
│   ├── history.json                       # 전체 후보 기준 관측 히스토리 (순위 400개=형식당 200개로 자르기 전, 35일 만료)
│   ├── channels.json                      # 수집 대상 채널 목록 (국내 3223 · 국외 174)
│   ├── category_rules.py                  # 영상 단위 카테고리 보정 규칙표 (보수적, categorySource=rule)
│   ├── validate_rankings.py               # rankings.json 스키마·정렬·delta·순위변동 근거 검증 CLI
│   ├── test_fetch_rankings.py             # 수집기·카테고리 규칙 단위·스키마 테스트 (40개)
│   └── discover.py                        # 채널 ID 찾기 보조 스크립트
├── public/rankings.json                   # 원격 피드(GitHub Pages) 배포용 사본
├── public/privacy.html                    # 한국어 개인정보처리방침 (gh-pages 루트로 배포)
├── store/                                 # Play 스토어 등록 자료 (store-listing-ko.md, icon-512.png, feature-graphic-1024x500.png, make_store_graphics.py)
│   └── screenshots/                       # 폰 스크린샷 6장 (01-domestic-daily.png ~ 06-info-dialog.png, 1080×1920)
├── design/make_icon.py                    # 앱 아이콘 생성 스크립트 + icon_preview.png
├── app/src/test/...                       # Android 단위 테스트 72개 (debug·release 변형 각각)
└── app/src/screenshotTest/...             # 스토어 스크린샷 JVM 렌더 테스트 (StoreScreenshotsTest, -PscreenshotTests 로만 포함)
```

## 데이터 수집

```bash
# 전체 수집 → app/src/main/assets/rankings.json, public/rankings.json, collector/history.json 갱신
python3 collector/fetch_rankings.py --workers 8

# 직전 수집본(기본 public/rankings.json)과 비교해 순위 변동(previousRank·rankDelta·isNewEntry)을 채운다
# --previous <path> 로 비교 기준 파일 변경 가능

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
4. 각 영상에 **시간당 조회수 증가 속도**를 계산합니다 (`collector/history.json` 의 기준 관측 사용):
   - **근사 조회수(`viewsApprox: true`)**: 증가량 계산에서 완전 제외. 항상 평균 속도(`viewsPerHourSource = "avg"`, delta 필드 `null`)이며 기준점(anchor)을 덮어쓰지 않습니다.
   - **기준점이 없는 정확 조회수 영상**(신규·첫 수집): 현재 관측을 기준점으로 저장하고 이번에는 `avg`(`viewsPerHour = round(views / max(ageHours + 2.0, 2.0), 1)`).
   - **정확 조회수 + 기준점 있음, 경과 시간 >= 1시간**: `deltaViews = views - anchorViews`, `deltaHours = 경과 시간(시간)`, `viewsPerHour = round(deltaViews / deltaHours, 1)`, `viewsPerHourSource = "delta"`.
     계산에 성공하면(증가량 >= 0) 기준점을 현재 관측으로 옮기고 `lastDeltaViewsPerHour`·`lastDeltaHours` 를 갱신합니다. 증가량이 음수(조회수 보정)면 `avg` 로 폴백하고 기준점은 그대로 둡니다.
   - **경과 시간 < 1시간**: 새로 계산하지 않고 직전에 측정한 `lastDeltaViewsPerHour`·`lastDeltaHours`(`lastDeltaHours >= 1.0`)를 그대로 사용합니다(`viewsPerHourSource = "delta"`, `deltaViews` 는 `round(deltaViews/deltaHours,1)` 가 일치하도록 복원). 직전 delta 가 없거나 `lastDeltaHours < 1.0` 이면 `avg`. **기준점은 옮기지 않습니다.**
   - `collector/history.json` 은 순위 400개(형식당 200개)로 자르기 전 **전체 후보**(월간 창 이내, 같은 videoId 는 정확 조회수·최대 조회수 우선)로 갱신되고, 기준 관측이 **35일 초과**로 오래된 항목은 삭제됩니다.
5. 국내/국외 × 기간마다 **일반 영상 상위 200개 + 쇼츠 상위 200개**(총 400개)를 급상승순(`viewsPerHour` 내림차순, 동률이면 `views`·`videoId` 순)으로 합쳐 저장합니다.
   앱에서 `일반 영상`/`쇼츠` 필터를 고르면 각각 200개씩, 화면 순서대로 1, 2, 3… 순위가 매겨지며,
   `조회수순`으로 바꾸면 함께 저장된 `views`로 다시 정렬합니다.

### 채널 구성 (2026-12-21 기준)

- **국내 3,223곳**: 예능·토크 326 · 이슈·정보 599 · 먹방·일상 664 · **요리 122** · **여행 145** · 스포츠·기타 295 · 게임 275 · **음악 318(9.9%)** · IT·과학 268 · 드라마 42 · 키즈 62 · 영화 107
  - 2026-12-21에 국내 채널을 348곳에서 3,162곳으로 +2,814곳 확장한 뒤, 같은 날 `요리` 카테고리를 추가하면서 요리·레시피·셰프·베이킹 중심 61곳을 재분류하고 RSS로 검증한 활성 요리 채널 61곳을 더했습니다(국내 3,223곳). 음악 비중은 9.9%로 15% 이하 제한을 지켰습니다.
  - v0.6.3에서 국내 채널을 120곳에서 348곳으로 +228곳 확장했습니다. 기존 120곳은 그대로 두고, YouTube 공개 검색(`discover.py` 방식)으로 후보를 모아 채널 RSS·동영상 탭에서 실제 채널명·최근 30일 내 업로드를 확인한 뒤 추가했습니다. 음악은 23곳(6.6%)으로 제한해 쏠림을 막았습니다.
  - 신규 카테고리: `IT·과학`(잇섭·테크몽·UNDERkg·뻘짓연구소·안될과학·과학드림·YTN 사이언스·EBS 컬렉션 사이언스·조코딩 등), `영화`(지무비·김시선·어퍼컷Tube·무비띵크·B tv 이동진의 파이아키아 등), `드라마`(SBS 스브스 Drama·JTBC Drama·옛드·SBS Catch·ENA·TVING 티빙 등), `키즈`(EBS 키즈·미니특공대TV·베이비버스·꼬마버스 타요·주니토니·브레드이발소 등).
  - 카테고리 보정 규칙(`collector/category_rules.py`)은 그대로 적용되어 일부 영상이 `영화`·`드라마`·`키즈` 로 옮겨집니다(예: 우정잉의 《어벤져스: 둠스데이》 리뷰 → 영화, KBS Drama `[41화 선공개]` → 드라마, 뽀로로 쇼츠 → 키즈).
  - v0.4.0에서 여행 성격이 뚜렷한 채널을 `여행` 카테고리로 분리했습니다: **곽튜브**, **원지의하루** (기존 `먹방·일상`에서 이동) + **빠니보틀 Pani Bottle** 추가.
  - v0.1.0에서 국내 음악(아이돌 뮤비) 채널이 45곳(38%)으로 쏠려 있던 것을 13곳(11%)으로 줄이고,
    채널십오야·뜬뜬·TEO·빠더너스·크크조이(Joy), 사피엔스 스튜디오·보다 BODA·김작가 TV·KBS/EBS 다큐, 곽튜브·원지의하루·우정잉·만개의레시피,
    동수칸TV·랄로·강지·PAKA, SPOTV·MBC Sports+·KBS N SPORTS·스포타임 등 다양한 인기 채널을 보강했습니다.
  - 결과(2026-12-21 00:49 KST 수집 기준, 국내 400개) 국내 주간 음악은 34개(8.5%), 월간 48개(12.0%), 일간 23개(5.8%)입니다.
  - 2026-12-30 수동 카테고리 정정: **라꼰즈 | Rakkonz** (`UCgiO7Kxib0SZEG0DoeuBkdQ`) `요리` → `예능·토크`, **민와와** (`UCJt-9Ku_D1Un6brccoTzglg`) `여행` → `먹방·일상` — `collector/channels.json`과 번들·배포 `rankings.json`(국내 채널 목록 및 일간·주간·월간 영상 항목)에 함께 반영했습니다(국내 3,223곳 기준 예능·토크 327 · 먹방·일상 665 · 요리 121 · 여행 144).
- **국외 174곳**: 기존 169곳 구성 유지 + `요리` 10곳(기존 `음식` 5곳 명칭 변경 + Binging with Babish·Maangchi·kennysong·NYT Cooking·Allrecipes 추가)

### `collector/history.json` (전체 후보 기준 관측 히스토리)

```jsonc
{
  "<videoId>": {
    "anchorViews": 123456,                    // 마지막 정확 조회수 기준점
    "anchorSeenAt": "2026-12-20T09:27:20Z",   // 기준점을 관측한 시각(UTC)
    "lastDeltaViewsPerHour": 54304.5,          // 직전 delta 측정값 (없으면 null)
    "lastDeltaHours": 6.02                     // 직전 delta 경과 시간(시간), >= 1.0 (없으면 null)
  }
}
```

- 순위 400개(형식당 200개)로 자르기 전의 전체 후보를 videoId 별로 저장합니다. `viewsApprox: true` 관측은 기준점을 만들거나 덮어쓰지 않습니다.
- 기준 관측이 35일 넘게 지난 항목은 `fetch_rankings.py` 실행 시 삭제됩니다.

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
| `previousRank` | 직전 수집본의 같은 지역·기간·형식(일반/쇼츠) 목록 순위. 처음 보는 영상·직전 파일 없음/깨짐이면 `null` |
| `rankDelta` | `previousRank - rank`. 상승이면 양수, 하락이면 음수, `previousRank`가 없으면 `null` |
| `isNewEntry` | 직전 수집본의 같은 형식 목록에 없던 신규 진입이면 `true` (`previousRank`·`rankDelta`는 `null`) |
| `videoId` | 유튜브 영상 ID (11자) |
| `title` | 영상 제목 (원문) |
| `channelId` / `channelName` | 채널 |
| `category` | 영상 카테고리 — 기본은 수집 채널 분류(국내: 예능·토크, 이슈·정보, 먹방·일상, 요리, 여행, 게임, 스포츠·기타, 음악, IT·과학, 영화, 드라마, 키즈 / 국외: 스포츠, 뉴스, 게임, 크리에이터, 요리 등) |
| `categorySource` | `"rule"`(보수적 영상 단위 보정 규칙 적용) 또는 `"channel"`(채널 카테고리 유지) |
| `views` | 누적 조회수(정수) |
| `viewsPerHour` | **시간당 조회수 증가 속도** — 기본 정렬 기준. `delta`면 `deltaViewsPerHour`, `avg`면 `round(views / max(경과시간 + 2.0, 2.0), 1)` |
| `viewsPerHourSource` | `"delta"`(기준 관측 대비 실제 증가량, `deltaHours >= 1`, `viewsApprox: false`만) 또는 `"avg"`(평균 속도 폴백). `viewsApprox: true` 영상은 항상 `"avg"` |
| `deltaViews` / `deltaHours` / `deltaViewsPerHour` | `delta`일 때의 근거: 증가 조회수(정수), 경과 시간(시간, 최소 1.0), `round(deltaViews / deltaHours, 1)`. `avg`면 모두 `null` |
| `viewsApprox` | `true`면 동영상 탭의 반올림 표시값(`55M` 등) 기반 근사치 — 증가량(`delta`) 계산에서 완전 제외 |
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

# 단위 테스트 (debug·release 변형 각 72개)
./gradlew --no-daemon test

# 릴리스 서명 빌드 (local.properties 에 RELEASE_STORE_FILE/PASSWORD/KEY_ALIAS/KEY_PASSWORD 가 있으면 release 서명)
./gradlew --no-daemon bundleRelease assembleRelease
cp app/build/outputs/bundle/release/app-release.aab /workspace/downloads/ingeupdong-v0.6.3.aab
cp app/build/outputs/apk/release/app-release.apk        /workspace/downloads/ingeupdong-v0.6.3.apk

# 서명 검증 (APK: apksigner, AAB: jarsigner/keytool — 둘 다 CN=Ingeupdong, SHA-256 3A:F5:33:5C:…:56:D9)
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --verbose --print-certs /workspace/downloads/ingeupdong-v0.6.3.apk
$JAVA_HOME/bin/jarsigner -verify -verbose -certs /workspace/downloads/ingeupdong-v0.6.3.aab

# 스토어 스크린샷 재생성 (JVM 렌더, 에뮬레이터 불필요 → store/screenshots/*.png)
./gradlew --no-daemon testDebugUnitTest --tests "com.ingeupdong.android.screenshots.StoreScreenshotsTest" -PscreenshotTests
```

- **GitHub Release `v0.6.3`**: https://github.com/jjeremy1206-dot/ingeupdong/releases/tag/v0.6.3 — 자산 `ingeupdong-v0.6.3.apk`(15,530,635 bytes) + `ingeupdong-v0.6.3.aab`(15,048,044 bytes) 둘 다 업로드(비인증 다운로드 링크 HTTP 200 · 로컬 사본과 SHA-256 일치 확인). `v0.6.0` 이후 릴리스는 APK+AAB, `v0.5.0` 이전 릴리스는 APK만 있습니다.
- **릴리스 검증(v0.6.3)**: `versionCode 9`(> 8) · `versionName 0.6.3` · `compileSdk`·`targetSdk` 36 · APK(v2 서명)와 AAB 서명 인증서 CN `Ingeupdong` / SHA-256 `3af5335cd4e22f76cd03475f6f47a76489714caac87e93cafbc96ab7f70356d9` 동일 · AAB·APK 매니페스트 `com.google.android.gms.ads.APPLICATION_ID` = `ca-app-pub-4102758359140001~3792896888`(테스트 ID 아님, dex 의 `BuildConfig` 에도 실 앱 ID·배너 ID `ca-app-pub-4102758359140001/6794464749`) · 내부 `lib/*/libandroidx.graphics.path.so` 4개(arm64-v8a·armeabi-v7a·x86·x86_64)이고 APK에서 `zipalign -c -P 16 -v 4` 통과(16KB 페이지 정렬 경고 없음) · AAB/APK 내장 `assets/rankings.json` = `public/rankings.json`(519,011 bytes, SHA-256 `097a0060…d22981`) · GitHub Pages `rankings.json` HTTP 200(updatedAt `2026-12-20T14:59:06Z`, 국내 348 · 국외 169).

- **릴리스 업로드 키**(저장소 밖, git 제외): `/workspace/.keys/ingeupdong-upload.jks` / 비밀번호 `/workspace/.keys/ingeupdong-upload.txt`
  (alias `ingeupdong-upload`, RSA 2048, 유효기간 30년(10950일), SHA-256 `3A:F5:33:5C:…:56:D9`). `local.properties` 에 연결되어 있고 `.gitignore` 로 제외됩니다.
- Android 단위 테스트 72개(변형별): `FormattersTest`, `YoutubeLinksTest`(영상 주소 + v0.6.3 검색 주소 인코딩), `RankingSearchTest`(v0.6.3 검색: 공백 제거·대소문자 무시, 제목·채널명 일치, 전체 지역/기간/일반·쇼츠 검색과 videoId 중복 정리, 순위/구분 뱃지 문구, 정렬, 빈 검색어·문서 없음, 번들 데이터 원이 채널 검색), `AppViewModelSearchTest`(v0.6.3 검색 상태 전이·전체 문서 검색 결과), `AppLinksTest`(개인정보처리방침 URL), `AdsConfigTest`(AdMob ID 형식·테스트 모드), `StaleDataBannerTest`(오래된 데이터 배너: 11h59m·11h59m59s 미표시, 정확히 12h00m 이상 표시, 누락(null·빈 값)·파싱 실패·미래 시각 미표시, `M월 d일 HH:mm` KST 24시간제 포맷·연도 경계·오프셋 입력), `RankingDataTest`(번들 `rankings.json` 파싱·필터별 개수·급상승순/조회수순 정렬·카테고리 필터·URL 규칙·delta 근거 필드 일관성·순위 변동/`categorySource` 필드·영화/드라마 카테고리, JSON 파싱 실패 처리, 최신 문서 선택), `NewTopLogicTest`(새 1위 알림: 첫 기준 저장·알림 없음, `updatedAt` 동일 시 스킵, 국내/국외 1위 변경 알림 제목·본문, 최대 2건, 알림 탭 목적지 국내/국외·일간·카테고리), `RankChangeTest`(순위 변동 표시 `▲3`·`▼2`·`–`·`NEW`·필터/정렬과 무관하게 고정), `InterestCategoryLogicTest`(관심 카테고리 알림: 첫 기준 저장만, `updatedAt` 동일 스킵, 카테고리 1위 변경 알림, 국내 일간만 사용, 새로 켠 카테고리 기준 저장만, 카테고리당 24시간 1건·전체 최대 3건 스팸 방지)
- 수집기 테스트: `collector/test_fetch_rankings.py` (총 40개) — 조회수/길이/상대시각/월 단위 처리 파싱, `viewsPerHour` 공식, RSS·채널 페이지 파싱(영문·국문), 기간 창·급상승순 선택·유형별 상위 선택, 순위 변동(직전 파일 없음/깨짐, 신규 진입, 상승·하락·동일, 형식·기간 분리, 검증 거부), 카테고리 보정 규칙(영화 리뷰·방송사 드라마·키즈·요리 제목 및 보수적 미적용), `history.json` 로드·저장·35일 만료, 근사 조회수 제외(기준점 불변 포함), 1시간 미만 간격의 직전 delta 재사용(기준점 불변), 1시간 이상 delta 계산·음수 폴백, 순위 밖 후보 히스토리 저장, delta 검증(근사+delta 거부, `deltaHours >= 1`), 스키마 검증(정렬·공식 일치), 채널 구성 균형, 실제 번들 데이터 검증

## 스토어 스크린샷 (`store/screenshots/`, v0.6.2)

Play Console 등록용 폰 스크린샷 6장입니다. 이 환경의 `/workspace/.toolchain/sdk`에는 **에뮬레이터·시스템 이미지가 없고 `/dev/kvm`도 없어** 실기기/에뮬레이터 실행 캡처가 불가능하므로, 실제 앱 화면(`InguepDongScreen` 컴포저블 — `InguepDongApp` 과 같은 화면)을 **JVM Compose 렌더러(Robolectric 4.18.1 네이티브 그래픽 + Roborazzi 1.49.0)** 로 그대로 렌더해 캡처했습니다(가짜 목업 아님).

- 화면 설정: `432dp × 768dp · 400dpi` → **1080 × 1920 px (9:16)**
  - v0.6.0까지 360dp(1080×1920@xxhdpi) 폭에서는 카드의 `조회수 · 업로드 시각 · 영상 길이` 줄이 한 줄에 다 들어가지 않아 길이 텍스트가 세로로 꺾이는 문제가 있었고, v0.6.1에서 카드 메타 줄을 `FlowRow`로 수정해 해결했습니다(360dp `w360dp-h640dp-480dpi` JVM 렌더로 영상 길이·`쇼츠` 배지가 세로로 꺾이지 않고 한 줄로 유지되거나 다음 줄로 자연스럽게 흐르는 것을 확인, 임시 확인 파일은 커밋하지 않음). 스토어 캡처 자체는 이전과 같이 432dp 폭 기기 설정으로 렌더했습니다.
- 하단 AdMob 배너는 `showAd = false` 로 제외해 테스트 광고가 찍히지 않습니다.
- 썸네일은 번들 `rankings.json` 의 실제 YouTube 썸네일 URL 을 Coil 로 받아 표시했습니다.
- 실행: `./gradlew --no-daemon testDebugUnitTest --tests "com.ingeupdong.android.screenshots.StoreScreenshotsTest" -PscreenshotTests`
  - `-PscreenshotTests` 를 붙일 때만 `app/src/screenshotTest/java` 와 Robolectric·Roborazzi 의존성이 추가됩니다(기본 `./gradlew test` 에는 영향 없음).

| 파일 | 화면 | 내용 |
| --- | --- | --- |
| `01-domestic-daily.png` | 국내 · 일간 · 전체 | 스크롤하지 않은 맨 위 화면 — 상단 `국내|국외` · 기간/영상/카테고리 필터 · 정렬 토글과 국내 일간 1~3위 |
| `02-global-daily.png` | 국외 · 일간 · 전체 | 국외 일간 1~3위 (급상승순) |
| `03-shorts-filter.png` | 국내 · 일간 · 쇼츠 | `쇼츠` 필터 적용 |
| `04-category-filter.png` | 국내 · 일간 · 게임 | 카테고리 필터 `게임` 선택 (8개) |
| `05-interest-category-notify.png` | 정보 다이얼로그 · 관심 카테고리 알림 | 카테고리별 알림 토글 (음악·게임 등 켜짐) |
| `06-info-dialog.png` | 정보 다이얼로그 | 인급동 v0.6.2(부제목 `인기 급상승 랭킹`), 데이터 갱신 시각, 수집 채널, 데이터 기준 |

- v0.6.1에서 6장 전체를 부제목 `인기 급상승 랭킹` 변경에 맞춰 다시 캡처했고, `01-domestic-daily.png`는 상단 필터와 1위부터 보이는 맨 위 상태로 새로 구성했습니다. v0.6.2에서는 버전 표기가 바뀐 `06-info-dialog.png`만 다시 캡처했습니다(`인급동 v0.6.2`).
- 국내 일간 수집본에는 `여행` 카테고리 항목이 없어(주간·월간 각 1개) 카테고리 필터 화면은 항목이 충분한 `게임`(8개)으로 캡처했습니다.

## 알려진 한계

- 무료 공개 경로(채널 RSS는 최근 15개 업로드)만 사용하므로, 한 채널의 모든 영상을 전수 조사하는 것은 아닙니다. 수집 대상 3,397개 채널(국내 3,223·국외 174)의 최근 업로드 기준입니다.
- 동영상 탭에서 보강한 항목은 조회수·업로드 시각이 YouTube 표시값 기반 근사치(`viewsApprox: true`)입니다. v0.4.0부터 이 항목들은 증가량 계산에서 완전히 제외되어 `viewsPerHour` 는 항상 평균 속도(`views / (경과시간 + 2시간)`)로만 계산합니다.
- 조회수는 수집 시점 기준이며 이후 변동됩니다. `viewsPerHour`는 수집 시점의 `views`와 `updatedAt` 기준 값입니다.
- `delta` 기반 `viewsPerHour`는 기준 관측과의 간격이 최소 1시간 이상일 때만 새로 계산하며, 간격이 1시간 미만이면 직전에 측정한 증가 속도를 그대로 사용합니다. 두 관측 사이 조회수가 그대로인 정확 조회수 영상은 `viewsPerHour = 0.0` 으로 계산되어 목록 아래로 내려갑니다.
- 새 1위 알림은 기기에서 직접 `WorkManager` 주기 작업(6시간, 네트워크 연결 시)으로 확인하는 로컬 알림입니다. 서버 푸시(FCM)나 exact alarm 을 쓰지 않으므로 실제 알림 시각은 시스템 배터리 최적화에 따라 몇 시간 늦어질 수 있습니다.
- GitHub Actions의 예약 실행은 GitHub 사정으로 몇 분~수십 분 지연될 수 있습니다.
- 광고는 v0.6.2부터 실 AdMob ID(`ca-app-pub-4102758359140001~3792896888` / `ca-app-pub-4102758359140001/6794464749`)로 빌드되어 실제 광고가 게재됩니다. `local.properties` 에 AdMob ID가 없으면 빌드는 Google 공식 테스트 ID로 폴백해 테스트 광고만 표시됩니다. 실제 광고 게재·수익은 AdMob 계정 측 상태(앱 검토·광고 단위 활성화)에 따릅니다.
