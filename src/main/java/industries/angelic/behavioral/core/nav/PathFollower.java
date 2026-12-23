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
    private static final double SAMPLE_STEP = 0.25;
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
        return update(terrain, x, y, z, yaw, null);
    }

    /** Reuse a line-of-travel check only for the same path, start, body and terrain tick. */
    public static final class Lookahead {

        private Path path;
        private Mobility mobility;
        private double x, y, z, halfWidth;
        private int from, to;
    }

    /** The caller owns the lookahead for one tick. Progress and stuck detection stay per body. */
    public boolean update(Terrain terrain, double x, double y, double z, float yaw, Lookahead first) {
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
            while (index <= cusp
                && (path.spin(index) ? turned(index, yaw) : reached(index, x, y, z) || passed(index, x, y, z))) {
                index++;
                reached++;
            }
            return index < path.length() && progressingPose(x, y, z, yaw);
        }
        for (int j = Math.min(path.length() - 1, index + 2); j >= index; j--) {
            if (reached(j, x, y, z)) {
                index = j + 1;
                anchor = index;
                reached++;
                break;
            }
        }
        if (index >= path.length()) {
            return false;
        }
        if (first != null && ticks == 1
            && first.path == path
            && first.mobility == mobility
            && first.halfWidth == halfWidth
            && first.from == index
            && first.x == x
            && first.y == y
            && first.z == z) {
            index = first.to;
        } else {
            int before = index;
            int from = mobility instanceof Roomy ? anchor : index;
            for (int j = Math.min(path.length() - 1, from + LOOKAHEAD); j > index; j--) {
                if (straight(terrain, x, y, z, j)) {
                    index = j;
                    break;
                }
            }
            if (first != null && ticks == 1) {
                first.path = path;
                first.mobility = mobility;
                first.halfWidth = halfWidth;
                first.x = x;
                first.y = y;
                first.z = z;
                first.from = before;
                first.to = index;
            }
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

    private boolean reached(int i, double x, double y, double z) {
        double dx = path.centerX(i) - x;
        double dz = path.centerZ(i) - z;
        double dy = path.centerY(i) - y;
        double vertical = mobility.threeDimensional() ? 0.6 : 1.0;
        // A wide body passes nodes on the way loosely, but has to get to the last one: a block off it, it could
        // stand out of reach of what it went for. A path of poses ends as near its last pose as its navigator asks.
        double within = i < path.length() - 1 ? reach
            : !path.hasPoses() ? Math.min(reach, FINAL_REACH) : Double.isNaN(finalReach) ? reach : finalReach;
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
