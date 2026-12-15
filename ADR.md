# ADR: headless screen mode

## Decision
jolt-pty exposes no headless fixed-size screen mode (open-pty! is a real
pseudo-terminal; size comes from TIOCSWINSZ, output is a byte stream). We
therefore take the **parser-only path**: ui_test.adapters.screen maintains
the char grid in-process by feeding it the pty byte stream, and the tui/cui
adapters set the pty size via set-winsize! before spawn so the child sees a
deterministic geometry.

## Consequences
- Deterministic screens in CI without a TTY; resize is a real ioctl.
- The parser covers the CSI subset TUIs use (movement, ED/EL, CR/LF/BS,
  auto-wrap). SGR is consumed and ignored in v1.
- If jolt-pty later grows a headless mode, only adapters/pty.clj changes.
