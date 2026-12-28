package industries.angelic.behavioral.core.nav;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A* over a mobility's nodes, run in slices so a long search can spread over several ticks. If the goal can't be
 * reached within the limits, the result leads to the node that came closest, as vanilla's path finder does.
 */
public final class PathSearch implements Search {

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
    private final NodeMap nodes = new NodeMap();
    /** The open list: a binary heap ordered by f, then h, that knows where each node sits for decrease-key. */
    private Node[] heap = new Node[32];
    private int heapSize;
    private final Mobility.Neighbors relax = this::relax;
    private Node current;
    private Node best;
    /** For a goal out of range, an estimate within a block of the best any node can have; negative within range. */
    private double nearest;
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
        // Each position is asked about from all its neighbours; the cache answers the repeats.
        this.terrain = SearchCache.of(terrain);
        this.mobility = mobility;
        this.goal = goal;
        this.maxNodes = maxNodes;
        // A block over, as a goal just within range can be in a cell whose middle is just out of it.
        this.maxDistanceSq = (maxDistance + 1) * (maxDistance + 1);
        this.weight = weight;
        this.startX = Voxel.x(start);
        this.startY = Voxel.y(start);
        this.startZ = Voxel.z(start);
        if (start == Long.MIN_VALUE || !mobility.valid(this.terrain, startX, startY, startZ)) {
            state = State.FAILED;
            return;
        }
        Node first = node(start);
        first.g = 0;
        first.h = estimate(first);
        first.f = first.h * weight;
        best = first;
        nearest = first.h > maxDistance ? first.h - maxDistance + 1 : -1;
        push(first);
    }

    @Override
    public State state() {
        return state;
    }

    @Override
    public Path path() {
        return path;
    }

    @Override
    public boolean terrainChanged(Terrain current) {
        return SearchCache.of(current)
            .differsFrom((SearchCache) terrain);
    }

    @Override
    public int expanded() {
        return expanded;
    }

    @Override
    public State step(int budget) {
        for (int i = 0; i < budget && state == State.SEARCHING; i++) {
            expandOne();
        }
        return state;
    }

    @Override
    public State run() {
        while (state == State.SEARCHING) {
            expandOne();
        }
        return state;
    }

    private void expandOne() {
        Node node = poll();
        if (node == null) {
            finish(false);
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
        if (expanded >= maxNodes || best.h <= nearest) {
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
        if (next.heapIndex < 0) {
            push(next);
        } else {
            siftUp(next.heapIndex);
        }
    }

    private static boolean before(Node a, Node b) {
        return a.f < b.f || a.f == b.f && a.h < b.h;
    }

    private void push(Node node) {
        if (heapSize == heap.length) {
            heap = java.util.Arrays.copyOf(heap, heapSize * 2);
        }
        heap[heapSize] = node;
        node.heapIndex = heapSize;
        siftUp(heapSize++);
    }

    private Node poll() {
        if (heapSize == 0) {
            return null;
        }
        Node top = heap[0];
        top.heapIndex = -1;
        Node last = heap[--heapSize];
        heap[heapSize] = null;
        if (heapSize > 0) {
            heap[0] = last;
            last.heapIndex = 0;
            siftDown(0);
        }
        return top;
    }

    private void siftUp(int i) {
        Node node = heap[i];
        while (i > 0) {
            int parent = (i - 1) >>> 1;
            if (!before(node, heap[parent])) {
                break;
            }
            heap[i] = heap[parent];
            heap[i].heapIndex = i;
            i = parent;
        }
        heap[i] = node;
        node.heapIndex = i;
    }

    private void siftDown(int i) {
        Node node = heap[i];
        int half = heapSize >>> 1;
        while (i < half) {
            int child = 2 * i + 1;
            int right = child + 1;
            if (right < heapSize && before(heap[right], heap[child])) {
                child = right;
            }
            if (!before(heap[child], node)) {
                break;
            }
            heap[i] = heap[child];
            heap[i].heapIndex = i;
            i = child;
        }
        heap[i] = node;
        node.heapIndex = i;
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
        java.util.Arrays.fill(heap, 0, heapSize, null);
        heapSize = 0;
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
        int heapIndex = -1;

        Node(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    /** Nodes by packed position, without boxing: open addressing with linear probing. */
    private static final class NodeMap {

        private long[] keys = new long[128];
        private Node[] values = new Node[128];
        private int size;

        Node get(long key) {
            int mask = keys.length - 1;
            for (int i = index(key, mask); values[i] != null; i = (i + 1) & mask) {
                if (keys[i] == key) {
                    return values[i];
                }
            }
            return null;
        }

        void put(long key, Node node) {
            int mask = keys.length - 1;
            int i = index(key, mask);
            while (values[i] != null) {
                if (keys[i] == key) {
                    values[i] = node;
                    return;
                }
                i = (i + 1) & mask;
            }
            keys[i] = key;
            values[i] = node;
            if (++size * 2 > keys.length) {
                grow();
            }
        }

        private static int index(long key, int mask) {
            return Voxel.hash(key) & mask;
        }

        private void grow() {
            long[] oldKeys = keys;
            Node[] oldValues = values;
            keys = new long[oldKeys.length * 2];
            values = new Node[oldValues.length * 2];
            size = 0;
            for (int i = 0; i < oldKeys.length; i++) {
                if (oldValues[i] != null) {
                    put(oldKeys[i], oldValues[i]);
                }
            }
        }
    }
}
