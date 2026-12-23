package industries.angelic.behavioral.host;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.entity.Behavior;

/**
 * Which mob classes have their AI replaced by a {@link Behavior}. A replacement applies to its exact class, not to
 * subclasses: a mod's zombie variant is a different mob. A mod's own mob ({@link #own}) is the exception: its
 * subclasses have no other AI, so they get its behaviour unless they have their own. Each switchable one can be
 * turned off by name, in the config or at run time.
 */
public final class Replacements {

    private static final Map<Class<?>, Replacement<?>> BY_CLASS = new HashMap<>();
    private static final Map<String, Replacement<?>> BY_NAME = new LinkedHashMap<>();

    private Replacements() {}

    /**
     * @param name    a stable config name, e.g. {@code minecraft.zombie}
     * @param enabled whether it applies unless the config says otherwise
     */
    public static synchronized <E extends EntityLiving> Replacement<E> register(String name, Class<? extends E> type,
        Behavior<E> behavior, boolean enabled) {
        return add(name, type, behavior, enabled, true);
    }

    /**
     * A mod's own mob, whose AI is this behaviour and nothing else: always on, with no config switch, since turning
     * it off would leave the mob without AI.
     *
     * @param name a stable name for reports, e.g. {@code mobrewind.gazelle}
     */
    public static synchronized <E extends EntityLiving> Replacement<E> own(String name, Class<? extends E> type,
        Behavior<E> behavior) {
        return add(name, type, behavior, true, false);
    }

    private static <E extends EntityLiving> Replacement<E> add(String name, Class<? extends E> type,
        Behavior<E> behavior, boolean enabled, boolean switchable) {
        Objects.requireNonNull(name, "name");
        if (BY_NAME.containsKey(name) || BY_CLASS.containsKey(type)) {
            throw new IllegalStateException("A replacement for " + name + " or " + type.getName() + " exists");
        }
        Replacement<E> replacement = new Replacement<>(name, type, behavior, enabled, switchable);
        BY_CLASS.put(type, replacement);
        BY_NAME.put(name, replacement);
        return replacement;
    }

    /**
     * Runs a mob's own AI inside a brain ({@link LegacyAi}), for mobs without a port, e.g. from the config's bridge
     * list. Does nothing if the class already has a replacement.
     *
     * @return the bridge, or null if the class is taken
     */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static synchronized Replacement<?> bridge(String entityName, Class<? extends EntityLiving> type) {
        if (BY_CLASS.containsKey(type)) {
            return null;
        }
        return register("bridge." + entityName, (Class) type, LegacyAi.behavior(), true);
    }

    /**
     * The enabled behaviour for this class, or null: its own replacement, or else that of the nearest superclass with
     * one if that is a mod's own mob.
     */
    public static Behavior<?> forClass(Class<?> type) {
        type = replacementType(type);
        Replacement<?> replacement = BY_CLASS.get(type);
        for (Class<?> parent = type.getSuperclass(); replacement == null
            && parent != null; parent = parent.getSuperclass()) {
            Replacement<?> inherited = BY_CLASS.get(parent);
            if (inherited != null) {
                if (inherited.switchable) {
                    break;
                }
                replacement = inherited;
            }
        }
        return replacement != null && replacement.enabled ? replacement.behavior : null;
    }

    // Et Futurum swaps every vanilla snowman at spawn for this shearable subclass.
    // It inherits vanilla AI, so the same switch must control both forms.
    static Class<?> replacementType(Class<?> type) {
        if (type.getName()
            .equals("ganymedes01.etfuturum.entities.EntityNewSnowGolem")
            && type.getSuperclass() == net.minecraft.entity.monster.EntitySnowman.class
            && !BY_CLASS.containsKey(type)) return type.getSuperclass();
        return type;
    }

    public static Replacement<?> named(String name) {
        return BY_NAME.get(name);
    }

    public static List<Replacement<?>> all() {
        return Collections.unmodifiableList(new ArrayList<>(BY_NAME.values()));
    }

    public static final class Replacement<E extends EntityLiving> {

        private final String name;
        private final Class<? extends E> type;
        private final Behavior<E> behavior;
        private final boolean enabledByDefault;
        private final boolean switchable;
        private volatile boolean enabled;

        private Replacement(String name, Class<? extends E> type, Behavior<E> behavior, boolean enabled,
            boolean switchable) {
            this.name = name;
            this.type = type;
            this.behavior = behavior;
            this.enabledByDefault = enabled;
            this.switchable = switchable;
            this.enabled = enabled;
        }

        /** False for a mod's own mob ({@link Replacements#own}), which is always on. */
        public boolean isSwitchable() {
            return switchable;
        }

        public String name() {
            return name;
        }

        /** Exactly the class it replaces, which may be a subclass of what the behaviour is written for. */
        public Class<? extends E> type() {
            return type;
        }

        public Behavior<E> behavior() {
            return behavior;
        }

        public boolean enabledByDefault() {
            return enabledByDefault;
        }

        public boolean isEnabled() {
            return enabled;
        }

        /** Takes effect for mobs that haven't been ticked yet; running mobs keep what they have until reloaded. */
        public void setEnabled(boolean enabled) {
            if (switchable) {
                this.enabled = enabled;
            }
        }
    }
}
