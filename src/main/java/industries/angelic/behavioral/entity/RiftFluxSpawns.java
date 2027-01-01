package industries.angelic.behavioral.entity;

import net.minecraft.entity.EnumCreatureType;

import industries.angelic.behavioral.Behavioral;

/** External mode leaves no biome entry for Rift Flux to infer the creature type from. */
final class RiftFluxSpawns {

    private RiftFluxSpawns() {}

    static void waterCreature(Class<?> type) {
        try {
            Class<?> api = Class.forName("com.voidsrift.riftflux.spawning.ConfiguredMobSpawns");
            Class<?> set = Class.forName("it.unimi.dsi.fastutil.ints.IntSet");
            Object empty = Class.forName("it.unimi.dsi.fastutil.ints.IntSets")
                .getField("EMPTY_SET")
                .get(null);
            // Rift Flux records the type first. Zero weight and no biomes leave the whitelist in charge.
            api.getMethod(
                "registerDefaultSpawn",
                Class.class,
                EnumCreatureType.class,
                int.class,
                int.class,
                int.class,
                set,
                set)
                .invoke(null, type, EnumCreatureType.waterCreature, 0, 1, 1, empty, empty);
        } catch (ReflectiveOperationException | LinkageError e) {
            Behavioral.LOG.warn(
                "Could not register {} as aquatic with Rift Flux. Check its external spawn category.",
                type.getName(),
                e);
        }
    }
}
