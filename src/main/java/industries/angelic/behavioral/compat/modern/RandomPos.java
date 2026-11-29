package industries.angelic.behavioral.compat.modern;

import java.util.Random;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.nav.Cell;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.nav.Mobility;
import industries.angelic.behavioral.core.nav.Terrain;
import industries.angelic.behavioral.core.nav.Voxel;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.WorldTerrain;

/**
 * Modern Minecraft's random positions ({@code DefaultRandomPos}, {@code LandRandomPos},
 * {@code BehaviorUtils.getRandomSwimmablePos}): the best of ten random spots by the mob's path weight, inside its
 * home if it has one. Each spot is moved to the nearest height the body can be at by its navigation profile, so a
 * walker's spot is on the ground and a swimmer's in the water, instead of being dropped when it lands in the air or
 * in a wall. Returns where the body's feet would be, or null.
 */
public final class RandomPos {

    /** Which spots count. */
    public enum Where {
        /** Anywhere the body can be. */
        ANY,
        /** Out of liquid. */
        LAND,
        /** In water. */
        WATER
    }

    private static final int TRIES = 10;

    private RandomPos() {}

    /** {@code DefaultRandomPos.getPos} and the like: a spot within {@code horizontal} and {@code vertical} blocks. */
    public static Vec3 find(EntityLiving mob, NavProfile nav, int horizontal, int vertical, Where where) {
        return find(mob, nav, horizontal, vertical, where, 0, 0, false);
    }

    /** {@code getPosAway}: a spot on the far side of the mob from a point. */
    public static Vec3 away(EntityLiving mob, NavProfile nav, int horizontal, int vertical, Where where, double x,
        double z) {
        return find(mob, nav, horizontal, vertical, where, mob.posX - x, mob.posZ - z, true);
    }

    /** {@code getPosTowards}: a spot on the side of the mob facing a point. */
    public static Vec3 towards(EntityLiving mob, NavProfile nav, int horizontal, int vertical, Where where, double x,
        double z) {
        return find(mob, nav, horizontal, vertical, where, x - mob.posX, z - mob.posZ, true);
    }

    private static Vec3 find(EntityLiving mob, NavProfile nav, int horizontal, int vertical, Where where, double dirX,
        double dirZ, boolean directed) {
        Random random = mob.getRNG();
        Mobility mobility = nav.forBody(mob);
        where = forBody(where, mobility, mob);
        Terrain terrain = new WorldTerrain(mob.worldObj);
        EntityCreature creature = mob instanceof EntityCreature ? (EntityCreature) mob : null;
        boolean nearHome = creature != null && creature.hasHome()
            && creature.getHomePosition()
                .getDistanceSquared(
                    MathHelper.floor_double(mob.posX),
                    MathHelper.floor_double(mob.posY),
                    MathHelper.floor_double(mob.posZ))
                < square(creature.func_110174_bM() + horizontal);
        int h = Math.max(1, horizontal);
        int v = Math.max(1, vertical);
        long best = Long.MIN_VALUE;
        float bestWeight = -Float.MAX_VALUE;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            int dx = random.nextInt(2 * h + 1) - h;
            int dz = random.nextInt(2 * h + 1) - h;
            int dy = random.nextInt(2 * v + 1) - v;
            if (directed && dx * dirX + dz * dirZ < 0) {
                continue;
            }
            long node = settle(mobility, terrain, where, mob.posX + dx, mob.posY + dy, mob.posZ + dz, Math.max(v, 3));
            if (node == Long.MIN_VALUE) {
                continue;
            }
            int x = feetBlock(Voxel.x(node), mobility);
            int y = Voxel.y(node);
            int z = feetBlock(Voxel.z(node), mobility);
            if (nearHome && !creature.isWithinHomeDistance(x, y, z)) {
                continue;
            }
            float weight = creature != null ? creature.getBlockPathWeight(x, y, z) : 0f;
            if (weight > bestWeight) {
                bestWeight = weight;
                best = node;
            }
        }
        if (best == Long.MIN_VALUE) {
            return null;
        }
        double half = mobility.footprint() / 2.0;
        return Vec3.createVectorHelper(Voxel.x(best) + half, Voxel.y(best), Voxel.z(best) + half);
    }

    /**
     * Where the feet go at the nearest height to this spot, within {@code reach} up or down, that the body can be
     * at and that is the right kind; null if there is none.
     */
    public static Vec3 settle(EntityLiving mob, NavProfile nav, double x, double y, double z, int reach, Where where) {
        Mobility mobility = nav.forBody(mob);
        where = forBody(where, mobility, mob);
        long node = settle(mobility, new WorldTerrain(mob.worldObj), where, x, y, z, reach);
        if (node == Long.MIN_VALUE) {
            return null;
        }
        double half = mobility.footprint() / 2.0;
        return Vec3.createVectorHelper(Voxel.x(node) + half, Voxel.y(node), Voxel.z(node) + half);
    }

    /** Modern versions only pick spots a ground mob can stand on, so a walker out of the water doesn't head into it. */
    private static Where forBody(Where where, Mobility mobility, EntityLiving mob) {
        return where == Where.ANY && mobility instanceof Ground && !mob.isInWater() ? Where.LAND : where;
    }

    /** The node nearest in height to feet at this spot that the body can be at and that is the right kind. */
    private static long settle(Mobility mobility, Terrain terrain, Where where, double x, double y, double z,
        int reach) {
        int w = mobility.footprint();
        int nx = Voxel.block(x - w / 2.0 + 0.5);
        int ny = Voxel.block(y);
        int nz = Voxel.block(z - w / 2.0 + 0.5);
        for (int d = 0; d <= reach; d++) {
            if (fits(mobility, terrain, where, nx, ny - d, nz)) {
                return Voxel.pack(nx, ny - d, nz);
            }
            if (d > 0 && fits(mobility, terrain, where, nx, ny + d, nz)) {
                return Voxel.pack(nx, ny + d, nz);
            }
        }
        return Long.MIN_VALUE;
    }

    private static boolean fits(Mobility mobility, Terrain terrain, Where where, int x, int y, int z) {
        if (y < terrain.minY() || y > terrain.maxY() || !mobility.valid(terrain, x, y, z)) {
            return false;
        }
        Cell feet = terrain.cell(feetBlock(x, mobility), y, feetBlock(z, mobility));
        switch (where) {
            case LAND:
                // Dry ground under the feet too: a walker can float on top of water.
                return !feet.isLiquid() && !terrain.cell(feetBlock(x, mobility), y - 1, feetBlock(z, mobility))
                    .isLiquid();
            case WATER:
                return feet == Cell.WATER;
            default:
                return true;
        }
    }

    private static int feetBlock(int node, Mobility mobility) {
        return node + mobility.footprint() / 2;
    }

    private static double square(double value) {
        return value * value;
    }

    /**
     * {@code PanicGoal.lookForWater}: the nearest water within {@code range} blocks across and {@code vertical} up or
     * down, where the feet would go; null if there is none or the mob is stuck in a block.
     */
    public static Vec3 nearestWater(EntityLiving mob, int range, int vertical) {
        World world = mob.worldObj;
        int x = MathHelper.floor_double(mob.posX);
        int y = MathHelper.floor_double(mob.boundingBox.minY);
        int z = MathHelper.floor_double(mob.posZ);
        if (world.getBlock(x, y, z)
            .getCollisionBoundingBoxFromPool(world, x, y, z) != null) {
            return null;
        }
        Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dy = -vertical; dy <= vertical; dy++) {
            for (int dx = -range; dx <= range; dx++) {
                for (int dz = -range; dz <= range; dz++) {
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance < bestDistance && world.getBlock(x + dx, y + dy, z + dz)
                        .getMaterial() == Material.water) {
                        bestDistance = distance;
                        best = Vec3.createVectorHelper(x + dx + 0.5, y + dy, z + dz + 0.5);
                    }
                }
            }
        }
        return best;
    }
}
