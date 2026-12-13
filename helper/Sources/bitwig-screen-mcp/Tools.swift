import BitwigScreenCore
import ApplicationServices
import CoreGraphics
import Foundation

/// The tools of this MCP server. Coordinates of click, hover, drag and scroll are pixels of the last image that
/// capture_window returned for that window, so what the AI sees on the picture is where it clicks.
final class Tools {
    private var maps: [CGWindowID: CaptureMap] = [:]

    static let definitions: [[String: Any]] = [
        tool("list_windows",
             "List windows of all apps: window_id, app, title, position and size in points. Use filter (part of the app or title, e.g. 'Bitwig' or 'Plug-in Host') to narrow it. Titles need the screen-recording permission.",
             properties: ["filter": ["type": "string"]]),
        tool("capture_window",
             "Screenshot of one window, also while other windows cover it or the app is in the background. Returns an image; click, double_click, mouse_move, drag and scroll take coordinates in the pixels of this image. Pass x, y, width, height (window points) to zoom into an area.",
             properties: ["window_id": integer, "x": number, "y": number, "width": number, "height": number],
             required: ["window_id"]),
        tool("click", "Click at image pixel (x, y) of the window's last capture. button: left (default) or right.",
             properties: pointProperties(["button": ["type": "string", "enum": ["left", "right"]]]), required: ["window_id", "x", "y"]),
        tool("double_click", "Double-click at image pixel (x, y) of the window's last capture.",
             properties: pointProperties(), required: ["window_id", "x", "y"]),
        tool("mouse_move",
             "Move the pointer to image pixel (x, y) without clicking. Needed to open the submenus of native menus and to show tooltips; capture again afterwards.",
             properties: pointProperties(), required: ["window_id", "x", "y"]),
        tool("drag", "Press at (x, y), move to (to_x, to_y) in image pixels and release, e.g. to turn a knob or move a slider.",
             properties: pointProperties(["to_x": number, "to_y": number]), required: ["window_id", "x", "y", "to_x", "to_y"]),
        tool("scroll", "Scroll at image pixel (x, y). dy > 0 scrolls up, dx > 0 scrolls left (pixels).",
             properties: pointProperties(["dx": number, "dy": number]), required: ["window_id", "x", "y"]),
        tool("type_text", "Type text into the window's focused field (click the field first).",
             properties: ["window_id": integer, "text": ["type": "string"], "bring_to_front": bringToFront], required: ["window_id", "text"]),
        tool("press_key",
             "Press one key, e.g. return, escape, tab, delete, space, arrows, f1-f12, a-z, 0-9. modifiers: command, shift, option, control.",
             properties: ["window_id": integer, "key": ["type": "string"], "bring_to_front": bringToFront,
                          "modifiers": ["type": "array", "items": ["type": "string", "enum": ["command", "shift", "option", "control"]]]],
             required: ["window_id", "key"]),
    ]

    private static let integer: [String: Any] = ["type": "integer"]
    private static let number: [String: Any] = ["type": "number"]

    private static let bringToFront: [String: Any] = [
        "type": "boolean", "description": "Bring the window to the front before acting (default true); plug-in editors ignore input in the background.",
    ]

    private static func pointProperties(_ extra: [String: Any] = [:]) -> [String: Any] {
        var properties: [String: Any] = ["window_id": integer, "x": number, "y": number, "bring_to_front": bringToFront]
        properties.merge(extra) { _, new in new }
        return properties
    }

    private static func tool(_ name: String, _ description: String, properties: [String: Any], required: [String] = []) -> [String: Any] {
        [
            "name": name, "description": description,
            "inputSchema": ["type": "object", "properties": properties, "required": required, "additionalProperties": false],
        ]
    }

    // MARK: calling

    func call(_ name: String, _ args: [String: Any]) async -> [String: Any] {
        do {
            switch name {
            case "list_windows": return text(try listWindows(args))
            case "capture_window": return try await captureWindow(args)
            case "click": return text(try click(args, count: 1))
            case "double_click": return text(try click(args, count: 2))
            case "mouse_move": return text(try mouseMove(args))
            case "drag": return text(try drag(args))
            case "scroll": return text(try scroll(args))
            case "type_text": return text(try typeText(args))
            case "press_key": return text(try pressKey(args))
            default: return failure("Unknown tool \(name)")
            }
        } catch {
            return failure("\(error)")
        }
    }

    private func listWindows(_ args: [String: Any]) throws -> String {
        let windows = Windows.list(matching: args["filter"] as? String).map(\.json)
        return json(["windows": windows, "screen_recording_allowed": CGPreflightScreenCaptureAccess(),
                     "accessibility_allowed": AXIsProcessTrusted()])
    }

    private func captureWindow(_ args: [String: Any]) async throws -> [String: Any] {
        let id = try windowID(args)
        var region: CGRect?
        if let w = args["width"] as? Double, let h = args["height"] as? Double {
            region = CGRect(x: args["x"] as? Double ?? 0, y: args["y"] as? Double ?? 0, width: w, height: h)
        }
        let capture = try await Capturer.capture(windowID: id, region: region)
        maps[id] = capture.map
        let note = "Image \(capture.width)x\(capture.height) px. Coordinates for click, drag, scroll and mouse_move are pixels of this image."
        return ["content": [
            ["type": "image", "data": capture.png.base64EncodedString(), "mimeType": "image/png"],
            ["type": "text", "text": note],
        ]]
    }

    private func click(_ args: [String: Any], count: Int) throws -> String {
        try Input.requireAccessibility()
        let (window, point) = try target(args)
        let button = Input.Button(rawValue: args["button"] as? String ?? "left") ?? .left
        try Input.click(at: point, pid: window.pid, button: button, count: count)
        return "Clicked."
    }

    private func mouseMove(_ args: [String: Any]) throws -> String {
        try Input.requireAccessibility()
        let (window, point) = try target(args)
        try Input.move(to: point, pid: window.pid)
        return "Moved."
    }

    private func drag(_ args: [String: Any]) throws -> String {
        try Input.requireAccessibility()
        let (window, start) = try target(args)
        guard let toX = args["to_x"] as? Double, let toY = args["to_y"] as? Double else { throw ScreenError.message("to_x and to_y are required.") }
        let end = point(window, toX, toY)
        try Input.drag(from: start, to: end, pid: window.pid)
        return "Dragged."
    }

    private func scroll(_ args: [String: Any]) throws -> String {
        try Input.requireAccessibility()
        let (window, point) = try target(args)
        try Input.scroll(at: point, pid: window.pid, dx: Int32(args["dx"] as? Double ?? 0), dy: Int32(args["dy"] as? Double ?? 0))
        return "Scrolled."
    }

    private func typeText(_ args: [String: Any]) throws -> String {
        try Input.requireAccessibility()
        guard let text = args["text"] as? String else { throw ScreenError.message("text is required.") }
        let window = try existing(args)
        raise(window, args)
        try Input.typeText(text, pid: window.pid)
        return "Typed \(text.count) characters."
    }

    private func pressKey(_ args: [String: Any]) throws -> String {
        try Input.requireAccessibility()
        guard let name = args["key"] as? String, let code = Keys.code(for: name) else {
            throw ScreenError.message("Unknown key. Use return, escape, tab, delete, space, arrows, f1-f12, a-z or 0-9.")
        }
        guard let flags = Keys.flags(for: args["modifiers"] as? [String] ?? []) else {
            throw ScreenError.message("modifiers can be command, shift, option and control.")
        }
        let window = try existing(args)
        raise(window, args)
        try Input.press(key: code, flags: flags, pid: window.pid)
        return "Pressed \(name)."
    }

    // MARK: helpers

    private func windowID(_ args: [String: Any]) throws -> CGWindowID {
        guard let id = args["window_id"] as? Int, id > 0 else { throw ScreenError.message("window_id is required (see list_windows).") }
        return CGWindowID(id)
    }

    private func existing(_ args: [String: Any]) throws -> WindowInfo {
        let id = try windowID(args)
        // A window can drop out of the list for a moment while its app is being brought to the front.
        for _ in 0..<10 {
            if let window = Windows.find(id: id) { return window }
            usleep(100_000)
        }
        throw ScreenError.message("No window with this window_id. Call list_windows again.")
    }

    private func point(_ window: WindowInfo, _ x: Double, _ y: Double) -> CGPoint {
        let map = maps[window.id] ?? CaptureMap(regionOrigin: .zero, scale: 1)
        return map.screenPoint(pixelX: x, pixelY: y, windowOrigin: window.frame.origin)
    }

    private func target(_ args: [String: Any]) throws -> (WindowInfo, CGPoint) {
        let window = try existing(args)
        guard let x = args["x"] as? Double, let y = args["y"] as? Double else { throw ScreenError.message("x and y are required.") }
        raise(window, args)
        return (window, point(window, x, y))
    }

    /// Input only reaches plug-in editors while their app is in front, so the window is raised first unless
    /// the caller passes bring_to_front: false.
    private func raise(_ window: WindowInfo, _ args: [String: Any]) {
        if args["bring_to_front"] as? Bool != false { Focus.bringToFront(window) }
    }

    private func text(_ string: String) -> [String: Any] {
        ["content": [["type": "text", "text": string]]]
    }

    private func failure(_ message: String) -> [String: Any] {
        ["isError": true, "content": [["type": "text", "text": message]]]
    }

    private func json(_ object: [String: Any]) -> String {
        guard let data = try? JSONSerialization.data(withJSONObject: object, options: [.sortedKeys]),
              let string = String(data: data, encoding: .utf8) else { return "{}" }
        return string
    }
}
