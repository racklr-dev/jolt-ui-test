#!/usr/bin/env bash
# Env wrapper for the pyatspi AT-SPI driver. The manifest :surface :atspi case
# uses this as :argv so the driver gets the nix pyatspi/pygobject/glib/atspi
# store paths and the bus addresses it needs. Every value is overridable via
# the matching env var; the defaults are the paths verified on this host.
set -u
ns() { ls -d /nix/store/*"$1"* 2>/dev/null | head -1; }
PY=${UI_TEST_ATSPI_PY:-/nix/store/3nsc9phchsd9c8336ahxgpgwp7q9df1b-python3-3.14.8-env/bin/python3}
SP_PYATSPI=${UI_TEST_ATSPI_SP_PYATSPI:-/nix/store/1anhzhg6gsvdckhkhpp082l674672ybv-python3.14-pyatspi-2.58.2/lib/python3.14/site-packages}
SP_PYGOBJECT=${UI_TEST_ATSPI_SP_PYGOBJECT:-/nix/store/c2z0q783s80x8h9nz49la18xacx7sbp4-python3.14-pygobject-3.58.1/lib/python3.14/site-packages}
ATSPI=${UI_TEST_ATSPI_ATSPI:-/nix/store/f071zdsvhigzjm4c4xk4chvpfmkl0cvd-at-spi2-core-2.60.6}
GI=${UI_TEST_ATSPI_GI:-/nix/store/vsvwra9379l4jk7qgrza5ng36g720z6n-gobject-introspection-1.86.0/lib/girepository-1.0}
GLIB=${UI_TEST_ATSPI_GLIB:-/nix/store/ddqbzpn77xmi900rj1a7wy8b5lbwm4ay-glib-2.88.3/lib/girepository-1.0}
export PYTHONPATH="$SP_PYATSPI:$SP_PYGOBJECT"
export GI_TYPELIB_PATH="$ATSPI/lib/girepository-1.0:$GI:$GLIB"
export LD_LIBRARY_PATH="$ATSPI/lib"
export DBUS_SESSION_BUS_ADDRESS=${UI_TEST_ATSPI_DBUS:-unix:path=/tmp/atspi-bus}
export AT_SPI_BUS=${UI_TEST_ATSPI_A11YBUS:-unix:path=/run/user/1000/at-spi/bus}
exec "$PY" "$(dirname "$0")/atspi_driver.py"
