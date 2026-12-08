package industries.angelic.behavioral.core.nav;

/**
 * How one body moves through cells: which nodes it can occupy and where it can go from each. A node is the
 * min-corner cell of the body's footprint, like vanilla's path points: a body {@link #footprint()} cells wide and
 * {@link #height()} cells tall at node (x, y, z) fills x..x+w-1, y..y+h-1, z..z+w-1, and its feet are centred at
 * (x + w/2, y, z + w/2). Immutable.
 */
public interface Mobility {

    /** Footprint width in cells. */
    int footprint();

    /** Height in cells. */
    int height();

    /** Whether the body can be at this node: it fits, and walkers have something to stand on. */
    boolean valid(Terrain terrain, int x, int y, int z);

    /** Reports every node reachable in one step, with its cost. Only called for valid nodes. */
    void neighbors(Terrain terrain, int x, int y, int z, Neighbors out);

    /**
     * Whether a step to this node costs more than open ground, such as water for a walker that pays for it. Path
     * followers don't cut straight across such nodes, so they keep to the way the search chose round them.
     */
    default boolean costsExtra(Terrain terrain, int x, int y, int z) {
        return false;
    }

    /**
     * The height to aim for to be at a point: the point's own for most bodies, the floor below it for one that sinks
     * and can't stay in midwater.
     */
    default double settle(Terrain terrain, double x, double y, double z) {
        return y;
    }

    /**
     * Whether the body can be inside one cell of this kind, for measuring how much room it has: open cells for most
     * bodies, water for swimmers.
     */
    default boolean passable(Cell cell) {
        return cell.isOpen();
    }

    /** True for swimmers and flyers, which move freely in three dimensions. */
    boolean threeDimensional();

    /**
     * Whether it may rise or sink where it likes, as a swimmer or flyer does, rather than only where the ground does:
     * true for one planned in {@link Level layers} too.
     */
    default boolean climbsFreely() {
        return threeDimensional();
    }

    /** Whether the body climbs the walls it walks into, as vanilla spiders do. */
    default boolean climbsWalls() {
        return false;
    }

    /** The same mobility for a body of this size in blocks. */
    Mobility resized(float width, float bodyHeight);

    /**
     * The node to start from when the body's feet are centred at (x, y, z), or {@link Long#MIN_VALUE} if no valid
     * node is near. Walkers check below and above for the floor; others look around the position.
     */
    default long snap(Terrain terrain, double x, double y, double z) {
        int w = footprint();
        int cx = Voxel.block(x - w / 2.0 + 0.5);
        int cy = Voxel.block(y + 0.5);
        int cz = Voxel.block(z - w / 2.0 + 0.5);
        int[] dys = { 0, -1, 1, -2, 2 };
        for (int dy : dys) {
            if (valid(terrain, cx, cy + dy, cz)) {
                return Voxel.pack(cx, cy + dy, cz);
            }
        }
        for (int dy : dys) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if ((dx != 0 || dz != 0) && valid(terrain, cx + dx, cy + dy, cz + dz)) {
                        return Voxel.pack(cx + dx, cy + dy, cz + dz);
                    }
                }
            }
        }
        return Long.MIN_VALUE;
    }

    @FunctionalInterface
    interface Neighbors {

        void add(int x, int y, int z, double cost);
    }
}
