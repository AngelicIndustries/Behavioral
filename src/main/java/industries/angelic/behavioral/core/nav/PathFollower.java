package industries.angelic.behavioral.core.nav;

/**
 * Follows a {@link Path}: advances past the nodes the body has reached, cuts straight to the farthest node within
 * {@link #LOOKAHEAD} that it can reach in a straight line, and notices when the body stops making progress. The
 * caller moves the body toward {@link #targetX()}, {@link #targetY()}, {@link #targetZ()}. A wall climber heading
 * for a node above it aims into the wall beside that node instead, since it climbs only what it walks into. A path of
 * poses is followed node by node instead, as its turns are ones the body has room for, and a path kept off walls by
 * {@link Roomy} cuts straight only within {@link #LOOKAHEAD} of the last node reached, so it can't slide along a wall.
 */
public final class PathFollower {

    /** How many nodes ahead a straight line may skip. */
    public static final int LOOKAHEAD = 8;
    /** Ticks between looks for a straight way further along the path, while it heads for the same node. */
    private static final int LOOK_INTERVAL = 4;
    /**
     * Degrees off the way a pose faces that count as having turned to it on the spot: under half a search's band of
     * headings, so it doesn't swim on before its turn reaches the band the next pose was planned in.
     */
    private static final float SPIN_TOLERANCE = 10;

    private final Path path;
    private final Mobility mobility;
    private final double halfWidth;
    private final double reach;
    /** How near the last node a body has to get, however wide. */
    private static final double FINAL_REACH = 0.5;
    /** How near the last pose of a path of poses a body has to get; see {@link #withFinalReach}. */
    private double finalReach = Double.NaN;
    private int stuckInterval = 60;
    private double minProgress = 1.0;
    private int index;
    /** The node it headed for after its last look ahead, and when that was. */
    private int lookedFrom = -1;
    private int lookedAt;
    private int ticks;
    private int lastCheck;
    private int reachedAtCheck;
    /** Nodes reached by walking, not skipped by straight lines; the measure of progress. */
    private int reached;
    /** The node after the last one reached, where a roomy path's lookahead counts from. */
    private int anchor;
    private double checkX;
    private double checkY;
    private double checkZ;
    /** Distance or angle remaining when the follower last made progress toward this pose. */
    private double remainingAtCheck;
    private int poseIndex = -1;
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

    /**
     * How near the last pose of a path of poses the body has to get: by default as near as the other nodes, as a body
     * that turns wide comes no nearer than its turns let it; its navigator matches it to how near counts as there.
     */
    public PathFollower withFinalReach(double blocks) {
        this.finalReach = blocks;
        return this;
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
        return update(terrain, x, y, z, Float.NaN);
    }

    /**
     * Updates progress from where the body's feet are and which way it faces, Minecraft yaw: on a path of poses that
     * turns on the spot, it is past such a pose only once it faces the way the pose does.
     *
     * @return true while there is a node left to walk to
     */
    public boolean update(Terrain terrain, double x, double y, double z, float yaw) {
        if (stuck) {
            return false;
        }
        if (!started) {
            started = true;
            // The start node is where the body already is.
            if (path.length() > 1) {
                index = 1;
            }
            anchor = index;
            mark(x, y, z);
        }
        ticks++;
        if (path.hasPoses()) {
            // Node by node, never past where it turns from ahead to astern: nodes beyond lie near ones before it.
            int cusp = path.nextCusp(index);
            while (index <= cusp && (path.spin(index) ? turned(index, yaw)
                : reached(terrain, index, x, y, z) || passed(index, x, y, z))) {
                index++;
                reached++;
            }
            return index < path.length() && progressingPose(x, y, z, yaw);
        }
        for (int j = Math.min(path.length() - 1, index + 2); j >= index; j--) {
            if (reached(terrain, j, x, y, z)) {
                index = j + 1;
                anchor = index;
                reached++;
                break;
            }
        }
        if (index >= path.length()) {
            return false;
        }
        // A swimmer or flyer pitches toward where it heads next, so it takes a straight way as soon as there is one.
        if (index != lookedFrom || mobility.threeDimensional() || ticks - lookedAt >= LOOK_INTERVAL) {
            int from = mobility instanceof Roomy ? anchor : index;
            for (int j = Math.min(path.length() - 1, from + LOOKAHEAD); j > index; j--) {
                if (straight(terrain, x, y, z, j)) {
                    index = j;
                    break;
                }
            }
            lookedFrom = index;
            lookedAt = ticks;
        }
        lean(terrain, x, y, z);
        return progressing(x, y, z);
    }

    /** A pose needs progress toward that point or heading. Backing away or drifting sideways does not count. */
    private boolean progressingPose(double x, double y, double z, float yaw) {
        boolean spin = path.spin(index);
        double dx = x - targetX(), dy = y - targetY(), dz = z - targetZ();
        double remaining = spin ? turnRemaining(index, yaw) : Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (index != poseIndex) {
            poseIndex = index;
            remainingAtCheck = remaining;
            lastCheck = ticks - 1;
        } else if (remainingAtCheck - remaining >= (spin ? SPIN_TOLERANCE : minProgress)) {
            remainingAtCheck = remaining;
            lastCheck = ticks;
        }
        stuck = ticks - lastCheck >= stuckInterval;
        return !stuck;
    }

    private boolean progressing(double x, double y, double z) {
        if (ticks - lastCheck >= stuckInterval) {
            double dx = x - checkX;
            double dy = y - checkY;
            double dz = z - checkZ;
            boolean moved = dx * dx + dy * dy + dz * dz >= minProgress * minProgress;
            if (reached == reachedAtCheck && !moved) {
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

    /**
     * Whether the body has gone past pose {@code i} the way the path goes there, within a step of it: a long body
     * that passes a node wide goes on rather than circling back to it.
     */
    private boolean passed(int i, double x, double y, double z) {
        if (i == 0 || Math.abs(path.centerY(i) - y) > 1.5) {
            return false;
        }
        double sx = path.centerX(i) - path.centerX(i - 1);
        double sz = path.centerZ(i) - path.centerZ(i - 1);
        double dx = x - path.centerX(i);
        double dz = z - path.centerZ(i);
        double step = Math.sqrt(sx * sx + sz * sz) + reach;
        return dx * sx + dz * sz > 0 && dx * dx + dz * dz < step * step;
    }

    /** Whether the body faces the way pose {@code i} does, near enough, having turned to it on the spot. */
    private boolean turned(int i, float yaw) {
        return Float.isNaN(yaw) || turnRemaining(i, yaw) <= SPIN_TOLERANCE;
    }

    private float turnRemaining(int i, float yaw) {
        return Math.abs(((yaw - path.yaw(i)) % 360 + 540) % 360 - 180);
    }

    private boolean reached(Terrain terrain, int i, double x, double y, double z) {
        double dx = path.centerX(i) - x;
        double dz = path.centerZ(i) - z;
        double dy = path.centerY(i) - y;
        double vertical = mobility.threeDimensional() ? 0.6 : 1.0;
        // A wide body passes nodes on the way loosely, but has to get to the last one: a block off it, it could
        // stand out of reach of what it went for. A path of poses ends as near its last pose as its navigator asks.
        double within = i < path.length() - 1 ? reach
            : !path.hasPoses() ? Math.min(reach, FINAL_REACH) : Double.isNaN(finalReach) ? reach : finalReach;
        if (dx * dx + dz * dz >= within * within) return false;
        if (Math.abs(dy) < vertical) return true;
        // A lily pad holds the feet 1/64 above the water. A walker can't dive to the node underneath.
        if (dy > -1 || dy <= -1.5) return false;
        Mobility inner = mobility instanceof Roomy ? ((Roomy) mobility).inner() : mobility;
        return inner instanceof Ground && ((Ground) inner).canStandOnWater(terrain, path.x(i), path.y(i), path.z(i));
    }

    /** Test the whole swept box, including corners a few rays through the body would miss. */
    private boolean straight(Terrain terrain, double x, double y, double z, int j) {
        boolean inSpace = mobility.threeDimensional();
        if (!inSpace) {
            y = Voxel.block(y + .5);
            if (path.y(j) != y) return false;
        }
        double dx = path.centerX(j) - x, dy = path.centerY(j) - y, dz = path.centerZ(j) - z;
        // Mobility.valid already tests the entire footprint starting at the low corner. In that
        // coordinate system only the width beyond the first w - 1 blocks needs sweeping.
        double offset = (mobility.footprint() - 1) * .5;
        double r = Math.max(0, halfWidth - offset);
        x -= offset;
        z -= offset;
        int sx = Voxel.block(x + Math.min(0, dx) - r);
        int ex = Math.max(sx, lastCell(x + Math.max(0, dx) + r));
        for (int cx = sx; cx <= ex; cx++) {
            // The interval of the trip spent in this column. Only visit z rows it intersects.
            double from = 0, to = 1;
            if (dx != 0) {
                double a = (cx - r - x) / dx, b = (cx + 1 + r - x) / dx;
                from = Math.max(0, Math.min(a, b));
                to = Math.min(1, Math.max(a, b));
            }
            int sz = Voxel.block(z + Math.min(from * dz, to * dz) - r);
            int ez = Math.max(sz, lastCell(z + Math.max(from * dz, to * dz) + r));
            for (int cz = sz; cz <= ez; cz++) {
                double begin = from, end = to;
                if (dz != 0) {
                    double a = (cz - r - z) / dz, b = (cz + 1 + r - z) / dz;
                    begin = Math.max(begin, Math.min(a, b));
                    end = Math.min(end, Math.max(a, b));
                    // Rounding the row bounds can include a corner touched only at one instant.
                    if (begin >= end) continue;
                }
                int low = Voxel.block(y + Math.min(begin * dy, end * dy));
                // A 3D mover pitches into the next layer once its feet rise a tenth of a block.
                int high = inSpace ? lastCell(y + Math.max(begin * dy, end * dy) + .9) : low;
                for (int cy = low; cy <= high; cy++) {
                    if (!mobility.valid(terrain, cx, cy, cz) || mobility.costsExtra(terrain, cx, cy, cz)) return false;
                }
            }
        }
        return true;
    }

    /** A face touching the next block does not enter it. */
    private static int lastCell(double high) {
        return (int) Math.ceil(high) - 1;
    }
}
