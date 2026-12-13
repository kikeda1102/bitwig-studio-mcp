package io.github.fabb.wigai.bitwig;

import io.github.fabb.wigai.common.error.BitwigApiException;
import io.github.fabb.wigai.common.error.ErrorCode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plan for "printing" launcher clips into the arranger: the Controller API cannot place arranger clips, so the
 * transport is run at a fast tempo with arranger recording on while launcher clips are started and stopped at the
 * right beats. This class only turns the requested regions into merged intervals and a sorted start/stop list; it
 * does not touch Bitwig. The approach follows remymazmanian/bitwig-control-deck (MIT), see NOTICE.
 */
public final class ArrangerPrintPlan {

    static final double ACCELERATED_TEMPO_BPM = 666.0;
    static final double MIN_TEMPO_BPM = 20.0;
    static final int MAX_SPAN_BEATS = 1024;
    static final int MAX_REGION_BEATS = 512;
    static final int MAX_REGIONS = 64;
    /** A launcher clip is queued this far ahead of its beat so that it starts on a 1-beat quantization. */
    static final double LEAD_BEATS = 0.75;

    /** A launcher clip (track and slot) that should sound in the arranger from startBeats for lengthBeats. */
    public record Region(int trackIndex, int slotIndex, double startBeats, double lengthBeats) {}

    record Interval(int trackIndex, int slotIndex, double startBeats, double lengthBeats) {
        double endBeats() {
            return startBeats + lengthBeats;
        }
    }

    record Event(double beat, boolean start, int trackIndex, int slotIndex) {}

    private final List<Interval> intervals;
    private final List<Event> events;
    private final double startBeats;
    private final double endBeats;

    private ArrangerPrintPlan(List<Interval> intervals, List<Event> events, double startBeats, double endBeats) {
        this.intervals = intervals;
        this.events = events;
        this.startBeats = startBeats;
        this.endBeats = endBeats;
    }

    /** A plan with nothing to record, for callers that only need the transport restored. */
    static ArrangerPrintPlan ofNothing() {
        return new ArrangerPrintPlan(List.of(), List.of(), 0, 0);
    }

    List<Interval> intervals() {
        return intervals;
    }

    List<Event> events() {
        return events;
    }

    double startBeats() {
        return startBeats;
    }

    double endBeats() {
        return endBeats;
    }

    List<Integer> trackIndexes() {
        return intervals.stream().map(Interval::trackIndex).distinct().toList();
    }

    static ArrangerPrintPlan of(List<Region> regions) throws BitwigApiException {
        final String operation = "printLauncherToArrangement";
        if (regions.isEmpty() || regions.size() > MAX_REGIONS) {
            throw invalid(operation, "Give 1.." + MAX_REGIONS + " regions");
        }
        Map<Integer, Integer> slotOfTrack = new LinkedHashMap<>();
        Map<Integer, List<double[]>> perTrack = new LinkedHashMap<>();
        for (int i = 0; i < regions.size(); i++) {
            Region r = regions.get(i);
            if (r.startBeats() < 0 || Double.isNaN(r.startBeats())) {
                throw invalid(operation, "Region " + i + " has an invalid start_beats");
            }
            if (r.lengthBeats() < 1 || r.lengthBeats() > MAX_REGION_BEATS || r.lengthBeats() != Math.floor(r.lengthBeats())) {
                throw invalid(operation, "Region " + i + " length_beats must be a whole number 1.." + MAX_REGION_BEATS);
            }
            Integer known = slotOfTrack.putIfAbsent(r.trackIndex(), r.slotIndex());
            if (known != null && known != r.slotIndex()) {
                throw invalid(operation, "Each track must use one launcher slot throughout one print; split it into several prints");
            }
            perTrack.computeIfAbsent(r.trackIndex(), k -> new ArrayList<>())
                .add(new double[]{r.startBeats(), r.startBeats() + r.lengthBeats()});
        }
        List<Interval> merged = new ArrayList<>();
        for (Map.Entry<Integer, List<double[]>> entry : perTrack.entrySet()) {
            for (double[] span : mergeSpans(entry.getValue())) {
                merged.add(new Interval(entry.getKey(), slotOfTrack.get(entry.getKey()), span[0], span[1] - span[0]));
            }
        }
        List<Event> events = new ArrayList<>();
        for (Interval i : merged) {
            events.add(new Event(i.startBeats(), true, i.trackIndex(), i.slotIndex()));
            events.add(new Event(i.endBeats(), false, i.trackIndex(), i.slotIndex()));
        }
        // At the same beat, stops come before starts so that a clip handing over to another one on the same
        // track is stopped first.
        events.sort(Comparator.comparingDouble(Event::beat).thenComparing(e -> e.start()));
        double start = merged.stream().mapToDouble(Interval::startBeats).min().orElse(0);
        double end = merged.stream().mapToDouble(Interval::endBeats).max().orElse(0);
        if (end - start > MAX_SPAN_BEATS) {
            throw invalid(operation, "The regions cover " + (end - start) + " beats in one print; at most "
                + MAX_SPAN_BEATS + " fit. Split it into smaller prints.");
        }
        return new ArrangerPrintPlan(merged, events, start, end);
    }

    /** Sorted [start, end] spans of one track, with overlapping or touching spans joined. */
    private static List<double[]> mergeSpans(List<double[]> spans) {
        List<double[]> sorted = new ArrayList<>(spans);
        sorted.sort(Comparator.comparingDouble(a -> a[0]));
        List<double[]> out = new ArrayList<>();
        for (double[] next : sorted) {
            double[] last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && next[0] <= last[1]) {
                last[1] = Math.max(last[1], next[1]);
            } else {
                out.add(new double[]{next[0], next[1]});
            }
        }
        return out;
    }

    private static BitwigApiException invalid(String operation, String message) {
        return new BitwigApiException(ErrorCode.INVALID_PARAMETER, operation, message);
    }
}
