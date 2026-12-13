First release of bitwig-studio-mcp, an independent fork of wigai-full / WigAI that lets AI agents do almost everything a person does by hand in Bitwig Studio.

## Install

1. Download `WigAI.bwextension` below and copy it to your Bitwig Studio `Extensions` folder (on macOS: `~/Documents/Bitwig Studio/Extensions/`).
2. In Bitwig Studio's settings, open the Controllers tab, add a controller with vendor "fabb" and model "WigAI MCP Server", and enable it. The MCP server then listens on `http://localhost:61169/mcp`.
3. Optional, macOS only: download `bitwig-screen-mcp-macos.zip` below, unzip it, and add `bitwig-screen-mcp` to your MCP client. Then allow it under Screen & System Audio Recording and Accessibility in System Settings. This lets an agent see and operate plug-in windows. See the [README](https://github.com/kikeda1102/bitwig-studio-mcp#the-window-helper-macos-optional).

## What is new compared with wigai-full

- Direct parameters of any plug-in (Serum 2 and others that expose no remote controls): `get_direct_parameters`, `set_direct_parameters`.
- Launcher clips printed to the arranger at exact positions, and track automation recording: `print_launcher_to_arrangement`, `record_track_automation`.
- Whole songs in one call: `build_song` writes a .dawproject file and opens it in Bitwig.
- A macOS helper that captures, clicks, drags and types in plug-in windows.

The helper is signed with a Developer ID certificate and notarized by Apple (universal: Apple Silicon and Intel).

Not affiliated with Bitwig GmbH.
