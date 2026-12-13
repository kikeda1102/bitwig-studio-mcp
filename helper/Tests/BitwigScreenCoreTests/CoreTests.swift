import CoreGraphics
import XCTest
@testable import BitwigScreenCore

final class CoreTests: XCTestCase {
    func test画像のピクセルをウィンドウの点に戻す() {
        let map = CaptureMap(regionOrigin: CGPoint(x: 10, y: 20), scale: 0.5)
        let point = map.screenPoint(pixelX: 100, pixelY: 40, windowOrigin: CGPoint(x: 300, y: 200))
        XCTAssertEqual(point.x, 300 + 10 + 200)
        XCTAssertEqual(point.y, 200 + 20 + 80)
    }

    func test大きなウィンドウだけ縮小する() {
        XCTAssertEqual(Geometry.fitScale(size: CGSize(width: 800, height: 600)), 1)
        XCTAssertEqual(Geometry.fitScale(size: CGSize(width: 3136, height: 1000)), 0.5)
    }

    func testキー名とモディファイアを解決する() {
        XCTAssertEqual(Keys.code(for: "Return"), 36)
        XCTAssertNil(Keys.code(for: "nope"))
        XCTAssertEqual(Keys.flags(for: ["cmd", "shift"]), [.maskCommand, .maskShift])
        XCTAssertNil(Keys.flags(for: ["hyper"]))
    }
}
