package industries.angelic.behavioral.inspect;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import industries.angelic.behavioral.entity.body.BodyClearance;
import industries.angelic.behavioral.entity.body.PosableBones;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.network.PoseMessage;

/**
 * Poses a mob by hand, to show where it should end up, as the end of a lunge: it freezes the mob, holds it where the
 * player moves it, along its heading, to its side, up and down, turned and pitched, turns its {@link PosableBones
 * bones} as the player turns them, and saves the pose with its bones' turns, where the
 * ten entities nearest it are and which of its parts are in blocks to {@code config/behavioral/poses}. Let go, the mob
 * goes back to where it was frozen, so it is never left in a bank it was posed into. Op only.
 */
public final class PoseService {

    private static final Queue<Object[]> QUEUE = new ConcurrentLinkedQueue<>();
    private static final Map<Integer, Frozen> FROZEN = new HashMap<>();
    /** How far round the mob the entities it saves the places of are, blocks. */
    private static final double AROUND = 24;

    private static final class Frozen {

        final EntityLiving entity;
        final boolean wasNoAI;
        final double fromX, fromY, fromZ;
        final float fromYaw, fromPitch;
        double x, y, z;
        float yaw, pitch;

        Frozen(EntityLiving entity) {
            this.entity = entity;
            wasNoAI = Hosts.isNoAI(entity);
            fromX = x = entity.posX;
            fromY = y = entity.posY;
            fromZ = z = entity.posZ;
            fromYaw = yaw = entity.rotationYaw;
            fromPitch = pitch = entity.rotationPitch;
        }
    }

    public static void enqueue(EntityPlayerMP player, PoseMessage message) {
        QUEUE.add(new Object[] { player, message });
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Object[] pending;
        while ((pending = QUEUE.poll()) != null) {
            apply((EntityPlayerMP) pending[0], (PoseMessage) pending[1]);
        }
        Iterator<Frozen> it = FROZEN.values()
            .iterator();
        while (it.hasNext()) {
            Frozen frozen = it.next();
            if (frozen.entity.isDead) {
                it.remove();
            } else {
                hold(frozen.entity, frozen.x, frozen.y, frozen.z, frozen.yaw, frozen.pitch);
            }
        }
    }

    private static void apply(EntityPlayerMP player, PoseMessage message) {
        if (!player.canCommandSenderUseCommand(2, "behavioral")) {
            tell(player, EnumChatFormatting.RED + "Posing mobs needs op.");
            return;
        }
        Entity found = player.worldObj.getEntityByID(message.entityId);
        if (!(found instanceof EntityLiving)) {
            tell(player, EnumChatFormatting.RED + "That isn't a mob that can be posed.");
            return;
        }
        EntityLiving entity = (EntityLiving) found;
        Frozen frozen = FROZEN.get(entity.getEntityId());
        switch (message.kind) {
            case TOGGLE:
                if (frozen == null) {
                    FROZEN.put(entity.getEntityId(), new Frozen(entity));
                    Hosts.setNoAI(entity, true);
                    tell(player, EnumChatFormatting.YELLOW + "Froze " + name(entity) + " to pose it.");
                } else {
                    FROZEN.remove(entity.getEntityId());
                    release(frozen);
                    tell(player, EnumChatFormatting.YELLOW + "Let " + name(entity) + " go, back where it was.");
                }
                break;
            case NUDGE:
                if (frozen == null) {
                    return;
                }
                double yaw = Math.toRadians(frozen.yaw);
                // Its heading and its right, as Minecraft's yaw has them: 0 faces south.
                double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
                frozen.x += fx * message.forward + rx * message.right;
                frozen.z += fz * message.forward + rz * message.right;
                frozen.y += message.up;
                frozen.yaw += message.turn;
                frozen.pitch = MathHelper.clamp_float(frozen.pitch - message.raise, -90, 90);
                hold(entity, frozen.x, frozen.y, frozen.z, frozen.yaw, frozen.pitch);
                break;
            case BONE:
                if (frozen == null || !(entity instanceof PosableBones)) {
                    return;
                }
                PosableBones bones = (PosableBones) entity;
                if (message.bone.isEmpty()) {
                    for (String bone : new ArrayList<>(
                        bones.boneTurns()
                            .keySet()))
                        bones.setBoneTurn(bone, null);
                } else if (message.boneX == 0 && message.boneY == 0 && message.boneZ == 0) {
                    bones.setBoneTurn(message.bone, null);
                } else {
                    bones.setBoneTurn(message.bone, new float[] { message.boneX, message.boneY, message.boneZ });
                }
                break;
            case SAVE:
                save(player, entity, frozen);
                break;
            default:
                break;
        }
    }

    /** Takes its bones' turns off and puts it back where it was frozen, as it was. */
    private static void release(Frozen frozen) {
        EntityLiving entity = frozen.entity;
        if (entity instanceof PosableBones) {
            for (String bone : new ArrayList<>(
                ((PosableBones) entity).boneTurns()
                    .keySet()))
                ((PosableBones) entity).setBoneTurn(bone, null);
        }
        hold(entity, frozen.fromX, frozen.fromY, frozen.fromZ, frozen.fromYaw, frozen.fromPitch);
        Hosts.setNoAI(entity, frozen.wasNoAI);
    }

    /** Lets every frozen mob go before the server stops, so none is saved frozen where it was posed. */
    public static void releaseAll() {
        for (Frozen frozen : FROZEN.values()) {
            if (!frozen.entity.isDead) {
                release(frozen);
            }
        }
        FROZEN.clear();
    }

    /** The NoAI to save for a mob: for one frozen to pose, what it had before, so a save never keeps it frozen. */
    public static boolean savedNoAI(EntityLiving entity, boolean noAI) {
        Frozen frozen = FROZEN.get(entity.getEntityId());
        return frozen != null && frozen.entity == entity ? frozen.wasNoAI : noAI;
    }

    private static void hold(EntityLiving entity, double x, double y, double z, float yaw, float pitch) {
        entity.setPosition(x, y, z);
        entity.prevPosX = entity.lastTickPosX = x;
        entity.prevPosY = entity.lastTickPosY = y;
        entity.prevPosZ = entity.lastTickPosZ = z;
        entity.motionX = entity.motionY = entity.motionZ = 0;
        entity.rotationYaw = entity.prevRotationYaw = yaw;
        entity.rotationYawHead = entity.prevRotationYawHead = yaw;
        entity.renderYawOffset = entity.prevRenderYawOffset = yaw;
        entity.rotationPitch = entity.prevRotationPitch = pitch;
        entity.fallDistance = 0;
    }

    /** Writes the pose, and tells the player where. */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static void save(EntityPlayerMP player, EntityLiving entity, Frozen frozen) {
        List<String> lines = new ArrayList<>();
        double yaw = Math.toRadians(entity.rotationYaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        lines.add(
            String.format(
                Locale.ROOT,
                "pose of %s #%d in dimension %d at world tick %d",
                name(entity),
                entity.getEntityId(),
                entity.dimension,
                entity.worldObj.getTotalWorldTime()));
        lines.add(
            String.format(
                Locale.ROOT,
                "at %.3f %.3f %.3f yaw %.1f pitch %.1f",
                entity.posX,
                entity.posY,
                entity.posZ,
                entity.rotationYaw,
                entity.rotationPitch));
        if (frozen != null) {
            double dx = entity.posX - frozen.fromX, dz = entity.posZ - frozen.fromZ;
            double fyaw = Math.toRadians(frozen.fromYaw);
            lines.add(
                String.format(
                    Locale.ROOT,
                    "from where it was frozen (%.3f %.3f %.3f yaw %.1f pitch %.1f): %.2f ahead, %.2f right, %.2f up,"
                        + " turned %.1f, pitched %.1f",
                    frozen.fromX,
                    frozen.fromY,
                    frozen.fromZ,
                    frozen.fromYaw,
                    frozen.fromPitch,
                    -Math.sin(fyaw) * dx + Math.cos(fyaw) * dz,
                    -Math.cos(fyaw) * dx - Math.sin(fyaw) * dz,
                    entity.posY - frozen.fromY,
                    MathHelper.wrapAngleTo180_float(entity.rotationYaw - frozen.fromYaw),
                    entity.rotationPitch - frozen.fromPitch));
        }
        if (entity instanceof PosableBones) {
            for (Map.Entry<String, float[]> turn : ((PosableBones) entity).boneTurns()
                .entrySet()) {
                lines.add(
                    String.format(
                        Locale.ROOT,
                        "bone %s turned %.1f %.1f %.1f degrees about its x, y and z",
                        turn.getKey(),
                        Math.toDegrees(turn.getValue()[0]),
                        Math.toDegrees(turn.getValue()[1]),
                        Math.toDegrees(turn.getValue()[2])));
            }
            lines.addAll(((PosableBones) entity).poseReport());
        }
        BodyClearance clearance = BodyClearance.of(entity);
        if (clearance != null) {
            long parts = clearance.blocked(entity, clearance.pose(entity));
            lines.add(
                "parts in blocks, one bit each in its shape's order, the first last: "
                    + (parts == 0 ? "none" : Long.toBinaryString(parts)));
        }
        // The ten nearest it, its target among them if it has one.
        List<Entity> around = new ArrayList<>();
        for (Object o : entity.worldObj
            .getEntitiesWithinAABBExcludingEntity(entity, entity.boundingBox.expand(AROUND, AROUND, AROUND))) {
            if (o instanceof EntityLivingBase) {
                around.add((Entity) o);
            }
        }
        around.sort((a, b) -> Double.compare(a.getDistanceSqToEntity(entity), b.getDistanceSqToEntity(entity)));
        Entity target = entity.getAttackTarget();
        for (Entity other : around.subList(0, Math.min(10, around.size()))) {
            double dx = other.posX - entity.posX, dz = other.posZ - entity.posZ;
            lines.add(
                String.format(
                    Locale.ROOT,
                    "%s%s #%d at %.3f %.3f %.3f: %.2f ahead of it, %.2f to its right, %.2f up, %.2f off",
                    other == target ? "its target, " : "",
                    name(other),
                    other.getEntityId(),
                    other.posX,
                    other.posY,
                    other.posZ,
                    fx * dx + fz * dz,
                    rx * dx + rz * dz,
                    other.posY - entity.posY,
                    Math.sqrt(dx * dx + dz * dz)));
        }
        File dir = new File(
            Loader.instance()
                .getConfigDir(),
            "behavioral/poses");
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date());
        File file = new File(dir, name(entity).replaceAll("[^A-Za-z0-9._-]", "_") + "-" + stamp + ".txt");
        try {
            Files.createDirectories(dir.toPath());
            Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
            tell(player, EnumChatFormatting.GREEN + "Saved the pose to " + file.getPath());
        } catch (IOException e) {
            tell(player, EnumChatFormatting.RED + "Couldn't save the pose: " + e.getMessage());
        }
        tell(player, EnumChatFormatting.GRAY + lines.get(1));
    }

    private static String name(Entity entity) {
        String name = EntityList.getEntityString(entity);
        return name == null ? entity.getCommandSenderName() : name;
    }

    private static void tell(EntityPlayerMP player, String text) {
        player.addChatMessage(new ChatComponentText(text));
    }
}
