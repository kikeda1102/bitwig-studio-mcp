import ApplicationServices
import CoreGraphics
import Foundation

public enum Input {
    private static let stepDelay: useconds_t = 25_000
    private static let doubleClickInterval: useconds_t = 60_000

    public enum Button: String {
        case left, right

        var down: CGEventType { self == .left ? .leftMouseDown : .rightMouseDown }
        var up: CGEventType { self == .left ? .leftMouseUp : .rightMouseUp }
        var cgButton: CGMouseButton { self == .left ? .left : .right }
    }

    public static func requireAccessibility() throws {
        guard AXIsProcessTrusted() else {
            throw ScreenError.message(
                "Accessibility is not allowed for this app. Open System Settings > Privacy & Security > Accessibility, allow the app that runs this helper, and restart it.")
        }
    }

    /// Moves the pointer for the app (a hover, which opens menus and shows tooltips) without clicking.
    public static func move(to point: CGPoint, pid: pid_t) throws {
        try post(CGEvent(mouseEventSource: nil, mouseType: .mouseMoved, mouseCursorPosition: point, mouseButton: .left), pid: pid)
    }

    public static func click(at point: CGPoint, pid: pid_t, button: Button = .left, count: Int = 1) throws {
        try move(to: point, pid: pid)
        usleep(stepDelay)
        for n in 1...max(1, count) {
            for type in [button.down, button.up] {
                guard let event = CGEvent(mouseEventSource: nil, mouseType: type, mouseCursorPosition: point, mouseButton: button.cgButton)
                else { throw ScreenError.message("Could not create a mouse event.") }
                event.setIntegerValueField(.mouseEventClickState, value: Int64(n))
                try post(event, pid: pid)
                usleep(stepDelay)
            }
            if n < count { usleep(doubleClickInterval) }
        }
    }

    public static func drag(from start: CGPoint, to end: CGPoint, pid: pid_t, steps: Int = 12) throws {
        try move(to: start, pid: pid)
        usleep(stepDelay)
        try post(CGEvent(mouseEventSource: nil, mouseType: .leftMouseDown, mouseCursorPosition: start, mouseButton: .left), pid: pid)
        for i in 1...steps {
            let t = CGFloat(i) / CGFloat(steps)
            let p = CGPoint(x: start.x + (end.x - start.x) * t, y: start.y + (end.y - start.y) * t)
            try post(CGEvent(mouseEventSource: nil, mouseType: .leftMouseDragged, mouseCursorPosition: p, mouseButton: .left), pid: pid)
            usleep(stepDelay)
        }
        try post(CGEvent(mouseEventSource: nil, mouseType: .leftMouseUp, mouseCursorPosition: end, mouseButton: .left), pid: pid)
    }

    public static func scroll(at point: CGPoint, pid: pid_t, dx: Int32, dy: Int32) throws {
        try move(to: point, pid: pid)
        try post(CGEvent(scrollWheelEvent2Source: nil, units: .pixel, wheelCount: 2, wheel1: dy, wheel2: dx, wheel3: 0), pid: pid)
    }

    public static func typeText(_ text: String, pid: pid_t) throws {
        let source = CGEventSource(stateID: .hidSystemState)
        for character in text {
            let units = Array(String(character).utf16)
            for keyDown in [true, false] {
                guard let event = CGEvent(keyboardEventSource: source, virtualKey: 0, keyDown: keyDown) else {
                    throw ScreenError.message("Could not create a keyboard event.")
                }
                // Unicode strings, not key codes: key codes go through the user's input method (kana conversion).
                event.keyboardSetUnicodeString(stringLength: units.count, unicodeString: units)
                try postKey(event, pid: pid)
                usleep(stepDelay)
            }
        }
    }

    public static func press(key: CGKeyCode, flags: CGEventFlags, pid: pid_t) throws {
        for keyDown in [true, false] {
            guard let event = CGEvent(keyboardEventSource: nil, virtualKey: key, keyDown: keyDown) else {
                throw ScreenError.message("Could not create a keyboard event.")
            }
            event.flags = flags
            try postKey(event, pid: pid)
            usleep(stepDelay)
        }
    }

    /// Keys use the global HID tap like the mouse. Events posted to the plug-in host's process (`postToPid`) are
    /// ignored by Serum 2's editor, while a raised window receives them through the HID tap.
    private static func postKey(_ event: CGEvent, pid: pid_t) throws {
        event.post(tap: .cghidEventTap)
    }

    private static func post(_ event: CGEvent?, pid: pid_t) throws {
        guard let event else { throw ScreenError.message("Could not create the event.") }
        event.post(tap: .cghidEventTap)
    }
}
