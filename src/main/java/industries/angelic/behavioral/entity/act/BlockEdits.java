package industries.angelic.behavioral.entity.act;

import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * Changing blocks the way a well-behaved mob should: never without the {@code mobGriefing} game rule, never blocks
 * the block itself or other mods forbid through Forge's {@code canEntityDestroy}, never unbreakable ones. For
 * termites, ogres, golems smashing terrain, mobs eating crops or raiding chests.
 */
public final class BlockEdits {

    private BlockEdits() {}

    /** Whether the mob may break the block at (x, y, z). */
    public static boolean mayBreak(EntityLiving mob, int x, int y, int z) {
        World world = mob.worldObj;
        Block block = world.getBlock(x, y, z);
        return world.getGameRules()
            .getGameRuleBooleanValue("mobGriefing") && !block.isAir(world, x, y, z)
            && block.getBlockHardness(world, x, y, z) >= 0
            && block.canEntityDestroy(world, x, y, z, mob);
    }

    /**
     * Breaks the block if the mob may, with the usual particles and sound.
     *
     * @return whether it broke
     */
    public static boolean breakBlock(EntityLiving mob, int x, int y, int z, boolean drop) {
        if (!mayBreak(mob, x, y, z)) {
            return false;
        }
        return mob.worldObj.func_147480_a(x, y, z, drop);
    }

    /** The nearest block within range passing the test, as {x, y, z}, or null; searches outward from the mob. */
    public static int[] nearest(EntityLiving mob, int horizontal, int vertical, Predicate<int[]> test) {
        int cx = MathHelper.floor_double(mob.posX);
        int cy = MathHelper.floor_double(mob.posY);
        int cz = MathHelper.floor_double(mob.posZ);
        int[] best = null;
        double bestDistance = Double.MAX_VALUE;
        int[] probe = new int[3];
        for (int dx = -horizontal; dx <= horizontal; dx++) {
            for (int dz = -horizontal; dz <= horizontal; dz++) {
                for (int dy = -vertical; dy <= vertical; dy++) {
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance >= bestDistance) {
                        continue;
                    }
                    probe[0] = cx + dx;
                    probe[1] = cy + dy;
                    probe[2] = cz + dz;
                    if (test.test(probe)) {
                        best = probe.clone();
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }
}
