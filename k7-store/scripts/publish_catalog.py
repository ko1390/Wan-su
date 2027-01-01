#!/usr/bin/env python3
"""Regenerate k7-store/catalog.json for the K7 원터치 업데이터 (kr.ygpehev.updater).

The K7 Updater app reads, on app start:
    https://raw.githubusercontent.com/ko1390/Wan-su/main/k7-store/catalog.json

and for each entry downloads `url`, checks `sha256`/`size`, then runs
`nemesis install [--update] <zip>` and deletes the temp zip.

Whenever a new `kr.ygpehev.<app>-v<version>.zip` package is built (in /workspace/downloads),
publish it with:

    # 1) copy the newest package(s) from downloads/ into k7-store/packages/ (one latest per app id)
    python3 k7-store/scripts/publish_catalog.py --sync-downloads /workspace/downloads

    # 2) regenerate catalog.json (sha256, size, version, raw GitHub url, Korean descriptions)
    python3 k7-store/scripts/publish_catalog.py

    # 3) from the Wan-su repo root: commit + push
    git add k7-store && git commit -m "k7-store: publish catalog" && git push

Or add a single zip explicitly:
    python3 k7-store/scripts/publish_catalog.py --add /workspace/downloads/kr.ygpehev.backup-v1.3.0.zip

Options:
    --check    verify the on-disk packages against catalog.json (exit 1 on mismatch) — no writes
    --prune    with --sync-downloads: delete older zips of an app when a newer one is copied
    --base-url override the raw GitHub base URL (default:
               https://raw.githubusercontent.com/ko1390/Wan-su/main/k7-store/packages)
"""
from __future__ import annotations

import argparse
import datetime
import hashlib
import json
import os
import re
import shutil
import sys
import zipfile
from pathlib import Path

STORE = Path(__file__).resolve().parent.parent          # .../k7-store
PACKAGES = STORE / "packages"
CATALOG = STORE / "catalog.json"
DEFAULT_REPO = "ko1390/Wan-su"
DEFAULT_BRANCH = "main"
KST = datetime.timezone(datetime.timedelta(hours=9))
PKG_RE = re.compile(r"^((?:kr\.ygpehev|ccnc\.theme)\.[a-z0-9-]+)-v(\d+(?:\.\d+)*)\.zip$")
# Package zip filename prefixes published in the store:
#   kr.ygpehev.*  — K7/Carnival apps built for the updater
#   ccnc.theme.*  — ccNC Home theme packs (added explicitly with --add)
PKG_GLOBS = ("kr.ygpehev.*.zip", "ccnc.theme.*.zip")

# Korean display name + short description shown in the K7 Updater list.
# `name` in catalog.json stays the NEMESIS package name; `displayName` is this Korean name.
APPS = {
    "kr.ygpehev.neoneq": ("Neon EQ", "차량용 네온 이퀄라이저 · KRELL 7밴드"),
    "kr.ygpehev.navibar": ("사이드 내비 바", "세로 6버튼 오버레이 바 · K7 왼쪽 / 카니발 오른쪽"),
    "kr.ygpehev.files": ("파일 관리", "터치 파일 탐색기 + 무선 전송 · K7 Link"),
    "kr.ygpehev.backup": ("시스템 백업", "NEMESIS 읽기 전용 백업 · 내부저장소"),
    "kr.ygpehev.healthcheck": ("K7 Health Check", "3분 진단 + 앱 설정 수집 · 읽기 전용"),
    "kr.ygpehev.customicons": ("커스텀 아이콘", "ccNC 홈 3D 글래스 단축 아이콘 21종"),
    "kr.ygpehev.cfghub": ("통합 설정", "휴대폰식 2단 설정 허브"),
    "kr.ygpehev.gpstaxi": ("GPS 택시미터기", "GPS 속도·거리 요금 추정 + 노래 정보"),
    "kr.ygpehev.overlayclock": ("상시 시계", "화면 위 상시 오버레이 시계"),
    "kr.ygpehev.rebootbtn": ("홈 재시작 버튼", "ccNC 홈 전용 재시작 버튼"),
    "kr.ygpehev.omok": ("오목 프로", "AI 3단계 · 렌주 규칙 · 테마 오목"),
    "kr.ygpehev.updater": ("K7 업데이터", "GitHub 카탈로그 · SHA-256 검증 설치"),
    "ccnc.theme.aa-dark-glass3d": ("AA Dark - 3D Glass", "배경화면 + 3D 글래스 아이콘 60종 테마팩"),
}
ORDER = list(APPS.keys())


def vtuple(v: str) -> tuple[int, ...]:
    return tuple(int(x) for x in v.split("."))


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def parse_nemesis_data(text: str) -> dict[str, str]:
    """[nemesis] key=value lines of NEMESIS.data ('\"' quoted values stripped)."""
    out: dict[str, str] = {}
    sec = ""
    for raw in text.replace("\r\n", "\n").split("\n"):
        line = raw.strip()
        if not line or line.startswith("#") or line.startswith(";"):
            continue
        if line.startswith("[") and line.endswith("]"):
            sec = line[1:-1].strip().lower()
            continue
        if sec != "nemesis" or "=" not in line:
            continue
        k, v = line.split("=", 1)
        v = v.strip()
        if len(v) >= 2 and v[0] == '"' and v[-1] == '"':
            v = v[1:-1]
        out[k.strip().lower()] = v
    return out


def read_package(path: Path) -> dict:
    """Opens a package zip and returns its NEMESIS metadata + file facts."""
    m = PKG_RE.match(path.name)
    if not m:
        raise SystemExit(f"{path.name}: not a kr.ygpehev.<app> / ccnc.theme.<name> -v<version>.zip package")
    with zipfile.ZipFile(path) as z:
        bad = z.testzip()
        if bad is not None:
            raise SystemExit(f"{path.name}: corrupt zip entry {bad}")
        if "NEMESIS.data" not in z.namelist():
            raise SystemExit(f"{path.name}: missing root NEMESIS.data")
        meta = parse_nemesis_data(z.read("NEMESIS.data").decode("utf-8"))
    pid = meta.get("id", "")
    ver = meta.get("package-version", "")
    if ver != m.group(2) or pid != m.group(1):
        raise SystemExit(f"{path.name}: NEMESIS.data id={pid!r} package-version={ver!r} does not match filename")
    st = path.stat()
    return dict(
        path=path,
        id=pid,
        name=meta.get("name", pid),
        version=ver,
        size=st.st_size,
        sha256=sha256_file(path),
        mtime=st.st_mtime,
        nemesis_short=meta.get("short-desc", ""),
    )


def scan_packages() -> dict[str, dict]:
    """All packages in k7-store/packages, newest version per id."""
    best: dict[str, dict] = {}
    if not PACKAGES.is_dir():
        return best
    files = sorted({p for g in PKG_GLOBS for p in PACKAGES.glob(g)})
    for p in files:
        info = read_package(p)
        prev = best.get(info["id"])
        if prev is None or vtuple(info["version"]) > vtuple(prev["version"]):
            best[info["id"]] = info
    return best


def sorted_ids(ids) -> list[str]:
    known = [i for i in ORDER if i in ids]
    unknown = sorted(i for i in ids if i not in ORDER)
    return known + unknown


def build_catalog(base_url: str) -> dict:
    pkgs = scan_packages()
    apps = []
    for pid in sorted_ids(pkgs.keys()):
        info = pkgs[pid]
        disp, desc = APPS.get(pid, (info["name"], info["nemesis_short"] or info["name"]))
        apps.append(dict(
            id=pid,
            name=info["name"],
            displayName=disp,
            version=info["version"],
            size=info["size"],
            sha256=info["sha256"],
            url=f"{base_url.rstrip('/')}/{info['path'].name}",
            shortDesc=desc,
            updatedAt=datetime.datetime.fromtimestamp(info["mtime"], KST).strftime("%Y-%m-%d"),
        ))
    return dict(
        schema=1,
        updatedAt=datetime.datetime.now(KST).replace(microsecond=0).isoformat(),
        apps=apps,
    )


def sync_downloads(src: Path, prune: bool = False) -> None:
    """Copies every kr.ygpehev.*.zip from src that is newer (version) than what packages/ has.

    Theme packs (ccnc.theme.*) are not bulk-synced (downloads/ holds several theme drafts);
    add the one to publish explicitly with --add.
    """
    PACKAGES.mkdir(parents=True, exist_ok=True)
    have = scan_packages()
    copied = []
    for p in sorted(src.glob("kr.ygpehev.*.zip")):
        m = PKG_RE.match(p.name)
        if not m:
            continue
        pid, ver = m.group(1), m.group(2)
        try:
            with zipfile.ZipFile(p) as z:
                if z.testzip() is not None or "NEMESIS.data" not in z.namelist():
                    print(f"  skip (bad zip): {p.name}")
                    continue
        except Exception as e:  # noqa: BLE001
            print(f"  skip ({e}): {p.name}")
            continue
        cur = have.get(pid)
        dst = PACKAGES / p.name
        if cur is not None and dst.exists():
            continue
        if cur is not None and vtuple(ver) <= vtuple(cur["version"]):
            continue
        shutil.copy2(p, dst)
        copied.append(p.name)
        print(f"  added {p.name} ({p.stat().st_size} B)")
        if prune and cur is not None:
            old = PACKAGES / cur["path"].name
            if old.exists():
                old.unlink()
                print(f"  pruned old {old.name}")
    if not copied:
        print("  no newer package in downloads/")
    # re-validate everything we now have
    for info in scan_packages().values():
        print(f"  package {info['id']} v{info['version']}  {info['size']} B  sha256={info['sha256'][:16]}…")


def add_one(zip_path: Path) -> None:
    PACKAGES.mkdir(parents=True, exist_ok=True)
    info = read_package(zip_path)
    dst = PACKAGES / zip_path.name
    shutil.copy2(zip_path, dst)
    print(f"  added {dst.name} ({info['size']} B) sha256={info['sha256']}")


def check(catalog: dict) -> int:
    pkgs = scan_packages()
    bad = 0
    seen = set()
    for app in catalog.get("apps", []):
        pid = app.get("id")
        seen.add(pid)
        info = pkgs.get(pid)
        if info is None:
            print(f"FAIL {pid}: no package in packages/")
            bad += 1
            continue
        for k in ("version", "size", "sha256"):
            if app.get(k) != info[k]:
                print(f"FAIL {pid}: {k} catalog={app.get(k)!r} disk={info[k]!r}")
                bad += 1
        if not str(app.get("url", "")).endswith("/" + info["path"].name):
            print(f"FAIL {pid}: url does not point to {info['path'].name}")
            bad += 1
    for pid in pkgs:
        if pid not in seen:
            print(f"FAIL {pid}: package on disk is missing from catalog.json")
            bad += 1
    print(f"check: {len(catalog.get('apps', []))} apps, {len(pkgs)} packages on disk, problems={bad}")
    return 1 if bad else 0


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--sync-downloads", type=Path, help="copy newer kr.ygpehev.*.zip from this folder")
    ap.add_argument("--add", type=Path, action="append", default=[], help="copy this zip into packages/")
    ap.add_argument("--prune", action="store_true", help="delete older zips when a newer one replaces them")
    ap.add_argument("--repo", default=DEFAULT_REPO)
    ap.add_argument("--branch", default=DEFAULT_BRANCH)
    ap.add_argument("--base-url", default=None)
    ap.add_argument("--check", action="store_true", help="verify catalog.json against packages/ (no writes)")
    args = ap.parse_args()

    base_url = args.base_url or f"https://raw.githubusercontent.com/{args.repo}/{args.branch}/k7-store/packages"

    if args.check:
        if not CATALOG.is_file():
            raise SystemExit(f"missing {CATALOG}")
        sys.exit(check(json.loads(CATALOG.read_text(encoding="utf-8"))))

    if args.sync_downloads:
        print(f"sync from {args.sync_downloads}:")
        sync_downloads(args.sync_downloads, prune=args.prune)
    for z in args.add:
        add_one(z)

    cat = build_catalog(base_url)
    if not cat["apps"]:
        raise SystemExit("no kr.ygpehev.*.zip packages in k7-store/packages/")
    CATALOG.write_text(json.dumps(cat, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"wrote {CATALOG}  ({len(cat['apps'])} apps, {CATALOG.stat().st_size} B)")
    for a in cat["apps"]:
        print(f"  {a['id']:<28} v{a['version']:<8} {a['size']:>8} B  sha256={a['sha256'][:12]}…  {a['updatedAt']}  {a['displayName']}")


if __name__ == "__main__":
    main()
