package industries.angelic.behavioral.entity.act;

import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;

/**
 * Teleporting the way vanilla endermen do, for any mob: drop the destination to the ground, refuse spots where the
 * body would be inside blocks or liquid, and let other mods veto or move it through {@link EnderTeleportEvent}. An
 * effect rather than movement: it moves the body at once, outside the motor.
 */
public final class Teleport {

    private Teleport() {}

    /** Tries one destination; on success the body is there and the trail and sounds have played. */
    public static boolean to(EntityLiving body, double x, double y, double z, String sound) {
        EnderTeleportEvent event = new EnderTeleportEvent(body, x, y, z, 0);
        if (MinecraftForge.EVENT_BUS.post(event)) {
            return false;
        }
        double fromX = body.posX;
        double fromY = body.posY;
        double fromZ = body.posZ;
        int bx = MathHelper.floor_double(event.targetX);
        int by = MathHelper.floor_double(event.targetY);
        int bz = MathHelper.floor_double(event.targetZ);
        if (!body.worldObj.blockExists(bx, by, bz)) {
            return false;
        }
        double ty = event.targetY;
        boolean grounded = false;
        while (!grounded && by > 0) {
            if (body.worldObj.getBlock(bx, by - 1, bz)
                .getMaterial()
                .blocksMovement()) {
                grounded = true;
            } else {
                --ty;
                --by;
            }
        }
        if (!grounded) {
            return false;
        }
        body.setPosition(event.targetX, ty, event.targetZ);
        if (!body.worldObj.getCollidingBoundingBoxes(body, body.boundingBox)
            .isEmpty() || body.worldObj.isAnyLiquid(body.boundingBox)) {
            body.setPosition(fromX, fromY, fromZ);
            return false;
        }
        trail(body, fromX, fromY, fromZ);
        if (sound != null) {
            body.worldObj.playSoundEffect(fromX, fromY, fromZ, sound, 1.0F, 1.0F);
            body.playSound(sound, 1.0F, 1.0F);
        }
        return true;
    }

    /** A random spot within {@code horizontal} blocks sideways and {@code vertical} up or down, a few tries. */
    public static boolean randomly(EntityLiving body, double horizontal, int vertical, int tries, String sound) {
        Random random = body.getRNG();
        for (int i = 0; i < tries; i++) {
            double x = body.posX + (random.nextDouble() - 0.5D) * horizontal * 2;
            double y = body.posY + (random.nextInt(vertical * 2) - vertical);
            double z = body.posZ + (random.nextDouble() - 0.5D) * horizontal * 2;
            if (to(body, x, y, z, sound)) {
                return true;
            }
        }
        return false;
    }

    /** Toward {@code target}, ending about {@code distance} blocks short of it, like an enderman closing in. */
    public static boolean toward(EntityLiving body, Entity target, double distance, String sound) {
        Random random = body.getRNG();
        Vec3 away = Vec3
            .createVectorHelper(
                body.posX - target.posX,
                body.boundingBox.minY + body.height / 2.0F - target.posY + target.getEyeHeight(),
                body.posZ - target.posZ)
            .normalize();
        double x = target.posX + (random.nextDouble() - 0.5D) * 8.0D + away.xCoord * distance;
        double y = target.posY + (random.nextInt(16) - 8) + away.yCoord * distance;
        double z = target.posZ + (random.nextDouble() - 0.5D) * 8.0D + away.zCoord * distance;
        return to(body, x, y, z, sound);
    }

    private static void trail(EntityLiving body, double fromX, double fromY, double fromZ) {
        Random random = body.getRNG();
        for (int i = 0; i < 128; ++i) {
            double t = i / 127.0D;
            body.worldObj.spawnParticle(
                "portal",
                fromX + (body.posX - fromX) * t + (random.nextDouble() - 0.5D) * body.width * 2.0D,
                fromY + (body.posY - fromY) * t + random.nextDouble() * body.height,
                fromZ + (body.posZ - fromZ) * t + (random.nextDouble() - 0.5D) * body.width * 2.0D,
                (random.nextFloat() - 0.5F) * 0.2F,
                (random.nextFloat() - 0.5F) * 0.2F,
                (random.nextFloat() - 0.5F) * 0.2F);
        }
    }
}
