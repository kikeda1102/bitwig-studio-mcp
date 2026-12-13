// swift-tools-version:5.9
import PackageDescription

// A small MCP server (stdio) that looks at and operates on windows of other apps, such as a plug-in's editor.
// It is a separate process so that the screen-recording and accessibility permissions go to this one app
// instead of Bitwig.
let package = Package(
    name: "bitwig-screen-mcp",
    platforms: [.macOS(.v14)],
    targets: [
        .target(name: "BitwigScreenCore"),
        .executableTarget(name: "bitwig-screen-mcp", dependencies: ["BitwigScreenCore"]),
        .testTarget(name: "BitwigScreenCoreTests", dependencies: ["BitwigScreenCore"]),
    ]
)
