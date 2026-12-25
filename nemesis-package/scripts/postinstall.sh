#!/system/bin/sh
echo "[overlayclock] postinstall start"
# Ensure service starts after install when Android is ready
am startservice -n kr.ygpehev.overlayclock/.OverlayClockService >/dev/null 2>&1 || true
exit 0
