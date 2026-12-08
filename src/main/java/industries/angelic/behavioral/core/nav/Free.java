package industries.angelic.behavioral.core.nav;

import java.util.EnumSet;
import java.util.Set;

/**
 * Moving freely in three dimensions through a set of cell kinds: air for flyers, water for swimmers. A node is valid
 * where every cell of the body is one of those kinds. Steps go to all 26 neighbours without cutting corners.
 * Immutable.
 */
public final class Free implements Mobility {

    private static final int[][] DIRECTIONS = directions();

    private final int footprint;
    private final int height;
    private final Set<Cell> medium;
    private final int minClearance;

    private Free(int footprint, int height, Set<Cell> medium, int minClearance) {
        if (footprint < 1 || height < 1 || medium.isEmpty()) {
            throw new IllegalArgumentException("Footprint and height must be positive and the medium not empty");
        }
        this.footprint = footprint;
        this.height = height;
        this.medium = EnumSet.copyOf(medium);
        this.minClearance = minClearance;
    }

    /** Flies through air, open doors, plants and the like. */
    public static Free flyer() {
        return new Free(1, 1, EnumSet.of(Cell.OPEN, Cell.CLIMBABLE, Cell.WOODEN_DOOR_OPEN, Cell.RAIL), 0);
    }

    /** Swims through water only. */
    public static Free swimmer() {
        return new Free(1, 1, EnumSet.of(Cell.WATER), 0);
    }

    public Free sized(float width, float bodyHeight) {
        return new Free(Ground.cells(width), Ground.cells(bodyHeight), medium, minClearance);
    }

    @Override
    public Free resized(float width, float bodyHeight) {
        return sized(width, bodyHeight);
    }

    public Free withCells(int footprint, int height) {
        return new Free(footprint, height, medium, minClearance);
    }

    /** Adds cell kinds the body can move through, e.g. lava for a fire-proof swimmer. */
    public Free alsoThrough(Cell... cells) {
        Set<Cell> wider = EnumSet.copyOf(medium);
        for (Cell cell : cells) {
            wider.add(cell);
        }
        return new Free(footprint, height, wider, minClearance);
    }

    /** Keeps the body at least this many cells above the floor, e.g. for big flyers that shouldn't scrape it. */
    public Free withGroundClearance(int cells) {
        return new Free(footprint, height, medium, cells);
    }

    @Override
    public int footprint() {
        return footprint;
    }

    @Override
    public int height() {
        return height;
    }

    @Override
    public boolean threeDimensional() {
        return true;
    }

    @Override
    public boolean passable(Cell cell) {
        return medium.contains(cell);
    }

    @Override
    public boolean valid(Terrain terrain, int x, int y, int z) {
        if (y < terrain.minY() || y + height - 1 > terrain.maxY()) {
            return false;
        }
        for (int i = x; i < x + footprint; i++) {
            for (int k = z; k < z + footprint; k++) {
                for (int j = y; j < y + height; j++) {
                    if (!medium.contains(terrain.cell(i, j, k))) {
                        return false;
                    }
                }
                for (int j = y - minClearance; j < y; j++) {
                    if (!medium.contains(terrain.cell(i, j, k))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    @Override
    public void neighbors(Terrain terrain, int x, int y, int z, Neighbors out) {
        // Each neighbour is checked once: the corner checks of the diagonal steps are among them, and a big body's
        // check reads many cells.
        boolean[] valid = new boolean[27];
        for (int[] d : DIRECTIONS) {
            valid[index(d[0], d[1], d[2])] = valid(terrain, x + d[0], y + d[1], z + d[2]);
        }
        for (int[] d : DIRECTIONS) {
            if (!valid[index(d[0], d[1], d[2])] || !noCornerCut(valid, d)) {
                continue;
            }
            out.add(x + d[0], y + d[1], z + d[2], Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]));
        }
    }

    private static int index(int dx, int dy, int dz) {
        return (dx + 1) * 9 + (dy + 1) * 3 + dz + 1;
    }

    /** A diagonal step also needs every axis-aligned part of it to be clear. */
    private static boolean noCornerCut(boolean[] valid, int[] d) {
        int axes = (d[0] != 0 ? 1 : 0) + (d[1] != 0 ? 1 : 0) + (d[2] != 0 ? 1 : 0);
        if (axes < 2) {
            return true;
        }
        for (int mask = 1; mask < 7; mask++) {
            int dx = (mask & 1) != 0 ? d[0] : 0;
            int dy = (mask & 2) != 0 ? d[1] : 0;
            int dz = (mask & 4) != 0 ? d[2] : 0;
            boolean partial = (dx != 0 || dy != 0 || dz != 0) && !(dx == d[0] && dy == d[1] && dz == d[2]);
            if (partial && !valid[index(dx, dy, dz)]) {
                return false;
            }
        }
        return true;
    }

    private static int[][] directions() {
        int[][] directions = new int[26][];
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        directions[n++] = new int[] { dx, dy, dz };
                    }
                }
            }
        }
        return directions;
    }
}
