# 홍차 레시피 수첩 — GitHub Pages 자동 업데이트 APK

`홍차 레시피 수첩`은 141종 레시피·추출 타이머·음성 알림(`tea-ready.mp3` 내장)·즐겨찾기·메모·나만의 레시피를 담은 **단일 HTML 앱**을 Android WebView로 감싼 앱입니다.

- 앱 이름: `홍차 레시피 수첩`
- 패키지명: `com.pickle.blacktearecipes`
- 버전: `versionCode 2` / `versionName 1.1` (이전 1.0 설치본 위에 업데이트용)
- `compileSdk 34` / `minSdk 24` (Android 7.0+) / `targetSdk 34`
- 외부 라이브러리 0개 (순수 Java `android.app.Activity` + `android.webkit.WebView`) → APK가 가볍고 빌드가 빠릅니다.

## 동작 방식 (자동 업데이트 + 오프라인 폴백)

1. 앱을 열면 **GitHub Pages 주소 `https://game-ranger.github.io/black-tea-recipes/`** 를 먼저 엽니다.
   - 저장소 루트의 `index.html`이 곧 앱 화면입니다. GitHub에서 `index.html`만 새 내용으로 바꿔 Commit하면 **APK를 다시 만들거나 설치하지 않아도** 다음에 앱을 열 때 최신 화면이 뜹니다.
   - 매번 최신 파일을 받도록 캐시를 쓰지 않고(`LOAD_NO_CACHE`) 주소에 `?v=시각`을 붙여 요청합니다.
2. 네트워크가 없거나, 요청이 실패하거나(`onReceivedError`), 서버가 4xx/5xx를 주거나(`onReceivedHttpError`), 8초 안에 응답이 없으면 APK 안에 들어 있는 **오프라인 사본 `file:///android_asset/index.html`** 로 자동 전환됩니다.
   - 오프라인 사본은 APK를 만들 때 들어간 시점의 `index.html`과 같습니다.
3. 저장소(localStorage): 즐겨찾기·메모·나만의 레시피·필터 상태는 WebView의 `localStorage`에 저장되어 앱을 껐다 켜도 유지됩니다.
   - 참고: 온라인 화면(`https://game-ranger.github.io/...`)과 오프라인 사본(`file:///android_asset/index.html`)은 브라우저 저장소 출처(origin)가 달라서 **저장된 목록을 공유하지 않습니다.** 평소에는 온라인 화면만 쓰게 되며, 오프라인 폴백 화면은 그때그때 볼 수 있는 사본으로 동작합니다.

## 폴더 구성

```
index.html                        ← GitHub Pages가 서빙하는 앱 화면 (루트 = / (root))
.nojekyll                         ← GitHub Pages에서 Jekyll 처리 없이 파일 그대로 서빙
.github/workflows/build-apk.yml   ← GitHub Actions가 APK를 자동 빌드하는 워크플로
app/
  build.gradle                    ← versionCode 2 / versionName 1.1
  debug.keystore                  ← 고정 디버그 서명키 (재빌드 APK끼리 덮어쓰기 설치용)
  proguard-rules.pro
  src/main/
    AndroidManifest.xml           ← INTERNET, ACCESS_NETWORK_STATE 권한
    java/com/pickle/blacktearecipes/MainActivity.java
    assets/index.html             ← 오프라인 폴백용 사본 (루트 index.html과 동일)
    res/values/…                  ← 색·문자열·테마 (상태바/내비게이션바 라이트 처리)
    res/mipmap-*/…                ← 앱 아이콘 (찻잔 심볼, 적응형 아이콘 포함)
build.gradle
settings.gradle
gradle.properties
.gitignore
README.md
```

## 처음 한 번: GitHub 웹에서 설정하기

GitHub 연결(CLI·앱) 없이 **GitHub 웹사이트**에서만 할 수 있습니다. 대상 저장소는 `game-ranger/black-tea-recipes`입니다.

### 1단계 — 저장소를 Public으로 전환
GitHub 무료 계정의 GitHub Pages는 **Public 저장소**에서만 동작합니다.
저장소 → **Settings** → 맨 아래 **Danger Zone** → **Change repository visibility** → **Change to public** → 확인 문구를 입력하고 전환합니다.

### 2단계 — 파일 올리기 (루트 `index.html` + 앱 프로젝트 + 워크플로)
zip 압축을 풉니다. 저장소 화면의 **Add file → Upload files**에 다음을 **끌어다 놓고** 아래 **Commit changes**를 누릅니다.

- `index.html` (루트 — GitHub Pages가 서빙할 최신 화면)
- `app` 폴더 (통째로)
- `build.gradle`, `settings.gradle`, `gradle.properties`, `README.md`, `.gitignore`, `.nojekyll`

> **중요 — `.github` 숨김 폴더:** `.github` 폴더는 숨김 폴더라서 파일 탐색기나 웹 업로드에서 빠지기 쉽습니다. 보이면 함께 끌어다 놓으면 되고, 보이지 않거나 업로드 후 저장소에 `.github`가 없다면 아래처럼 워크플로 파일만 직접 만드세요.
>
> 1. 저장소에서 **Add file → Create new file** 클릭
> 2. 파일 이름 칸에 `.github/workflows/build-apk.yml` 입력 (슬래시 `/`를 치면 폴더 경로가 자동으로 잡힙니다)
> 3. 압축을 푼 폴더의 `.github/workflows/build-apk.yml` 내용을 **그대로 전체 복사**해서 붙여넣기
> 4. **Commit changes** — 이 커밋(push)이 곧 빌드 시작 신호입니다.
>
> `.nojekyll` 파일이 빠졌더라도 GitHub Pages는 동작하지만, 함께 올려 두면 Jekyll 처리 없이 파일을 그대로 서빙합니다.

### 3단계 — GitHub Pages 켜기 (`main` / `/ (root)`)
저장소 → **Settings** → 왼쪽 **Pages** →

- **Build and deployment → Source**: `Deploy from a branch`
- **Branch**: `main` 선택, 폴더는 **`/ (root)`** 선택 → **Save**

1~3분 뒤 브라우저에서 `https://game-ranger.github.io/black-tea-recipes/` 를 열면 `홍차 레시피 수첩` 화면이 바로 보입니다. (위 2단계에서 `index.html`이 루트에 올라가 있어야 합니다.)

### 4단계 — 새 APK 받아서 한 번 설치
- **Actions** 탭 → **Build APK** 실행이 초록 체크가 되면 클릭 → 페이지 맨 아래 **Artifacts**의 `black-tea-recipes-apk`를 내려받아 압축을 풉니다 → `black-tea-recipes.apk`(버전 1.1).
- 휴대폰으로 옮겨 설치합니다. (파일 관리자에서 APK를 탭 → "이 출처의 앱 설치 허용"을 한 번 켜 주면 됩니다.)
- **설치가 "앱이 설치되지 않음"으로 막히면**: 이전 1.0 APK는 GitHub Actions 빌드 서버가 그때그때 만든 임시 디버그 서명키로 서명되어 있어서, 새 APK(이 프로젝트에 들어 있는 고정 서명키 `app/debug.keystore`)로 덮어쓰기가 거부될 수 있습니다. 이 경우에만 예전 `홍차 레시피 수첩` 앱을 삭제한 뒤 새 APK를 설치하세요. (예전 앱의 저장 데이터는 함께 지워집니다.) **이 한 번의 설치 뒤에는 APK를 다시 설치할 일이 없습니다** — 화면은 GitHub Pages에서 자동으로 갱신되고, 나중에 APK를 다시 빌드해도 같은 서명키라 덮어쓰기 설치가 됩니다.

## 이후 레시피(화면)를 고칠 때 — APK 재설치 불필요

1. 저장소 루트의 `index.html`을 새 내용으로 교체합니다. (GitHub 웹에서 `index.html` 클릭 → 연필 아이콘 **Edit** → 전체 내용 바꿔 붙여넣고 **Commit changes**, 또는 **Add file → Upload files**로 `index.html` 덮어쓰기)
2. GitHub Pages가 반영하는 데 보통 1~2분, 길게는 약 10분(CDN 캐시) 걸립니다.
3. 휴대폰에서 `홍차 레시피 수첩` 앱을 완전히 닫았다가 다시 열면 최신 화면이 뜹니다.

오프라인 사본도 최신으로 유지하고 싶다면 `app/src/main/assets/index.html`도 같은 내용으로 바꿔 올립니다. 이 경우 Actions가 APK를 다시 빌드해 주지만, 평소에는 위 1번만 하면 됩니다.

## App에서의 동작 메모

- **온라인 우선**: `https://game-ranger.github.io/black-tea-recipes/?v=시각`을 `LOAD_NO_CACHE`로 로드합니다.
- **오프라인 폴백**: 네트워크 없음(`ACCESS_NETWORK_STATE`) → 바로 `file:///android_asset/index.html`; 메인 프레임 `onReceivedError` / HTTP 4xx·5xx(`onReceivedHttpError`) / 8초 타임아웃 → 같은 사본으로 전환.
- **내부 이동만 허용**: `game-ranger.github.io/black-tea-recipes…`와 `file:///android_asset/…` 외의 주소는 WebView에서 열지 않습니다.
- **소리**: `setMediaPlaybackRequiresUserGesture(false)`로 타이머 종료 시 사용자 탭 없이도 `tea-ready.mp3` 음성 알림이 재생됩니다.
- **상태바/내비게이션바**: 화면 바탕색에 맞춰 자동으로 밝게/어둡게 따라갑니다(라이트 `#FFFFFF`·다크 `#12151A`, 아이콘 대비 자동 전환).
- **뒤로가기**: 레시피 상세/추가 창이 열려 있으면 먼저 닫고, 아니면 앱을 종료합니다.

## 빌드 설정 (참고)

| 항목 | 값 |
| --- | --- |
| Android Gradle Plugin | 8.5.2 |
| Gradle | 8.7 (워크플로에서 `gradle/actions/setup-gradle@v4`로 설치, wrapper 파일 불필요) |
| JDK | 17 (Temurin) |
| compileSdk / targetSdk | 34 / 34 |
| minSdk | 24 |
| 의존성 | 없음 (Android 프레임워크만 사용) |
