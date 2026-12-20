# 홍차 레시피 수첩 — Android APK (GitHub Actions 자동 빌드)

`홍차 레시피 수첩`은 141종 레시피·추출 타이머·음성 알림(`tea-ready.mp3` 내장)·즐겨찾기·메모·나만의 레시피를 담은 **완전 오프라인 단일 HTML 앱**을 Android WebView로 감싼 앱입니다.

- 앱 이름: `홍차 레시피 수첩`
- 패키지명: `com.pickle.blacktearecipes`
- `compileSdk 34` / `minSdk 24` (Android 7.0+) / `targetSdk 34`
- 외부 라이브러리 0개 (순수 Java `android.app.Activity` + `android.webkit.WebView`) → APK가 가볍고 빌드가 빠릅니다.
- 웹 자산: `app/src/main/assets/index.html` (최신 141종 오프라인 단일 HTML, 수정 없이 그대로 내장)

## 폴더 구성

```
.github/workflows/build-apk.yml   ← GitHub Actions가 APK를 자동 빌드하는 워크플로
app/
  build.gradle
  proguard-rules.pro
  src/main/
    AndroidManifest.xml
    java/com/pickle/blacktearecipes/MainActivity.java
    assets/index.html             ← 앱 화면 (141종 레시피, 오프라인 단일 HTML)
    res/values/…                  ← 색·문자열·테마 (상태바/내비게이션바 라이트 처리)
    res/mipmap-*/…                ← 앱 아이콘 (찻잔 심볼, 적응형 아이콘 포함)
build.gradle
settings.gradle
gradle.properties
.gitignore
```

## GitHub에서 APK 빌드하기 (웹 화면만으로, 3단계)

GitHub 연결(CLI·앱) 없이 **GitHub 웹사이트**에서 파일을 올려 자동 빌드할 수 있습니다. GitHub 계정 하나만 있으면 됩니다.

### 1단계 — 새 저장소 만들기
GitHub 오른쪽 위 **+ → New repository**에서 이름(예: `black-tea-recipes`)을 정하고 Create repository를 누릅니다. (Public / Private 모두 가능 — Public 저장소는 Actions 무료 시간 제한이 없습니다.)

### 2단계 — 파일 올리기 (워크플로 파일 포함)
이 zip의 압축을 풉니다. 저장소 화면의 **Add file → Upload files** (빈 저장소라면 `uploading an existing file` 링크)에 다음을 **끌어다 놓고** 아래 **Commit changes**를 누릅니다.

- `app` 폴더 (통째로)
- `build.gradle`, `settings.gradle`, `gradle.properties`, `README.md`, `.gitignore`

> **중요 — `.github` 숨김 폴더:** `.github` 폴더는 숨김 폴더라서 파일 탐색기나 웹 업로드에서 빠지기 쉽습니다. 보이면 `app`과 함께 끌어다 놓으면 되고, 보이지 않거나 업로드 후 저장소에 `.github`가 없다면 아래처럼 워크플로 파일만 직접 만드세요.
>
> 1. 저장소에서 **Add file → Create new file** 클릭
> 2. 파일 이름 칸에 `.github/workflows/build-apk.yml` 입력 (슬래시 `/`를 치면 폴더 경로가 자동으로 잡힙니다)
> 3. 압축을 푼 폴더의 `.github/workflows/build-apk.yml` 내용을 **그대로 전체 복사**해서 붙여넣기
> 4. **Commit changes** — 이 커밋(push)이 곧 빌드 시작 신호입니다.

### 3단계 — 빌드 결과(APK) 내려받기
저장소 위쪽 **Actions** 탭을 열면 **Build APK** 실행이 자동으로 돌고 있습니다(초록 체크까지 보통 1~3분, 첫 실행은 3~5분). 완료된 실행을 클릭 → 페이지 맨 아래 **Artifacts**의 `black-tea-recipes-apk`를 클릭해 내려받습니다.

- 내려받은 `black-tea-recipes-apk.zip`의 압축을 풀면 **`black-tea-recipes.apk`** 가 나옵니다.
- 이 APK를 Android 휴대폰으로 옮겨 설치합니다. (파일 관리자에서 APK를 탭 → "이 출처의 앱 설치 허용"을 한 번 켜 주면 됩니다. 서명되지 않은 디버그 키 서명 APK이므로 개인 기기 설치용입니다.)

빌드가 돌지 않았다면: **Actions** 탭에서 워크플로 사용 설정(Enable workflows)을 확인하고, `.github/workflows/build-apk.yml` 경로가 정확한지(대소문자·점 포함) 확인한 뒤 **Run workflow** 버튼을 눌러도 됩니다.

## 레시피(HTML)를 고친 뒤에는

`app/src/main/assets/index.html`만 새 파일로 바꿔 올리고 Commit하면 Actions가 자동으로 다시 빌드합니다. 다시 3단계의 Artifacts에서 새 APK를 받으면 됩니다. (저장소에 push할 때마다 빌드가 돌고, 이전 APK는 각 실행의 Artifacts에 30일간 보관됩니다.)

## App에서의 동작 메모

- **저장소(localStorage)**: WebView에서 `setDomStorageEnabled(true)`로 켜 두어 즐겨찾기·메모·나만의 레시피가 앱을 껐다 켜도 유지됩니다. 혹시 막힌 환경이면 HTML 자체 폴백(메모리 저장)으로 오류 없이 동작합니다.
- **소리**: `setMediaPlaybackRequiresUserGesture(false)`로 타이머 종료 시 사용자 탭 없이도 `tea-ready.mp3` 음성 알림이 재생됩니다.
- **상태바/내비게이션바**: 화면 바탕색에 맞춰 자동으로 밝게/어둡게 따라갑니다(라이트 `#FFFFFF`·다크 `#12151A`, 아이콘 대비 자동 전환).
- **뒤로가기**: 레시피 상세/추가 창이 열려 있으면 먼저 닫고, 아니면 앱을 종료합니다.
- **오프라인**: 인터넷 권한조차 요청하지 않습니다.

## 빌드 설정 (참고)

| 항목 | 값 |
| --- | --- |
| Android Gradle Plugin | 8.5.2 |
| Gradle | 8.7 (워크플로에서 `gradle/actions/setup-gradle@v4`로 설치, wrapper 파일 불필요) |
| JDK | 17 (Temurin) |
| compileSdk / targetSdk | 34 / 34 |
| minSdk | 24 |
| 의존성 | 없음 (Android 프레임워크만 사용) |
