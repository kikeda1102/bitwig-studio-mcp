import CoreGraphics
import Foundation

public struct WindowInfo: Equatable {
    public let id: CGWindowID
    public let pid: pid_t
    public let app: String
    public let title: String
    public let frame: CGRect
    public let onScreen: Bool

    public var json: [String: Any] {
        [
            "window_id": Int(id), "pid": Int(pid), "app": app, "title": title,
            "x": frame.origin.x, "y": frame.origin.y, "width": frame.width, "height": frame.height,
            "on_screen": onScreen,
        ]
    }
}

public enum Windows {
    /// Normal windows are layer 0; a plug-in editor floats a little higher while its app is active. Menu bar and
    /// status items sit far above this.
    static let maxLayer = 8

    /// Normal and floating windows of all apps, optionally only those whose app or title contains `filter`.
    /// Titles are empty until the screen-recording permission is granted.
    public static func list(matching filter: String? = nil) -> [WindowInfo] {
        let options: CGWindowListOption = [.optionAll, .excludeDesktopElements]
        guard let raw = CGWindowListCopyWindowInfo(options, kCGNullWindowID) as? [[String: Any]] else { return [] }
        let needle = filter?.lowercased()
        return raw.compactMap { entry -> WindowInfo? in
            guard let id = entry[kCGWindowNumber as String] as? Int,
                  let pid = entry[kCGWindowOwnerPID as String] as? Int,
                  let layer = entry[kCGWindowLayer as String] as? Int, layer <= maxLayer,
                  let boundsDict = entry[kCGWindowBounds as String] as? NSDictionary,
                  let frame = CGRect(dictionaryRepresentation: boundsDict),
                  frame.width > 1, frame.height > 1
            else { return nil }
            let app = entry[kCGWindowOwnerName as String] as? String ?? ""
            let title = entry[kCGWindowName as String] as? String ?? ""
            if let needle, !app.lowercased().contains(needle), !title.lowercased().contains(needle) { return nil }
            let onScreen = entry[kCGWindowIsOnscreen as String] as? Bool ?? false
            return WindowInfo(id: CGWindowID(id), pid: pid_t(pid), app: app, title: title, frame: frame, onScreen: onScreen)
        }
    }

    public static func find(id: CGWindowID) -> WindowInfo? {
        list().first { $0.id == id }
    }
}
