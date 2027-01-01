package industries.angelic.behavioral;

import java.io.File;

import net.minecraft.launchwrapper.Launch;
import net.minecraft.server.MinecraftServer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.entity.ItemMobSpawnEgg;
import industries.angelic.behavioral.entity.act.Squad;
import industries.angelic.behavioral.gametest.GameTestRunner;
import industries.angelic.behavioral.gametest.GameTests;
import industries.angelic.behavioral.inspect.PoseService;

@Mod(
    modid = Behavioral.MODID,
    version = Tags.VERSION,
    name = "Behavioral",
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "after:nimble-spiders",
    customProperties = { @Mod.CustomProperty(k = "license", v = "LGPLv3"),
        @Mod.CustomProperty(k = "issueTrackerUrl", v = "https://github.com/AngelicIndustries/Behavioral/issues") },
    guiFactory = "industries.angelic." + Behavioral.MODID + ".gui.GuiFactory")
public class Behavioral {

    public static final String MODID = "behavioral";
    public static final String MODGROUP = "industries.angelic";
    public static final Logger LOG = LogManager.getLogger(MODID);

    @Mod.Instance(MODID)
    public static Behavioral instance;

    public static File confFile;

    private static boolean DEBUG_MODE;

    @SidedProxy(
        clientSide = MODGROUP + "." + MODID + ".ClientProxy",
        serverSide = MODGROUP + "." + MODID + ".CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        confFile = event.getSuggestedConfigurationFile();
        DEBUG_MODE = System.getenv("MCMODDING_DEBUG_MODE") != null;
        proxy.preInit(event);
        LOG.info("Debug mode: {}", isDebugMode());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.postInit(event);
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        ItemMobSpawnEgg.indexRegisteredEggs();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        proxy.serverStarting(event);
    }

    /** With {@code -Dbehavioral.gametest=<all|name|prefix>}, run those game tests and exit with their result. */
    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        String pattern = System.getProperty("behavioral.gametest");
        if (pattern != null) {
            GameTestRunner.start(GameTests.matching(pattern), MinecraftServer.getServer(), true);
        }
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        PoseService.releaseAll();
        Brain.forgetWatched();
        Squad.disbandAll();
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        int code = GameTestRunner.headlessExitCode();
        // A crashed server can shut down normally from Gradle's point of view.
        if (code < 0 && System.getProperty("behavioral.gametest") != null) {
            LOG.error("Server stopped before the game tests finished");
            code = 1;
        }
        if (code >= 0) {
            // FML refuses a mod's System.exit; this is its sanctioned way out.
            FMLCommonHandler.instance()
                .exitJava(code, false);
        }
    }

    public static boolean isDebugMode() {
        return DEBUG_MODE || Config.debugMode;
    }

    /** True when running from the development workspace. */
    public static boolean isDevEnvironment() {
        return Boolean.TRUE.equals(Launch.blackboard.get("fml.deobfuscatedEnvironment"));
    }

    /** Whether {@code /behavioral spawn} may place test mobs: always in dev, otherwise when enabled in the config. */
    public static boolean testEntitiesEnabled() {
        return isDevEnvironment() || Config.enableTestEntities;
    }

    public static void debug(String message) {
        if (isDebugMode()) {
            LOG.info("DEBUG: {}", message);
        }
    }
}
