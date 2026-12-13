package io.github.fabb.wigai.song;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Saves a generated song and hands it to Bitwig. */
public final class SongFiles {

    private static final String EXTENSION = ".dawproject";
    private static final String TEMP_FOLDER = "bitwig-studio-mcp";
    private static final String BITWIG_APP = "Bitwig Studio";

    private SongFiles() {}

    /** The file to write: outputPath when given (absolute, .dawproject), else a new file in the temp folder. */
    public static Path target(String name, String outputPath) throws IOException {
        if (outputPath != null) {
            Path p = Path.of(outputPath);
            if (!p.isAbsolute() || !p.getFileName().toString().endsWith(EXTENSION)) {
                throw new IllegalArgumentException("output_path must be an absolute path ending in " + EXTENSION);
            }
            if (p.getParent() == null || !Files.isDirectory(p.getParent())) {
                throw new IllegalArgumentException("The folder of output_path does not exist");
            }
            return p;
        }
        Path folder = Path.of(System.getProperty("java.io.tmpdir"), TEMP_FOLDER);
        Files.createDirectories(folder);
        String safe = name.replaceAll("[^\\p{L}\\p{N}._-]+", "_");
        return folder.resolve(safe + "-" + System.currentTimeMillis() + EXTENSION);
    }

    /** True when the OS was asked to open the file in Bitwig (macOS only); the project appears as a new tab. */
    public static boolean openInBitwig(Path file) throws IOException {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac")) {
            return false;
        }
        new ProcessBuilder(List.of("open", "-a", BITWIG_APP, file.toString())).start();
        return true;
    }
}
