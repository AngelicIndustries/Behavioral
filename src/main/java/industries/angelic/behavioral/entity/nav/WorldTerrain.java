package industries.angelic.behavioral.entity.nav;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.nav.Cell;
import industries.angelic.behavioral.core.nav.SearchCache;
import industries.angelic.behavioral.core.nav.Terrain;
import industries.angelic.behavioral.core.nav.Voxel;

/**
 * A world as navigation cells, classified the way vanilla's path finder sees blocks. Cells in chunks that aren't
 * loaded count as solid, so a search never loads chunks. Caches what it reads; make a new one when the world may
 * have changed.
 */
public final class WorldTerrain implements Terrain {

    private final World world;
    private final Map<Long, Cell> cells;

    public WorldTerrain(World world) {
        this(world, new HashMap<>());
    }

    private WorldTerrain(World world, Map<Long, Cell> cells) {
        this.world = world;
        this.cells = cells;
    }

    /** PathSearch and TurningSearch already use SearchCache. Keep a single copy of each cell. */
    static Terrain forSearch(World world) {
        return SearchCache.of(new WorldTerrain(world, null));
    }

    @Override
    public Cell cell(int x, int y, int z) {
        if (y < 0 || y > maxY()) {
            return y < 0 ? Cell.SOLID : Cell.OPEN;
        }
        if (cells == null) return read(x, y, z);
        long key = Voxel.pack(x, y, z);
        Cell cell = cells.get(key);
        if (cell == null) {
            cell = read(x, y, z);
            cells.put(key, cell);
        }
        return cell;
    }

    private Cell read(int x, int y, int z) {
        return world.blockExists(x, y, z) ? classify(world, x, y, z) : Cell.SOLID;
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
        Block block = world.getBlock(x, y, z);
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
        return Cell.OPEN;
    }
}
