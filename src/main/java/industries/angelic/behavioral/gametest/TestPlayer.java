package industries.angelic.behavioral.gametest;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;

import com.mojang.authlib.GameProfile;

import cpw.mods.fml.relauncher.ReflectionHelper;
import industries.angelic.behavioral.core.motion.Angles;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.concurrent.GenericFutureListener;

/**
 * A scripted player for game tests. It is a real {@link EntityPlayerMP} in the world, so mobs see, chase, flee from
 * and hurt it exactly as they would a person, and watching players see it. Its connection drops every packet.
 *
 * <p>
 * It moves with real player physics: each tick the runner sets its inputs and calls {@code onUpdateEntity}, which
 * is what the server does for each movement packet from a real client.
 */
public final class TestPlayer {

    private static final double ARRIVED = 0.6;

    private final EntityPlayerMP entity;
    private boolean walking;
    private double goalX;
    private double goalZ;
    private boolean undying;
    private int hits;
    private long firstHitTick = -1;
    private long ticks;
    private float lastHealth = -1;
    private int attacks;
    private float steerForward;
    private float steerYaw = Float.NaN;
    private static final java.util.Map<EntityPlayerMP, TestPlayer> BY_ENTITY = new java.util.WeakHashMap<>();

    private final SilentConnection connection;

    private TestPlayer(EntityPlayerMP entity, SilentConnection connection) {
        this.entity = entity;
        this.connection = connection;
        connection.owner = this;
    }

    static TestPlayer spawn(WorldServer world, String name, double x, double y, double z) {
        MinecraftServer server = MinecraftServer.getServer();
        GameProfile profile = new GameProfile(
            UUID.nameUUIDFromBytes(("Behavioral test player:" + name).getBytes(StandardCharsets.UTF_8)),
            name);
        ItemInWorldManager interaction = new ItemInWorldManager(world);
        EntityPlayerMP player = new EntityPlayerMP(server, world, profile, interaction);
        SilentConnection connection = new SilentConnection();
        new NetHandlerPlayServer(server, connection, player);
        interaction.setGameType(WorldSettings.GameType.SURVIVAL);
        // Vanilla makes a freshly joined player invulnerable for 60 ticks; a test player should be hittable at once,
        // like someone who has been online for a while.
        ReflectionHelper.setPrivateValue(EntityPlayerMP.class, player, 0, "field_147101_bU");
        player.setLocationAndAngles(x, y, z, 0f, 0f);
        world.spawnEntityInWorld(player);
        TestPlayer testPlayer = new TestPlayer(player, connection);
        BY_ENTITY.put(player, testPlayer);
        return testPlayer;
    }

    /** Mounts an entity, the way right-clicking a saddled pig does. */
    public TestPlayer ride(Entity mount) {
        entity.mountEntity(mount);
        return this;
    }

    /** While riding, holds the forward key at {@code forward} (-1 to 1) and looks along {@code yaw}. */
    public TestPlayer steer(float forward, float yaw) {
        steerForward = forward;
        steerYaw = yaw;
        return this;
    }

    /** How often something tried to hurt the player, whether or not it landed. */
    public int attacks() {
        return attacks;
    }

    /** Counts attack attempts on test players. */
    public static final class Events {

        @cpw.mods.fml.common.eventhandler.SubscribeEvent
        public void onAttack(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
            TestPlayer player = event.entityLiving instanceof EntityPlayerMP ? BY_ENTITY.get(event.entityLiving) : null;
            if (player != null) {
                player.attacks++;
            }
        }
    }

    public EntityPlayerMP entity() {
        return entity;
    }

    /** Walks toward a point until within 0.6 blocks of it. */
    public TestPlayer walkTo(double x, double z) {
        walking = true;
        goalX = x;
        goalZ = z;
        return this;
    }

    public TestPlayer walkTo(Entity target) {
        return walkTo(target.posX, target.posZ);
    }

    public void stop() {
        walking = false;
    }

    public boolean isWalking() {
        return walking;
    }

    public TestPlayer sprint(boolean sprinting) {
        entity.setSprinting(sprinting);
        return this;
    }

    public TestPlayer sneak(boolean sneaking) {
        entity.setSneaking(sneaking);
        return this;
    }

    public TestPlayer gameMode(WorldSettings.GameType mode) {
        entity.setGameType(mode);
        return this;
    }

    public void lookAt(Entity target) {
        lookAt(target.posX, target.posY + target.getEyeHeight(), target.posZ);
    }

    /** Looks at a point, e.g. the middle of a mob, where an enderman checks for a stare. */
    public void lookAt(double x, double y, double z) {
        double dy = y - (entity.posY + entity.getEyeHeight());
        entity.rotationYaw = Angles.yawToward(x - entity.posX, z - entity.posZ);
        entity.rotationPitch = Angles.pitchToward(x - entity.posX, dy, z - entity.posZ);
        entity.rotationYawHead = entity.rotationYaw;
    }

    /** Faces the target and hits it with whatever is in hand, through the normal player attack. */
    public void attack(Entity target) {
        lookAt(target);
        entity.swingItem();
        entity.attackTargetEntityWithCurrentItem(target);
    }

    /**
     * Hits the target as a client aiming at it does: with the packet a click sends, so the server decides whether
     * the target is in reach. {@link #attack} skips that.
     */
    public void strike(Entity target) {
        io.netty.buffer.ByteBuf bytes = io.netty.buffer.Unpooled.buffer();
        bytes.writeInt(target.getEntityId());
        bytes.writeByte(1);
        net.minecraft.network.play.client.C02PacketUseEntity click = new net.minecraft.network.play.client.C02PacketUseEntity();
        try {
            click.readPacketData(new net.minecraft.network.PacketBuffer(bytes));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        entity.swingItem();
        entity.playerNetServerHandler.processUseEntity(click);
    }

    public double distanceTo(Entity target) {
        return entity.getDistanceToEntity(target);
    }

    /** Whether the player has lost health since it spawned. */
    public boolean wasHurt() {
        return hits > 0 || entity.getHealth() < entity.getMaxHealth();
    }

    /** Heals the player back to full after every hit, so a test can count hits for as long as it likes. */
    public TestPlayer undying() {
        undying = true;
        return this;
    }

    /** How often the player lost health. */
    public int hits() {
        return hits;
    }

    /** The player's tick of the first hit, counted from its spawn, or -1. */
    public long firstHitTick() {
        return firstHitTick;
    }

    void tick() {
        if (entity.isDead) {
            return;
        }
        ticks++;
        if (lastHealth >= 0 && entity.getHealth() < lastHealth) {
            hits++;
            if (firstHitTick < 0) {
                firstHitTick = ticks;
            }
        }
        if (undying && entity.getHealth() < entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
        lastHealth = entity.getHealth();
        if (walking) {
            double dx = goalX - entity.posX;
            double dz = goalZ - entity.posZ;
            if (dx * dx + dz * dz < ARRIVED * ARRIVED) {
                walking = false;
            } else {
                entity.rotationYaw = Angles.yawToward(dx, dz);
                entity.rotationYawHead = entity.rotationYaw;
            }
        }
        if (entity.ridingEntity != null) {
            // What a riding client sends as its inputs.
            entity.moveForward = steerForward;
            if (!Float.isNaN(steerYaw)) {
                entity.rotationYaw = steerYaw;
                entity.rotationYawHead = steerYaw;
            }
            entity.moveStrafing = 0f;
            entity.onUpdateEntity();
            return;
        }
        entity.moveForward = walking ? 1f : 0f;
        entity.moveStrafing = 0f;
        entity.setJumping(walking && entity.onGround && entity.isCollidedHorizontally);
        entity.onUpdateEntity();
    }

    void remove() {
        entity.worldObj.removeEntity(entity);
    }

    /** A connection that swallows everything the server sends. */
    private static final class SilentConnection extends NetworkManager {

        private int velocityPackets;
        private double lastMotionY;
        private TestPlayer owner;

        SilentConnection() {
            super(false);
            // Forge's mod packets and screens to a player look up its channel; a closed one with no dispatcher on it
            // makes them drop the packet as they do for a player who just left, rather than throw.
            EmbeddedChannel channel = new EmbeddedChannel(new ChannelInboundHandlerAdapter());
            channel.close();
            ReflectionHelper.setPrivateValue(NetworkManager.class, this, channel, "field_150746_k", "channel");
        }

        @Override
        public void scheduleOutboundPacket(Packet packet, GenericFutureListener... listeners) {
            if (packet instanceof net.minecraft.network.play.server.S12PacketEntityVelocity && owner != null) {
                // The packet's getters are client-only; its fields are there on both sides.
                net.minecraft.network.play.server.S12PacketEntityVelocity velocity = (net.minecraft.network.play.server.S12PacketEntityVelocity) packet;
                int id = ReflectionHelper.getPrivateValue(
                    net.minecraft.network.play.server.S12PacketEntityVelocity.class,
                    velocity,
                    "field_149417_a");
                if (id == owner.entity.getEntityId()) {
                    velocityPackets++;
                    int motionY = ReflectionHelper.getPrivateValue(
                        net.minecraft.network.play.server.S12PacketEntityVelocity.class,
                        velocity,
                        "field_149416_c");
                    lastMotionY = motionY / 8000.0D;
                }
            }
        }
    }

    /** How many velocity updates for this player its client would have been sent, e.g. by knockback. */
    public int velocityPackets() {
        return connection.velocityPackets;
    }

    /** The upward speed in the last velocity update sent to its client, in blocks per tick. */
    public double lastSentMotionY() {
        return connection.lastMotionY;
    }
}
