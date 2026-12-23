package industries.angelic.behavioral.entity.body;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * The collision boxes of the blocks in a box, as {@code World.func_147461_a} finds them, but read from each chunk once
 * rather than looked up block by block, and skipping air without asking it: a long body checks hundreds of blocks a
 * tick.
 */
final class BlockBoxes {

    private BlockBoxes() {}

    /**
     * Adds the collision boxes that meet the box, of blocks in loaded chunks, to {@code out}.
     *
     * @param first stop at the first block that meets it
     * @return whether any does
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    static boolean collect(World world, AxisAlignedBB box, List out, boolean first) {
        int minX = MathHelper.floor_double(box.minX), maxX = MathHelper.floor_double(box.maxX + 1);
        int minZ = MathHelper.floor_double(box.minZ), maxZ = MathHelper.floor_double(box.maxZ + 1);
        // A block below reaches up into the box when its collision box is taller than a block, as fences' are.
        int minY = Math.max(0, MathHelper.floor_double(box.minY) - 1),
            maxY = Math.min(world.getHeight(), MathHelper.floor_double(box.maxY + 1));
        boolean any = false;
        for (int x = minX; x < maxX; x++) {
            Chunk chunk = null;
            int chunkZ = Integer.MIN_VALUE;
            for (int z = minZ; z < maxZ; z++) {
                if (z >> 4 != chunkZ) {
                    chunkZ = z >> 4;
                    chunk = world.blockExists(x, 64, z) ? world.getChunkFromChunkCoords(x >> 4, chunkZ) : null;
                }
                if (chunk == null) continue;
                // Over the highest solid block or liquid there is at most something thin on it, as a carpet.
                int top = Math.min(maxY, chunk.getPrecipitationHeight(x & 15, z & 15) + 1);
                for (int y = minY; y < top; y++) {
                    Block block = chunk.getBlock(x & 15, y, z & 15);
                    if (block.getMaterial() == Material.air) continue;
                    int before = out.size();
                    block.addCollisionBoxesToList(world, x, y, z, box, out, null);
                    if (out.size() > before) {
                        if (first) return true;
                        any = true;
                    }
                }
            }
        }
        return any;
    }
}
