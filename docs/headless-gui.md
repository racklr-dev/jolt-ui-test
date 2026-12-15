# Headless GUI testing

Two recipes, both scripted in `scripts/gui-headless.sh`:

- **X11 / Xvfb** — `scripts/gui-headless.sh xvfb <cmd...>` starts a virtual
  X server on `:99` at 1024x768x24 and runs the command with `DISPLAY=:99`.
  Works with GTK and Qt apps alike; the server is killed on exit.
- **Wayland virtual** — `scripts/gui-headless.sh sway <cmd...>` or
  `... kwin <cmd...>` runs under the sway or KWin Wayland compositor when
  installed (exit 127 with a hint otherwise). KWin is started with
  `--xwayland` so X11 apps still work.

## Accessibility environment

AT-SPI is how the gui adapters (atspi.clj, qt.clj) see widgets:

- GTK and Qt apps register on the a11y bus unless `GTK_A11Y=none`.
- The bus address comes from the session DBus (or the `AT_SPI_BUS` env var);
  headless runs without a session bus need `dbus-run-session`.
- `libatspi.so.0` must be on the loader path (it is on this host).
