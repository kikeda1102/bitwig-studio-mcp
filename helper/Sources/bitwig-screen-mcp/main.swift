import AppKit
import Foundation

// MCP over stdio: one JSON-RPC message per line. Logs go to stderr because stdout carries the protocol.

Disclaim.relaunchIfNeeded()

// ScreenCaptureKit needs the window server connection that NSApplication sets up; .prohibited keeps this helper
// out of the Dock and the app switcher.
let application = NSApplication.shared
application.setActivationPolicy(.prohibited)

let tools = Tools()
let supportedProtocol = "2025-03-26"

func send(_ message: [String: Any]) {
    guard let data = try? JSONSerialization.data(withJSONObject: message), var line = String(data: data, encoding: .utf8) else { return }
    line.append("\n")
    FileHandle.standardOutput.write(Data(line.utf8))
}

func reply(_ id: Any, result: [String: Any]) {
    send(["jsonrpc": "2.0", "id": id, "result": result])
}

func fail(_ id: Any, code: Int, _ message: String) {
    send(["jsonrpc": "2.0", "id": id, "error": ["code": code, "message": message]])
}

func handle(_ message: [String: Any]) async {
    guard let method = message["method"] as? String else { return }
    guard let id = message["id"] else { return } // notifications need no answer
    let params = message["params"] as? [String: Any] ?? [:]
    switch method {
    case "initialize":
        reply(id, result: [
            "protocolVersion": params["protocolVersion"] as? String ?? supportedProtocol,
            "capabilities": ["tools": [String: Any]()],
            "serverInfo": ["name": "bitwig-screen-mcp", "version": "0.1.0"],
        ])
    case "ping":
        reply(id, result: [:])
    case "tools/list":
        reply(id, result: ["tools": Tools.definitions])
    case "tools/call":
        guard let name = params["name"] as? String else { return fail(id, code: -32602, "Missing tool name") }
        reply(id, result: await tools.call(name, params["arguments"] as? [String: Any] ?? [:]))
    default:
        fail(id, code: -32601, "Method not found: \(method)")
    }
}

for try await line in FileHandle.standardInput.bytes.lines {
    guard let data = line.data(using: .utf8),
          let message = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { continue }
    await handle(message)
}
