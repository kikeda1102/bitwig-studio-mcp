package io.github.fabb.wigai.song;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A whole song as plain data: tempo, tracks with arranger clips, launcher clips, notes and automation.
 * {@link #fromMap} validates everything an AI client sends, so {@link DawProjectWriter} can trust it.
 */
public record SongSpec(String name, double tempo, int beatsPerBar, int beatUnit, List<TrackSpec> tracks) {

    static final double MIN_TEMPO = 20;
    static final double MAX_TEMPO = 666;
    static final int MAX_TRACKS = 128;
    static final int MAX_SLOTS = 128;
    static final int MAX_NOTES_PER_CLIP = 20_000;
    static final int MAX_POINTS = 2_000;
    static final double MAX_VOLUME_LINEAR = 2.0;
    static final int MAX_MIDI = 127;
    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");

    public record Note(double start, int pitch, double duration, int velocity) {}

    /** A clip with notes. start is in arranger beats for arranger clips; launcher clips ignore it. */
    public record ClipSpec(String name, double start, double length, List<Note> notes) {}

    public record LauncherClip(int slot, ClipSpec clip) {}

    public record Point(double beat, double value) {}

    public record TrackSpec(String name, String color, double volume, double pan, List<ClipSpec> arrangerClips,
                            List<LauncherClip> launcherClips, List<Point> volumeAutomation, List<Point> panAutomation) {}

    public int sceneCount() {
        return tracks.stream().flatMap(t -> t.launcherClips().stream()).mapToInt(c -> c.slot() + 1).max().orElse(0);
    }

    public static SongSpec fromMap(Map<String, Object> m) {
        double tempo = number(m, "tempo", 120.0);
        if (tempo < MIN_TEMPO || tempo > MAX_TEMPO) {
            throw new IllegalArgumentException("tempo must be " + MIN_TEMPO + ".." + MAX_TEMPO);
        }
        int bar = (int) number(m, "beats_per_bar", 4);
        int unit = (int) number(m, "beat_unit", 4);
        if (bar < 1 || bar > 32 || !List.of(1, 2, 4, 8, 16, 32).contains(unit)) {
            throw new IllegalArgumentException("Invalid time signature");
        }
        List<Map<String, Object>> rawTracks = list(m, "tracks");
        if (rawTracks.isEmpty() || rawTracks.size() > MAX_TRACKS) {
            throw new IllegalArgumentException("Give 1.." + MAX_TRACKS + " tracks");
        }
        List<TrackSpec> tracks = new ArrayList<>();
        for (Map<String, Object> t : rawTracks) {
            tracks.add(track(t, tracks.size()));
        }
        return new SongSpec(string(m, "name", "Song"), tempo, bar, unit, tracks);
    }

    private static TrackSpec track(Map<String, Object> t, int index) {
        String color = string(t, "color", null);
        if (color != null && !COLOR.matcher(color).matches()) {
            throw new IllegalArgumentException("color must look like #rrggbb");
        }
        double volume = number(t, "volume", 1.0);
        double pan = number(t, "pan", 0.5);
        if (volume < 0 || volume > MAX_VOLUME_LINEAR || pan < 0 || pan > 1) {
            throw new IllegalArgumentException("volume is a linear gain 0..2 (1 = 0 dB) and pan is 0..1 (0.5 = center)");
        }
        List<ClipSpec> arranger = new ArrayList<>();
        for (Map<String, Object> c : list(t, "arranger_clips")) {
            arranger.add(clip(c, true));
        }
        List<LauncherClip> launcher = new ArrayList<>();
        for (Map<String, Object> c : list(t, "launcher_clips")) {
            int slot = (int) number(c, "slot_index", -1);
            if (slot < 0 || slot >= MAX_SLOTS) {
                throw new IllegalArgumentException("slot_index must be 0.." + (MAX_SLOTS - 1));
            }
            launcher.add(new LauncherClip(slot, clip(c, false)));
        }
        Map<String, Object> automation = map(t, "automation");
        return new TrackSpec(string(t, "name", "Track " + (index + 1)), color, volume, pan, arranger, launcher,
            points(automation, "volume", 0, MAX_VOLUME_LINEAR), points(automation, "pan", 0, 1));
    }

    private static ClipSpec clip(Map<String, Object> c, boolean arranger) {
        double start = arranger ? number(c, "start_beats", -1) : 0;
        double length = number(c, "length_beats", -1);
        if (start < 0 || length <= 0) {
            throw new IllegalArgumentException("A clip needs length_beats > 0" + (arranger ? " and start_beats >= 0" : ""));
        }
        List<Map<String, Object>> raw = list(c, "notes");
        if (raw.size() > MAX_NOTES_PER_CLIP) {
            throw new IllegalArgumentException("At most " + MAX_NOTES_PER_CLIP + " notes per clip");
        }
        List<Note> notes = new ArrayList<>();
        for (Map<String, Object> n : raw) {
            int pitch = (int) number(n, "pitch", -1);
            int velocity = (int) number(n, "velocity", 100);
            double ns = number(n, "start", -1);
            double duration = number(n, "duration", -1);
            if (pitch < 0 || pitch > MAX_MIDI || velocity < 1 || velocity > MAX_MIDI || ns < 0 || duration <= 0) {
                throw new IllegalArgumentException("A note needs start >= 0, duration > 0, pitch 0..127 and velocity 1..127");
            }
            notes.add(new Note(ns, pitch, duration, velocity));
        }
        return new ClipSpec(string(c, "name", ""), start, length, notes);
    }

    private static List<Point> points(Map<String, Object> automation, String key, double min, double max) {
        List<Point> out = new ArrayList<>();
        List<Map<String, Object>> raw = list(automation, key);
        if (raw.size() > MAX_POINTS) {
            throw new IllegalArgumentException("At most " + MAX_POINTS + " automation points");
        }
        for (Map<String, Object> p : raw) {
            double beat = number(p, "beat", -1);
            double value = number(p, "value", Double.NaN);
            if (beat < 0 || Double.isNaN(value) || value < min || value > max) {
                throw new IllegalArgumentException("Automation point for " + key + " needs beat >= 0 and value " + min + ".." + max);
            }
            out.add(new Point(beat, value));
        }
        out.sort(java.util.Comparator.comparingDouble(Point::beat));
        return out;
    }

    private static double number(Map<String, Object> m, String key, double fallback) {
        Object v = m.get(key);
        if (v == null) {
            return fallback;
        }
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        throw new IllegalArgumentException("'" + key + "' must be a number");
    }

    private static String string(Map<String, Object> m, String key, String fallback) {
        Object v = m.get(key);
        if (v == null) {
            return fallback;
        }
        if (v instanceof String s) {
            return s;
        }
        throw new IllegalArgumentException("'" + key + "' must be a string");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v == null) {
            return List.of();
        }
        if (v instanceof List<?> l && l.stream().allMatch(e -> e instanceof Map)) {
            return (List<Map<String, Object>>) l;
        }
        throw new IllegalArgumentException("'" + key + "' must be an array of objects");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v == null) {
            return Map.of();
        }
        if (v instanceof Map<?, ?> mm) {
            return (Map<String, Object>) mm;
        }
        throw new IllegalArgumentException("'" + key + "' must be an object");
    }
}
