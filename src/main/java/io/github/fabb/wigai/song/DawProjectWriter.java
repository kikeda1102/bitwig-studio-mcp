package io.github.fabb.wigai.song;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Writes a {@link SongSpec} as a DAWproject (https://github.com/bitwig/dawproject): a zip with project.xml and
 * metadata.xml. Only note tracks are produced (no devices), laid out like Bitwig's own export. Bitwig opens the
 * result as a new project, so the file can be generated without touching the project that is open.
 */
public final class DawProjectWriter {

    private static final String APP_NAME = "bitwig-studio-mcp";
    private static final String APP_VERSION = "1";
    private static final double MAX_VELOCITY = 127.0;
    private static final String DEFAULT_COLOR = "#7550e5";

    private final StringBuilder xml = new StringBuilder();
    private int nextId;

    private DawProjectWriter() {}

    public static byte[] write(SongSpec song) throws IOException {
        String project = projectXml(song);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            entry(zip, "metadata.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n<MetaData/>\n");
            entry(zip, "project.xml", project);
        }
        return bytes.toByteArray();
    }

    static String projectXml(SongSpec song) {
        return new DawProjectWriter().build(song);
    }

    private String build(SongSpec song) {
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n<Project version=\"1.0\">\n");
        xml.append("  <Application name=\"").append(APP_NAME).append("\" version=\"").append(APP_VERSION).append("\"/>\n");
        xml.append("  <Transport><Tempo max=\"666\" min=\"20\" unit=\"bpm\" value=\"").append(num(song.tempo()))
            .append("\"/><TimeSignature denominator=\"").append(song.beatUnit()).append("\" numerator=\"")
            .append(song.beatsPerBar()).append("\"/></Transport>\n");
        int count = song.tracks().size();
        String masterChannel = "id" + (nextId++);
        int[] trackIds = new int[count];
        int[] volumeIds = new int[count];
        int[] panIds = new int[count];
        xml.append("  <Structure>\n");
        for (int i = 0; i < count; i++) {
            SongSpec.TrackSpec t = song.tracks().get(i);
            trackIds[i] = nextId++;
            int channel = nextId++;
            volumeIds[i] = nextId++;
            panIds[i] = nextId++;
            xml.append("    <Track contentType=\"notes\" id=\"id").append(trackIds[i]).append("\" loaded=\"true\" name=\"")
                .append(esc(t.name())).append("\" color=\"").append(t.color() == null ? DEFAULT_COLOR : t.color()).append("\">\n");
            xml.append("      <Channel audioChannels=\"2\" destination=\"").append(masterChannel).append("\" id=\"id")
                .append(channel).append("\" role=\"regular\">")
                .append("<Volume id=\"id").append(volumeIds[i]).append("\" max=\"2\" min=\"0\" unit=\"linear\" value=\"")
                .append(num(t.volume())).append("\"/>")
                .append("<Pan id=\"id").append(panIds[i]).append("\" max=\"1\" min=\"0\" unit=\"normalized\" value=\"")
                .append(num(t.pan())).append("\"/></Channel>\n    </Track>\n");
        }
        xml.append("    <Track contentType=\"audio mixer\" id=\"id").append(nextId++).append("\" loaded=\"true\" name=\"Master\">")
            .append("<Channel audioChannels=\"2\" id=\"").append(masterChannel).append("\" role=\"master\">")
            .append("<Volume id=\"id").append(nextId++).append("\" max=\"2\" min=\"0\" unit=\"linear\" value=\"1\"/>")
            .append("<Pan id=\"id").append(nextId++).append("\" max=\"1\" min=\"0\" unit=\"normalized\" value=\"0.5\"/>")
            .append("</Channel></Track>\n  </Structure>\n");
        arrangement(song, trackIds, volumeIds, panIds);
        scenes(song, trackIds);
        xml.append("</Project>\n");
        return xml.toString();
    }

    private void arrangement(SongSpec song, int[] trackIds, int[] volumeIds, int[] panIds) {
        xml.append("  <Arrangement id=\"id").append(nextId++).append("\"><Lanes timeUnit=\"beats\" id=\"id").append(nextId++).append("\">\n");
        for (int i = 0; i < trackIds.length; i++) {
            SongSpec.TrackSpec t = song.tracks().get(i);
            xml.append("    <Lanes track=\"id").append(trackIds[i]).append("\" id=\"id").append(nextId++).append("\">\n");
            xml.append("      <Clips id=\"id").append(nextId++).append("\">\n");
            for (SongSpec.ClipSpec c : t.arrangerClips()) {
                clip(c, true, "        ");
            }
            xml.append("      </Clips>\n");
            points(t.volumeAutomation(), volumeIds[i], "linear");
            points(t.panAutomation(), panIds[i], "normalized");
            xml.append("    </Lanes>\n");
        }
        xml.append("  </Lanes></Arrangement>\n");
    }

    private void points(java.util.List<SongSpec.Point> pts, int targetId, String unit) {
        if (pts.isEmpty()) {
            return;
        }
        xml.append("      <Points unit=\"").append(unit).append("\" id=\"id").append(nextId++).append("\"><Target parameter=\"id")
            .append(targetId).append("\"/>");
        for (SongSpec.Point p : pts) {
            xml.append("<RealPoint value=\"").append(num(p.value())).append("\" interpolation=\"linear\" time=\"")
                .append(num(p.beat())).append("\"/>");
        }
        xml.append("</Points>\n");
    }

    private void scenes(SongSpec song, int[] trackIds) {
        int scenes = song.sceneCount();
        if (scenes == 0) {
            return;
        }
        xml.append("  <Scenes>\n");
        for (int s = 0; s < scenes; s++) {
            xml.append("    <Scene id=\"id").append(nextId++).append("\" name=\"Scene ").append(s + 1).append("\"><Lanes id=\"id")
                .append(nextId++).append("\">\n");
            for (int i = 0; i < trackIds.length; i++) {
                xml.append("      <ClipSlot hasStop=\"true\" track=\"id").append(trackIds[i]).append("\" id=\"id").append(nextId++).append("\"");
                final int slot = s;
                SongSpec.LauncherClip lc = song.tracks().get(i).launcherClips().stream().filter(c -> c.slot() == slot).findFirst().orElse(null);
                if (lc == null) {
                    xml.append("/>\n");
                } else {
                    xml.append(">\n");
                    clip(lc.clip(), false, "        ");
                    xml.append("      </ClipSlot>\n");
                }
            }
            xml.append("    </Lanes></Scene>\n");
        }
        xml.append("  </Scenes>\n");
    }

    private void clip(SongSpec.ClipSpec c, boolean arranger, String indent) {
        xml.append(indent).append("<Clip time=\"").append(arranger ? num(c.start()) : "0").append("\" duration=\"")
            .append(num(c.length())).append("\" name=\"").append(esc(c.name())).append("\"");
        if (!arranger) {
            xml.append(" playStart=\"0\" loopStart=\"0\" loopEnd=\"").append(num(c.length())).append("\"");
        }
        xml.append("><Notes id=\"id").append(nextId++).append("\">");
        for (SongSpec.Note n : c.notes()) {
            String vel = num(n.velocity() / MAX_VELOCITY);
            xml.append("<Note time=\"").append(num(n.start())).append("\" duration=\"").append(num(n.duration()))
                .append("\" channel=\"0\" key=\"").append(n.pitch()).append("\" vel=\"").append(vel).append("\" rel=\"")
                .append(vel).append("\"/>");
        }
        xml.append("</Notes></Clip>\n");
    }

    /** Plain decimal text, never scientific notation or a locale-specific separator. */
    static String num(double v) {
        return String.format(Locale.ROOT, "%.6f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    static String esc(String s) {
        StringBuilder out = new StringBuilder();
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                default -> {
                    if (ch >= 0x20 || ch == '\t' || ch == '\n') {
                        out.append(ch);
                    }
                }
            }
        }
        return out.toString();
    }

    private static void entry(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
