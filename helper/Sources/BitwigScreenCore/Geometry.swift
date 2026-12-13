import CoreGraphics

/// Where an image returned by capture_window sits in the window, so that clicks given in image pixels
/// can be turned back into screen points.
public struct CaptureMap: Equatable {
    /// Top-left of the captured area, in points relative to the window's top-left corner.
    public let regionOrigin: CGPoint
    /// Image pixels per window point.
    public let scale: CGFloat

    public init(regionOrigin: CGPoint, scale: CGFloat) {
        self.regionOrigin = regionOrigin
        self.scale = scale
    }

    /// Screen point (global, origin top-left) for a pixel of the image.
    public func screenPoint(pixelX: Double, pixelY: Double, windowOrigin: CGPoint) -> CGPoint {
        CGPoint(
            x: windowOrigin.x + regionOrigin.x + CGFloat(pixelX) / scale,
            y: windowOrigin.y + regionOrigin.y + CGFloat(pixelY) / scale)
    }
}

public enum Geometry {
    /// Largest side of an image sent back to the AI; bigger captures are scaled down.
    public static let maxImageEdge: CGFloat = 1568

    /// Pixels per point so that the longer side of `size` stays within `maxEdge` (never enlarges).
    public static func fitScale(size: CGSize, maxEdge: CGFloat = maxImageEdge) -> CGFloat {
        let longest = max(size.width, size.height)
        guard longest > 0 else { return 1 }
        return min(1, maxEdge / longest)
    }
}
