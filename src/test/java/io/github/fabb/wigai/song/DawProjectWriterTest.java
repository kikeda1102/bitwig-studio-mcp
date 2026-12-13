package io.github.fabb.wigai.song;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DawProjectWriterTest {

    private static Map<String, Object> note(double start, int pitch, double duration) {
        return Map.of("start", start, "pitch", pitch, "duration", duration, "velocity", 100);
    }

    private static Map<String, Object> sample() {
        Map<String, Object> bass = Map.of(
            "name", "Bass & <Sub>",
            "color", "#ff0000",
            "arranger_clips", List.of(Map.of("start_beats", 8, "length_beats", 8, "name", "A",
                "notes", List.of(note(0, 36, 1), note(2, 38, 1)))),
            "launcher_clips", List.of(Map.of("slot_index", 1, "length_beats", 4, "notes", List.of(note(0, 40, 2)))),
            "automation", Map.of("volume", List.of(Map.of("beat", 0, "value", 0.5), Map.of("beat", 8, "value", 1.0)),
                "pan", List.of(Map.of("beat", 0, "value", 0.2))));
        return Map.of("name", "Demo", "tempo", 123, "tracks", List.of(bass, Map.of("name", "Lead")));
    }

    private static Document parse(String xml) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new ByteArrayInputStream(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    void 曲の指定からxmlを組み立てて整った形式で読める() throws Exception {
        Document doc = parse(DawProjectWriter.projectXml(SongSpec.fromMap(sample())));
        assertEquals("123", ((org.w3c.dom.Element) doc.getElementsByTagName("Tempo").item(0)).getAttribute("value"));
        assertEquals(3, doc.getElementsByTagName("Track").getLength());
        assertEquals(1, doc.getElementsByTagName("Scene").getLength() - 1); // slot 1 needs two scenes
        assertEquals(3, doc.getElementsByTagName("Note").getLength());
        NodeList points = doc.getElementsByTagName("RealPoint");
        assertEquals(3, points.getLength());
        assertEquals("Bass & <Sub>", ((org.w3c.dom.Element) doc.getElementsByTagName("Track").item(0)).getAttribute("name"));
    }

    @Test
    void 書き出したzipにproject_xmlとmetadata_xmlが入る() throws Exception {
        byte[] bytes = DawProjectWriter.write(SongSpec.fromMap(sample()));
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry first = zip.getNextEntry();
            ZipEntry second = zip.getNextEntry();
            assertEquals(List.of("metadata.xml", "project.xml"), List.of(first.getName(), second.getName()));
        }
    }

    @Test
    void 数値は小数点つきの10進で書く() {
        assertEquals("0.5", DawProjectWriter.num(0.5));
        assertEquals("123", DawProjectWriter.num(123.0));
        assertEquals("0.787402", DawProjectWriter.num(100 / 127.0));
    }

    @Test
    void 範囲外の指定は断る() {
        assertThrows(IllegalArgumentException.class, () -> SongSpec.fromMap(Map.of("tempo", 5, "tracks", List.of(Map.of()))));
        assertThrows(IllegalArgumentException.class, () -> SongSpec.fromMap(Map.of("tracks", List.of())));
        assertThrows(IllegalArgumentException.class, () -> SongSpec.fromMap(Map.of("tracks", List.of(
            Map.of("arranger_clips", List.of(Map.of("start_beats", 0, "length_beats", 4,
                "notes", List.of(Map.of("start", 0, "pitch", 200, "duration", 1)))))))));
        assertTrue(SongSpec.fromMap(Map.of("tracks", List.of(Map.of()))).tracks().size() == 1);
    }
}
