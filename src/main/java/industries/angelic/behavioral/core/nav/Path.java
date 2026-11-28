package industries.angelic.behavioral.core.nav;

import java.util.Locale;

/** A found path: the nodes from start to end, for a body of the given footprint. Immutable. */
public final class Path {

    private final long[] nodes;
    private final int footprint;
    private final boolean complete;

    Path(long[] nodes, int footprint, boolean complete) {
        if (nodes.length == 0) {
            throw new IllegalArgumentException("A path has at least its start");
        }
        this.nodes = nodes;
        this.footprint = footprint;
        this.complete = complete;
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
        return x(i) + footprint / 2.0;
    }

    public double centerY(int i) {
        return y(i);
    }

    public double centerZ(int i) {
        return z(i) + footprint / 2.0;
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
