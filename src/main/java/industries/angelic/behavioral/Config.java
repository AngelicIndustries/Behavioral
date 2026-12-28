package industries.angelic.behavioral;

import java.io.File;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraftforge.common.config.Configuration;

import industries.angelic.behavioral.host.Replacements;

public class Config {

    private static Configuration config;

    public static class Categories {

        public static final String general = "general";
        public static final String debug = "debug";
        public static final String replacements = "replacements";
    }

    public static boolean requireWingSpace = true;

    // debug
    public static boolean debugMode = false;
    public static boolean enableTestEntities = false;

    public static void loadConfig(File configFile) {
        if (config == null) {
            config = new Configuration(configFile);
        }
        config.load();
        sync();
    }

    static void sync() {
        config.getCategory(Categories.general)
            .setComment("General settings.");

        requireWingSpace = config.getBoolean(
            "requireWingSpace",
            Categories.general,
            true,
            "Winged mobs need room to take off and stop short of obstacles that would block their wings in flight.");

        debugMode = config.getBoolean("debugMode", Categories.debug, debugMode, "Log extra debug information.");
        enableTestEntities = config.getBoolean(
            "enableTestEntities",
            Categories.debug,
            enableTestEntities,
            "Allow /behavioral spawn to place test mobs outside the dev environment. Only the server needs this.");

        industries.angelic.behavioral.entity.nav.SearchBudgets.setNodesPerTick(
            config.getInt(
                "pathNodesPerTick",
                Categories.general,
                industries.angelic.behavioral.entity.nav.SearchBudgets.DEFAULT_NODES_PER_TICK,
                0,
                1000000,
                "Path search nodes each world may expand per tick, shared by its mobs; a crowd that searches at once takes turns. 0 for no limit."));

        String detail = "detail";
        config.getCategory(detail)
            .setComment(
                "Levels of detail: brains far from every player think less often, keeping their mobs moving as they last decided, and stand still out of everyone's sight. Mobs with a target, hurt, ridden, led or falling always think every tick.");
        industries.angelic.behavioral.entity.Detail.enabled = config
            .getBoolean("enabled", detail, true, "Think less often far from players.");
        industries.angelic.behavioral.entity.Detail.fullRange = config
            .getInt("fullRange", detail, 24, 0, 1024, "Blocks from a player within which a brain thinks every tick.");
        industries.angelic.behavioral.entity.Detail.nearRange = config
            .getInt("nearRange", detail, 48, 0, 1024, "Blocks within which it thinks every other tick.");
        industries.angelic.behavioral.entity.Detail.farRange = config.getInt(
            "farRange",
            detail,
            96,
            0,
            1024,
            "Blocks within which it thinks every fourth tick; past them it stands still and thinks once a second.");
        industries.angelic.behavioral.entity.Detail.budgetMillis = config.getFloat(
            "budgetMillis",
            detail,
            5,
            0,
            50,
            "Milliseconds of each server tick brains may take. Past it, mobs think less often the farther from players and out of their view they are, fights included, until brains fit again. 0 for no limit.");
        industries.angelic.behavioral.entity.Detail.dormantSleep = config.getBoolean(
            "dormantSleep",
            detail,
            true,
            "Dormant mobs also skip most of their own update, waking once a second, and far ones that stand still skip it between thoughts; all update whenever they burn, are hurt, have a potion effect or move fast. Despawnable ones still age and check for players every tick, so despawning and mob caps are unchanged.");

        if (config.hasChanged()) {
            config.save();
        }
    }

    /**
     * Reads which replacements apply, once every mod has registered its replacements and entities: one switch per
     * replacement, and the bridge list of mobs whose own AI should run inside a brain.
     */
    public static void applyReplacements() {
        config.getCategory(Categories.replacements)
            .setRequiresMcRestart(true)
            .setComment(
                "Which mobs Behavioral drives. Native ports replace a mob's AI with a Behavioral port of it; bridged mobs run their own AI inside a brain, which adds inspection and reflexes without changing what they do.");
        String[] bridged = config.getStringList(
            "bridge",
            Categories.replacements,
            new String[0],
            "Entity names, as /summon takes them, of mobs whose own AI runs inside a brain, e.g. Creeper or MoCreatures.Bear.");
        for (String name : bridged) {
            Object type = EntityList.stringToClassMapping.get(name);
            if (type instanceof Class && EntityLiving.class.isAssignableFrom((Class<?>) type)) {
                @SuppressWarnings("unchecked")
                Class<? extends EntityLiving> living = (Class<? extends EntityLiving>) type;
                if (Replacements.bridge(name, living) == null) {
                    Behavioral.LOG.warn("{} already has a replacement; not bridging it", name);
                }
            } else {
                Behavioral.LOG.warn("No mob named {} to bridge", name);
            }
        }
        for (Replacements.Replacement<?> replacement : Replacements.all()) {
            if (replacement.name()
                .startsWith("bridge.") || !replacement.isSwitchable()) {
                continue;
            }
            replacement.setEnabled(
                config.getBoolean(
                    replacement.name(),
                    Categories.replacements,
                    replacement.enabledByDefault(),
                    replacement.name()
                        .endsWith(".legacy")
                            ? "Run the own AI of " + replacement.type()
                                .getSimpleName() + " inside a brain."
                            : "Replace the AI of " + replacement.type()
                                .getSimpleName() + " with Behavioral's port."));
        }
        if (config.hasChanged()) {
            config.save();
        }
    }

    public static Configuration getRawConfig() {
        return config;
    }
}
