import CoreGraphics
import Foundation
import ImageIO
import ScreenCaptureKit
import UniformTypeIdentifiers

public struct Capture {
    public let png: Data
    public let width: Int
    public let height: Int
    public let map: CaptureMap
}

public enum ScreenError: Error, CustomStringConvertible {
    case message(String)

    public var description: String {
        switch self {
        case .message(let text): return text
        }
    }
}

public enum Capturer {
    /// Captures one window, also when other windows cover it or it is on another desktop. `region` is in window
    /// points; without it the whole window is captured. Large captures are scaled down to Geometry.maxImageEdge.
    public static func capture(windowID: CGWindowID, region: CGRect?) async throws -> Capture {
        guard CGPreflightScreenCaptureAccess() else {
            throw ScreenError.message(
                "Screen recording is not allowed for this app. Open System Settings > Privacy & Security > Screen & System Audio Recording, allow the app that runs this helper, and restart it.")
        }
        let content = try await SCShareableContent.excludingDesktopWindows(false, onScreenWindowsOnly: false)
        guard let window = content.windows.first(where: { $0.windowID == windowID }) else {
            throw ScreenError.message("No window with this window_id. Call list_windows again.")
        }
        let bounds = CGRect(origin: .zero, size: window.frame.size)
        let area = region.map { $0.intersection(bounds) } ?? bounds
        guard !area.isNull, area.width >= 1, area.height >= 1 else {
            throw ScreenError.message("The region is outside the window (window size \(Int(bounds.width))x\(Int(bounds.height)) points).")
        }
        let scale = Geometry.fitScale(size: area.size)
        let config = SCStreamConfiguration()
        config.sourceRect = area
        config.width = max(1, Int((area.width * scale).rounded()))
        config.height = max(1, Int((area.height * scale).rounded()))
        config.showsCursor = false
        let filter = SCContentFilter(desktopIndependentWindow: window)
        let image = try await SCScreenshotManager.captureImage(contentFilter: filter, configuration: config)
        guard let png = encodePNG(image) else { throw ScreenError.message("Could not encode the screenshot.") }
        return Capture(png: png, width: image.width, height: image.height,
                       map: CaptureMap(regionOrigin: area.origin, scale: scale))
    }

    static func encodePNG(_ image: CGImage) -> Data? {
        let data = NSMutableData()
        guard let destination = CGImageDestinationCreateWithData(data, UTType.png.identifier as CFString, 1, nil) else { return nil }
        CGImageDestinationAddImage(destination, image, nil)
        return CGImageDestinationFinalize(destination) ? data as Data : nil
    }
}
