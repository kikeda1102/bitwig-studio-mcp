import AppKit
import ApplicationServices

public enum Focus {
    private static let frameTolerance: CGFloat = 3
    private static let settleDelay: useconds_t = 150_000

    /// Brings the window's app and the window itself to the front. Plug-in editors ignore mouse and key events
    /// while their app is in the background, so input tools call this first. Needs the Accessibility permission.
    public static func bringToFront(_ window: WindowInfo) {
        NSRunningApplication(processIdentifier: window.pid)?.activate(options: [.activateAllWindows])
        let app = AXUIElementCreateApplication(window.pid)
        var value: CFTypeRef?
        guard AXUIElementCopyAttributeValue(app, kAXWindowsAttribute as CFString, &value) == .success,
              let windows = value as? [AXUIElement] else { return }
        for element in windows where matches(element, window.frame) {
            AXUIElementPerformAction(element, kAXRaiseAction as CFString)
            AXUIElementSetAttributeValue(element, kAXMainAttribute as CFString, kCFBooleanTrue)
        }
        usleep(settleDelay)
    }

    private static func matches(_ element: AXUIElement, _ frame: CGRect) -> Bool {
        guard let position = point(element, kAXPositionAttribute), let size = size(element, kAXSizeAttribute) else { return false }
        return abs(position.x - frame.origin.x) <= frameTolerance && abs(position.y - frame.origin.y) <= frameTolerance
            && abs(size.width - frame.width) <= frameTolerance && abs(size.height - frame.height) <= frameTolerance
    }

    private static func point(_ element: AXUIElement, _ attribute: String) -> CGPoint? {
        var value: CFTypeRef?
        var result = CGPoint.zero
        guard AXUIElementCopyAttributeValue(element, attribute as CFString, &value) == .success,
              let raw = value, CFGetTypeID(raw) == AXValueGetTypeID(),
              AXValueGetValue(raw as! AXValue, .cgPoint, &result) else { return nil }
        return result
    }

    private static func size(_ element: AXUIElement, _ attribute: String) -> CGSize? {
        var value: CFTypeRef?
        var result = CGSize.zero
        guard AXUIElementCopyAttributeValue(element, attribute as CFString, &value) == .success,
              let raw = value, CFGetTypeID(raw) == AXValueGetTypeID(),
              AXValueGetValue(raw as! AXValue, .cgSize, &result) else { return nil }
        return result
    }
}
