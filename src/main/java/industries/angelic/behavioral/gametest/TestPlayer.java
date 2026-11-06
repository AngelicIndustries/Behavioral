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

    private TestPlayer(EntityPlayerMP entity) {
        this.entity = entity;
    }

    static TestPlayer spawn(WorldServer world, String name, double x, double y, double z) {
        MinecraftServer server = MinecraftServer.getServer();
        GameProfile profile = new GameProfile(
            UUID.nameUUIDFromBytes(("Behavioral test player:" + name).getBytes(StandardCharsets.UTF_8)),
            name);
        ItemInWorldManager interaction = new ItemInWorldManager(world);
        EntityPlayerMP player = new EntityPlayerMP(server, world, profile, interaction);
        new NetHandlerPlayServer(server, new SilentConnection(), player);
        interaction.setGameType(WorldSettings.GameType.SURVIVAL);
        // Vanilla makes a freshly joined player invulnerable for 60 ticks; a test player should be hittable at once,
        // like someone who has been online for a while.
        ReflectionHelper.setPrivateValue(EntityPlayerMP.class, player, 0, "field_147101_bU");
        player.setLocationAndAngles(x, y, z, 0f, 0f);
        world.spawnEntityInWorld(player);
        return new TestPlayer(player);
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
        double dy = target.posY + target.getEyeHeight() - (entity.posY + entity.getEyeHeight());
        entity.rotationYaw = Angles.yawToward(target.posX - entity.posX, target.posZ - entity.posZ);
        entity.rotationPitch = Angles.pitchToward(target.posX - entity.posX, dy, target.posZ - entity.posZ);
        entity.rotationYawHead = entity.rotationYaw;
    }

    /** Faces the target and hits it with whatever is in hand, through the normal player attack. */
    public void attack(Entity target) {
        lookAt(target);
        entity.swingItem();
        entity.attackTargetEntityWithCurrentItem(target);
    }

    public double distanceTo(Entity target) {
        return entity.getDistanceToEntity(target);
    }

    /** Whether the player has lost health since it spawned. */
    public boolean wasHurt() {
        return entity.getHealth() < entity.getMaxHealth();
    }

    void tick() {
        if (entity.isDead) {
            return;
        }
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

        SilentConnection() {
            super(false);
        }

        @Override
        public void scheduleOutboundPacket(Packet packet, GenericFutureListener... listeners) {}
    }
}
