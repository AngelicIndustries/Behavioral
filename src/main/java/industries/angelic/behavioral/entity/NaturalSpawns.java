package industries.angelic.behavioral.entity;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;
import net.minecraftforge.common.config.Configuration;

import cpw.mods.fml.common.Loader;
import industries.angelic.behavioral.Behavioral;

/** Opt-in, server-side spawn policy. Only the owning mod decides which species participate. */
public final class NaturalSpawns {

    private static final Map<Class<?>, SpawnRule> FILTERS = new IdentityHashMap<>();
    private static final Map<Class<?>, Predicate<EntityLiving>> OVERRIDES = new IdentityHashMap<>();
    private static final Map<Class<?>, BiPredicate<World, ChunkPosition>> CANDIDATES = new IdentityHashMap<>();
    private static final Map<EnumCreatureType, List<BiFunction<World, ChunkPosition, List<SpawnListEntry>>>> LAYERS = new IdentityHashMap<>();
    private static final Set<Class<?>> SHORE = new HashSet<>();
    private static final ThreadLocal<Boolean> BLOCK_SPAWNER = new ThreadLocal<>();
    private static final Map<String, Configuration> FILES = new HashMap<>();

    private NaturalSpawns() {}

    /**
     * Called after entity registration, before adding biome entries. A missing override means use the
     * existing mob policy. Otherwise skip registration and consult the predicate in getCanSpawnHere.
     */
    public static Function<Class<?>, Predicate<EntityLiving>> configure(String mod, Class<?>[] land, Class<?>[] water,
        Class<?>[] lava) {
        Configuration config = FILES.computeIfAbsent(mod, id -> {
            Configuration c = new Configuration(
                new File(
                    Loader.instance()
                        .getConfigDir(),
                    id + "/spawning.cfg"));
            c.load();
            c.setCategoryRequiresMcRestart("spawning", true);
            c.setCategoryComment(
                "spawning",
                "Natural spawn rules. Restart after changes. "
                    + "builtin uses the mod's normal spawn rules and inclusive Y bounds (-1 means no upper bound). "
                    + "dimensions=default keeps the mob's dimension rules. Use comma-separated dimension IDs "
                    + "(e.g. 0,-15) or * for all. Species must support replacing their native dimension check. "
                    + "external leaves registration and policy to another spawner. disabled blocks natural spawns. "
                    + "Neither external nor disabled changes eggs, breeding or structures.");
            return c;
        });
        configure(config, mod, land, null);
        configure(config, mod, water, Material.water);
        configure(config, mod, lava, Material.lava);
        if (config.hasChanged()) config.save();
        return type -> {
            Predicate<EntityLiving> override = OVERRIDES.get(type);
            return override == null || BLOCK_SPAWNER.get() != null ? null : override;
        };
    }

    private static void configure(Configuration config, String mod, Class<?>[] types, Material fluid) {
        for (Class<?> type : types) {
            String name = (String) EntityList.classToStringMapping.get(type);
            if (name == null || !name.startsWith(mod + ".")) {
                Behavioral.LOG.warn("No {} entity ID for spawn rules on {}", mod, type.getName());
                continue;
            }
            String category = "spawning." + name.substring(mod.length() + 1);
            String mode = config.get(category, "mode", "builtin")
                .getString();
            String min = config.get(category, "minY", 0)
                .getString();
            String max = config.get(category, "maxY", -1)
                .getString();
            String dimensions = config.get(category, "dimensions", "default")
                .getString();
            SpawnRule rule;
            try {
                int bottom = Integer.parseInt(min.trim());
                int top = Integer.parseInt(max.trim());
                try {
                    rule = new SpawnRule(mode, bottom, top, dimensions);
                } catch (NumberFormatException bad) {
                    Behavioral.LOG
                        .warn("Invalid dimensions '{}' for {}, keeping native dimension rules", dimensions, name);
                    rule = new SpawnRule(mode, bottom, top);
                }
            } catch (IllegalArgumentException bad) {
                Behavioral.LOG
                    .warn("Ignoring invalid spawn rule for {} (mode={}, minY={}, maxY={})", name, mode, min, max);
                continue;
            }
            if (rule.filters()) FILTERS.put(type, rule);
            if (rule.mode == SpawnRule.Mode.DISABLED) OVERRIDES.put(type, mob -> false);
            if (rule.mode == SpawnRule.Mode.EXTERNAL) {
                OVERRIDES.put(type, mob -> fits(mob, fluid));
                if (fluid == Material.water && !EntityWaterMob.class.isAssignableFrom(type)
                    && Loader.isModLoaded("riftflux")) RiftFluxSpawns.waterCreature(type);
            }
        }
    }

    /** Vanilla spawner blocks call getCanSpawnHere too. Preserve their existing checks, even on exceptions. */
    public static void blockSpawnerTick(Runnable tick) {
        if ((FILTERS.isEmpty() && OVERRIDES.isEmpty()) || BLOCK_SPAWNER.get() != null) {
            tick.run();
            return;
        }
        BLOCK_SPAWNER.set(true);
        try {
            tick.run();
        } finally {
            BLOCK_SPAWNER.remove();
        }
    }

    /** Aquatic profiles that can also be placed on dry, solid ground by an external spawner. */
    public static void allowShore(Class<?> type) {
        SHORE.add(type);
    }

    // Delegate light, biome, altitude, substrate and population policy, never collision or breathing medium.
    private static boolean fits(EntityLiving mob, Material fluid) {
        World world = mob.worldObj;
        if (mob instanceof net.minecraft.entity.monster.IMob
            && world.difficultySetting == net.minecraft.world.EnumDifficulty.PEACEFUL) return false;
        if (mob.boundingBox.minY < 0 || mob.boundingBox.maxY > world.getHeight()
            || !world.checkNoEntityCollision(mob.boundingBox)
            || !world.getCollidingBoundingBoxes(mob, mob.boundingBox)
                .isEmpty())
            return false;
        if (fluid == null) return !world.isAnyLiquid(mob.boundingBox);
        int x = MathHelper.floor_double(mob.posX), z = MathHelper.floor_double(mob.posZ);
        int bottom = MathHelper.floor_double(mob.boundingBox.minY);
        int top = MathHelper.floor_double(mob.boundingBox.maxY - .001);
        if (SHORE.contains(mob.getClass()) && !world.isAnyLiquid(mob.boundingBox))
            return World.doesBlockHaveSolidTopSurface(world, x, bottom - 1, z);
        for (int y = bottom; y <= top; y++) {
            if (world.getBlock(x, y, z)
                .getMaterial() != fluid) return false;
        }
        return true;
    }

    /** For getCanSpawnHere. Supply the species' original dimension check as the second argument. */
    public static BiPredicate<EntityLiving, Boolean> dimensionRule() {
        return (mob, fallback) -> {
            SpawnRule rule = FILTERS.get(mob.getClass());
            return rule == null || BLOCK_SPAWNER.get() != null ? fallback
                : rule.allowsDimension(mob.worldObj.provider.dimensionId, fallback);
        };
    }

    /**
     * Register necessary conditions for a built-in species after configure. The position is in blocks.
     * Tests run before the weighted draw, so keep them cheap and deterministic. Do not roll chance,
     * load chunks or depend on entity construction. Group members still need final placement checks.
     */
    public static BiConsumer<Class<?>, BiPredicate<World, ChunkPosition>> candidateRules() {
        return (type, test) -> { if (!OVERRIDES.containsKey(type)) CANDIDATES.put(type, test); };
    }

    /**
     * Supply entries for vertical layers without a biome object of their own. Run before the Forge event
     * so other spawners can still remove or reweight them. Never change the provider's shared list.
     */
    public static void registerLayer(EnumCreatureType kind,
        BiFunction<World, ChunkPosition, List<SpawnListEntry>> layer) {
        LAYERS.computeIfAbsent(kind, ignored -> new ArrayList<>())
            .add(layer);
    }

    public static List<SpawnListEntry> withLayers(List<SpawnListEntry> entries, World world, EnumCreatureType kind,
        int x, int y, int z) {
        List<BiFunction<World, ChunkPosition, List<SpawnListEntry>>> layers = LAYERS.get(kind);
        if (layers == null || entries == null || !world.blockExists(x, y, z)) return entries;
        ChunkPosition pos = new ChunkPosition(x, y, z);
        List<SpawnListEntry> result = entries;
        for (BiFunction<World, ChunkPosition, List<SpawnListEntry>> layer : layers) {
            for (SpawnListEntry extra : layer.apply(world, pos)) {
                if (OVERRIDES.containsKey(extra.entityClass) || contains(result, extra.entityClass)) continue;
                if (result == entries) result = new ArrayList<>(entries);
                result.add(extra);
            }
        }
        return result;
    }

    private static boolean contains(List<SpawnListEntry> entries, Class<?> type) {
        for (SpawnListEntry entry : entries) if (entry != null && entry.entityClass == type) return true;
        return false;
    }

    /** For mods that pick a position themselves instead of selecting through Forge. */
    public static BiPredicate<Class<?>, Integer> placementRule() {
        return NaturalSpawns::allows;
    }

    public static boolean allows(Class<?> type, int y) {
        SpawnRule rule = FILTERS.get(type);
        return rule == null || rule.allows(y);
    }

    public static boolean allows(Class<?> type, int y, int dimension) {
        SpawnRule rule = FILTERS.get(type);
        return rule == null || rule.allows(y) && rule.allowsDimension(dimension, true);
    }

    public static List<SpawnListEntry> filter(List<SpawnListEntry> entries, int y) {
        return filter(entries, y, null, FILTERS);
    }

    public static List<SpawnListEntry> filter(List<SpawnListEntry> entries, int y, int dimension) {
        if (FILTERS.isEmpty() || entries == null) return entries;
        return filter(entries, y, dimension, FILTERS);
    }

    static List<SpawnListEntry> filter(List<SpawnListEntry> entries, int y, Integer dimension,
        Map<Class<?>, SpawnRule> rules) {
        return filter(entries, y, dimension, rules, null, 0, 0);
    }

    public static List<SpawnListEntry> filter(List<SpawnListEntry> entries, World world, int x, int y, int z) {
        return filter(entries, y, world.provider.dimensionId, FILTERS, world, x, z);
    }

    private static List<SpawnListEntry> filter(List<SpawnListEntry> entries, int y, Integer dimension,
        Map<Class<?>, SpawnRule> rules, World world, int x, int z) {
        boolean contextual = world != null && !CANDIDATES.isEmpty();
        if (entries == null || rules.isEmpty() && !contextual) return entries;
        ChunkPosition pos = null;
        List<SpawnListEntry> result = null;
        int size = entries.size();
        for (int i = 0; i < size; i++) {
            SpawnListEntry entry = entries.get(i);
            SpawnRule rule = entry == null ? null : rules.get(entry.entityClass);
            boolean valid = rule == null
                || rule.allows(y) && (dimension == null || rule.allowsDimension(dimension, true));
            if (valid && contextual && entry != null) {
                BiPredicate<World, ChunkPosition> test = CANDIDATES.get(entry.entityClass);
                if (test != null) {
                    // Some list queries are previews outside loaded terrain. Never provision a chunk for one.
                    if (pos == null) {
                        if (world.blockExists(x, y, z)) pos = new ChunkPosition(x, y, z);
                        else contextual = false;
                    }
                    if (pos != null) valid = test.test(world, pos);
                }
            }
            if (!valid) {
                if (result == null) {
                    result = new ArrayList<>(size - 1);
                    for (int j = 0; j < i; j++) result.add(entries.get(j));
                }
            } else if (result != null) result.add(entry);
        }
        return result == null ? entries : result;
    }
}
