# 버스 초보 노선 내비 — Android WebView 래퍼

`https://shalom365good.github.io/shalom/` 웹앱을 그대로 담는 초경량 Android 앱입니다.

- 앱 이름: 버스 초보 노선 내비
- 패키지명: `io.github.shalom365good.busnavi`
- 버전: versionCode 3 / versionName 3.0.0
- minSdk 24 (Android 7.0) · targetSdk 34 · compileSdk 34
- 순수 Java + 프레임워크 API만 사용 (AndroidX·외부 라이브러리 없음)

## 기능

- WebView로 `https://shalom365good.github.io/shalom/` 로드 (Referer·도메인 그대로라 카카오맵 JS SDK 도메인 검증 통과)
- `INTERNET`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` 권한 선언 + 런타임 위치 권한 요청
  (`WebChromeClient.onGeolocationPermissionsShowPrompt` → `requestPermissions` → `GeolocationPermissions.Callback`)
- `FLAG_KEEP_SCREEN_ON` (운전 중 화면 꺼짐 방지)
- 음성 안내: `android.speech.tts.TextToSpeech`(한국어)를 `window.AndroidTTS`(`isAvailable`/`speak`/`stop`)로 노출 — 웹앱의 미리보기·GPS 안내를 휴대폰 TTS로 읽음 (QUEUE_FLUSH)
- 사진 고르기: `WebChromeClient.onShowFileChooser` + `onActivityResult` 로 `<input type="file" accept="image/*">`(버스 아이콘 '내 사진') 지원
- WebView 설정: JavaScript, DOM storage, database, geolocation, `MIXED_CONTENT_NEVER_ALLOW`, `allowContentAccess=true`(고른 사진 content:// 읽기), 기본 userAgent 유지
- 뒤로가기: WebView 히스토리가 있으면 뒤로, 없으면 2초 안에 한 번 더 누르면 종료(토스트 안내)
- 오프라인/로드 실패: 한국어 안내 화면 + `다시 시도` 버튼
- 외부 링크(카카오맵 등)는 시스템 앱/브라우저로 열기
- 앱 아이콘: 버스 벡터(adaptive icon, API 26+) + 같은 디자인 PNG(API 24~25)

## 빌드

GitHub Actions 워크플로 `.github/workflows/build-apk.yml`이 `android/**` 변경 시 자동으로
`assembleDebug`를 실행하고, APK를 아티팩트 `bus-navi-v3-apk`와 Release `v3.0.0` 에셋으로 올립니다.
수동 실행은 Actions 탭의 "Build Android APK" → Run workflow.

로컬 빌드 (JDK 17 + Android SDK platform 34 필요):

```bash
cd android
gradle assembleDebug
# 결과: app/build/outputs/apk/debug/app-debug.apk
```

## 서명

디버그 키 스토어(`~/.android/debug.keystore`, CI 러너에서 자동 생성)로 v1+v2+v3 서명합니다.
기기에 바로 설치할 수 있지만 Play 스토어 정식 등록용 서명은 아닙니다.
