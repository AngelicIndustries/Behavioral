package industries.angelic.behavioral.compat.alexsmobs.goal;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/** Block checks the water goals share. */
final class Water {

    private Water() {}

    static boolean isWater(World world, int x, int y, int z) {
        return world.getBlock(x, y, z)
            .getMaterial() == Material.water;
    }

    static boolean isLiquid(World world, int x, int y, int z) {
        return world.getBlock(x, y, z)
            .getMaterial()
            .isLiquid();
    }

    static boolean isAir(World world, int x, int y, int z) {
        return world.isAirBlock(x, y, z);
    }

    /** Whether the feet of the mob are in water, as modern's {@code getFluidState(blockPosition()).is(WATER)}. */
    static boolean feetInWater(EntityLiving mob) {
        return isWater(
            mob.worldObj,
            MathHelper.floor_double(mob.posX),
            MathHelper.floor_double(mob.boundingBox.minY),
            MathHelper.floor_double(mob.posZ));
    }

    /** Whether any block in the box from (x1, y1, z1) to (x2, y2, z2) is water. */
    static boolean anyWater(World world, int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    if (isWater(world, x, y, z)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * {@code findSurfaceTarget}: the top liquid block above the mob, where its feet go to surface, if open air is
     * above it; else null.
     */
    static Vec3 surface(EntityLiving mob) {
        World world = mob.worldObj;
        int x = MathHelper.floor_double(mob.posX);
        int y = MathHelper.floor_double(mob.posY);
        int z = MathHelper.floor_double(mob.posZ);
        while (y < world.getHeight() && isLiquid(world, x, y, z)) {
            y++;
        }
        Block top = world.getBlock(x, y - 1, z);
        if (!top.getMaterial()
            .isLiquid() || !isAir(world, x, y, z) || !isAir(world, x, y + 1, z)) {
            return null;
        }
        return Vec3.createVectorHelper(x + 0.5, y - 1, z + 0.5);
    }
}
