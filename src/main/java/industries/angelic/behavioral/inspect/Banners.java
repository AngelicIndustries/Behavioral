package industries.angelic.behavioral.inspect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.behavioral.entity.BehavioralHost;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.network.BannerMessage;
import industries.angelic.behavioral.network.Network;

/**
 * Sends banner text for nearby brain-driven entities to the players who turned banners on. Opt-in, so it costs
 * nothing when nobody is inspecting.
 */
public final class Banners {

    private static final Set<UUID> ENABLED = new HashSet<>();
    private static final double RANGE = 24;
    private static final int INTERVAL_TICKS = 4;
    private static final int MAX_BANNERS = 32;

    private int ticks;

    /** @return true if banners are now on for the player */
    public static boolean toggle(EntityPlayerMP player) {
        if (ENABLED.remove(player.getUniqueID())) {
            Network.CHANNEL.sendTo(new BannerMessage(Collections.emptyList()), player);
            return false;
        }
        ENABLED.add(player.getUniqueID());
        return true;
    }

    public static boolean isOn(EntityPlayerMP player) {
        return ENABLED.contains(player.getUniqueID());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ENABLED.isEmpty() || ++ticks % INTERVAL_TICKS != 0) {
            return;
        }
        for (Object o : MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList) {
            EntityPlayerMP player = (EntityPlayerMP) o;
            if (ENABLED.contains(player.getUniqueID())) {
                Network.CHANNEL.sendTo(new BannerMessage(collect(player)), player);
            }
        }
    }

    private static List<BannerMessage.Entry> collect(EntityPlayerMP player) {
        List<BannerMessage.Entry> entries = new ArrayList<>();
        for (Object o : player.worldObj.loadedEntityList) {
            if (!(o instanceof BehavioralHost) || player.getDistanceSqToEntity((Entity) o) > RANGE * RANGE) {
                continue;
            }
            Brain<?> brain = ((BehavioralHost) o).behavioralBrain();
            if (brain == null) {
                continue;
            }
            entries.add(new BannerMessage.Entry(((Entity) o).getEntityId(), BannerText.lines(brain)));
            if (entries.size() >= MAX_BANNERS) {
                break;
            }
        }
        return entries;
    }
}
