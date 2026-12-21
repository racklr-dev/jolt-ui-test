Feature: libpqq-parity mechanisms are locked by law
  The capture-mode recorder, the named-object registry and the golden-log
  diff are each covered by a writ law over every input, named here with
  @covered-by-writ (and triangulated with @covered-by / @covered-by-test).

  @covered-by ui_test.plan/duplicate-test-ids
  @covered-by-test ui_test.libpqq-parity-spec/dup-ids-detects-known-dup
  @covered-by-writ ui_test.libpqq-parity-spec
  Scenario: Duplicate :test-id names are fatal
    Then a tree with two :a controls reports [:a] as duplicate
    And a uniquely-named tree reports no duplicates

  @covered-by ui_test.trace/strip-timestamps
  @covered-by-test ui_test.libpqq-parity-spec/strip-idempotent
  @covered-by-writ ui_test.libpqq-parity-spec
  Scenario: Golden-log diff strips timing and is idempotent
    Then stripping an op-log removes every leading millis token
    And stripping twice equals stripping once

  @covered-by ui_test.capture/recorded-manifest
  @covered-by-test ui_test.libpqq-parity-spec/manifest-steps-eq-buffer
  @covered-by-writ ui_test.libpqq-parity-spec
  Scenario: A recorded session replays as a manifest
    Then the recorded manifest's steps equal the capture buffer
    And the default case name is "recorded"
