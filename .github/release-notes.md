First release of bitwig-studio-mcp, an independent fork of wigai-full / WigAI that lets AI agents do almost everything a person does by hand in Bitwig Studio.

## Install

1. Download `WigAI.bwextension` below and copy it to your Bitwig Studio `Extensions` folder (on macOS: `~/Documents/Bitwig Studio/Extensions/`).
2. In Bitwig Studio's settings, open the Controllers tab, add a controller with vendor "fabb" and model "WigAI MCP Server", and enable it. The MCP server then listens on `http://localhost:61169/mcp`.
3. Optional, macOS only: build the `bitwig-screen-mcp` helper from source to let an agent see and operate plug-in windows. See [helper/README.md](https://github.com/kikeda1102/bitwig-studio-mcp/blob/main/helper/README.md).

## What is new compared with wigai-full

- Direct parameters of any plug-in (Serum 2 and others that expose no remote controls): `get_direct_parameters`, `set_direct_parameters`.
- Launcher clips printed to the arranger at exact positions, and track automation recording: `print_launcher_to_arrangement`, `record_track_automation`.
- Whole songs in one call: `build_song` writes a .dawproject file and opens it in Bitwig.
- A macOS helper that captures, clicks, drags and types in plug-in windows.

Not affiliated with Bitwig GmbH. The helper is not part of this download because macOS needs a signed and notarized build for that.
