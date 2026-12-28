package industries.angelic.behavioral.core.nav;

/**
 * An amphibious body: valid wherever either mobility is, moving the way each one allows from the nodes valid for it,
 * and changing over with a one-block step up, down or sideways. A body taller than one cell also changes over by
 * rising or sinking straight by up to its height, e.g. diving from the surface: a swimmer must be wholly under water,
 * while a walker floats with its feet in the top layer or stands on the water, up to a body's height above it. Both
 * have the same footprint and height.
 */
public final class Either implements Mobility {

    private static final int[][] AXES = { { 0, -1, 0 }, { 0, 1, 0 }, { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 },
        { 0, 0, -1 } };

    private final Mobility first;
    private final Mobility second;

    private Either(Mobility first, Mobility second) {
        if (first.footprint() != second.footprint() || first.height() != second.height()) {
            throw new IllegalArgumentException("Both mobilities must have the same size");
        }
        this.first = first;
        this.second = second;
    }

    /**
     * The second is sized to the first if they differ, since a profile sizes both to each body anyway, so
     * {@code Either.of(Ground.walker(), Free.swimmer())} works as it reads.
     */
    public static Mobility of(Mobility first, Mobility second) {
        if (first.footprint() != second.footprint() || first.height() != second.height()) {
            // Cells are a body's size in blocks plus one, rounded down.
            second = second.resized(first.footprint() - 0.5f, first.height() - 0.5f);
        }
        return new Either(first, second);
    }

    @Override
    public int footprint() {
        return first.footprint();
    }

    @Override
    public int height() {
        return first.height();
    }

    @Override
    public boolean climbsWalls() {
        return first.climbsWalls() || second.climbsWalls();
    }

    @Override
    public boolean costsExtra(Terrain terrain, int x, int y, int z) {
        // Only a mode usable at this node can waive another mode's penalty.
        boolean a = first.costsExtra(terrain, x, y, z);
        boolean b = second.costsExtra(terrain, x, y, z);
        if (a == b) return a;
        return !(a ? second : first).valid(terrain, x, y, z);
    }

    @Override
    public boolean valid(Terrain terrain, int x, int y, int z) {
        return first.valid(terrain, x, y, z) || second.valid(terrain, x, y, z);
    }

    @Override
    public boolean passable(Cell cell) {
        return first.passable(cell) || second.passable(cell);
    }

    @Override
    public void neighbors(Terrain terrain, int x, int y, int z, Neighbors out) {
        boolean inFirst = first.valid(terrain, x, y, z);
        boolean inSecond = second.valid(terrain, x, y, z);
        if (inFirst) {
            first.neighbors(terrain, x, y, z, out);
        }
        if (inSecond) {
            second.neighbors(terrain, x, y, z, out);
        }
        for (int[] d : AXES) {
            int nx = x + d[0];
            int ny = y + d[1];
            int nz = z + d[2];
            boolean changesOver = inFirst && !inSecond ? second.valid(terrain, nx, ny, nz)
                : inSecond && !inFirst && first.valid(terrain, nx, ny, nz);
            if (changesOver) {
                out.add(nx, ny, nz, 1.0);
            }
        }
        if (inFirst != inSecond) {
            // No longer than the body, so every cell passed through is one of where it starts or ends.
            Mobility other = inFirst ? second : first;
            int most = height();
            for (int sign = -1; sign <= 1; sign += 2) {
                for (int k = 2; k <= most; k++) {
                    if (other.valid(terrain, x, y + sign * k, z)) {
                        out.add(x, y + sign * k, z, k);
                        break;
                    }
                }
            }
        }
    }

    @Override
    public Mobility resized(float width, float bodyHeight) {
        return new Either(first.resized(width, bodyHeight), second.resized(width, bodyHeight));
    }

    @Override
    public boolean threeDimensional() {
        return first.threeDimensional() || second.threeDimensional();
    }
}
