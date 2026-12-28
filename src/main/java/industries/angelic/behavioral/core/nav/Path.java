package industries.angelic.behavioral.core.nav;

import java.util.Locale;

/**
 * A found path: the nodes from start to end, for a body of the given footprint. A path of poses, from
 * {@link TurningSearch}, also keeps where exactly the body's feet are centred at each node and which way it faces,
 * so following it keeps to its turns. Immutable.
 */
public final class Path {

    private final long[] nodes;
    private final int footprint;
    private final boolean complete;
    /** Exact feet centres and headings (radians, as {@link TurningSearch}), or null for a path of cells. */
    private final double[] px, pz, heading;

    /** A path found by another search, as cells packed by {@link Voxel}. */
    public Path(long[] nodes, int footprint, boolean complete) {
        this(nodes, footprint, complete, null, null, null);
    }

    private Path(long[] nodes, int footprint, boolean complete, double[] px, double[] pz, double[] heading) {
        if (nodes.length == 0) {
            throw new IllegalArgumentException("A path has at least its start");
        }
        this.nodes = nodes;
        this.footprint = footprint;
        this.complete = complete;
        this.px = px;
        this.pz = pz;
        this.heading = heading;
    }

    /** A path of poses: exact feet centres and headings, with the nodes they fall in. */
    static Path ofPoses(double[] px, int[] y, double[] pz, double[] heading, int footprint, boolean complete) {
        long[] nodes = new long[px.length];
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = Voxel
                .pack(Voxel.block(px[i] - footprint / 2.0 + 0.5), y[i], Voxel.block(pz[i] - footprint / 2.0 + 0.5));
        }
        return new Path(nodes, footprint, complete, px, pz, heading);
    }

    /** Whether this is a path of poses, whose turns its follower keeps to rather than cutting across. */
    public boolean hasPoses() {
        return px != null;
    }

    /** Which way the body faces at node {@code i}, Minecraft yaw in degrees, or NaN for a path of cells. */
    public float yaw(int i) {
        return heading == null ? Float.NaN : TurningSearch.yawOf(heading[i]);
    }

    /**
     * Whether this route still fits after a terrain edit. Check steps as well as their ends: a new wall across
     * the inside of a diagonal, or a roof above a step, can close a route without changing any of its nodes.
     * Turning paths use poses instead of neighbouring cells. As in the search, allow an initially trapped
     * body to work its way out without increasing its overlap.
     */
    public boolean stillOpen(Terrain terrain, Mobility mobility, Footprint shape) {
        if (hasPoses()) {
            int overlap = Integer.MAX_VALUE;
            for (int i = 0; i < length(); i++) {
                if (!mobility.valid(terrain, x(i), y(i), z(i))) return false;
                if (shape == null) continue;
                int limit = i == 0 ? Integer.MAX_VALUE : overlap + 1;
                overlap = shape.blocked(mobility, terrain, px[i], y(i), pz[i], heading[i], limit);
                if (overlap >= limit) return false;
            }
            return true;
        }
        if (!mobility.valid(terrain, x(0), y(0), z(0))) return false;
        Step step = new Step();
        for (int i = 1; i < length(); i++) {
            step.goal = nodes[i];
            step.open = false;
            mobility.neighbors(terrain, x(i - 1), y(i - 1), z(i - 1), step);
            if (!step.open) return false;
        }
        return true;
    }

    private static final class Step implements Mobility.Neighbors {

        long goal;
        boolean open;

        @Override
        public void add(int x, int y, int z, double cost) {
            if (Voxel.pack(x, y, z) == goal) open = true;
        }
    }

    /** Whether the body turns on the spot to node {@code i} from the one before it, on a path of poses. */
    public boolean spin(int i) {
        return heading != null && i > 0
            && i < nodes.length
            && Math.abs(px[i] - px[i - 1]) + Math.abs(pz[i] - pz[i - 1]) < 1e-6;
    }

    /** Whether the body backs into node {@code i} from the one before it, on a path of poses. */
    public boolean astern(int i) {
        if (heading == null || i <= 0 || i >= nodes.length) {
            return false;
        }
        return (px[i] - px[i - 1]) * Math.cos(heading[i]) + (pz[i] - pz[i - 1]) * Math.sin(heading[i]) < 0;
    }

    /**
     * The first node from {@code i} on where the body changes between going ahead and astern, which it has to reach
     * before going on, or the last node.
     */
    public int nextCusp(int i) {
        if (heading == null) {
            return nodes.length - 1;
        }
        for (int c = Math.max(1, i); c < nodes.length - 1; c++) {
            if (astern(c) != astern(c + 1)) {
                return c;
            }
        }
        return nodes.length - 1;
    }

    public int length() {
        return nodes.length;
    }

    /** False when the goal wasn't reached and this path leads to the closest node found. */
    public boolean isComplete() {
        return complete;
    }

    public int footprint() {
        return footprint;
    }

    public int x(int i) {
        return Voxel.x(nodes[i]);
    }

    public int y(int i) {
        return Voxel.y(nodes[i]);
    }

    public int z(int i) {
        return Voxel.z(nodes[i]);
    }

    /** Where the body's feet are centred at node {@code i}. */
    public double centerX(int i) {
        return px != null ? px[i] : x(i) + footprint / 2.0;
    }

    public double centerY(int i) {
        return y(i);
    }

    public double centerZ(int i) {
        return pz != null ? pz[i] : z(i) + footprint / 2.0;
    }

    public int endX() {
        return x(nodes.length - 1);
    }

    public int endY() {
        return y(nodes.length - 1);
    }

    public int endZ() {
        return z(nodes.length - 1);
    }

    @Override
    public String toString() {
        return String.format(
            Locale.ROOT,
            "%d nodes to (%d, %d, %d)%s",
            nodes.length,
            endX(),
            endY(),
            endZ(),
            complete ? "" : ", partial");
    }
}
