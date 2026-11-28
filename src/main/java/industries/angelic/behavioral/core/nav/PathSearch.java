package industries.angelic.behavioral.core.nav;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * A* over a mobility's nodes, run in slices so a long search can spread over several ticks. If the goal can't be
 * reached within the limits, the result leads to the node that came closest, as vanilla's path finder does.
 */
public final class PathSearch {

    public enum State {
        SEARCHING,
        /** The path reaches the goal. */
        FOUND,
        /** The goal wasn't reached; the path leads to the closest node found. */
        PARTIAL,
        /** No path at all: the start is invalid or nothing better than it was found. */
        FAILED
    }

    private final Terrain terrain;
    private final Mobility mobility;
    private final Goal goal;
    private final int maxNodes;
    private final double maxDistanceSq;
    private final double weight;
    private final int startX;
    private final int startY;
    private final int startZ;
    private final Map<Long, Node> nodes = new HashMap<>();
    private final PriorityQueue<Entry> open = new PriorityQueue<>();
    private final Mobility.Neighbors relax = this::relax;
    private Node current;
    private Node best;
    private State state = State.SEARCHING;
    private Path path;
    private int expanded;

    /**
     * @param start       a node from {@link Mobility#snap}
     * @param maxNodes    how many nodes to expand at most
     * @param maxDistance how far from the start any node may be, like vanilla's follow range
     * @param weight      1 for shortest paths; more expands fewer nodes for paths up to that factor longer
     */
    public PathSearch(Terrain terrain, Mobility mobility, long start, Goal goal, int maxNodes, double maxDistance,
        double weight) {
        this.terrain = terrain;
        this.mobility = mobility;
        this.goal = goal;
        this.maxNodes = maxNodes;
        this.maxDistanceSq = maxDistance * maxDistance;
        this.weight = weight;
        this.startX = Voxel.x(start);
        this.startY = Voxel.y(start);
        this.startZ = Voxel.z(start);
        if (start == Long.MIN_VALUE || !mobility.valid(terrain, startX, startY, startZ)) {
            state = State.FAILED;
            return;
        }
        Node first = node(start);
        first.g = 0;
        first.h = estimate(first);
        first.f = first.h * weight;
        best = first;
        open.add(new Entry(first));
    }

    public State state() {
        return state;
    }

    public boolean isDone() {
        return state != State.SEARCHING;
    }

    /** The result once done, or null if it failed. */
    public Path path() {
        return path;
    }

    public int expanded() {
        return expanded;
    }

    /** Expands up to {@code budget} nodes. */
    public State step(int budget) {
        for (int i = 0; i < budget && state == State.SEARCHING; i++) {
            expandOne();
        }
        return state;
    }

    /** Runs to the end. */
    public State run() {
        while (state == State.SEARCHING) {
            expandOne();
        }
        return state;
    }

    private void expandOne() {
        Entry entry = open.poll();
        if (entry == null) {
            finish(false);
            return;
        }
        Node node = entry.node;
        if (node.closed || entry.f != node.f) {
            return;
        }
        node.closed = true;
        expanded++;
        if (goal.reached(cx(node), node.y, cz(node))) {
            best = node;
            finish(true);
            return;
        }
        if (node.h < best.h) {
            best = node;
        }
        if (expanded >= maxNodes) {
            finish(false);
            return;
        }
        current = node;
        mobility.neighbors(terrain, node.x, node.y, node.z, relax);
        current = null;
    }

    private void relax(int x, int y, int z, double cost) {
        double dx = x - startX;
        double dy = y - startY;
        double dz = z - startZ;
        if (dx * dx + dy * dy + dz * dz > maxDistanceSq) {
            return;
        }
        Node next = node(Voxel.pack(x, y, z));
        if (next.closed) {
            return;
        }
        double g = current.g + cost;
        if (g >= next.g) {
            return;
        }
        if (next.g == Double.MAX_VALUE) {
            next.h = estimate(next);
        }
        next.parent = current;
        next.g = g;
        next.f = g + next.h * weight;
        // The old entry, if any, goes stale and is skipped when polled.
        open.add(new Entry(next));
    }

    private void finish(boolean reached) {
        if (!reached && best.parent == null) {
            state = State.FAILED;
            return;
        }
        List<Long> reversed = new ArrayList<>();
        for (Node n = best; n != null; n = n.parent) {
            reversed.add(Voxel.pack(n.x, n.y, n.z));
        }
        Collections.reverse(reversed);
        long[] packed = new long[reversed.size()];
        for (int i = 0; i < packed.length; i++) {
            packed[i] = reversed.get(i);
        }
        path = new Path(packed, mobility.footprint(), reached);
        state = reached ? State.FOUND : State.PARTIAL;
        open.clear();
    }

    private double estimate(Node node) {
        return goal.estimate(cx(node), node.y, cz(node));
    }

    private double cx(Node node) {
        return node.x + mobility.footprint() / 2.0;
    }

    private double cz(Node node) {
        return node.z + mobility.footprint() / 2.0;
    }

    private Node node(long packed) {
        Node node = nodes.get(packed);
        if (node == null) {
            node = new Node(Voxel.x(packed), Voxel.y(packed), Voxel.z(packed));
            nodes.put(packed, node);
        }
        return node;
    }

    private static final class Node {

        final int x;
        final int y;
        final int z;
        double g = Double.MAX_VALUE;
        double h;
        double f;
        Node parent;
        boolean closed;

        Node(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private static final class Entry implements Comparable<Entry> {

        final Node node;
        final double f;
        final double h;

        Entry(Node node) {
            this.node = node;
            this.f = node.f;
            this.h = node.h;
        }

        @Override
        public int compareTo(Entry other) {
            int byF = Double.compare(f, other.f);
            return byF != 0 ? byF : Double.compare(h, other.h);
        }
    }
}
