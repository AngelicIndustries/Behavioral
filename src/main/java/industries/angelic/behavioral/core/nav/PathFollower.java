package industries.angelic.behavioral.core.nav;

/**
 * Follows a {@link Path}: advances past the nodes the body has reached, cuts straight to the farthest node within
 * {@link #LOOKAHEAD} that it can reach in a straight line, and notices when the body stops making progress. The
 * caller moves the body toward {@link #targetX()}, {@link #targetY()}, {@link #targetZ()}. A wall climber heading
 * for a node above it aims into the wall beside that node instead, since it climbs only what it walks into.
 */
public final class PathFollower {

    /** How many nodes ahead a straight line may skip. */
    public static final int LOOKAHEAD = 8;
    private static final double SAMPLE_STEP = 0.25;

    private final Path path;
    private final Mobility mobility;
    private final double halfWidth;
    private final double reach;
    /** How near the last node a body has to get, however wide. */
    private static final double FINAL_REACH = 0.5;
    private int stuckInterval = 60;
    private double minProgress = 1.0;
    private int index;
    private int ticks;
    private int lastCheck;
    private int reachedAtCheck;
    /** Nodes reached by walking, not skipped by straight lines; the measure of progress. */
    private int reached;
    private double checkX;
    private double checkY;
    private double checkZ;
    private boolean stuck;
    private boolean started;
    private double leanX;
    private double leanZ;

    /** @param bodyWidth the body's real width in blocks, for checking straight lines */
    public PathFollower(Path path, Mobility mobility, double bodyWidth) {
        this.path = path;
        this.mobility = mobility;
        this.halfWidth = bodyWidth / 2.0;
        this.reach = Math.max(0.5, mobility.footprint() / 2.0);
    }

    /** Stuck when the body moved less than {@code minBlocks} and reached no node in {@code intervalTicks}. */
    public PathFollower withStuckCheck(int intervalTicks, double minBlocks) {
        this.stuckInterval = intervalTicks;
        this.minProgress = minBlocks;
        return this;
    }

    public Path path() {
        return path;
    }

    public int index() {
        return index;
    }

    public boolean isFinished() {
        return index >= path.length();
    }

    public boolean isStuck() {
        return stuck;
    }

    /**
     * Updates progress from where the body's feet are.
     *
     * @return true while there is a node left to walk to
     */
    public boolean update(Terrain terrain, double x, double y, double z) {
        if (stuck) {
            return false;
        }
        if (!started) {
            started = true;
            // The start node is where the body already is.
            if (path.length() > 1) {
                index = 1;
            }
            mark(x, y, z);
        }
        ticks++;
        for (int j = Math.min(path.length() - 1, index + 2); j >= index; j--) {
            if (reached(j, x, y, z)) {
                index = j + 1;
                reached++;
                break;
            }
        }
        if (index >= path.length()) {
            return false;
        }
        for (int j = Math.min(path.length() - 1, index + LOOKAHEAD); j > index; j--) {
            if (straight(terrain, x, y, z, j)) {
                index = j;
                break;
            }
        }
        lean(terrain, x, y, z);
        if (ticks - lastCheck >= stuckInterval) {
            double dx = x - checkX;
            double dy = y - checkY;
            double dz = z - checkZ;
            if (reached == reachedAtCheck && dx * dx + dy * dy + dz * dz < minProgress * minProgress) {
                stuck = true;
                return false;
            }
            mark(x, y, z);
        }
        return true;
    }

    private void mark(double x, double y, double z) {
        lastCheck = ticks;
        reachedAtCheck = reached;
        checkX = x;
        checkY = y;
        checkZ = z;
    }

    public double targetX() {
        return path.centerX(Math.min(index, path.length() - 1)) + leanX;
    }

    public double targetY() {
        return path.centerY(Math.min(index, path.length() - 1));
    }

    public double targetZ() {
        return path.centerZ(Math.min(index, path.length() - 1)) + leanZ;
    }

    /**
     * For a wall climber whose next node is above its feet: the step from that node's middle to just inside the wall
     * beside it, the wall nearest the body when there are several. Aiming at the middle, it would stand under the node
     * for good; vanilla spiders and modern climbers get up a wall by walking into it.
     */
    private void lean(Terrain terrain, double x, double y, double z) {
        leanX = 0;
        leanZ = 0;
        int i = Math.min(index, path.length() - 1);
        int nx = path.x(i);
        int ny = path.y(i);
        int nz = path.z(i);
        if (!mobility.climbsWalls() || ny <= Voxel.block(y + 1e-3)) {
            return;
        }
        int w = path.footprint();
        double into = w / 2.0 + 0.1;
        double best = Double.MAX_VALUE;
        for (int j = ny; j < ny + mobility.height(); j++) {
            for (int s = 0; s < w; s++) {
                if (terrain.cell(nx + s, j, nz - 1) == Cell.SOLID && z - nz < best) {
                    best = z - nz;
                    leanX = 0;
                    leanZ = -into;
                }
                if (terrain.cell(nx + s, j, nz + w) == Cell.SOLID && nz + w - z < best) {
                    best = nz + w - z;
                    leanX = 0;
                    leanZ = into;
                }
                if (terrain.cell(nx - 1, j, nz + s) == Cell.SOLID && x - nx < best) {
                    best = x - nx;
                    leanX = -into;
                    leanZ = 0;
                }
                if (terrain.cell(nx + w, j, nz + s) == Cell.SOLID && nx + w - x < best) {
                    best = nx + w - x;
                    leanX = into;
                    leanZ = 0;
                }
            }
        }
    }

    private boolean reached(int i, double x, double y, double z) {
        double dx = path.centerX(i) - x;
        double dz = path.centerZ(i) - z;
        double dy = path.centerY(i) - y;
        double vertical = mobility.threeDimensional() ? 0.6 : 1.0;
        // A wide body passes nodes on the way loosely, but has to get to the last one: a block off it, it could
        // stand out of reach of what it went for.
        double within = i == path.length() - 1 ? Math.min(reach, FINAL_REACH) : reach;
        return dx * dx + dz * dz < within * within && Math.abs(dy) < vertical;
    }

    /** Whether the body can move in a straight line from where it is to node {@code j}. */
    private boolean straight(Terrain terrain, double x, double y, double z, int j) {
        double tx = path.centerX(j);
        double ty = path.centerY(j);
        double tz = path.centerZ(j);
        int floorY = Voxel.block(y + 0.5);
        if (!mobility.threeDimensional() && path.y(j) != floorY) {
            return false;
        }
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        double length = Math.sqrt(dx * dx + dz * dz + (mobility.threeDimensional() ? dy * dy : 0));
        if (length < 1e-6) {
            return true;
        }
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        // Lines along both sides of the body as well as through its middle.
        double px = horizontal < 1e-6 ? 0 : -dz / horizontal * halfWidth;
        double pz = horizontal < 1e-6 ? 0 : dx / horizontal * halfWidth;
        int samples = (int) Math.ceil(length / SAMPLE_STEP);
        for (int s = 1; s <= samples; s++) {
            double t = (double) s / samples;
            double sx = x + dx * t;
            double sz = z + dz * t;
            double sy = mobility.threeDimensional() ? y + dy * t : floorY;
            for (int side = -1; side <= 1; side++) {
                if (!clearAt(terrain, sx + px * side, sy, sz + pz * side)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean clearAt(Terrain terrain, double x, double y, double z) {
        int w = mobility.footprint();
        int cx = Voxel.block(x - w / 2.0 + 0.5);
        int cz = Voxel.block(z - w / 2.0 + 0.5);
        int cy = Voxel.block(y);
        if (!mobility.valid(terrain, cx, cy, cz) || mobility.costsExtra(terrain, cx, cy, cz)) {
            return false;
        }
        return !mobility.threeDimensional() || y - cy < 0.1 || mobility.valid(terrain, cx, cy + 1, cz);
    }
}
