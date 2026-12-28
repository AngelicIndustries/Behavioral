package industries.angelic.behavioral.core.nav;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Hybrid A* (Dolgov, Thrun, Montemerlo & Diebel 2010) over poses, for long bodies that can't turn on the spot. A node
 * is a cell and a band of headings holding one exact pose; it is expanded by short arcs no tighter than the body's
 * turning radius, ahead and, for a body that backs up, astern, the pieces Reeds-Shepp paths are made of; a swimmer's
 * or flyer's arcs may also climb or sink a block. A move counts only if the body's box fits along it and, where walls
 * are near, its rigid {@link Footprint} too. The path found is one the body can follow, and a goal past a turn it has
 * no room for is out of reach rather than a corner it sticks at. A goal may ask for a heading as well, as "arrive
 * facing the prey". Runs in slices like {@link PathSearch}, and like it leads to the nearest pose found if the goal
 * is out of reach.
 *
 * <p>
 * It first finds the path of cells the body's box alone would take, quickly, and is guided by it round obstacles: a
 * pose's estimate is the way to the nearest cell of that path and on along it, the obstacle-aware heuristic of Dolgov
 * et al. A goal the box can't reach at all is one the body can't either, so it then heads for where the box gets
 * nearest,
 * and a swimmer's or flyer's arcs climb or sink only toward the path's height or where a level arc is blocked.
 *
 * <p>
 * Headings here are radians with 0 along +x, turning toward +z; {@link #headingOf} and {@link #yawOf} convert from and
 * to Minecraft's yaw.
 */
public final class TurningSearch implements Search {

    private static final int HEADINGS = 16;
    private static final double TAU = Math.PI * 2;
    /** How much more a block driven astern costs than one ahead, and a change of direction on top. */
    private static final double ASTERN = 2.0, CUSP = 3.0;
    /**
     * The same for a body that can turn on the spot: it backs up only where it has no room to turn, as when its nose
     * is in a corner, rather than backing and filling to turn round.
     */
    private static final double ASTERN_SPINNING = 15, CUSP_SPINNING = 15;
    /** What turning on the spot costs, against turning as far on an arc of its radius. */
    private static final double SPIN = 1.5;
    /** What turning costs on top of going straight, per block, so paths don't weave. */
    private static final double TURNING = 0.1;
    /** How near the goal's heading the body has to end up, radians. */
    private static final double HEADING_TOLERANCE = Math.toRadians(25);

    /** How many cells of the guiding path either side of its parent's a pose looks for its nearest among. */
    private static final int GUIDE_WINDOW = 6;
    /** How much longer than the shortest the guiding path may be. */
    private static final double GUIDE_WEIGHT = 2;

    private final Terrain terrain;
    private final Mobility mobility;
    /** The goal asked for, or where the box gets nearest it when the box can't reach it. */
    private Goal goal;
    /** Whether the box can reach the goal asked for: only then does reaching {@link #goal} count as found. */
    private boolean reachable = true;
    private final double goalHeading;
    private final double curvature;
    private final double step;
    private final boolean reverses;
    /** Whether it can turn on the spot, about its middle, as a fish can, where it has room. */
    private final boolean spins;
    private final Footprint footprint;
    /** How many arcs a body that starts in blocks may take to get out: its rigid part's reach. */
    private final int unfitDepth;
    private final int maxNodes;
    private final double maxDistanceSq;
    private final double weight;
    private final double startX;
    private final int startY;
    private final double startZ;
    private final long startCell;
    /** The guiding path's cell centres and the way left along it from each, or null before it is found. */
    private double[] guideX, guideY, guideZ, toGo;
    private boolean guided;
    private int guideExpanded;
    /** The search for the guiding path while it runs, in slices on the same budget as the poses. */
    private PathSearch guideSearch;
    private final LongObjectMap<Node> nodes = new LongObjectMap<>();
    private Node[] heap = new Node[256];
    private int heapSize;
    private Node best;
    private PathSearch.State state = PathSearch.State.SEARCHING;
    private Path path;
    private int expanded;

    /**
     * @param x           where the body's feet are centred
     * @param y           its feet's height
     * @param z           where its feet are centred
     * @param yaw         which way it faces, Minecraft yaw in degrees
     * @param goalYaw     which way it should face at the goal, Minecraft yaw in degrees, or NaN for any way
     * @param radius      its turning radius in blocks
     * @param reverses    whether it can back up
     * @param spins       whether it can turn on the spot where its rigid part has room to
     * @param footprint   its rigid part, checked near walls, or null to check its box only
     * @param maxNodes    how many poses to expand at most
     * @param maxDistance how far from the start any pose may be
     * @param weight      1 for shortest paths; more expands fewer poses for paths up to that factor longer
     */
    public TurningSearch(Terrain terrain, Mobility mobility, double x, double y, double z, float yaw, Goal goal,
        float goalYaw, double radius, boolean reverses, boolean spins, Footprint footprint, int maxNodes,
        double maxDistance, double weight) {
        if (radius <= 0) {
            throw new IllegalArgumentException("A turning radius is positive");
        }
        this.terrain = SearchCache.of(terrain);
        this.mobility = mobility;
        this.goal = goal;
        this.goalHeading = Float.isNaN(goalYaw) ? Double.NaN : headingOf(goalYaw);
        this.curvature = 1 / radius;
        this.step = step(radius);
        this.reverses = reverses;
        this.spins = spins;
        this.footprint = footprint;
        this.unfitDepth = footprint == null ? 0 : (int) Math.ceil(footprint.radius() / step) + 1;
        this.maxNodes = maxNodes;
        this.maxDistanceSq = maxDistance * maxDistance;
        this.weight = weight;
        long start = mobility.snap(this.terrain, x, y, z);
        this.startCell = start;
        if (start == Long.MIN_VALUE) {
            this.startX = x;
            this.startY = Voxel.block(y + 0.5);
            this.startZ = z;
            state = PathSearch.State.FAILED;
            return;
        }
        int w = mobility.footprint();
        // Its own position where that is in the snapped node, the node's middle where it had to move.
        int sx = Voxel.x(start), sz = Voxel.z(start);
        this.startX = Voxel.block(x - w / 2.0 + 0.5) == sx ? x : sx + w / 2.0;
        this.startY = Voxel.y(start);
        this.startZ = Voxel.block(z - w / 2.0 + 0.5) == sz ? z : sz + w / 2.0;
        Node first = new Node(startX, startY, startZ, headingOf(yaw));
        first.overlap = footprint == null ? 0
            : footprint.blocked(mobility, this.terrain, startX, startY, startZ, first.heading, Integer.MAX_VALUE);
        nodes.put(key(first), first);
        first.g = 0;
        first.h = goal.estimate(startX, startY, startZ);
        first.f = first.h * weight;
        best = first;
        push(first);
    }

    /**
     * How far each arc goes for a turning radius: long enough to leave a cell each step however a big body is placed,
     * short enough to thread a channel. Its poses land anywhere, so a goal it is to reach wants half this in slack.
     */
    public static double step(double radius) {
        return Math.max(1.5, Math.min(3, radius / 2));
    }

    /** A Minecraft yaw in degrees as a heading here. */
    public static double headingOf(float yaw) {
        return normalize(Math.toRadians(yaw + 90));
    }

    /** A heading here as a Minecraft yaw in degrees. */
    public static float yawOf(double heading) {
        return (float) (Math.toDegrees(heading) - 90);
    }

    @Override
    public PathSearch.State state() {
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
        return guideExpanded + expanded;
    }

    @Override
    public PathSearch.State step(int budget) {
        if (!guided && state == PathSearch.State.SEARCHING) {
            budget -= guide(budget);
        }
        for (int i = 0; i < budget && state == PathSearch.State.SEARCHING; i++) {
            expandOne();
        }
        return state;
    }

    @Override
    public PathSearch.State run() {
        if (!guided && state == PathSearch.State.SEARCHING) {
            guide(Integer.MAX_VALUE);
        }
        while (state == PathSearch.State.SEARCHING) {
            expandOne();
        }
        return state;
    }

    /**
     * Searches on, up to {@code budget} cells, for the path of cells its box would take; once found, heads for its end
     * if the box can't reach the goal.
     *
     * @return the cells it expanded
     */
    private int guide(int budget) {
        if (guideSearch == null) {
            // Only a guide: a longer way than the shortest is good enough, for far fewer cells, and the room a roomy
            // body wants only shapes its costs, which its poses pay.
            Mobility box = mobility instanceof Roomy && ((Roomy) mobility).minimum() == 0 ? ((Roomy) mobility).inner()
                : mobility;
            guideSearch = new PathSearch(
                terrain,
                box,
                startCell,
                goal,
                maxNodes,
                Math.sqrt(maxDistanceSq),
                Math.max(weight, GUIDE_WEIGHT));
        }
        int before = guideSearch.expanded();
        PathSearch.State done = budget == Integer.MAX_VALUE ? guideSearch.run() : guideSearch.step(budget);
        guideExpanded = guideSearch.expanded();
        if (done != PathSearch.State.SEARCHING) {
            guided = true;
            useGuide(guideSearch);
            guideSearch = null;
        }
        return guideExpanded - before;
    }

    /** Takes the guiding path, and heads for its end if the box can't reach the goal. */
    private void useGuide(PathSearch cells) {
        Path found = cells.path();
        if (found == null) {
            state = PathSearch.State.FAILED;
            return;
        }
        int n = found.length();
        guideX = new double[n];
        guideY = new double[n];
        guideZ = new double[n];
        toGo = new double[n];
        for (int j = 0; j < n; j++) {
            guideX[j] = found.centerX(j);
            guideY[j] = found.centerY(j);
            guideZ[j] = found.centerZ(j);
        }
        for (int j = n - 2; j >= 0; j--) {
            double dx = guideX[j + 1] - guideX[j], dy = guideY[j + 1] - guideY[j], dz = guideZ[j + 1] - guideZ[j];
            toGo[j] = toGo[j + 1] + Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        // Out of cells to try, not out of budget: the box can't get there, so the body can't either.
        if (!found.isComplete() && cells.expanded() < maxNodes) {
            reachable = false;
            double slack = Math.max(step / 2, 0.87);
            goal = mobility.threeDimensional() ? Goal.inCell(guideX[n - 1], guideY[n - 1], guideZ[n - 1], slack)
                : Goal.near(guideX[n - 1], guideY[n - 1], guideZ[n - 1], slack);
        }
        Node first = heap[0];
        first.guide = nearest(first.x, first.y, first.z, 0, n - 1);
        first.h = estimate(first.x, first.y, first.z, first.guide);
        first.f = first.h * weight;
    }

    /** The guiding path's cell from {@code from} to {@code to} that the way on from (x, y, z) is shortest through. */
    private int nearest(double x, int y, double z, int from, int to) {
        int best = -1;
        double shortest = Double.MAX_VALUE;
        for (int j = Math.max(0, from); j <= Math.min(toGo.length - 1, to); j++) {
            double dx = x - guideX[j], dy = y - guideY[j], dz = z - guideZ[j];
            double way = Math.sqrt(dx * dx + dy * dy + dz * dz) + toGo[j];
            if (way < shortest) {
                shortest = way;
                best = j;
            }
        }
        return best;
    }

    /** The estimate of the way left: on along the guiding path through its cell {@code guide}, or straight. */
    private double estimate(double x, int y, double z, int guide) {
        double straight = goal.estimate(x, y, z);
        if (toGo == null) {
            return straight;
        }
        double dx = x - guideX[guide], dy = y - guideY[guide], dz = z - guideZ[guide];
        return Math.max(straight, Math.sqrt(dx * dx + dy * dy + dz * dz) + toGo[guide]);
    }

    private void expandOne() {
        Node node = poll();
        if (node == null) {
            finish(false);
            return;
        }
        node.closed = true;
        expanded++;
        if (goal.reached(node.x, node.y, node.z) && (!reachable || Double.isNaN(goalHeading)
            || Math.abs(difference(node.heading, goalHeading)) <= HEADING_TOLERANCE)) {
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
        // A 3D body climbs or sinks toward the guiding path's height, or where a level arc is blocked.
        int toward = toGo == null ? 0 : (int) Math.signum(Math.round(guideY[node.guide] - node.y));
        if (spins) {
            spin(node, 1);
            spin(node, -1);
        }
        for (int direction = 1; direction >= (reverses ? -1 : 1); direction -= 2) {
            for (int steer = -1; steer <= 1; steer++) {
                boolean level = move(node, direction, steer, 0);
                if (mobility.climbsFreely()) {
                    for (int climb = 1; climb >= -1; climb -= 2) {
                        if (!level || climb == toward) {
                            move(node, direction, steer, climb);
                        }
                    }
                }
            }
        }
    }

    /**
     * One arc from a pose: ahead or astern, turning either way or not, and a block up or down for 3D bodies.
     *
     * @return whether the body fits along it
     */
    private boolean move(Node from, int direction, int steer, int climb) {
        double k = steer * curvature;
        double d = direction * step;
        double heading = from.heading + k * d;
        int w = mobility.footprint();
        // Its box along the arc, often enough that a small body can't slip past a block between checks.
        int samples = Math.max(2, (int) Math.ceil(step / Math.max(0.5, w / 2.0)));
        int y = from.y;
        double x = from.x, z = from.z;
        for (int i = 1; i <= samples; i++) {
            double s = d * i / samples;
            double h = from.heading + k * s;
            x = k == 0 ? from.x + s * Math.cos(from.heading) : from.x + (Math.sin(h) - Math.sin(from.heading)) / k;
            z = k == 0 ? from.z + s * Math.sin(from.heading) : from.z - (Math.cos(h) - Math.cos(from.heading)) / k;
            // Climbing or sinking, from halfway along; otherwise at the height the arc has come to.
            y = fit(x, climb != 0 && i * 2 > samples ? from.y + climb : y, z);
            if (y == Integer.MIN_VALUE) {
                return false;
            }
        }
        double dx = x - startX, dy = y - startY, dz = z - startZ;
        if (dx * dx + dy * dy + dz * dz > maxDistanceSq) {
            return false;
        }
        int cx = cell(x), cz = cell(z);
        // Its rigid part, at this heading. A body that starts with it in blocks, as after a knock, may move no further
        // in for a body's reach, as its motor lets it, to get out; once it fits, every pose after has to.
        int overlap = footprint == null || fits(x, y, z, heading) ? 0
            : from.overlap == 0 || from.depth >= unfitDepth ? -1
                : footprint.blocked(mobility, terrain, x, y, z, heading, from.overlap + 1);
        if (overlap < 0 || overlap > from.overlap) {
            return false;
        }
        double length = Math.sqrt(step * step + (y - from.y) * (y - from.y));
        double cost = length * (direction < 0 ? spins ? ASTERN_SPINNING : ASTERN : 1)
            + (steer != 0 ? TURNING * step : 0)
            + (from.direction != 0 && from.direction != direction ? spins ? CUSP_SPINNING : CUSP : 0);
        if (mobility instanceof Roomy) {
            cost *= ((Roomy) mobility).costFactor(terrain, cx, y, cz);
        }
        offer(from, x, y, z, heading, direction, overlap, cost);
        return true;
    }

    /**
     * A turn on the spot by a band of headings, about its middle, where its rigid part fits at the new heading: slower
     * than turning as far on an arc, so it does so only where it has no room for the arc.
     */
    private void spin(Node from, int side) {
        double heading = normalize(from.heading + side * TAU / HEADINGS);
        int overlap = footprint == null || fits(from.x, from.y, from.z, heading) ? 0
            : from.overlap == 0 || from.depth >= unfitDepth ? -1
                : footprint.blocked(mobility, terrain, from.x, from.y, from.z, heading, from.overlap + 1);
        if (overlap < 0 || overlap > from.overlap) {
            return;
        }
        double cost = SPIN / curvature * TAU / HEADINGS;
        if (mobility instanceof Roomy) {
            cost *= ((Roomy) mobility).costFactor(terrain, cell(from.x), from.y, cell(from.z));
        }
        offer(from, from.x, from.y, from.z, heading, from.direction, overlap, cost);
    }

    /** A pose reached from {@code from} at {@code cost}, kept if it is the cheapest way there yet. */
    private void offer(Node from, double x, int y, double z, double heading, int direction, int overlap, double cost) {
        Node probe = new Node(x, y, z, normalize(heading));
        long key = key(probe);
        Node next = nodes.get(key);
        if (next == null) {
            next = probe;
            nodes.put(key, next);
        } else if (next.closed) {
            return;
        }
        double g = from.g + cost;
        if (g >= next.g) {
            return;
        }
        next.x = x;
        next.y = y;
        next.z = z;
        next.heading = normalize(heading);
        next.direction = direction;
        next.overlap = overlap;
        next.depth = from.depth + 1;
        next.parent = from;
        next.g = g;
        next.guide = toGo == null ? 0 : nearest(x, y, z, from.guide - GUIDE_WINDOW, from.guide + GUIDE_WINDOW);
        next.h = estimate(x, y, z, next.guide);
        next.f = g + next.h * weight;
        if (next.heapIndex < 0) {
            push(next);
        } else {
            siftUp(next.heapIndex);
        }
    }

    /**
     * Whether the footprint fits at this exact pose. Not remembered per cell and band of headings: a long body's stern
     * swings blocks across within a band, and its cells are remembered for the search anyway, so checking each pose
     * costs no more and is never wrong.
     */
    private boolean fits(double x, int y, double z, double heading) {
        return footprint.fits(mobility, terrain, x, y, z, heading);
    }

    /**
     * The height the box fits at with its feet centred at (x, z): the one wanted for a 3D body, or for a walker or a
     * body planned in layers that height or a step up or a drop of up to three. Integer.MIN_VALUE if none.
     */
    private int fit(double x, int wanted, double z) {
        int cx = cell(x), cz = cell(z);
        if (mobility.threeDimensional()) {
            return valid(cx, wanted, cz) ? wanted : Integer.MIN_VALUE;
        }
        int[] tries = { wanted, wanted + 1, wanted - 1, wanted - 2, wanted - 3 };
        for (int y : tries) {
            if (valid(cx, y, cz)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** Whether the box fits at a node, remembered for the search: a big box reads many cells. */
    private boolean valid(int x, int y, int z) {
        SearchCache cache = (SearchCache) terrain;
        int known = cache.recall(this, x, y, z);
        if (known >= 0) {
            return known == 1;
        }
        boolean valid = mobility.valid(terrain, x, y, z);
        cache.remember(this, x, y, z, valid ? 1 : 0);
        return valid;
    }

    private int cell(double coordinate) {
        return Voxel.block(coordinate - mobility.footprint() / 2.0 + 0.5);
    }

    private long key(Node node) {
        // The top bits are x's highest, which no search reaches across.
        return Voxel.pack(cell(node.x), node.y, cell(node.z)) ^ ((long) band(node.heading) << 59);
    }

    private static int band(double heading) {
        return Math.floorMod((int) Math.floor(heading / TAU * HEADINGS + 0.5), HEADINGS);
    }

    private static double normalize(double heading) {
        double h = heading % TAU;
        return h < 0 ? h + TAU : h;
    }

    private static double difference(double a, double b) {
        double d = normalize(a - b);
        return d > Math.PI ? d - TAU : d;
    }

    private void finish(boolean reached) {
        if (!reached && best.parent == null) {
            state = PathSearch.State.FAILED;
            return;
        }
        List<Node> reversed = new ArrayList<>();
        for (Node n = best; n != null; n = n.parent) {
            reversed.add(n);
        }
        Collections.reverse(reversed);
        int n = reversed.size();
        double[] px = new double[n], pz = new double[n], heading = new double[n];
        int[] py = new int[n];
        for (int i = 0; i < n; i++) {
            Node node = reversed.get(i);
            px[i] = node.x;
            py[i] = node.y;
            pz[i] = node.z;
            heading[i] = node.heading;
        }
        path = Path.ofPoses(px, py, pz, heading, mobility.footprint(), reached && reachable);
        state = reached && reachable ? PathSearch.State.FOUND : PathSearch.State.PARTIAL;
        java.util.Arrays.fill(heap, 0, heapSize, null);
        heapSize = 0;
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

    private static final class Node {

        double x;
        int y;
        double z;
        double heading;
        /** 1 if it got here going ahead, -1 astern, 0 for the start. */
        int direction;
        /** The guiding path's cell its estimate goes on through. */
        int guide;
        /** How far its rigid part is in blocks, 0 if it fits: once it does, every pose after has to. */
        int overlap;
        /** How many arcs from the start it is. */
        int depth;
        double g = Double.MAX_VALUE;
        double h;
        double f;
        Node parent;
        boolean closed;
        int heapIndex = -1;

        Node(double x, int y, double z, double heading) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.heading = heading;
        }
    }
}
