package industries.angelic.behavioral.compat.modern;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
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
        Terrain terrain = WorldTerrain.cached(mob.worldObj);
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
        long node = settle(mobility, WorldTerrain.cached(mob.worldObj), where, x, y, z, reach);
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
                // Dry ground under the feet too: a walker can float on top of water. To a walker that walks on
                // lava, as a strider does, lava is ground.
                Cell below = terrain.cell(feetBlock(x, mobility), y - 1, feetBlock(z, mobility));
                if (mobility instanceof Ground && ((Ground) mobility).isLavaSafe()) {
                    return feet != Cell.WATER && below != Cell.WATER;
                }
                return !feet.isLiquid() && !below.isLiquid();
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

    /**
     * {@code HoverRandomPos.getPos}: a spot up to {@code horizontal} blocks across and {@code vertical} up or down,
     * within {@code radians} of the way ({@code dirX}, {@code dirZ}), above something other than air; a spot inside a
     * solid block rises out of it and on up to {@code minAbove} to {@code maxAbove} blocks clear of it. Never in water
     * or where modern paths would cost extra. For bees and Alex's Mobs' fly. The spot is the block's bottom middle.
     */
    public static Vec3 hover(EntityLiving mob, int horizontal, int vertical, double dirX, double dirZ, float radians,
        int maxAbove, int minAbove) {
        Random random = mob.getRNG();
        boolean restricted = restricted(mob, horizontal);
        return best(mob, () -> {
            int[] at = toward(
                mob,
                horizontal,
                restricted,
                direction(random, horizontal, vertical, 0, dirX, dirZ, radians));
            if (at == null || mob.worldObj.isAirBlock(at[0], at[1] - 1, at[2])) {
                return null;
            }
            at = upToAboveSolid(mob.worldObj, at, random.nextInt(maxAbove - minAbove + 1) + minAbove);
            return isWater(mob.worldObj, at) || hasMalus(mob.worldObj, at) ? null : at;
        });
    }

    /**
     * {@code AirAndWaterRandomPos.getPos}: a spot up to {@code horizontal} blocks across and {@code vertical} up or
     * down from {@code yOffset} above the mob, within {@code radians} of the way ({@code dirX}, {@code dirZ}), risen
     * out
     * of any solid block it is in. Never where modern paths would cost extra.
     */
    public static Vec3 airAndWater(EntityLiving mob, int horizontal, int vertical, int yOffset, double dirX,
        double dirZ, double radians) {
        Random random = mob.getRNG();
        boolean restricted = restricted(mob, horizontal);
        return best(mob, () -> {
            int[] at = toward(
                mob,
                horizontal,
                restricted,
                direction(random, horizontal, vertical, yOffset, dirX, dirZ, radians));
            if (at == null) {
                return null;
            }
            at = upOutOfSolid(mob.worldObj, at);
            return hasMalus(mob.worldObj, at) ? null : at;
        });
    }

    /** The best of ten tries by the mob's path weight, as the block's bottom middle. */
    private static Vec3 best(EntityLiving mob, java.util.function.Supplier<int[]> attempt) {
        EntityCreature creature = mob instanceof EntityCreature ? (EntityCreature) mob : null;
        int[] best = null;
        float bestWeight = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < TRIES; i++) {
            int[] at = attempt.get();
            if (at != null) {
                float weight = creature != null ? creature.getBlockPathWeight(at[0], at[1], at[2]) : 0f;
                if (weight > bestWeight) {
                    bestWeight = weight;
                    best = at;
                }
            }
        }
        return best == null ? null : Vec3.createVectorHelper(best[0] + 0.5, best[1], best[2] + 0.5);
    }

    /** {@code generateRandomDirectionWithinRadians}: an offset, or null when it falls outside the square. */
    private static int[] direction(Random random, int horizontal, int vertical, int yOffset, double dirX, double dirZ,
        double radians) {
        double heading = Math.atan2(dirZ, dirX) - Math.PI / 2;
        double angle = heading + (2.0F * random.nextFloat() - 1.0F) * radians;
        double reach = Math.sqrt(random.nextDouble()) * Math.sqrt(2) * horizontal;
        double dx = -reach * Math.sin(angle);
        double dz = reach * Math.cos(angle);
        if (Math.abs(dx) > horizontal || Math.abs(dz) > horizontal) {
            return null;
        }
        int dy = random.nextInt(2 * vertical + 1) - vertical + yOffset;
        return new int[] { MathHelper.floor_double(dx), dy, MathHelper.floor_double(dz) };
    }

    /**
     * {@code generateRandomPosTowardDirection} and the limits after it: the offset from the mob, nudged toward its
     * home, or null outside the world or, for a mob near its home, outside it.
     */
    private static int[] toward(EntityLiving mob, int horizontal, boolean restricted, int[] offset) {
        if (offset == null) {
            return null;
        }
        int dx = offset[0];
        int dz = offset[2];
        EntityCreature creature = mob instanceof EntityCreature ? (EntityCreature) mob : null;
        if (creature != null && creature.hasHome() && horizontal > 1) {
            Random random = mob.getRNG();
            net.minecraft.util.ChunkCoordinates home = creature.getHomePosition();
            dx += mob.posX > home.posX ? -random.nextInt(horizontal / 2) : random.nextInt(horizontal / 2);
            dz += mob.posZ > home.posZ ? -random.nextInt(horizontal / 2) : random.nextInt(horizontal / 2);
        }
        int x = MathHelper.floor_double(dx + mob.posX);
        int y = MathHelper.floor_double(offset[1] + mob.posY);
        int z = MathHelper.floor_double(dz + mob.posZ);
        if (y < 0 || y > mob.worldObj.getHeight() || restricted && !creature.isWithinHomeDistance(x, y, z)) {
            return null;
        }
        return new int[] { x, y, z };
    }

    /** {@code GoalUtils.mobRestricted}: whether the mob is near enough its home to keep to it. */
    private static boolean restricted(EntityLiving mob, int horizontal) {
        if (!(mob instanceof EntityCreature) || !((EntityCreature) mob).hasHome()) {
            return false;
        }
        EntityCreature creature = (EntityCreature) mob;
        net.minecraft.util.ChunkCoordinates home = creature.getHomePosition();
        double reach = creature.func_110174_bM() + horizontal + 1.0D;
        return mob.getDistanceSq(home.posX + 0.5, home.posY + 0.5, home.posZ + 0.5) < reach * reach;
    }

    private static boolean isSolid(World world, int x, int y, int z) {
        return world.getBlock(x, y, z)
            .getMaterial()
            .isSolid();
    }

    /** {@code moveUpOutOfSolid}. */
    private static int[] upOutOfSolid(World world, int[] at) {
        int y = at[1];
        while (y < world.getHeight() && isSolid(world, at[0], y, at[2])) {
            y++;
        }
        return new int[] { at[0], y, at[2] };
    }

    /** {@code moveUpToAboveSolid}: out of the solid block and on up to {@code above} more blocks of open air. */
    private static int[] upToAboveSolid(World world, int[] at, int above) {
        if (!isSolid(world, at[0], at[1], at[2])) {
            return at;
        }
        int clear = upOutOfSolid(world, at)[1];
        int y = clear;
        while (y < world.getHeight() && y - clear < above && !isSolid(world, at[0], y + 1, at[2])) {
            y++;
        }
        return new int[] { at[0], y, at[2] };
    }

    private static boolean isWater(World world, int[] at) {
        return world.getBlock(at[0], at[1], at[2])
            .getMaterial() == Material.water;
    }

    /**
     * Whether a modern mob's path would cost extra there, by its default penalties: in liquid, leaves, fences, fire,
     * cactus or webs, or over fire, lava or cactus.
     */
    private static boolean hasMalus(World world, int[] at) {
        Block block = world.getBlock(at[0], at[1], at[2]);
        Block below = world.getBlock(at[0], at[1] - 1, at[2]);
        return block.getMaterial()
            .isLiquid() || block instanceof BlockLeavesBase
            || block instanceof BlockFence
            || block == Blocks.fire
            || block == Blocks.cactus
            || block == Blocks.web
            || below == Blocks.fire
            || below == Blocks.cactus
            || below.getMaterial() == Material.lava;
    }
}
