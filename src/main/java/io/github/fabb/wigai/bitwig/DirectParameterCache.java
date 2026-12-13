package io.github.fabb.wigai.bitwig;

import com.bitwig.extension.controller.api.Device;
import com.bitwig.extension.controller.api.DirectParameterValueDisplayObserver;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Mirror of one cursor device's "direct parameters": every parameter a plug-in exposes to Bitwig, whether or
 * not the user assigned it to a remote control. Remote-control pages show only a handful of those, so plug-ins
 * such as Serum 2 look empty through them.
 *
 * The observers must be registered during init(); callbacks arrive on Bitwig's thread while tool calls read
 * on another one, hence the concurrent maps. The approach (observers on a cursor device, display strings
 * opted in through setObservedParameterIds, writes with an integer scale and a resolution) follows
 * remymazmanian/bitwig-control-deck (MIT), see NOTICE.
 */
final class DirectParameterCache {

    /** Resolution that works for VST3 direct parameters; larger values get a second scaling pass by some plug-ins. */
    static final int WRITE_RESOLUTION = 128;
    /** Largest gap, in normalized units, that still counts as "Bitwig applied my value". */
    static final double VERIFY_TOLERANCE = 0.02;
    private static final int MAX_TEXT_CHARS = 256;
    /** A VST3 quirk: Bitwig normalizes some non-linear parameters a second time, leaving value / 16384. */
    private static final double DOUBLE_NORMALIZATION_FACTOR = 16384.0;
    private static final double DOUBLE_NORMALIZATION_MIN_REQUEST = 0.02;
    private static final double DOUBLE_NORMALIZATION_MAX_ACTUAL = 0.001;

    /** One parameter as last reported by Bitwig. display is null until Bitwig delivered it. */
    record Entry(String id, String name, Double value, String display) {}

    private volatile List<String> ids = List.of();
    private final Map<String, String> names = new ConcurrentHashMap<>();
    private final Map<String, Double> values = new ConcurrentHashMap<>();
    private final Map<String, String> displays = new ConcurrentHashMap<>();
    private final AtomicLong generation = new AtomicLong();
    private final DirectParameterValueDisplayObserver displayObserver;
    private final Device device;

    DirectParameterCache(Device device) {
        this.device = device;
        device.addDirectParameterIdObserver(newIds -> {
            names.clear();
            values.clear();
            displays.clear();
            ids = List.of(newIds);
            generation.incrementAndGet();
        });
        device.addDirectParameterNameObserver(MAX_TEXT_CHARS, (id, name) -> names.put(id, name));
        device.addDirectParameterNormalizedValueObserver((id, value) -> values.put(id, value));
        this.displayObserver = device.addDirectParameterValueDisplayObserver(MAX_TEXT_CHARS,
            (id, text) -> displays.put(id, text));
    }

    long generation() {
        return generation.get();
    }

    List<String> ids() {
        return ids;
    }

    /** True once a name has arrived for every id (a parameter without a name never reports one, so callers time out). */
    boolean namesComplete() {
        return names.size() >= ids.size();
    }

    /** Asks Bitwig for display strings of exactly these ids; they arrive on later flushes. */
    void observeDisplays(List<String> wanted) {
        for (String id : wanted) {
            displays.remove(id);
        }
        displayObserver.setObservedParameterIds(wanted.toArray(new String[0]));
    }

    boolean displaysComplete(List<String> wanted) {
        return wanted.stream().allMatch(displays::containsKey);
    }

    Entry entry(String id) {
        return new Entry(id, names.get(id), values.get(id), displays.get(id));
    }

    Double value(String id) {
        return values.get(id);
    }

    /** Ids whose name or id contains the query (case-insensitive); every id when the query is blank. */
    List<String> search(String query) {
        List<String> found = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (String id : ids) {
            String name = names.get(id);
            if (q.isEmpty() || id.toLowerCase(Locale.ROOT).contains(q)
                    || (name != null && name.toLowerCase(Locale.ROOT).contains(q))) {
                found.add(id);
            }
        }
        return found;
    }

    /** Ids whose name equals the given one (case-insensitive); more than one means the name is ambiguous. */
    List<String> idsNamed(String name) {
        List<String> found = new ArrayList<>();
        for (String id : ids) {
            String n = names.get(id);
            if (n != null && n.equalsIgnoreCase(name)) {
                found.add(id);
            }
        }
        return found;
    }

    /** Writes a normalized 0-1 value. */
    void write(String id, double normalized) {
        device.setDirectParameterValueNormalized(id, scale(normalized), WRITE_RESOLUTION);
    }

    /** Second write for the VST3 double-normalization quirk; call only when {@link #looksDoubleNormalized} is true. */
    void writeCompensated(String id, double normalized) {
        device.setDirectParameterValueNormalized(id, scale(normalized) * DOUBLE_NORMALIZATION_FACTOR, WRITE_RESOLUTION);
    }

    static double scale(double normalized) {
        return Math.round(normalized * (WRITE_RESOLUTION - 1));
    }

    static boolean within(double requested, Double actual) {
        return actual != null && Math.abs(actual - requested) <= VERIFY_TOLERANCE;
    }

    /** Readback shows exactly the value / 16384 signature of a plug-in that Bitwig normalized twice. */
    static boolean looksDoubleNormalized(double requested, Double actual) {
        return actual != null && requested > DOUBLE_NORMALIZATION_MIN_REQUEST
            && actual < DOUBLE_NORMALIZATION_MAX_ACTUAL
            && Math.abs(actual * DOUBLE_NORMALIZATION_FACTOR - requested) <= VERIFY_TOLERANCE;
    }
}
