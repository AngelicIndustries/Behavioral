package industries.angelic.behavioral;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public class Config {

    private static Configuration config;

    public static class Categories {

        public static final String general = "general";
        public static final String debug = "debug";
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
            "Register the test mobs outside the dev environment. Must match on client and server. Requires a restart.");

        if (config.hasChanged()) {
            config.save();
        }
    }

    public static Configuration getRawConfig() {
        return config;
    }
}
