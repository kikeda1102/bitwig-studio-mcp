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

- Events are posted to the window's app without bringing it to the front. Some controls may still need the app
  in front; the helper does not change which window is in front.
- The submenus of native macOS menus only open on hover: use `mouse_move`, then capture.
- Clicking, typing and key presses have only been compiled and unit-tested for their coordinate and key mapping;
  they have not been run against a plug-in window yet (that needs the Accessibility permission).
