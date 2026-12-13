# bitwig-screen-mcp

A small MCP server (stdio, macOS 14 or later, no dependencies) that lets an AI agent see and operate windows of
other apps, mainly a plug-in's editor window. It runs as its own process so that the macOS permissions go to this
one program instead of Bitwig.

## Build

```bash
swift build -c release     # → .build/release/bitwig-screen-mcp
swift test
```

## Connect

Add it to your MCP client next to the WigAI server, for example:

```json
{ "mcpServers": { "bitwig-screen": { "command": "/absolute/path/to/helper/.build/release/bitwig-screen-mcp" } } }
```

## Permissions

macOS asks for two permissions, and gives them to the app that starts the helper (your terminal or MCP client),
not to the helper file:

- Screen & System Audio Recording, for `capture_window` and for window titles in `list_windows`.
- Accessibility, for the tools that click, type, scroll and press keys.

The helper starts a copy of itself that disclaims the starting app's responsibility (a private macOS call), so
the permissions are judged for the helper file itself: add `bitwig-screen-mcp` to both lists, not your terminal or
MCP client. If that call is missing, the starting app's permissions apply instead.

macOS ties a permission to the file's code signature. A plain `swift build` result is signed ad hoc, so every
rebuild loses the permission. To keep it across rebuilds, sign the copy you use with a stable identity, for example
`codesign --force --sign "<your signing identity>" --identifier io.github.bitwig-studio-mcp.screen-helper <path>`, and add that
file once.

`list_windows` reports whether both are allowed. After changing a permission, restart the app that runs the helper.

## Tools

- `list_windows` lists windows (id, app, title, position, size); `filter` matches app or title, e.g. `Plug-in Host`.
- `capture_window` returns a PNG of one window, even when it is covered or its app is in the background. Pass
  `x`, `y`, `width`, `height` (window points) to zoom into an area.
- `click`, `double_click`, `mouse_move`, `drag`, `scroll` take pixels of the last image captured for that window.
- `type_text` and `press_key` send keys to the window's app.

Typical flow with WigAI: `set_device_window_open` opens the plug-in editor, `list_windows` finds it, then capture,
act, capture again to check.

## Limits

- Input is posted as global HID events. It moves the real mouse pointer and brings the window to the front
  first (`bring_to_front`, default true), because a plug-in window in the background ignores events sent to its process.
- The submenus of native macOS menus only open on hover: use `mouse_move`, then capture.
- Verified against Serum 2 FX in Bitwig: click (tab switch, preset browser), double_click (loads a preset),
  drag (Main Vol 54% to 28%), and `type_text` / `press_key` (click the preset search field, select all and delete,
  type "Drift Pluck", Return: the list narrows to that preset) take effect.
- Click inside the text field itself. A click next to it gives no focus and the typed text goes nowhere.
- `type_text` sends Unicode strings, so it does not go through the input method (no kana conversion).
  `press_key` sends key codes, so with a Japanese input method active, letters may be converted: use it for
  keys such as return, delete, escape and shortcuts.
