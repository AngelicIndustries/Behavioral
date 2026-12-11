package industries.angelic.behavioral.network;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import industries.angelic.behavioral.Behavioral;

public final class Network {

    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(Behavioral.MODID);

    private Network() {}

    public static void init() {
        CHANNEL.registerMessage(TraceLinesMessage.Handler.class, TraceLinesMessage.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(BannerMessage.Handler.class, BannerMessage.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(InspectCommandMessage.Handler.class, InspectCommandMessage.class, 2, Side.SERVER);
        CHANNEL.registerMessage(InspectStateMessage.Handler.class, InspectStateMessage.class, 3, Side.CLIENT);
        CHANNEL.registerMessage(PoseMessage.Handler.class, PoseMessage.class, 4, Side.SERVER);
    }
}
