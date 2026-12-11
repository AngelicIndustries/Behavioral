package industries.angelic.behavioral.entity.body;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A model's parts cut into slabs along the body, a box each, for a {@link BodyShape}: a long part pitched up or down
 * fills only the slabs its faces cross, a staircase of small boxes along it, where one box round it would take in all
 * the space over and under it too. A jaw a block thick pitched 30 degrees up is a box 7 blocks tall whole; in slabs of
 * a block it is boxes under 2 tall.
 * <p>
 * Feed it each part's faces in the model's frame, x across, y up, z along the body, as {@link #vertex} four corners a
 * face, as a model renderer gives them; then read each part's {@link #slabs}. The slabs are fixed along z, so the same
 * slab of two poses is the same stretch of the body: one pose's slabs can take their height from another's, as a
 * swim's sweep up and down.
 */
public final class PartSlabs {

    private final double width;
    private final List<TreeMap<Integer, double[]>> parts = new ArrayList<>();
    private final double[][] face = new double[4][];
    private int part = -1, corners;

    /** Slabs {@code width} long along the body, for {@code parts} parts. */
    public PartSlabs(int parts, double width) {
        this.width = width;
        for (int i = 0; i < parts; i++) this.parts.add(new TreeMap<>());
    }

    /** The part the faces after this are of; -1 for none, whose faces are passed over. */
    public void part(int part) {
        this.part = part;
        corners = 0;
    }

    /** A corner of a face of the current part: every four make a face. */
    public void vertex(double x, double y, double z) {
        face[corners++] = new double[] { x, y, z };
        if (corners == 4) {
            corners = 0;
            if (part >= 0) face(part, face);
        }
    }

    /** A flat convex face of a part, its corners in turn. */
    public void face(int part, double[][] corners) {
        double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
        for (double[] c : corners) {
            low = Math.min(low, c[2]);
            high = Math.max(high, c[2]);
        }
        int first = slab(low), last = slab(high);
        TreeMap<Integer, double[]> slabs = parts.get(part);
        if (first == last) {
            for (double[] c : corners) grow(slabs, first, c);
            return;
        }
        // Across slabs: each slab gets the face cut to it, its corners there and where its edges cross the cuts.
        for (int k = first; k <= last; k++) {
            List<double[]> cut = clip(clip(corners, k * width, true), (k + 1) * width, false);
            for (double[] c : cut) grow(slabs, k, c);
        }
    }

    /** A part's slabs by their place along the body, each {minX, minY, minZ, maxX, maxY, maxZ}; empty for none. */
    public TreeMap<Integer, double[]> slabs(int part) {
        TreeMap<Integer, double[]> slabs = parts.get(part);
        // A face just on a cut, as a part's end face, makes a slab of no length there: it is the end of the slab
        // behind.
        Map.Entry<Integer, double[]> behind = null;
        for (Iterator<Map.Entry<Integer, double[]>> it = slabs.entrySet()
            .iterator(); it.hasNext();) {
            Map.Entry<Integer, double[]> slab = it.next();
            double[] box = slab.getValue();
            if (box[5] - box[2] < 1e-9 && behind != null && behind.getKey() == slab.getKey() - 1) {
                double[] into = behind.getValue();
                for (int a = 0; a < 3; a++) {
                    into[a] = Math.min(into[a], box[a]);
                    into[a + 3] = Math.max(into[a + 3], box[a + 3]);
                }
                it.remove();
            } else behind = slab;
        }
        return slabs;
    }

    /** The slab a point this far along the body is in. */
    public int slab(double z) {
        return (int) Math.floor(z / width);
    }

    private static void grow(Map<Integer, double[]> slabs, int k, double[] c) {
        double[] box = slabs.get(k);
        if (box == null) slabs.put(k, new double[] { c[0], c[1], c[2], c[0], c[1], c[2] });
        else for (int a = 0; a < 3; a++) {
            box[a] = Math.min(box[a], c[a]);
            box[a + 3] = Math.max(box[a + 3], c[a]);
        }
    }

    /** The polygon's part on one side of the plane z = {@code at}: above it, or below. */
    private static List<double[]> clip(Iterable<double[]> polygon, double at, boolean above) {
        List<double[]> out = new ArrayList<>();
        double[] previous = null, first = null;
        for (double[] c : polygon) {
            if (first == null) first = c;
            if (previous != null) edge(previous, c, at, above, out);
            previous = c;
        }
        if (previous != null && first != previous) edge(previous, first, at, above, out);
        else if (previous != null && inside(previous, at, above)) out.add(previous);
        return out;
    }

    private static List<double[]> clip(double[][] polygon, double at, boolean above) {
        List<double[]> list = new ArrayList<>(polygon.length);
        for (double[] c : polygon) list.add(c);
        return clip(list, at, above);
    }

    /** One edge of Sutherland and Hodgman's clip: where it crosses the plane, and its end if that is inside. */
    private static void edge(double[] from, double[] to, double at, boolean above, List<double[]> out) {
        boolean a = inside(from, at, above), b = inside(to, at, above);
        if (a != b) {
            double f = (at - from[2]) / (to[2] - from[2]);
            out.add(
                new double[] { from[0] + (to[0] - from[0]) * f, from[1] + (to[1] - from[1]) * f,
                    from[2] + (to[2] - from[2]) * f });
        }
        if (b) out.add(to);
    }

    private static boolean inside(double[] c, double at, boolean above) {
        return above ? c[2] >= at : c[2] <= at;
    }
}
