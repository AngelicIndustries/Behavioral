package industries.angelic.behavioral.core.tune;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The tunable numbers of one mob's behaviour, and which entities its goals are about, overridable from a data file
 * without recompiling. Structure stays in code; every number a designer might want to change becomes a {@link Param}
 * here, and every set of entities, such as what it hunts or flees, a {@link Relation}. Applying values reports unknown
 * names, wrong types and values out of range, and keeps the default for those, never silently ignoring them.
 *
 * <pre>
 * 
 * static final Tuning TUNING = Tuning.of("mymod", "deer");
 * static final Param FLEE_SPEED = TUNING.number("flee.speed", 1.6, 0.5, 3, "x speed");
 * static final Param HERD_INERTIA = TUNING.number("herd.inertia", 0.3, 0, 1, "score");
 * static final Relation FLEES = TUNING.relation("flees", "player", "Wolf");
 * </pre>
 *
 * In the file a relation's list replaces its own; {@code "flees+"} and {@code "flees-"} add to it and take from it.
 */
public final class Tuning {

    private static final Map<String, Tuning> ALL = new LinkedHashMap<>();

    private final String mod;
    private final String mob;
    private final Map<String, Param> params = new LinkedHashMap<>();
    private final Map<String, Relation> relations = new LinkedHashMap<>();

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
        if (params.containsKey(param.name()) || relations.containsKey(param.name())) {
            throw new IllegalStateException(id() + " already has a parameter " + param.name());
        }
        params.put(param.name(), param);
        return param;
    }

    /** A set of entities one of its goals is about, by default those the selectors given take. */
    public synchronized Relation relation(String name, String... defaults) {
        if (params.containsKey(name) || relations.containsKey(name) || name.endsWith("+") || name.endsWith("-")) {
            throw new IllegalStateException(id() + " can't have a relation named " + name);
        }
        Relation relation = new Relation(name, Arrays.asList(defaults));
        relations.put(name, relation);
        return relation;
    }

    public synchronized List<Param> params() {
        return Collections.unmodifiableList(new ArrayList<>(params.values()));
    }

    public synchronized List<Relation> relations() {
        return Collections.unmodifiableList(new ArrayList<>(relations.values()));
    }

    /**
     * Resets every parameter, then takes the given values.
     *
     * @return problems, one line each; empty if everything was taken
     */
    public synchronized List<String> apply(Map<String, ?> values) {
        reset();
        List<String> problems = new ArrayList<>();
        // Lists that replace a relation first, then those that add to one or take from it.
        for (int pass = 0; pass < 2; pass++) {
            for (Map.Entry<String, ?> entry : values.entrySet()) {
                String key = entry.getKey();
                boolean change = key.endsWith("+") || key.endsWith("-");
                Relation relation = relations.get(change ? key.substring(0, key.length() - 1) : key);
                if (relation == null || change != (pass == 1)) {
                    continue;
                }
                if (!(entry.getValue() instanceof List)) {
                    problems.add(key + " must be a list of selectors, not " + entry.getValue());
                    continue;
                }
                List<String> given = new ArrayList<>();
                for (Object each : (List<?>) entry.getValue()) {
                    given.add(String.valueOf(each));
                }
                if (!change) {
                    relation.set(given);
                    continue;
                }
                List<String> now = new ArrayList<>(relation.entries());
                if (key.endsWith("+")) {
                    for (String each : given) {
                        if (!now.contains(each)) {
                            now.add(each);
                        }
                    }
                } else {
                    now.removeAll(given);
                }
                relation.set(now);
            }
        }
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            String key = entry.getKey();
            if (relations.containsKey(key) || (key.endsWith("+") || key.endsWith("-"))
                && relations.containsKey(key.substring(0, key.length() - 1))) {
                continue;
            }
            Param param = params.get(key);
            if (param == null) {
                List<String> known = new ArrayList<>(params.keySet());
                known.addAll(relations.keySet());
                problems.add("unknown parameter " + key + "; known: " + String.join(", ", known));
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
        for (Relation relation : relations.values()) {
            relation.reset();
        }
    }
}
