# empty-os

LineageOS 기반 Galaxy S10e 게임기용 커스텀 ROM 개발 프로젝트.

**ROM 개발이 주 경로다.** [ROM 빌드 가이드](rom/README.md) · [홈 화면 디자인 명세](docs/home-reference.md)

현재 ROM 통합 소스 단계이며 전체 ROM 컴파일 및 실기기 부팅은 미검증이다. 아래 HOME 앱은 ROM에 포함되는 UI 구성 요소이며 독립 APK는 개발용이다.

# empty-os — Home 0.0.2

LineageOS 기반 게임기용 HOME 시스템 앱. 이 단계는 독립 APK로 홈 UI를 검증하는 단계이며 전체 ROM은 아직 아니다.

## 구현
- 가로 전체 화면, 실제 시간·배터리·Wi-Fi 표시
- 게임 선택에 따라 전체 배경 전환, 최근 게임 카드 및 실행 버튼
- 터치, D-pad, 왼쪽 스틱, A/B, L1/R1 입력
- Android에서 게임으로 분류된 앱 검색, 실행, 마지막 실행 시각 저장
- 홈, 라이브러리, 마켓, 설정, 전원 도크. 홈 외 기능은 아직 미구현.
- 설치 게임이 없을 때는 자체 벡터 아트 예시 카드 표시. 정식 게임 아트, 세이브 상태 복원 미구현.

## 빌드
Android Studio에서 이 프로젝트를 열고 JDK 17, SDK 35, Gradle 8.9로 동기화한다. 로컬 Gradle 8.9에서 `gradle :app:assembleDebug`. Gradle wrapper 바이너리는 포함하지 않는다.
APK: `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Releases에서 빌드된 APK를 확인한다. 실기기 검증은 아직 수행하지 않았다.

## ROM 통합
독립 앱 검증 후 LineageOS 제품 설정에 HOME 모듈로 통합한다. 실제 전원 종료, 시스템 전역 입력, 부팅 애니메이션은 ROM 통합 단계에서 개발한다.

## Home UI reference
See [design specification](docs/home-reference.md). The project codename is temporarily `empty-os`. The existing Android application ID is retained for update compatibility.
