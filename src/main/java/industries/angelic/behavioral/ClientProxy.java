package industries.angelic.behavioral;

import net.minecraftforge.common.MinecraftForge;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import industries.angelic.behavioral.client.BannerRenderer;
import industries.angelic.behavioral.client.InspectKey;
import industries.angelic.behavioral.client.RenderTestCow;
import industries.angelic.behavioral.client.SalamanderHeads;
import industries.angelic.behavioral.client.TraceOverlay;
import industries.angelic.behavioral.testmob.EntityTestCow;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        RenderingRegistry.registerEntityRenderingHandler(EntityTestCow.class, new RenderTestCow());
        MinecraftForge.EVENT_BUS.register(new TraceOverlay());
        MinecraftForge.EVENT_BUS.register(new BannerRenderer());
        ClientRegistry.registerKeyBinding(InspectKey.KEY);
        SalamanderHeads.register();
        FMLCommonHandler.instance()
            .bus()
            .register(new InspectKey());
    }
}
