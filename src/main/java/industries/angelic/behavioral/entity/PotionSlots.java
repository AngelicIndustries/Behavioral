package industries.angelic.behavioral.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import net.minecraft.potion.Potion;

import cpw.mods.fml.common.Loader;
import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorPotion;

/** Check a mod's effects together before constructing any of them. Never remap a saved effect ID. */
public final class PotionSlots {

    private final String config;
    private final boolean extended;
    private final List<Slot> slots = new ArrayList<>();

    public PotionSlots(String config) {
        this(config, false);
    }

    PotionSlots(String config, boolean extended) {
        this.config = config;
        this.extended = extended;
    }

    /**
     * Use the caller's legacy ranges unless EndlessIDs extends both potion storage and packets.
     * A larger array alone does not make higher IDs safe to save or send.
     */
    public static PotionSlots forRegistry(String config, int legacyCapacity) {
        ensureCapacity(legacyCapacity);
        return new PotionSlots(config, Loader.isModLoaded("endlessids_potion"));
    }

    /** Call in preInit. Preserve every existing entry and larger tables from ID extenders. */
    public static void ensureCapacity(int count) {
        if (count < 1 || count > 256) throw new IllegalArgumentException("Expected 1 to 256 potion slots");
        if (Potion.potionTypes.length < count)
            AccessorPotion.behavioral$setPotionTypes(Arrays.copyOf(Potion.potionTypes, count));
    }

    public PotionSlots add(String key, int id, int min, int max) {
        if (min < 0 || min > max || max > 255) throw new IllegalArgumentException("Invalid potion range");
        slots.add(new Slot(key, id, min, extended ? Integer.MAX_VALUE : max));
        return this;
    }

    public void check() {
        String[] occupied = new String[extended ? Potion.potionTypes.length : Math.min(256, Potion.potionTypes.length)];
        for (int i = 0; i < occupied.length; i++) {
            Potion effect = Potion.potionTypes[i];
            if (effect != null) occupied[i] = effect.getName() + " ("
                + effect.getClass()
                    .getName()
                + ")";
        }
        String message = conflicts(occupied);
        if (message.isEmpty()) return;
        // On some launchers Log4j fails resolving Item subclasses in FML's exception stack trace.
        Behavioral.LOG.error(message);
        throw new IllegalStateException(message);
    }

    String conflicts(String[] occupied) {
        String[] used = occupied.clone();
        List<Slot> problems = new ArrayList<>();
        for (Slot slot : slots) {
            if (!slot.inRange(used.length) || used[slot.id] != null) problems.add(slot);
            else used[slot.id] = slot.key;
        }
        if (problems.isEmpty()) return "";
        // Give limited ranges first choice. Never offer another configured effect's ID.
        problems.sort(Comparator.comparingInt(s -> s.max - s.min));
        StringBuilder out = new StringBuilder("Potion ID conflicts in ").append(config);
        for (Slot slot : problems) {
            out.append("\n  ")
                .append(slot.key)
                .append('=')
                .append(slot.id);
            if (slot.inRange(used.length)) out.append(" conflicts with ")
                .append(used[slot.id]);
            else {
                out.append(" is outside ")
                    .append(slot.min)
                    .append("..")
                    .append(Math.min(slot.max, used.length - 1));
                if (!extended && slot.id > slot.max) out.append(" (higher IDs require the EndlessIDs potion module)");
            }
            int free = Math.min(slot.max, used.length - 1);
            while (free >= slot.min && used[free] != null) free--;
            if (free < slot.min) out.append(". No free ID in range.");
            else {
                used[free] = slot.key;
                out.append(". Currently free ID to try is ")
                    .append(free)
                    .append('.');
            }
        }
        return out.append("\nNo IDs changed. Check later-loading mods and use the same IDs on server and clients.")
            .toString();
    }

    private static final class Slot {

        final String key;
        final int id, min, max;

        Slot(String key, int id, int min, int max) {
            this.key = key;
            this.id = id;
            this.min = min;
            this.max = max;
        }

        boolean inRange(int length) {
            return id >= min && id <= max && id < length;
        }
    }
}
