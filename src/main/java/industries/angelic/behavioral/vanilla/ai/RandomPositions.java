package industries.angelic.behavioral.vanilla.ai;

import java.util.Random;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

/** Vanilla's {@code RandomPositionGenerator}: the best of ten random blocks by the mob's path weight. */
public final class RandomPositions {

    private RandomPositions() {}

    public static Vec3 anywhere(EntityCreature entity, int horizontal, int vertical) {
        return find(entity, horizontal, vertical, null);
    }

    public static Vec3 towards(EntityCreature entity, int horizontal, int vertical, Vec3 point) {
        return find(
            entity,
            horizontal,
            vertical,
            Vec3.createVectorHelper(
                point.xCoord - entity.posX,
                point.yCoord - entity.posY,
                point.zCoord - entity.posZ));
    }

    public static Vec3 awayFrom(EntityCreature entity, int horizontal, int vertical, Vec3 point) {
        return find(
            entity,
            horizontal,
            vertical,
            Vec3.createVectorHelper(
                entity.posX - point.xCoord,
                entity.posY - point.yCoord,
                entity.posZ - point.zCoord));
    }

    private static Vec3 find(EntityCreature entity, int horizontal, int vertical, Vec3 direction) {
        Random random = entity.getRNG();
        boolean found = false;
        int bestX = 0;
        int bestY = 0;
        int bestZ = 0;
        float bestWeight = -99999.0F;
        boolean nearHome;
        if (entity.hasHome()) {
            double distance = entity.getHomePosition()
                .getDistanceSquared(
                    MathHelper.floor_double(entity.posX),
                    MathHelper.floor_double(entity.posY),
                    MathHelper.floor_double(entity.posZ))
                + 4.0F;
            double range = entity.func_110174_bM() + horizontal;
            nearHome = distance < range * range;
        } else {
            nearHome = false;
        }
        for (int attempt = 0; attempt < 10; ++attempt) {
            int x = random.nextInt(2 * horizontal) - horizontal;
            int y = random.nextInt(2 * vertical) - vertical;
            int z = random.nextInt(2 * horizontal) - horizontal;
            if (direction == null || x * direction.xCoord + z * direction.zCoord >= 0.0D) {
                x += MathHelper.floor_double(entity.posX);
                y += MathHelper.floor_double(entity.posY);
                z += MathHelper.floor_double(entity.posZ);
                if (!nearHome || entity.isWithinHomeDistance(x, y, z)) {
                    float weight = entity.getBlockPathWeight(x, y, z);
                    if (weight > bestWeight) {
                        bestWeight = weight;
                        bestX = x;
                        bestY = y;
                        bestZ = z;
                        found = true;
                    }
                }
            }
        }
        return found ? Vec3.createVectorHelper(bestX, bestY, bestZ) : null;
    }
}
