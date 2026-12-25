#!/system/bin/sh
echo "[overlayclock] preuninstall start"
am stopservice -n kr.ygpehev.overlayclock/.OverlayClockService >/dev/null 2>&1 || true
exit 0
