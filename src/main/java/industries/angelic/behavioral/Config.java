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

    // debug
    public static boolean debugMode = false;
    public static boolean enableTestEntities = false;

    public static void loadConfig(File configFile) {
        if (config == null) {
            config = new Configuration(configFile);
        }
        config.load();
        config.getCategory(Categories.general)
            .setComment("General settings.");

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
