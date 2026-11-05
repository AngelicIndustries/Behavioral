package industries.angelic.behavioral;

import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.registry.EntityRegistry;
import industries.angelic.behavioral.command.CommandBehavioral;
import industries.angelic.behavioral.entity.EventRouter;
import industries.angelic.behavioral.inspect.Banners;
import industries.angelic.behavioral.network.Network;
import industries.angelic.behavioral.testmob.EntityTestCow;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.loadConfig(Behavioral.confFile);
        Network.init();
        // Always registered so client and server agree; only spawning it is gated.
        EntityRegistry.registerModEntity(EntityTestCow.class, "TestCow", 0, Behavioral.instance, 80, 3, true);
        Behavioral.LOG.info("Behavioral " + Tags.VERSION);
    }

    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(new Banners());
        MinecraftForge.EVENT_BUS.register(new EventRouter());
    }

    public void postInit(FMLPostInitializationEvent event) {}

    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandBehavioral());
    }
}
