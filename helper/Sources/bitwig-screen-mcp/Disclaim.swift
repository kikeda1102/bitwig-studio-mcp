import Darwin
import Foundation

/// macOS gives the screen-recording and accessibility permissions to the "responsible process", which for a
/// program started by an MCP client is that client (or the app that started it), not this helper. To make the
/// permission apply to this program itself, the helper starts a copy of itself that disclaims that responsibility
/// and lets the copy do the work. The copy inherits stdin and stdout, so the MCP connection needs no relaying.
/// The disclaim call is a private but long-standing macOS function; if it is missing, the helper keeps running
/// in this process and the permissions of the starting app apply as before.
enum Disclaim {
    private static let marker = "BITWIG_SCREEN_MCP_DISCLAIMED"
    private typealias SetDisclaim = @convention(c) (UnsafeMutablePointer<posix_spawnattr_t?>, Int32) -> Int32

    /// Runs the helper as its own responsible process and exits with its status; returns when this process
    /// should serve requests itself.
    static func relaunchIfNeeded() {
        guard ProcessInfo.processInfo.environment[marker] == nil,
              let path = Bundle.main.executablePath,
              let symbol = dlsym(UnsafeMutableRawPointer(bitPattern: -2), "responsibility_spawnattrs_setdisclaim")
        else { return }
        let setDisclaim = unsafeBitCast(symbol, to: SetDisclaim.self)
        var attributes: posix_spawnattr_t?
        guard posix_spawnattr_init(&attributes) == 0 else { return }
        defer { posix_spawnattr_destroy(&attributes) }
        guard setDisclaim(&attributes, 1) == 0 else { return }

        var environment = ProcessInfo.processInfo.environment
        environment[marker] = "1"
        let arguments = [path] + CommandLine.arguments.dropFirst()
        let argv = arguments.map { strdup($0) } + [nil]
        let envp = environment.map { strdup("\($0.key)=\($0.value)") } + [nil]
        defer {
            argv.forEach { free($0) }
            envp.forEach { free($0) }
        }
        var pid: pid_t = 0
        guard posix_spawn(&pid, path, nil, &attributes, argv, envp) == 0 else { return }

        var status: Int32 = 0
        while waitpid(pid, &status, 0) < 0 && errno == EINTR {}
        let exited = (status & 0x7f) == 0
        exit(exited ? (status >> 8) & 0xff : 1)
    }
}
