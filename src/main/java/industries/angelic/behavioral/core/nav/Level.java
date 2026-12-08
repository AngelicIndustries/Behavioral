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

    private Level(Mobility inner) {
        if (!inner.threeDimensional()) {
            throw new IllegalArgumentException("Only a swimmer or flyer is planned in layers");
        }
        this.inner = inner;
    }

    public static Level of(Mobility inner) {
        return new Level(inner);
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
        boolean valid = inner.valid(terrain, x, y, z);
        if (cache != null) {
            cache.remember(this, x, y, z, valid ? 1 : 0);
        }
        return valid;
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

    @Override
    public double settle(Terrain terrain, double x, double y, double z) {
        return inner.settle(terrain, x, y, z);
    }

    @Override
    public long snap(Terrain terrain, double x, double y, double z) {
        return inner.snap(terrain, x, y, z);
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
        return new Level(inner.resized(width, bodyHeight));
    }
}
