# k7-store — K7 앱 카탈로그 (원터치 업데이터용)

K7 프리미어 하이브리드(YGPEHEV) Gen5W용 `kr.ygpehev.*` NEMESIS 패키지의 최신 배포본과
**원터치 `K7 업데이터` (`kr.ygpehev.updater`)** 앱이 읽는 카탈로그입니다.

- 카탈로그: `catalog.json`
  - 앱 열자마자 `https://raw.githubusercontent.com/ko1390/Wan-su/main/k7-store/catalog.json` 을 받아
    설치된 NEMESIS 패키지 버전과 비교합니다.
  - 각 항목: `id`, `name`, `displayName`, `version`, `size`, `sha256`, `url`, `shortDesc`, `updatedAt`
- 패키지: `packages/kr.ygpehev.<앱>-v<버전>.zip` (NEMESIS 패키지 ZIP 그대로, 수정 없음)
- 테마팩: `packages/ccnc.theme.<이름>-v<버전>.zip` (`type=theme`, ccNC Home 배경/아이콘 테마. `--add`로 한 개씩 추가)
- 스크립트: `scripts/publish_catalog.py` — 새 `.zip`이 나오면 카탈로그를 다시 만드는 재사용 스크립트

## 새 버전 배포하기

새 패키지 `.zip`이 `downloads/`에 생기면 저장소 루트에서:

```bash
# 1) downloads/에서 더 새로운 kr.ygpehev.*.zip 을 packages/로 복사 (앱 id별 최신 버전만)
python3 k7-store/scripts/publish_catalog.py --sync-downloads ../../downloads

#    또는 특정 zip 하나만 추가 (테마팩 ccnc.theme.* 도 --add 로 추가)
python3 k7-store/scripts/publish_catalog.py --add ../../downloads/kr.ygpehev.backup-v1.3.0.zip

# 2) catalog.json 재생성 (sha256·size·version·raw GitHub url·한글 표시 이름/설명)
python3 k7-store/scripts/publish_catalog.py

# 3) 검증 후 커밋·푸시
python3 k7-store/scripts/publish_catalog.py --check
git add k7-store && git commit -m "k7-store: publish <app> v<version>" && git push
```

`--prune`를 주면 새 버전으로 바뀐 앱의 예전 zip을 `packages/`에서 지웁니다(기본은 유지).
`catalog.json`의 `updatedAt`(앱별)은 zip 파일의 수정 시간(KST) 날짜, top-level `updatedAt`은 생성 시각입니다.

## 안전 규칙

- 여기에는 **순수 NEMESIS 패키지 `.zip`과 `catalog.json`만** 올립니다. 개인정보·시크릿·차량 로그·백업 파일 금지.
- 업데이터 앱은 받은 파일을 **SHA-256으로 검증**한 뒤에만 `nemesis install [--update]`를 실행하고,
  임시 `.zip`은 성공/실패와 관계없이 즉시 삭제합니다. `--accept-risk`/`--force`는 절대 쓰지 않습니다.
- `kr.ygpehev.updater` 자신을 카탈로그에 넣더라도 앱은 자기 자신을 설치하지 않고 안내만 표시합니다
  (업데이터 자체 업데이트는 USB 설치 또는 NEMESIS Manager로).
