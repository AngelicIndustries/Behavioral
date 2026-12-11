package industries.angelic.behavioral.core.tune;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which entities one of a mob's goals is about, such as what it hunts or flees, overridable from its tuning file as its
 * numbers are, so a pack maker can change what a mod's mob goes for without code. Each entry is a selector the entity
 * side reads: a name, a group, or either after {@code !} to leave it out.
 */
public final class Relation {

    private final String name;
    private final List<String> defaults;
    private volatile List<String> entries;

    Relation(String name, List<String> defaults) {
        this.name = name;
        this.defaults = Collections.unmodifiableList(new ArrayList<>(defaults));
        this.entries = this.defaults;
    }

    public String name() {
        return name;
    }

    public List<String> defaults() {
        return defaults;
    }

    /** Its selectors now. */
    public List<String> entries() {
        return entries;
    }

    public boolean isDefault() {
        return entries.equals(defaults);
    }

    void set(List<String> entries) {
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
    }

    void reset() {
        entries = defaults;
    }

    /**
     * Whether an entity is in it: some selector without {@code !} takes it and none with {@code !} does.
     *
     * @param takes whether a selector, without its {@code !}, takes the entity
     */
    public boolean matches(Predicate<String> takes) {
        boolean in = false;
        for (String entry : entries) {
            if (entry.startsWith("!")) {
                if (takes.test(entry.substring(1))) {
                    return false;
                }
            } else if (!in && takes.test(entry)) {
                in = true;
            }
        }
        return in;
    }

    @Override
    public String toString() {
        return name + " = " + entries + (isDefault() ? "" : " (default " + defaults + ")");
    }
}
