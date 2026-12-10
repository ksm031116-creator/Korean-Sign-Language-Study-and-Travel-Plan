<p align="center"><img src="docs/images/app_icon.png" width="88" alt="Sign Korean 앱 아이콘"></p>

# Sign Korean — 간판을 읽으며 떠나는 서울 여행

> 거리의 한국어 간판을 카드로 익히고, 그 간판이 걸린 실제 장소로 서울 여행 일정을 짜는 Android 앱

생성형 AI와 서비스개발 (3학년 2학기) · 중간고사 대체 과제 · Android(Kotlin) · Galaxy S24+ 실기기 시연

| 간판 카드 | 이 간판을 볼 수 있는 곳 | 날짜별 여행 계획 | 대중교통 경로 |
|:---:|:---:|:---:|:---:|
| <img src="docs/images/screen_card_swipe.png" width="190" alt="간판 카드 학습 화면"> | <img src="docs/images/screen_sign_places.png" width="190" alt="간판을 볼 수 있는 장소 화면"> | <img src="docs/images/screen_trip_plan.png" width="190" alt="날짜별 여행 계획 화면"> | <img src="docs/images/screen_transit_route.png" width="190" alt="대중교통 경로 화면"> |

---

## 어떤 앱인가

한국을 여행하는 외국인은 간판을 읽지 못해 화장실, 역, 가게를 그냥 지나칩니다. Sign Korean은 한글을 대략 읽을 수 있는 방한 여행자가 **거리의 간판 단어를 익히고, 그 간판을 실제로 볼 수 있는 장소를 골라 여행 일정에 넣는** 앱입니다.

**1순위는 여행 계획, 2순위는 간판 학습**입니다. 학습은 여행 계획으로 들어오는 입구 역할을 합니다.

```
[국밥] 카드  →  아래로 스와이프  →  국밥 간판을 볼 수 있는 시장들 (사진·주소·위치)
                                  →  마음에 드는 곳을 여행 일정에 추가  →  구간별 경로 계산
```

## 주요 기능

| 기능 | 내용 |
|---|---|
| **간판 카드 학습** | 거리 기초 표지판 100장(화장실·미세요/당기세요·영업시간·환승 등)과 장소 유형 간판 35장, 모두 135장. 카드마다 로마자 표기·읽는 법·뜻이 있습니다. |
| **스와이프 조작** | 오른쪽 = 알아요, 왼쪽 = 몰라요(다른 카드 3장 뒤에 다시 나옴), 아래 = 그 간판을 볼 수 있는 장소, 탭 = 뒤집기. 화면 아래 버튼으로도 똑같이 조작합니다. |
| **발음 듣기** | Gemini TTS로 미리 만들고 받아쓰기로 검수한 발음 49장을 앱에 넣었습니다. 검수를 통과하지 못한 카드는 아직 소리가 없습니다. |
| **장소 탐색** | 서울 8개 지역, 장소 49곳(실존 45곳 + 개별 상점을 대신하는 예시 4곳). 실존 45곳은 모두 출처가 표시된 사진이 있습니다. |
| **여행 계획** | 날짜별 일정, 장소 순서 바꾸기, 머무는 시간, 출발 시각. 구간마다 도보·대중교통·택시 중 하나를 골라 시간을 계산합니다. |
| **경로 지도** | 카카오맵 도보·대중교통 길찾기와 카카오모빌리티 자동차(택시 예상 요금) 길찾기를 중계 서버를 거쳐 받아 개략 지도로 그립니다. |
| **그날 간판 공부** | 일정에서 하루를 고르면 그날 갈 곳에서 보게 될 간판만 모아 카드로 공부합니다(Study this day). |
| **리뷰** | 앱 안에 리뷰를 긁어 오지 않고, 이름이 같은 카카오맵 장소 페이지로 연결합니다. |
| **무료 / 유료** | 간판 학습과 장소 탐색은 무료입니다. 여행 계획·경로·무제한 북마크(무료는 5개)는 US$0.99 1회 결제입니다. 스토어에 올리지 않아 **결제는 모의 결제**이고 실제로 과금되지 않습니다. |
| **언어** | 앱 화면은 영어가 기본입니다. 일본어는 직역하지 않고 새로 쓴 초안으로, 디버그 빌드에 들어 있습니다(원어민 검수 전). |

## 구조

```
Android 앱 (Kotlin · Jetpack Compose · 경량 헥사고날)
 ├─ :app      화면(Compose)과 의존성 조립(Koin)
 ├─ :adapter  포트 구현 — Room DB, DataStore, 콘텐츠 팩, HTTP, Play 결제
 ├─ :domain   순수 Kotlin 규칙·유스케이스 (Android를 모름)
 └─ :testing  테스트용 가짜 구현·고정 시계
        │  https 주소, 또는 USB로 연결한 기기에서 http://127.0.0.1:포트 (adb reverse)
        ▼
중계 서버  server/relay.mjs  (Node.js, 외부 패키지 없음)  ← 카카오 REST API 키는 여기에만 둠
        │
        ▼
카카오맵 도보·대중교통 · 카카오모빌리티 자동차 · 카카오 장소 검색
```

API 키는 앱에 넣지 않고 중계 서버에만 둡니다. 서버 주소 없이 빌드해도 학습·장소·여행 계획은 그대로 동작합니다. 경로·카카오맵 연결은 릴리스 빌드에서는 "연결되지 않음"으로, 디버그 빌드에서는 표본 데이터로 보입니다.

## 저장소 구성

```
├── README.md
├── Sign_Korean_인터랙티브_디자인.html   ← 웹 프로토타입 단일 파일 (내려받아 더블클릭)
├── android/                          ← Android 앱 (Gradle, 모듈 4개)
│   └── adapter/src/main/assets/content/   ← 콘텐츠 팩(카드·장소·발음·내장 사진)
├── server/                           ← 카카오 경로 중계 서버와 테스트
├── prototype/                        ← 웹 프로토타입 원본 (index.html · app.js · data.js · 발음 mp3)
├── .work/                            ← 콘텐츠 제작 스크립트 (사진 수집, 발음 생성, 콘텐츠 팩·HTML 번들 만들기)
├── docs/                             ← 기획·설계·개발 기록 (아래 표)
└── .github/workflows/android.yml     ← android/ 가 바뀐 main push·PR 마다 단위 테스트·아키텍처 규칙·커버리지·Lint·릴리스 빌드
```

## 실행 방법

### 1. 웹 프로토타입 (가장 쉬움)

[`Sign_Korean_인터랙티브_디자인.html`](Sign_Korean_인터랙티브_디자인.html)을 내려받아 더블클릭합니다. 설치·서버·빌드가 필요 없습니다. 원본으로 보려면 [`prototype/index.html`](prototype/index.html)을 브라우저로 엽니다.

- 학습 기록·저장한 카드·여행 일정은 그 브라우저에만 저장되고 서버로 보내지 않습니다.
- 발음은 미리 만든 mp3를 재생하고, 없는 카드는 브라우저 음성합성으로 대신합니다.

### 2. Android 앱 빌드

필요한 것: JDK 17, Android SDK(API 35). `android/local.properties`에 `sdk.dir=<Android SDK 경로>`를 슬래시(`/`)로 적습니다.

```bash
cd android
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # 스토어에 올리지 않으므로 디버그 키로 서명한 설치용 APK
```

테스트는 CI([android.yml](.github/workflows/android.yml))와 같은 명령으로 돌립니다.

```bash
./gradlew :domain:test :domain:jacocoTestCoverageVerification :testing:test testDebugUnitTest :app:compileReleaseUnitTestKotlin lint assembleRelease
```

### 3. 실제 경로 연결 (선택)

1. [카카오 디벨로퍼스](https://developers.kakao.com)에서 앱을 만들고 REST API 키를 받습니다.
2. [`server/.env.example`](server/.env.example)을 `server/.env`로 복사해 `KAKAO_REST_API_KEY=`를 채웁니다. `.env`는 Git에 올라가지 않습니다.
3. 서버를 켜고, USB로 연결한 기기에서 PC의 서버를 쓰도록 포트를 이은 뒤 주소를 넣어 설치합니다.

```bash
node server/relay.mjs
adb reverse tcp:8787 tcp:8787
cd android && ./gradlew :app:installDebug -PapiBaseUrl=http://127.0.0.1:8787
```

중계 서버는 Node.js 18 이상에서 외부 패키지 없이 돕니다. 테스트는 `node --test server/relay.test.mjs`로 돌립니다(31개). 지금 서버는 루프백 전용이며, 인터넷에 배포할 때는 https 주소로 `-PapiBaseUrl=https://...`를 넣습니다.

## 문서

| 문서 | 내용 |
|---|---|
| [docs/PRD_SRS.md](docs/PRD_SRS.md) | 요구사항 명세 (v2.6): 제품 범위, 수익 모델, 기능·비기능 요구사항, 데이터 모델, 사진 권리 원칙, 화면 목록 |
| [docs/IMPLEMENTATION_DESIGN.md](docs/IMPLEMENTATION_DESIGN.md) | Android 구현 설계: 경량 헥사고날, 의존성 주입, TDD, 다국어, 테스트 케이스 |
| [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md) | 구현 계획: 21개 Phase, 요구사항과 기능 매핑 |
| [docs/DEVELOPMENT_LOG.md](docs/DEVELOPMENT_LOG.md) | 개발 기록: 진행 과정, 결정 기록, 검증 방식, 남은 과제 |
| [docs/BUGFIX_LOG.md](docs/BUGFIX_LOG.md) | 버그 수정 기록: 증상·원인·수정·검증, 실기기 QA 32건 |
| [docs/privacy_policy.md](docs/privacy_policy.md) · [docs/store_listing.md](docs/store_listing.md) | 개인정보 처리방침, 스토어 등록 정보 초안 |
| [docs/랜드마크_간판_한국어앱_PRD_SRS.docx](docs/랜드마크_간판_한국어앱_PRD_SRS.docx) | 출발점이 된 기획서와 화면 명세 (Word) |

## 개발 과정

Git 이력만 읽어도 **요구사항 → 설계 → 구현 → 검증** 흐름이 보이도록 커밋을 나눴습니다. 2026-10-07부터 11-02까지 커밋 약 300개이며, 그중 버그 수정(`fix`) 커밋이 87개, 테스트(`test`) 커밋이 70개입니다. Android 코드는 Kotlin 파일 231개이고 그중 105개가 테스트입니다.

| 단계 | 날짜 | 내용 |
|---|---|---|
| 기획 v2.0~v2.2 | 10-07 ~ 10-10 | 기존 기획서를 분석해 요구사항을 다시 정의. 우선순위를 "여행 계획 1순위"로 바꾸고, 카드를 단어 1개 = 1장으로 만들어 장소와 연결. Tinder식 스와이프로 재설계 |
| 사진·콘텐츠 v2.3~v2.4 | 10-12 ~ 10-19 | 한국관광공사 TourAPI 장소 사진, 수익 모델 확정, 기초 표지판 100장, Wikimedia Commons 사진 보충 |
| 설계 v2.5 | 10-20 | Android 구현 설계·구현 계획, 영어·일본어 다국어, 디자인 시스템과 화면 시안 |
| Android 구현 | 10-20 ~ 10-21 | Phase 1~21: 학습·북마크·결제·장소·리뷰·여행 계획·경로 지도·일정 학습·설정. Phase마다 별도 리뷰와 수정 커밋 |
| 실제 경로·실기기 QA | 10-23 ~ 10-25 | 카카오 중계 서버 연결, 택시 구간, Galaxy S24+ 실기기 QA 32건 수정과 재확인 |
| 발음 음성 | 10-20 ~ 11-02 | Gemini TTS로 발음 생성, 받아쓰기 검수를 통과한 것만 앱에 넣음 |

**커밋 규칙**
- 메시지는 `<유형>(<범위>): <요약>` 형식입니다 (`feat` · `fix` · `test` · `refactor` · `docs` · `chore`).
- 테스트를 먼저 넣는 커밋은 끝에 `(RED)`를 붙이고, 다음 커밋에서 통과시킵니다.
- `fix` 커밋 본문에는 **증상 · 원인 · 수정 · 검증**을 적습니다.

이 프로젝트는 생성형 AI(Claude Code)와 함께 개발했습니다. 무엇을 사용자가 정했고 무엇을 설계상 정했는지는 [DEVELOPMENT_LOG의 결정 기록](docs/DEVELOPMENT_LOG.md#4-결정-기록)에 나눠 적었습니다.

## 데이터와 사진 출처

| 대상 | 출처 | 라이선스 |
|---|---|---|
| 장소 사진 25곳 | 한국관광공사 TourAPI (`KorService2`) | 공공누리 제1유형 14 · 제3유형 11 |
| 장소 사진 3곳 (경복궁·명동성당·DDP) | Wikimedia Commons (앱에 내장) | CC0 · CC BY 4.0 ([credits.json](prototype/assets/credits.json)) |
| 장소 사진 17곳 (역·거리·쇼핑몰 등) | Wikimedia Commons 16 · Flickr 1 ([commons_photos.js](prototype/commons_photos.js)) | CC0 7 · CC BY 10 |
| 간판·표지판 이미지, 픽토그램 | 앱이 직접 그림(SVG·벡터) | 해당 없음 |
| 장소 이름·주소·좌표 | 공개된 사실 정보. 좌표는 Wikidata(CC0)·TourAPI(공공누리 제1유형) | 거리·골목 8곳은 근사치([coordinates_report.txt](.work/coordinates_report.txt)) |
| 발음 음성 | Gemini TTS로 생성 ([generate_tts.py](.work/generate_tts.py)) | 상업 재배포 조건은 확인 전 |
| 경로 | 카카오맵 길찾기 · 카카오모빌리티 (중계 서버에서 요청할 때마다 받음) | 저장하지 않음 |

- 사진마다 화면에 출처를 표시합니다. CC BY 사진은 저작자와 라이선스도 함께 표시합니다.
- 공공누리 제3유형은 변경 금지라 자르지 않고 원본 비율로 보여 줍니다.
- 간판 사진은 쓰지 않습니다. 직접 촬영할 수 없고, 리뷰 사진은 저작권이 작성자에게 있습니다. 근거는 PRD §11.2에 있습니다.
- `Example`이 붙은 장소 4곳은 개별 상점을 대신하는 예시이며, 실제 상호가 아닙니다.

### 콘텐츠 다시 만들기

`.work/`의 스크립트는 모두 저장소 맨 위에서 실행합니다. 키는 저장소 맨 위 `.env`에 두며 Git에 올라가지 않습니다. 아래 명령은 Windows의 `py` 기준이며, macOS·Linux에서는 `python3 -X utf8`로 바꿔 씁니다.

| 하는 일 | 명령 | 필요한 키 |
|---|---|---|
| TourAPI 장소 사진 받기 | `py -X utf8 .work/fetch_tourapi.py` | `TOUR_API_KEY` ([공공데이터포털](https://www.data.go.kr/data/15101578/openapi.do)) |
| Commons 보충 사진 정보 받기 | `py -X utf8 .work/fetch_commons.py` | 없음 |
| 발음 생성과 받아쓰기 검수 | `py -X utf8 .work/generate_tts.py` | `GEMINI_API_KEY` |
| Android 콘텐츠 팩 만들기 | `py -X utf8 .work/build_content_pack.py` | 없음 (발음 변환에 ffmpeg 필요) |
| 웹 프로토타입 단일 HTML 만들기 | `py -X utf8 .work/package_html.py` | 없음 |

TourAPI 사진은 검색 결과를 그대로 쓰지 않고, 장소 이름으로 시작하고 "~점" 지점이 아니며 관광지·문화시설·쇼핑 유형이고 등록 좌표에서 1.5km 안이며 공공누리 제1·3유형인 것만 씁니다. 판정 결과는 [tourapi_report.txt](.work/tourapi_report.txt)에 남습니다. Commons 사진은 직접 보고 확인한 파일만 `fetch_commons.py`의 `PICKS`에 적고, 허용 라이선스(CC0·Public domain·CC BY)를 벗어나면 스크립트가 멈춥니다.

## 한계

| 항목 | 현재 |
|---|---|
| 중계 서버 | PC에서 USB로 연결하는 루프백 전용입니다. 인터넷에 배포한 https 서버는 없습니다. |
| 결제 | 모의 결제입니다. Play 결제 코드는 `-PrealBilling=true` 빌드용으로 남겨 두었습니다. |
| 발음 | 135장 중 49장만 앱에 들어 있습니다(검수 통과분). |
| 일본어 | 초안이며 원어민 검수는 하지 않았습니다. |
| 지도 | 거리가 그려지지 않은 개략 지도입니다. 택시 구간은 지도에 선을 그리지 않습니다. |
| 장소 좌표 | 거리·골목 8곳은 한 점으로 정한 공개 출처가 없어 근사치입니다. |

전체 목록은 [DEVELOPMENT_LOG의 남은 과제](docs/DEVELOPMENT_LOG.md#7-남은-과제)에 있습니다.
