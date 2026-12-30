## 버스 초보 노선 내비 v2.0.0 (Android APK)

`https://shalom365good.github.io/shalom/` 웹앱을 그대로 담은 초경량 Android WebView 앱입니다.

### 설치 방법
1. 아래 `bus-navi-v2.apk` 파일을 안드로이드 폰에서 내려받습니다.
2. 내려받은 파일을 눌러 설치합니다. "출처를 알 수 없는 앱 설치" 안내가 나오면 브라우저(또는 파일 관리자)에 설치를 허용해 주세요.
3. 첫 실행 때 **위치 권한**을 "허용"해 주세요. GPS 버스 아이콘을 쓰려면 필요합니다.
4. 앱 안 설정 카드에서 카카오 JavaScript 키를 한 번 입력해 주세요.

### 앱 정보
- 패키지명 `io.github.shalom365good.busnavi` · versionCode 2 · versionName 2.0.0
- minSdk 24 (Android 7.0 이상) · targetSdk 34 · compileSdk 34
- 순수 Java WebView 래퍼 (AndroidX·외부 라이브러리 없음), APK 약 78 KB
- 서명: 디버그 키(v1 + v2 + v3, `CN=Android Debug`) — 기기에 바로 설치 가능
- 운전 중 화면 꺼짐 방지(`FLAG_KEEP_SCREEN_ON`), 뒤로가기 두 번 종료, 오프라인 안내 화면 + 다시 시도 버튼
- 외부 링크(카카오맵 등)는 시스템 앱/브라우저로 열림

### 참고
- 테스트·배포용 디버그 키 서명이라 Play 스토어 정식 등록용 서명은 아닙니다.
- 소스는 저장소 `android/` 폴더에, 자동 빌드 워크플로는 `.github/workflows/build-apk.yml`에 있습니다.
