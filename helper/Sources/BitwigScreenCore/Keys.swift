import CoreGraphics

/// Key names accepted by press_key, mapped to macOS virtual key codes (ANSI layout).
public enum Keys {
    public static let codes: [String: CGKeyCode] = [
        "return": 36, "enter": 36, "tab": 48, "space": 49, "delete": 51, "backspace": 51, "escape": 53, "esc": 53,
        "forward_delete": 117, "home": 115, "end": 119, "page_up": 116, "page_down": 121,
        "left": 123, "right": 124, "down": 125, "up": 126,
        "f1": 122, "f2": 120, "f3": 99, "f4": 118, "f5": 96, "f6": 97, "f7": 98, "f8": 100, "f9": 101, "f10": 109,
        "f11": 103, "f12": 111,
        "a": 0, "s": 1, "d": 2, "f": 3, "h": 4, "g": 5, "z": 6, "x": 7, "c": 8, "v": 9, "b": 11, "q": 12, "w": 13,
        "e": 14, "r": 15, "y": 16, "t": 17, "1": 18, "2": 19, "3": 20, "4": 21, "6": 22, "5": 23, "9": 25, "7": 26,
        "8": 28, "0": 29, "o": 31, "u": 32, "i": 34, "p": 35, "l": 37, "j": 38, "k": 40, "n": 45, "m": 46,
    ]

    public static let modifiers: [String: CGEventFlags] = [
        "command": .maskCommand, "cmd": .maskCommand, "shift": .maskShift, "option": .maskAlternate,
        "alt": .maskAlternate, "control": .maskControl, "ctrl": .maskControl,
    ]

    public static func code(for name: String) -> CGKeyCode? {
        codes[name.lowercased()]
    }

    public static func flags(for names: [String]) -> CGEventFlags? {
        var result: CGEventFlags = []
        for name in names {
            guard let flag = modifiers[name.lowercased()] else { return nil }
            result.insert(flag)
        }
        return result
    }
}
