package industries.angelic.behavioral;

import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInterModComms;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.behavioral.client.BannerRenderer;
import industries.angelic.behavioral.client.InspectKey;
import industries.angelic.behavioral.client.PoseEditor;
import industries.angelic.behavioral.client.PoseKeys;
import industries.angelic.behavioral.client.RenderTestCow;
import industries.angelic.behavioral.client.SalamanderHeads;
import industries.angelic.behavioral.client.TraceOverlay;
import industries.angelic.behavioral.testmob.EntityTestCow;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        RenderingRegistry.registerEntityRenderingHandler(EntityTestCow.class, new RenderTestCow());
        MinecraftForge.EVENT_BUS.register(new TraceOverlay());
        MinecraftForge.EVENT_BUS.register(new BannerRenderer());
        ClientRegistry.registerKeyBinding(InspectKey.KEY);
        ClientRegistry.registerKeyBinding(PoseKeys.TOGGLE);
        MinecraftForge.EVENT_BUS.register(new PoseEditor.Renderer());
        // The pose editor shows the world behind it as it is: Blur, where it's installed, leaves it unblurred.
        FMLInterModComms.sendMessage("blur", "exclude", PoseEditor.class.getName());
        SalamanderHeads.register();
        FMLCommonHandler.instance()
            .bus()
            .register(new InspectKey());
        FMLCommonHandler.instance()
            .bus()
            .register(new PoseKeys());
    }

    // The native Done button handles its named config. Generic editors send a file-wide event.
    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.PostConfigChangedEvent event) {
        if (!Behavioral.MODID.equals(event.modID) || event.configID != null) return;
        Config.sync();
    }
}
