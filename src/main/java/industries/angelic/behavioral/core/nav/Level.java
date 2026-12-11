package industries.angelic.behavioral.core.nav;

/**
 * A swimmer or flyer planned in layers: it moves across at its height, a block higher or lower where the way across
 * is blocked, or straight up or down where it is, rather than every way at once. A big body that holds its depth, as
 * a whale does, then searches the layer of water it swims in rather than the whole of it, which for a body that reads
 * a hundred cells a node is most of the cost. Its paths follow the bed and the surface as a walker's follow the ground.
 * Immutable.
 */
public final class Level implements Mobility {

    private static final int[][] ACROSS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { 1, -1 }, { -1, 1 },
        { -1, -1 } };
    /** Tried in this order: across at its height first. */
    private static final int[] HEIGHTS = { 0, 1, -1 };
    /** What a step across that changes height costs on top. */
    private static final double CLIMB = 0.5;
    /** What a step straight up or down costs: it holds its depth, so changes it only where that pays. */
    private static final double RISE = 2;

    private final Mobility inner;
    /** Cells of its medium it wants above its box, or 0. */
    private final int headroom;

    private Level(Mobility inner, int headroom) {
        if (!inner.threeDimensional()) {
            throw new IllegalArgumentException("Only a swimmer or flyer is planned in layers");
        }
        this.inner = inner;
        this.headroom = headroom;
    }

    public static Level of(Mobility inner) {
        return new Level(inner, 0);
    }

    /**
     * The same, kept {@code cells} under the top of its medium, or on the bottom where it is shallower than that, for a
     * body that keeps out of sight as the colossoteus keeps under the surface: it is planned only where its motor takes
     * it, not wherever it fits.
     */
    public Level under(int cells) {
        return new Level(inner, cells);
    }

    public Mobility inner() {
        return inner;
    }

    @Override
    public int footprint() {
        return inner.footprint();
    }

    @Override
    public int height() {
        return inner.height();
    }

    @Override
    public boolean valid(Terrain terrain, int x, int y, int z) {
        SearchCache cache = terrain instanceof SearchCache ? (SearchCache) terrain : null;
        if (cache != null) {
            int known = cache.recall(this, x, y, z);
            if (known >= 0) {
                return known == 1;
            }
        }
        // Its depth first: that reads a few cells, where whether its box fits reads all of it, and the layer over the
        // one it swims in is asked about for every cell of that.
        boolean valid = (roofed(terrain, x, y, z) || bedded(terrain, x, y, z) || banked(terrain, x, y, z))
            && inner.valid(terrain, x, y, z);
        if (cache != null) {
            cache.remember(this, x, y, z, valid ? 1 : 0);
        }
        return valid;
    }

    /** Whether its medium goes on above its box as far as its headroom, at its corners and middle. */
    private boolean roofed(Terrain terrain, int x, int y, int z) {
        int w = footprint() - 1, top = y + height();
        for (int[] c : new int[][] { { 0, 0 }, { w, 0 }, { 0, w }, { w, w }, { w / 2, w / 2 } }) {
            for (int j = top; j < top + headroom; j++) {
                if (!inner.passable(terrain.cell(x + c[0], j, z + c[1]))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Whether its box rests on the bottom at a corner or its middle: where its medium is too shallow for its headroom,
     * its motor holds it there.
     */
    private boolean bedded(Terrain terrain, int x, int y, int z) {
        int w = footprint() - 1;
        for (int[] c : new int[][] { { 0, 0 }, { w, 0 }, { 0, w }, { w, w }, { w / 2, w / 2 } }) {
            if (!inner.passable(terrain.cell(x + c[0], y - 1, z + c[1]))) {
                return true;
            }
        }
        return false;
    }

    private static final int[][] AROUND = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { 1, -1 }, { -1, 1 },
        { -1, -1 } };

    /**
     * Whether the bed steps up near the foot of its box: a block at the layer under its box, where a bed it would lie
     * on is, within reach of it across, as where a lake's bed rises into a river. Nearing such a step it rises above
     * its depth, a block at
     * a time, onto the higher bed, as a whale rises nearing a shelf; without this the layer it keeps to in deep water
     * and the bed above it would never meet. Its reach is twice its headroom and two more: it never has more than its
     * headroom to rise, and rises a block every other block of its way.
     */
    private boolean banked(Terrain terrain, int x, int y, int z) {
        if (headroom == 0) {
            return false;
        }
        int w = footprint() - 1, reach = 2 * headroom + 2;
        for (int[] d : AROUND) {
            // From the corners and middle of the side that faces that way, or the one corner for a diagonal.
            for (int k = 0; k <= 2; k++) {
                int sx = d[0] > 0 ? x + w : d[0] < 0 ? x : x + k * w / 2;
                int sz = d[1] > 0 ? z + w : d[1] < 0 ? z : z + k * w / 2;
                for (int i = 1; i <= reach; i++) {
                    if (!inner.passable(terrain.cell(sx + d[0] * i, y - 1, sz + d[1] * i))) {
                        return true;
                    }
                }
                if (d[0] != 0 && d[1] != 0) {
                    break;
                }
            }
        }
        return false;
    }

    @Override
    public void neighbors(Terrain terrain, int x, int y, int z, Neighbors out) {
        for (int[] d : ACROSS) {
            boolean diagonal = d[0] != 0 && d[1] != 0;
            for (int dy : HEIGHTS) {
                int ny = y + dy;
                // A diagonal step also needs both straight steps it cuts between, at the height it goes to.
                if (valid(terrain, x + d[0], ny, z + d[1])
                    && (!diagonal || valid(terrain, x + d[0], ny, z) && valid(terrain, x, ny, z + d[1])
                        && (dy == 0 || valid(terrain, x, ny, z)))) {
                    out.add(x + d[0], ny, z + d[1], (diagonal ? Math.sqrt(2) : 1) + (dy != 0 ? CLIMB : 0));
                    break;
                }
            }
        }
        for (int dy = 1; dy >= -1; dy -= 2) {
            if (valid(terrain, x, y + dy, z)) {
                out.add(x, y + dy, z, RISE);
            }
        }
    }

    @Override
    public boolean costsExtra(Terrain terrain, int x, int y, int z) {
        return inner.costsExtra(terrain, x, y, z);
    }

    /**
     * The height to aim for to be at a point: above its depth, where it keeps its headroom or rests on the bottom below
     * the point, as its motor holds it there; a goal above every layer it is planned in would be out of reach.
     */
    @Override
    public double settle(Terrain terrain, double x, double y, double z) {
        double settled = inner.settle(terrain, x, y, z);
        if (headroom == 0) {
            return settled;
        }
        int w = footprint(), cx = Voxel.block(x - w / 2.0 + 0.5), cz = Voxel.block(z - w / 2.0 + 0.5);
        int top = Voxel.block(settled);
        for (int j = top; j >= top - headroom - height(); j--) {
            // Its depth even near a step in the bed, where it may rise above it: it does so only on its way.
            if (inner.valid(terrain, cx, j, cz) && (roofed(terrain, cx, j, cz) || bedded(terrain, cx, j, cz))) {
                return j == top ? settled : j;
            }
        }
        return settled;
    }

    /**
     * Where it fits and keeps its headroom near the point; above its depth, as after rising to strike, where it sinks
     * to, as its motor takes it down; failing that where it fits at all, which is no node it is planned at, so the
     * search finds no path from there.
     */
    @Override
    public long snap(Terrain terrain, double x, double y, double z) {
        long kept = headroom > 0 ? Mobility.super.snap(terrain, x, y, z) : Long.MIN_VALUE;
        if (kept != Long.MIN_VALUE) {
            return kept;
        }
        long fits = inner.snap(terrain, x, y, z);
        if (headroom == 0 || fits == Long.MIN_VALUE) {
            return fits;
        }
        int fx = Voxel.x(fits), fy = Voxel.y(fits), fz = Voxel.z(fits);
        for (int j = fy - 1; j >= fy - headroom && inner.valid(terrain, fx, j, fz); j--) {
            if (valid(terrain, fx, j, fz)) {
                return Voxel.pack(fx, j, fz);
            }
        }
        return fits;
    }

    @Override
    public boolean passable(Cell cell) {
        return inner.passable(cell);
    }

    /** Planned in layers, followed as a walker's path is. */
    @Override
    public boolean threeDimensional() {
        return false;
    }

    @Override
    public boolean climbsFreely() {
        return true;
    }

    @Override
    public Mobility resized(float width, float bodyHeight) {
        return new Level(inner.resized(width, bodyHeight), headroom);
    }
}
