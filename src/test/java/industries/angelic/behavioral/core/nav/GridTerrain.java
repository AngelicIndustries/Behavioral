package industries.angelic.behavioral.core.nav;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** A test world: solid up to y 63, open above, with whatever cells a test sets. */
final class GridTerrain implements Terrain {

    static final int GROUND = 64;

    private final Map<Long, Cell> cells = new HashMap<>();
    private final Set<Long> shade = new HashSet<>();
    private boolean sunny;

    GridTerrain set(int x, int y, int z, Cell cell) {
        cells.put(Voxel.pack(x, y, z), cell);
        return this;
    }

    GridTerrain fill(int x1, int y1, int z1, int x2, int y2, int z2, Cell cell) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    set(x, y, z, cell);
                }
            }
        }
        return this;
    }

    /** Everything sees the sky except the shaded columns. */
    GridTerrain sunny() {
        sunny = true;
        return this;
    }

    GridTerrain shade(int x1, int z1, int x2, int z2) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                shade.add(Voxel.pack(x, 0, z));
            }
        }
        return this;
    }

    @Override
    public Cell cell(int x, int y, int z) {
        Cell cell = cells.get(Voxel.pack(x, y, z));
        if (cell != null) {
            return cell;
        }
        return y < GROUND ? Cell.SOLID : Cell.OPEN;
    }

    @Override
    public boolean seesSky(int x, int y, int z) {
        return sunny && !shade.contains(Voxel.pack(x, 0, z));
    }
}
