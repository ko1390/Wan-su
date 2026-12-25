# K7 프리미어 하이브리드 (YGPEHEV) · Gen5W 상시 오버레이 시계 키트

NEMESIS **v1.18.0** 규격(`version=1.3`)에 맞춘 **Android 4.4.2(API 19)** 상시 오버레이 시계 소스코드 + 패키지 뼈대입니다.

## 폴더 구성
- `android-src/` : 안드로이드 스튜디오 / Gradle 프로젝트 (순수 프레임워크 API만 사용)
  - `OverlayClockService.java` : 터치 통과(`TYPE_SYSTEM_OVERLAY`, `FLAG_NOT_TOUCHABLE`) 상시 시계 오버레이 서비스
  - `BootReceiver.java` : 부팅 시 자동 실행
  - `MainActivity.java` : 위치(5곳)·글자 크기·배경 투명도·24시간제·초 표시·2015년 부팅 시계 가리기 설정 화면
- `nemesis-package/` : NEMESIS 패키지 구조
  - `NEMESIS.data` : `YGPEHEV*`, `*.KOR.S5W_M.*` 조건 포함
  - `scripts/` : 설치/삭제 훅 스크립트 (`#!/system/bin/sh`)
  - `app/` : 빌드한 `OverlayClock.apk`를 넣는 위치
- `usb-install-example/NEMESIS.data` : USB 자동 설치용 매니페스트(`type=install`)
- `.github/workflows/build.yml` : PC에 Android Studio 없이 GitHub에서 무료 자동 빌드할 수 있는 워크플로

## 빌드 & 패키징 방법

### 방법 A) GitHub Actions로 무료 클라우드 빌드 (PC 설치 불필요)
1. 이 폴더 전체를 본인 GitHub 저장소에 올립니다.
2. 저장소 **Actions** 탭 → **Build OverlayClock APK and NEMESIS Package** → **Run workflow** 실행
3. 완료 후 Artifacts에서 `kr.ygpehev.overlayclock.zip` 다운로드

### 방법 B) Android Studio로 직접 빌드
1. Android Studio에서 `android-src/` 열기 → **Build → Build APK(s)**
2. 생성된 `app-debug.apk`를 `nemesis-package/app/OverlayClock.apk`로 복사
3. `nemesis-package/` **안의 내용물**을 그대로 압축해 `kr.ygpehev.overlayclock.zip` 생성

## 차량 설치 (반드시 정차 P단에서 진행)
1. 빈 USB(FAT32/exFAT) 루트에 아래처럼 복사
   ```
   NEMESIS.data               (usb-install-example/NEMESIS.data)
   packages/kr.ygpehev.overlayclock.zip
   ```
2. NEMESIS 설치된 차량에 USB 꽂기 → 설치 확인 후 완료
3. 앱 실행(`상시 시계`)에서 위치/크기/투명도 조정 후 **저장 및 적용**

## 주의사항
- 비공식 커스텀 패키지이며 실차 검증 전 초안입니다. 반드시 **정차(P단)** 상태에서 테스트하세요.
- 화면 위치가 어긋나거나 불편하면 **NEMESIS Manager → My Packages → Always-On Clock → Uninstall**로 바로 제거할 수 있습니다.
