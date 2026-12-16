Feature: hyperjay as a VM manager (UTM UX port)

  @covered-by-writ hyperjay-bench
  Scenario: bench renders headless
    Given the hyperjay manifest
    When the bench renders headless
    Then every case passes

  Scenario: fleet row has a play button
    Then the fleet row shows a play button

  Scenario: create wizard flow
    Then the create wizard offers Virtualize and Emulate

  Scenario: detail panel fields
    Then the detail panel shows Status and Architecture

  Scenario: run window framebuffer
    Then the run window fills with the framebuffer

  Scenario: unit suite
    Then the unit suite passes

  Scenario: welcome and toolbar
    Then the welcome grid and toolbar are wired

  Scenario: mouse click
    Then a mouse click at 512,384 lands

  Scenario: xfce4 mouse
    Then the xfce4 instance takes a mouse click

  Scenario: xfce4 keyboard
    Then the xfce4 instance takes keyboard events
