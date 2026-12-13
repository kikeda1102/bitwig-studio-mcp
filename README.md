# bitwig-studio-mcp

An MCP server that lets AI agents do almost everything a person can do by hand in Bitwig Studio: build a song, arrange clips, play with plug-in parameters, and even look at a plug-in's window and use it. It is an independent project and is not affiliated with Bitwig GmbH.

![Demo: an agent builds a song in Bitwig Studio and operates Serum 2's own window](docs/media/demo.gif)

Demo (1 min 17 s): an agent builds a song, then opens Serum 2 and loads a preset through its own window. The picture above is a silent preview. The [video with English narration](https://github.com/kikeda1102/bitwig-studio-mcp/raw/main/docs/media/demo.mp4) (2.7 MB, mp4) downloads when you open it.

## What it can do

97 tools, grouped by what an agent wants to do (see [docs/AGENT-GUIDE.md](docs/AGENT-GUIDE.md) for workflows):

- Read the project: tracks, devices, clips, scenes, mixer, meters, playing notes, and an event log that follows what you do.
- Edit it: create, duplicate and delete tracks and scenes; mixer, sends, devices (Bitwig devices, CLAP, VST3, VST2), clips and MIDI notes with expressions, presets, Drum Machine pads, layers, transport, any Bitwig menu action, undo and redo.
- Build a whole song in one call: `build_song` writes a `.dawproject` file (tracks, clips, arranger clips, automation) and opens it in Bitwig.
- Arrange: `print_launcher_to_arrangement` places launcher clips at exact positions in the arranger, and `record_track_automation` records volume or pan automation.
- Control any plug-in: `get_direct_parameters` and `set_direct_parameters` read and write every parameter a plug-in exposes (Serum 2 FX has 539), even when no remote controls are assigned.
- Operate a plug-in's own window (macOS): the optional `bitwig-screen-mcp` helper captures the window, clicks, drags and types. An agent can search and load a preset in Serum 2's own browser, or reach controls that are not parameters.

## Install

Requirements: Bitwig Studio 5.2.7 or later (tested on 6.1.3), and an MCP client that can connect to an HTTP server (Claude Code, Claude Desktop, Cursor, and others).

1. Get `WigAI.bwextension`: download it from the [latest release](https://github.com/kikeda1102/bitwig-studio-mcp/releases), or build it with `./gradlew bwextension` (needs a JDK 21). The file ends up in `build/extensions/`.
2. Copy it to Bitwig's `Extensions` folder (on macOS: `~/Documents/Bitwig Studio/Extensions/`).
3. In Bitwig's settings, open the Controllers tab, add a controller with vendor "fabb" and model "WigAI MCP Server", and enable it.
4. Point your MCP client at `http://localhost:61169/mcp`. For Claude Code: `claude mcp add --transport http bitwig http://localhost:61169/mcp`.

The extension keeps the extension ID, name and port of [WigAI](https://github.com/fabb/WigAI), so Bitwig treats it as the same controller. Do not install it next to WigAI or wigai-full.

## The window helper (macOS, optional)

Everything except window operation works without it. The helper is a small Swift program with no dependencies. The download is signed with a Developer ID certificate and notarized by Apple, so macOS runs it without a warning.

1. Download `bitwig-screen-mcp-macos.zip` from the [latest release](https://github.com/kikeda1102/bitwig-studio-mcp/releases) and unzip it. It runs on Apple Silicon and Intel Macs. Put `bitwig-screen-mcp` somewhere permanent, for example `~/.local/bin/`.
2. Add it to your MCP client as a second server, for example `claude mcp add bitwig-screen -- /absolute/path/to/bitwig-screen-mcp`.
3. Give it two permissions in System Settings > Privacy & Security: Screen & System Audio Recording (to capture windows), and Accessibility (to click and type). Add the `bitwig-screen-mcp` file itself to both lists, not your terminal or your MCP client; the helper starts a copy of itself so that macOS judges the permissions for the file. Releases are signed with the same identity, so macOS should keep the permission when you replace the file with a newer release.

To build it yourself instead (needs the Xcode command line tools), run `cd helper && swift build -c release`. A plain build is signed ad hoc, so macOS forgets the permission after every rebuild. Sign your copy with a stable identity to keep it (`codesign --force --sign "<identity>" --identifier io.github.bitwig-studio-mcp.screen-helper <file>`). Details and the tool list are in [helper/README.md](helper/README.md).

Please know before you use it:

- While the helper clicks, drags or types, it uses your real mouse pointer and brings the plug-in window to the front. Do not use the mouse or keyboard at the same time. Plug-in windows ignore input sent to a background app, so there is no way around this.
- Typing goes to whatever has keyboard focus in that window, so an agent should click the text field first.

## Limits

- Not possible with Bitwig's API: changing routing (track outputs, sidechain and Audio Receiver sources), adding modulators or editing single automation points, moving tracks, adding or deleting layers, emptying a drum pad, opening or saving projects from the extension, and fine audio-clip editing (warp markers, fades). See [ROADMAP.md](ROADMAP.md).
- Plug-in internals that are not exposed as parameters (for example Serum 2's wavetable editor) can only be reached through the window helper, which depends on how the plug-in looks and is less reliable.
- `record_track_automation` is experimental: the first beats of the recording are lost.
- Parameters read as 0 while the audio engine is off. Turn it on with `set_engine_active`.
- Tested with Serum 2 and Bitwig's own devices. Other plug-ins may differ.
- Back up your work and save before large changes. Edits can be undone with `undo`.

## Development

```bash
./gradlew test                          # unit tests (needs a JDK 21)
python3 scripts/live_test.py            # end-to-end against a running Bitwig with the extension enabled
cd helper && swift test                 # helper tests
```

The live tests (`scripts/live_test_*.py`) create and delete their own tracks, so they refuse to run unless an empty project is open. Never run them against a song you care about. Releases are created as drafts by the `Release Extension` workflow and published by hand.

## Origin and credits

- A fork of [glassdimly/wigai-full](https://github.com/glassdimly/wigai-full), which is a fork of [fabb/WigAI](https://github.com/fabb/WigAI) by Fabian Ehrentraud (MIT). Most of the code was written by them and by the contributors credited in those repositories.
- Parts of the approach to arranger printing come from [remymazmanian/bitwig-control-deck](https://github.com/remymazmanian/bitwig-control-deck) (MIT); copied code carries its notice (see [NOTICE](NOTICE)).
- The goals and the design notes are in [docs/plan.md](docs/plan.md).

## License

MIT. See [LICENSE](LICENSE): the original copyright notice of Fabian Ehrentraud is kept, and the changes made in this repository are copyright kikeda1102.
