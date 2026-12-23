package industries.angelic.behavioral.entity.act;

import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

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

    /**
     * The nearest block within range passing the test, as {x, y, z}, or null. It searches outward from the mob and
     * stops at the first ring that can't do better, never tests air and never loads chunks. It is still thousands of
     * blocks when nothing passes: wait a few seconds after a failure.
     */
    public static int[] nearest(EntityLiving mob, int horizontal, int vertical, Predicate<int[]> test) {
        World world = mob.worldObj;
        int cx = MathHelper.floor_double(mob.posX);
        int cy = MathHelper.floor_double(mob.posY);
        int cz = MathHelper.floor_double(mob.posZ);
        int bottom = Math.max(0, cy - vertical);
        int top = Math.min(world.getHeight() - 1, cy + vertical);
        int[] best = null;
        int bestDistance = Integer.MAX_VALUE;
        int[] probe = new int[3];
        for (int r = 0; r <= horizontal && r * r < bestDistance; r++) {
            for (int dx = -r; dx <= r; dx++) {
                // The ring's two edges along z whole, only the ends of the rows between them.
                for (int dz = -r; dz <= r; dz += Math.abs(dx) == r ? 1 : 2 * r) {
                    int x = cx + dx;
                    int z = cz + dz;
                    if (!world.blockExists(x, 0, z)) {
                        continue;
                    }
                    Chunk chunk = world.getChunkFromBlockCoords(x, z);
                    if (chunk.getAreLevelsEmpty(bottom, top)) {
                        continue;
                    }
                    for (int y = bottom; y <= top; y++) {
                        int distance = dx * dx + (y - cy) * (y - cy) + dz * dz;
                        if (distance >= bestDistance || chunk.getBlock(x & 15, y, z & 15) == Blocks.air) {
                            continue;
                        }
                        probe[0] = x;
                        probe[1] = y;
                        probe[2] = z;
                        if (test.test(probe)) {
                            best = probe.clone();
                            bestDistance = distance;
                        }
                    }
                }
            }
        }
        return best;
    }
}
