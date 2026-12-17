<img src="./ic_launcher.svg" width="48" alt="GameSpace icon"> GameSpace
=========

GameSpace by crDroid Team is in-game dashboard and an open alternative to Google's Game Dashboard.
It builds on the Android Game Mode API and adds a game overlay, per-session system tweaks and
gaming stats. It started from chaldeaprjkt's GameSpace and has since been rewritten with Material 3
Expressive and lot of new features.

## Game overlay

- Sidebar handle that docks to either screen edge, fades when idle and can show live FPS
- Game panel with the game's title, battery, temperature and network latency
- Game modes: Balanced, Performance and Battery
- Quick settings tiles that match SystemUI's, rearrangeable in an edit screen, with tiles the
  device can't use hidden automatically
- Brightness slider with auto-brightness toggle
- FPS graph with min, average, max and frame stability
- Music controls for the active media session
- Boost Memory, which shows how much memory was freed
- Custom crosshair with style, size, color, opacity and position
- Quick Start apps that open in a floating window
- Refresh rate lock
- Overlay styles: Default, Glass and Tinted

## While gaming

- Disable auto-brightness, automatic outdoor mode and three-finger screenshots
- Disable status bar double tap to sleep and pulse bass haptics
- Lock screen gestures
- Stay awake
- High touch polling rate, fast charge and bypass charging on supported devices
- Auto Do Not Disturb and in-game ringer mode
- Notifications shown as danmaku (bullet comments)
- Minimal call overlay to answer or reject calls
- Auto-answer or auto-reject calls, with an optional countdown shown on the call overlay
- Heat warning at a chosen temperature, with optional switch to Battery mode
- Every setting is restored when the game closes

## After gaming

- Session summary with play time, FPS, frame stability, battery used and peak temperature

## Library

- Games are added automatically when their developer marks them as games, or by hand
- Per-game preferred mode and graphics driver
- Smart memory management and cache management on launch

## Requirements

GameSpace is a privileged system app. It needs crDroid's framework support for game detection and
SystemUI's screen recording requests.

## License

This work is licensed under the Apache 2.0 License.
