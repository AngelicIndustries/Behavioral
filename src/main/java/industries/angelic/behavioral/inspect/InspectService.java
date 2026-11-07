package industries.angelic.behavioral.inspect;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.entity.BehavioralCreature;
import industries.angelic.behavioral.entity.BehavioralHost;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.network.InspectCommandMessage;
import industries.angelic.behavioral.network.InspectStateMessage;
import industries.angelic.behavioral.network.Network;

/**
 * Serves the inspector screen. Commands arrive on the network thread and are applied here on the server thread; ops
 * only. While a player's inspector is open, the mob's state is sent to them every few ticks.
 */
public final class InspectService {

    private static final int INTERVAL_TICKS = 5;
    private static final Queue<Pending> QUEUE = new ConcurrentLinkedQueue<>();
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private int ticks;

    public static void enqueue(EntityPlayerMP player, InspectCommandMessage message) {
        QUEUE.add(new Pending(player, message));
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Pending pending;
        while ((pending = QUEUE.poll()) != null) {
            apply(pending.player, pending.message);
        }
        if (++ticks % INTERVAL_TICKS != 0 || SESSIONS.isEmpty()) {
            return;
        }
        Iterator<Session> it = SESSIONS.values()
            .iterator();
        while (it.hasNext()) {
            Session session = it.next();
            boolean online = MinecraftServer.getServer()
                .getConfigurationManager().playerEntityList.contains(session.player);
            if (!online) {
                it.remove();
            } else if (!send(session.player, session.entityId)) {
                it.remove();
            }
        }
    }

    private static void apply(EntityPlayerMP player, InspectCommandMessage message) {
        if (!player.canCommandSenderUseCommand(2, "behavioral")) {
            tell(player, EnumChatFormatting.RED + "The inspector needs op.");
            return;
        }
        if (message.kind == InspectCommandMessage.Kind.CLOSE) {
            SESSIONS.remove(player.getUniqueID());
            return;
        }
        Brain<?> brain = brain(player, message.entityId);
        if (brain == null) {
            tell(player, EnumChatFormatting.RED + "That isn't a brain-driven mob.");
            send(player, message.entityId);
            return;
        }
        try {
            switch (message.kind) {
                case OPEN:
                    SESSIONS.put(player.getUniqueID(), new Session(player, message.entityId));
                    break;
                case TOGGLE:
                    brain.toggleActivity(message.name);
                    break;
                case SET_MEMORY:
                    brain.setMemory(message.name, message.value);
                    break;
                case CLEAR_MEMORY:
                    brain.setMemory(message.name, "clear");
                    break;
                case WATCH:
                    if (Brain.watchedBy(player) == brain) {
                        Brain.unwatch(player);
                    } else {
                        brain.watch(player);
                    }
                    break;
                case BANNERS:
                    Banners.toggle(player);
                    break;
                case DUMP:
                    File file = Dumps.write(brain);
                    tell(
                        player,
                        file == null ? "Started recording; dump again in a moment."
                            : "Wrote the trace to " + file.getPath());
                    break;
                case NO_AI:
                    if (brain.entity() instanceof BehavioralCreature) {
                        BehavioralCreature creature = (BehavioralCreature) brain.entity();
                        creature.setNoAI(!creature.isNoAI());
                    }
                    break;
                default:
                    break;
            }
        } catch (IllegalArgumentException | IOException e) {
            tell(player, EnumChatFormatting.RED + e.getMessage());
        }
        send(player, message.entityId);
    }

    /** Sends the current state; returns false if the mob is no longer there. */
    private static boolean send(EntityPlayerMP player, int entityId) {
        Brain<?> brain = brain(player, entityId);
        InspectStateMessage state = new InspectStateMessage();
        state.entityId = entityId;
        if (brain != null) {
            fill(state, brain, player);
        }
        Network.CHANNEL.sendTo(state, player);
        return brain != null;
    }

    private static void fill(InspectStateMessage state, Brain<?> brain, EntityPlayerMP player) {
        EntityLiving entity = brain.entity();
        state.present = true;
        state.title = BannerText.shortName(entity) + " #"
            + entity.getEntityId()
            + "  "
            + (int) Math.ceil(entity.getHealth())
            + "/"
            + (int) entity.getMaxHealth()
            + " hp";
        if (brain.hasFailed()) {
            state.status = "FAILED";
            state.statusColour = rgb(EnumChatFormatting.DARK_RED);
        } else if (entity instanceof BehavioralCreature && ((BehavioralCreature) entity).isNoAI()) {
            state.status = "NoAI";
            state.statusColour = rgb(EnumChatFormatting.GRAY);
        } else if (brain.foreignWrites() > 0) {
            state.status = "foreign writes " + brain.foreignWrites();
            state.statusColour = rgb(EnumChatFormatting.RED);
        } else {
            state.status = "ok";
            state.statusColour = rgb(EnumChatFormatting.GREEN);
        }
        state.watched = Brain.watchedBy(player) == brain;
        state.banners = Banners.isOn(player);
        state.noAiAvailable = entity instanceof BehavioralCreature;
        state.noAi = state.noAiAvailable && ((BehavioralCreature) entity).isNoAI();

        for (ActivitySelector.View view : brain.selectors(false)) {
            InspectStateMessage.Selector selector = new InspectStateMessage.Selector();
            selector.name = view.path.substring(view.path.lastIndexOf('/') + 1);
            selector.current = view.current;
            selector.runningFor = (int) Math.min(Integer.MAX_VALUE, view.runningFor);
            boolean reflexes = BannerText.isReflexRoot(view);
            for (ActivitySelector.Option view0 : view.options) {
                InspectStateMessage.Option option = new InspectStateMessage.Option();
                option.name = view0.name;
                option.rank = view0.rank;
                option.score = view0.score;
                option.off = view0.off;
                option.colour = reflexes ? rgb(EnumChatFormatting.AQUA) : rgb(BannerText.rankColour(view, view0.rank));
                selector.options.add(option);
            }
            state.selectors.add(selector);
        }
        for (String[] machine : brain.runningMachines()) {
            InspectStateMessage.Machine m = new InspectStateMessage.Machine();
            m.name = machine[0].substring(machine[0].lastIndexOf('/') + 1);
            m.state = machine[1];
            m.ticks = Integer.parseInt(machine[2]);
            state.machines.add(m);
        }
        brain.agent()
            .memory()
            .forEach((key, value) -> {
                if (key == ActivitySelector.DISABLED) {
                    return;
                }
                InspectStateMessage.Entry entry = new InspectStateMessage.Entry();
                entry.key = key.name();
                entry.value = BannerText.format(value);
                entry.kind = key.persistence() == Persistence.PERSIST ? "P"
                    : key.persistence() == Persistence.REDERIVE ? "R" : "T";
                entry.age = (int) Math.min(
                    Integer.MAX_VALUE,
                    brain.agent()
                        .memory()
                        .age(key));
                entry.lifetime = key.lifetime();
                entry.entity = value instanceof Entity;
                entry.editable = !entry.entity && brain.isEditable(key);
                state.memory.add(entry);
            });
    }

    private static Brain<?> brain(EntityPlayerMP player, int entityId) {
        Entity entity = player.worldObj.getEntityByID(entityId);
        return entity instanceof BehavioralHost && !entity.isDead ? ((BehavioralHost) entity).behavioralBrain() : null;
    }

    private static void tell(EntityPlayerMP player, String message) {
        player.addChatMessage(new ChatComponentText(message));
    }

    private static int rgb(EnumChatFormatting colour) {
        switch (colour) {
            case RED:
                return 0xFF5555;
            case DARK_RED:
                return 0xAA0000;
            case GOLD:
                return 0xFFAA00;
            case GREEN:
                return 0x55FF55;
            case AQUA:
                return 0x55FFFF;
            case GRAY:
                return 0xAAAAAA;
            default:
                return 0xFFFFFF;
        }
    }

    private static final class Pending {

        final EntityPlayerMP player;
        final InspectCommandMessage message;

        Pending(EntityPlayerMP player, InspectCommandMessage message) {
            this.player = player;
            this.message = message;
        }
    }

    private static final class Session {

        final EntityPlayerMP player;
        final int entityId;

        Session(EntityPlayerMP player, int entityId) {
            this.player = player;
            this.entityId = entityId;
        }
    }
}
