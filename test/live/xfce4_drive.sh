#!/bin/sh
# Drive a real xfce4 instance under Xvfb: mouse click + keyboard, assert.
export DISPLAY=:97
Xvfb :97 -screen 0 1024x768x24 >/dev/null 2>&1 &
XVFB=$!
sleep 1
startxfce4 >/dev/null 2>&1 &
WM=$!
sleep 4
xdotool mousemove 512 384 click 1 || exit 1
loc=$(xdotool getmouselocation)
case "$loc" in *x:512*y:384*) ;; *) exit 1 ;; esac
xdotool key --clearmodifiers a b c || exit 1
kill $XVFB $WM 2>/dev/null
exit 0
