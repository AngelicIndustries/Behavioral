package industries.angelic.behavioral.entity.nav;

import java.lang.ref.WeakReference;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import industries.angelic.behavioral.core.nav.Cell;
import industries.angelic.behavioral.core.nav.SearchCache;
import industries.angelic.behavioral.core.nav.Terrain;

/**
 * A world as navigation cells, classified the way vanilla's path finder sees blocks. Cells in chunks that aren't
 * loaded count as solid, so a search never loads chunks. Reads the world afresh each time;
 * {@link #cached} remembers.
 */
public final class WorldTerrain implements Terrain {

    /** Weak, so it never keeps a world loaded. */
    private static WeakReference<WorldTerrain> latest = new WeakReference<>(null);

    private static long revision;

    private final World world;
    private final long tick;
    private Terrain cache;
    private Chunk chunk;

    public WorldTerrain(World world) {
        this.world = world;
        this.tick = world.getTotalWorldTime();
    }

    /**
     * The world remembering what was read, shared by everything on the server thread that asks in the same tick, until
     * a block changes.
     */
    public static Terrain cached(World world) {
        WorldTerrain last = latest.get();
        if (last == null || last.world != world || last.tick != world.getTotalWorldTime()) {
            last = new WorldTerrain(world);
            last.cache = SearchCache.of(last);
            latest = new WeakReference<>(last);
        }
        return last.cache;
    }

    /** A block changed: the next {@link #cached} terrain starts over. */
    public static void changed() {
        revision++;
        latest.clear();
    }

    /** A search can outlive the tick that supplied its terrain. Only the server thread advances this. */
    static long revision() {
        return revision;
    }

    @Override
    public Cell cell(int x, int y, int z) {
        if (y < 0 || y > maxY()) {
            return y < 0 ? Cell.SOLID : Cell.OPEN;
        }
        // Cells are asked for side by side, so mostly in one chunk after another.
        if (chunk == null || chunk.xPosition != x >> 4 || chunk.zPosition != z >> 4) {
            if (!world.blockExists(x, y, z)) return Cell.SOLID;
            chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
        }
        return classify(chunk.getBlock(x & 15, y, z & 15), world, x, y, z);
    }

    @Override
    public boolean seesSky(int x, int y, int z) {
        return world.blockExists(x, y, z) && world.canBlockSeeTheSky(x, y, z);
    }

    @Override
    public int minY() {
        return 1;
    }

    @Override
    public int maxY() {
        return world.getHeight() - 1;
    }

    /** What a block means to navigation, following vanilla 1.7.10's {@code PathFinder.func_82565_a}. */
    public static Cell classify(World world, int x, int y, int z) {
        return classify(world.getBlock(x, y, z), world, x, y, z);
    }

    private static Cell classify(Block block, World world, int x, int y, int z) {
        Material material = block.getMaterial();
        if (material == Material.air) {
            return Cell.OPEN;
        }
        if (material == Material.water) {
            return Cell.WATER;
        }
        if (material == Material.lava) {
            return Cell.LAVA;
        }
        boolean passable = block.getBlocksMovement(world, x, y, z);
        if (block instanceof BlockDoor) {
            if (material == Material.wood) {
                return passable ? Cell.WOODEN_DOOR_OPEN : Cell.WOODEN_DOOR_CLOSED;
            }
            return passable ? Cell.OPEN : Cell.SOLID;
        }
        if (block == Blocks.trapdoor) {
            return passable ? Cell.OPEN : Cell.TRAPDOOR;
        }
        int render = block.getRenderType();
        if (render == 9) {
            return Cell.RAIL;
        }
        if (!passable && (render == 11 || render == 32 || block instanceof BlockFenceGate)) {
            return Cell.FENCE;
        }
        if (!passable) {
            return Cell.SOLID;
        }
        if (material == Material.fire) {
            return Cell.DANGER;
        }
        if (block.isLadder(world, x, y, z, null)) {
            return Cell.CLIMBABLE;
        }
        // A plant can say it doesn't block movement yet stand in the way, as Plant Mega Pack's bamboo or a grown
        // cocoa pod: a body can't stand on it or walk through it.
        if (standsInTheWay(block, world, x, y, z)) {
            return Cell.FENCE;
        }
        return Cell.OPEN;
    }

    /** Its collision box rises above a step, so a body would bump into it rather than step over it. */
    private static boolean standsInTheWay(Block block, World world, int x, int y, int z) {
        AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, x, y, z);
        return box != null && box.maxY - y > 0.5D;
    }
}
