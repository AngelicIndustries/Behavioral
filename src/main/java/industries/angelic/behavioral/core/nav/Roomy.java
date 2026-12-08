package industries.angelic.behavioral.core.nav;

/**
 * A mobility that keeps a big body off walls where it can. A node's room is about how many cells the body's box could
 * shift sideways before it met a cell it can't be in, measured along rays from the middles of the box's sides and from
 * its corners, at its bottom and top, and remembered for the search: a shaping of costs, not a check that it fits.
 * Steps cost more the less room they leave under the room wanted, so paths keep to the
 * middle of rivers and corridors, as Dolgov et al.'s Voronoi field does, and nodes with less than a minimum are out,
 * as in Harabor and Botea's clearance-annotated search. Immutable.
 */
public final class Roomy implements Mobility {

    /** The directions out from the box's corners. */
    private static final int[][] DIAGONALS = { { 1, 1 }, { 1, -1 }, { -1, 1 }, { -1, -1 } };

    private final Mobility inner;
    private final int wanted;
    private final int minimum;
    private final double weight;

    private Roomy(Mobility inner, int wanted, int minimum, double weight) {
        if (wanted < 1 || minimum < 0 || minimum > wanted || weight < 0) {
            throw new IllegalArgumentException("Room wanted must be positive and at least the minimum");
        }
        this.inner = inner;
        this.wanted = wanted;
        this.minimum = minimum;
        this.weight = weight;
    }

    /**
     * @param wanted  cells of room beyond which a node costs nothing extra, e.g. the body's turning radius
     * @param minimum cells of room a node needs at all
     * @param weight  how much more a step with no room costs than an open one: 1 doubles it
     */
    public static Roomy of(Mobility inner, int wanted, int minimum, double weight) {
        return new Roomy(inner, wanted, minimum, weight);
    }

    public Mobility inner() {
        return inner;
    }

    /** The same room kept, for another mobility, e.g. the inner one with its doors shut. */
    public Roomy around(Mobility other) {
        return new Roomy(other, wanted, minimum, weight);
    }

    /** Cells of room wanted. */
    public int wanted() {
        return wanted;
    }

    /** Cells of room a node needs at all. */
    public int minimum() {
        return minimum;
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
        return inner.valid(terrain, x, y, z) && (minimum == 0 || room(terrain, x, y, z) >= minimum);
    }

    @Override
    public void neighbors(Terrain terrain, int x, int y, int z, Neighbors out) {
        inner.neighbors(terrain, x, y, z, (nx, ny, nz, cost) -> {
            int room = room(terrain, nx, ny, nz);
            if (room >= minimum) {
                out.add(nx, ny, nz, cost * factor(room));
            }
        });
    }

    /** What a step into a node costs over one in the open: more the less room it leaves under the room wanted. */
    public double costFactor(Terrain terrain, int x, int y, int z) {
        return factor(room(terrain, x, y, z));
    }

    private double factor(int room) {
        return 1 + weight * (wanted - room) / wanted;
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

    @Override
    public boolean threeDimensional() {
        return inner.threeDimensional();
    }

    @Override
    public boolean climbsWalls() {
        return inner.climbsWalls();
    }

    @Override
    public boolean climbsFreely() {
        return inner.climbsFreely();
    }

    @Override
    public Mobility resized(float width, float bodyHeight) {
        return new Roomy(inner.resized(width, bodyHeight), wanted, minimum, weight);
    }

    /** Cells of room the body's box has at a node, up to the room wanted; remembered for the search. */
    public int room(Terrain terrain, int x, int y, int z) {
        SearchCache cache = terrain instanceof SearchCache ? (SearchCache) terrain : null;
        if (cache != null) {
            int known = cache.recall(this, x, y, z);
            if (known >= 0) {
                return known;
            }
        }
        int room = measure(terrain, x, y, z);
        if (cache != null) {
            cache.remember(this, x, y, z, room);
        }
        return room;
    }

    private int measure(Terrain terrain, int x, int y, int z) {
        int w = footprint();
        int room = wanted;
        // Straight out from the middle of each side.
        int a = w / 2;
        room = Math.min(room, ray(terrain, x + w - 1, y, z + a, 1, 0, room));
        room = Math.min(room, ray(terrain, x, y, z + a, -1, 0, room));
        room = Math.min(room, ray(terrain, x + a, y, z + w - 1, 0, 1, room));
        room = Math.min(room, ray(terrain, x + a, y, z, 0, -1, room));
        if (room == 0) {
            return 0;
        }
        // Out from each corner, a diagonal step counting as one and a half cells.
        for (int[] d : DIAGONALS) {
            int cx = d[0] > 0 ? x + w - 1 : x;
            int cz = d[1] > 0 ? z + w - 1 : z;
            int steps = ray(terrain, cx, y, cz, d[0], d[1], (room * 2 + 2) / 3);
            room = Math.min(room, steps * 3 / 2);
        }
        return room;
    }

    /** Free cells beyond (x, z) in a direction, up to {@code limit}, at the body's bottom and top. */
    private int ray(Terrain terrain, int x, int y, int z, int dx, int dz, int limit) {
        int top = y + height() - 1;
        for (int k = 1; k <= limit; k++) {
            int cx = x + dx * k;
            int cz = z + dz * k;
            if (!inner.passable(terrain.cell(cx, y, cz)) || !inner.passable(terrain.cell(cx, top, cz))) {
                return k - 1;
            }
        }
        return limit;
    }
}
