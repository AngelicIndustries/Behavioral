package industries.angelic.behavioral.core.tune;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The tunable numbers of one mob's behaviour, overridable from a data file without recompiling. Structure stays in
 * code; every number a designer might want to change becomes a {@link Param} here. Applying values reports unknown
 * names, wrong types and values out of range, and keeps the default for those, never silently ignoring them.
 *
 * <pre>
 * 
 * static final Tuning TUNING = Tuning.of("mymod", "deer");
 * static final Param FLEE_SPEED = TUNING.number("flee.speed", 1.6, 0.5, 3, "x speed");
 * static final Param HERD_INERTIA = TUNING.number("herd.inertia", 0.3, 0, 1, "score");
 * </pre>
 */
public final class Tuning {

    private static final Map<String, Tuning> ALL = new LinkedHashMap<>();

    private final String mod;
    private final String mob;
    private final Map<String, Param> params = new LinkedHashMap<>();

    private Tuning(String mod, String mob) {
        this.mod = mod;
        this.mob = mob;
    }

    /** The tuning of one mob, made on first use; its file is {@code config/behavioral/<mod>/<mob>.json}. */
    public static synchronized Tuning of(String mod, String mob) {
        return ALL.computeIfAbsent(mod + "/" + mob, key -> new Tuning(mod, mob));
    }

    public static synchronized Collection<Tuning> all() {
        return Collections.unmodifiableList(new ArrayList<>(ALL.values()));
    }

    public String mod() {
        return mod;
    }

    public String mob() {
        return mob;
    }

    public String id() {
        return mod + "/" + mob;
    }

    public synchronized Param number(String name, double defaultValue, double min, double max, String unit) {
        return add(new Param(name, defaultValue, min, max, unit, false));
    }

    public synchronized Param integer(String name, int defaultValue, int min, int max, String unit) {
        return add(new Param(name, defaultValue, min, max, unit, true));
    }

    private Param add(Param param) {
        if (params.containsKey(param.name())) {
            throw new IllegalStateException(id() + " already has a parameter " + param.name());
        }
        params.put(param.name(), param);
        return param;
    }

    public synchronized List<Param> params() {
        return Collections.unmodifiableList(new ArrayList<>(params.values()));
    }

    /**
     * Resets every parameter, then takes the given values.
     *
     * @return problems, one line each; empty if everything was taken
     */
    public synchronized List<String> apply(Map<String, ?> values) {
        for (Param param : params.values()) {
            param.reset();
        }
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            Param param = params.get(entry.getKey());
            if (param == null) {
                problems.add("unknown parameter " + entry.getKey() + "; known: " + String.join(", ", params.keySet()));
                continue;
            }
            Object value = entry.getValue();
            if (!(value instanceof Number)) {
                problems.add(entry.getKey() + " must be a number, not " + value);
                continue;
            }
            String problem = param.set(((Number) value).doubleValue());
            if (problem != null) {
                problems.add(problem);
            }
        }
        return problems;
    }

    /** Back to every default, as before any file was read. */
    public synchronized void reset() {
        for (Param param : params.values()) {
            param.reset();
        }
    }
}
