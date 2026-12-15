#!/bin/sh
# Headless GUI recipes for ui-test.
#
# X11 (Xvfb): run any GUI surface under a virtual X server.
#   scripts/gui-headless.sh xvfb <cmd...>
# Wayland virtual (sway or KWin): same, when the compositor is installed.
#   scripts/gui-headless.sh sway <cmd...>
#   scripts/gui-headless.sh kwin <cmd...>
# A11y env: GTK/Qt apps expose AT-SPI unless GTK_A11Y=none; the bus comes
# from the session DBus, so start one (dbus-run-session) when none exists.
set -e
mode=$1; shift
case $mode in
  xvfb)
    Xvfb :99 -screen 0 1024x768x24 >/dev/null 2>&1 &
    xvfb_pid=$!
    trap 'kill $xvfb_pid 2>/dev/null' EXIT
    DISPLAY=:99 "${@:-sh}"
    ;;
  sway|kwin)
    command -v "$mode" >/dev/null || { echo "$mode not installed; Xvfb recipe covers X11" >&2; exit 127; }
    if [ "$mode" = sway ]; then
      sway --config /dev/null >/dev/null 2>&1 & comp=$!
    else
      kwin_wayland --xwayland >/dev/null 2>&1 & comp=$!
    fi
    trap 'kill $comp 2>/dev/null' EXIT
    sleep 1
    "${@:-sh}"
    ;;
  *)
    echo "usage: gui-headless.sh xvfb|sway|kwin [cmd...]" >&2; exit 2;;
esac
