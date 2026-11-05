package industries.angelic.behavioral;

import java.io.File;

import net.minecraft.launchwrapper.Launch;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

@Mod(
    modid = Behavioral.MODID,
    version = Tags.VERSION,
    name = "Behavioral",
    acceptedMinecraftVersions = "[1.7.10]",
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
    public void serverStarting(FMLServerStartingEvent event) {
        proxy.serverStarting(event);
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
