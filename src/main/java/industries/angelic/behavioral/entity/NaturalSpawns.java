package industries.angelic.behavioral.entity;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;
import net.minecraftforge.common.config.Configuration;

import cpw.mods.fml.common.Loader;
import industries.angelic.behavioral.Behavioral;

/** Opt-in, server-side spawn policy. Only the owning mod decides which species participate. */
public final class NaturalSpawns {

    private static final Map<Class<?>, SpawnRule> FILTERS = new IdentityHashMap<>();
    private static final Map<Class<?>, Predicate<EntityLiving>> OVERRIDES = new IdentityHashMap<>();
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
            SpawnRule rule;
            try {
                rule = new SpawnRule(mode, Integer.parseInt(min.trim()), Integer.parseInt(max.trim()));
            } catch (IllegalArgumentException bad) {
                Behavioral.LOG
                    .warn("Ignoring invalid spawn rule for {} (mode={}, minY={}, maxY={})", name, mode, min, max);
                continue;
            }
            if (rule.filters()) FILTERS.put(type, rule);
            if (rule.mode == SpawnRule.Mode.DISABLED) OVERRIDES.put(type, mob -> false);
            if (rule.mode == SpawnRule.Mode.EXTERNAL) OVERRIDES.put(type, mob -> fits(mob, fluid));
        }
    }

    /** Vanilla spawner blocks call getCanSpawnHere too. Preserve their existing checks, even on exceptions. */
    public static void blockSpawnerTick(Runnable tick) {
        if (OVERRIDES.isEmpty() || BLOCK_SPAWNER.get() != null) {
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
        return world.getBlock(x, MathHelper.floor_double(mob.boundingBox.minY), z)
            .getMaterial() == fluid
            && world.getBlock(x, MathHelper.floor_double(mob.boundingBox.maxY - .001), z)
                .getMaterial() == fluid;
    }

    /** For mods that pick a position themselves instead of selecting through Forge. */
    public static BiPredicate<Class<?>, Integer> placementRule() {
        return NaturalSpawns::allows;
    }

    public static boolean allows(Class<?> type, int y) {
        SpawnRule rule = FILTERS.get(type);
        return rule == null || rule.allows(y);
    }

    public static List<SpawnListEntry> filter(List<SpawnListEntry> entries, int y) {
        if (FILTERS.isEmpty() || entries == null) return entries;
        return filter(entries, y, FILTERS);
    }

    static List<SpawnListEntry> filter(List<SpawnListEntry> entries, int y, Map<Class<?>, SpawnRule> rules) {
        List<SpawnListEntry> result = null;
        int size = entries.size();
        for (int i = 0; i < size; i++) {
            SpawnListEntry entry = entries.get(i);
            SpawnRule rule = entry == null ? null : rules.get(entry.entityClass);
            if (rule != null && !rule.allows(y)) {
                if (result == null) {
                    result = new ArrayList<>(size - 1);
                    for (int j = 0; j < i; j++) result.add(entries.get(j));
                }
            } else if (result != null) result.add(entry);
        }
        return result == null ? entries : result;
    }
}
