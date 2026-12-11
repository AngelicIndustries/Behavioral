package industries.angelic.behavioral.core.steer;

/**
 * The body of a serpent, centipede or train of segments: each segment follows the one before it at a fixed
 * spacing, like FABRIK's forward pass with the head as the moving end, and no joint bends more than a set angle, so
 * a turning head drags its body through the same curve instead of folding it. The head is moved by the mob's motor;
 * the chain only places the rest. Positions are segment centres. One instance per body.
 */
public final class Chain {

    private final int segments;
    /** Each segment's length, from the joint ahead of it, blocks. */
    private final double[] lengths;
    private final double maxBendCos;
    /** How far each segment eases toward straight a step, 0 to 1; 0 holds whatever bend it is left in. */
    private double straighten;
    /** The ways its segments ease toward, unit vectors in the world, or null for straight behind the one ahead. */
    private double[] restX, restY, restZ;
    private final double[] x;
    private final double[] y;
    private final double[] z;

    /**
     * @param segments how many segments follow the head
     * @param spacing  distance between neighbouring centres, blocks
     * @param maxBend  the most a joint may bend, degrees; 180 for no limit
     */
    public Chain(int segments, double spacing, double maxBend) {
        this(lengths(segments, spacing), maxBend);
    }

    /**
     * A chain whose segments each have a length of their own, as a tail that tapers.
     *
     * @param lengths each segment's length, from the joint ahead of it, blocks
     * @param maxBend the most a joint may bend, degrees; 180 for no limit
     */
    public Chain(double[] lengths, double maxBend) {
        int segments = lengths.length;
        boolean positive = true;
        for (double length : lengths) positive &= length > 0;
        if (segments < 1 || !positive || maxBend <= 0 || maxBend > 180) {
            throw new IllegalArgumentException("Invalid chain");
        }
        this.segments = segments;
        this.lengths = lengths.clone();
        this.maxBendCos = Math.cos(Math.toRadians(maxBend));
        this.x = new double[segments + 1];
        this.y = new double[segments + 1];
        this.z = new double[segments + 1];
    }

    /** A chain where this one is now, to try a move on without moving this one. */
    public Chain copy() {
        Chain copy = new Chain(lengths, Math.toDegrees(Math.acos(maxBendCos)));
        copy.straighten = straighten;
        System.arraycopy(x, 0, copy.x, 0, x.length);
        System.arraycopy(y, 0, copy.y, 0, y.length);
        System.arraycopy(z, 0, copy.z, 0, z.length);
        return copy;
    }

    /**
     * Lets every segment ease a share of the way toward straight behind the one ahead each step it follows, where the
     * whole chain is then clear, as a tail in water straightens behind a body holding still. Without it a still head
     * leaves the chain however bent it was.
     *
     * @param perStep the share of the way, 0 to 1
     * @return this chain
     */
    public Chain straightening(double perStep) {
        if (perStep < 0 || perStep > 1) {
            throw new IllegalArgumentException("Straightening is a share of the way, 0 to 1");
        }
        this.straighten = perStep;
        return this;
    }

    /**
     * The way each segment eases toward from now on, a unit vector in the world for each, as the pose a model's
     * animation gives its tail; null for straight behind the one ahead. Only with {@link #straightening}.
     */
    public void restingAlong(double[] x, double[] y, double[] z) {
        if (x != null && (x.length != segments || y.length != segments || z.length != segments)) {
            throw new IllegalArgumentException("A way for each segment");
        }
        restX = x;
        restY = y;
        restZ = z;
    }

    private static double[] lengths(int segments, double spacing) {
        double[] lengths = new double[Math.max(segments, 0)];
        java.util.Arrays.fill(lengths, spacing);
        return lengths;
    }

    /** How far joint {@code i} lies from the head along a straight chain. */
    private double reach(int i) {
        double reach = 0;
        for (int k = 0; k < i; k++) reach += lengths[k];
        return reach;
    }

    public int segments() {
        return segments;
    }

    /** Lays the chain out straight behind the head, along the yaw it faces (Minecraft yaw, degrees). */
    public void reset(double hx, double hy, double hz, float yaw) {
        double dx = Math.sin(Math.toRadians(yaw));
        double dz = -Math.cos(Math.toRadians(yaw));
        for (int i = 0; i <= segments; i++) {
            x[i] = hx + dx * reach(i);
            y[i] = hy;
            z[i] = hz + dz * reach(i);
        }
    }

    /** Moves the head and lets every segment follow. */
    public void follow(double hx, double hy, double hz) {
        follow(hx, hy, hz, Double.NaN, Double.NaN, Double.NaN);
    }

    /**
     * Moves the head, facing a yaw and pitch (Minecraft's, degrees), and lets every segment follow: the first bends at
     * most the limit from straight behind the head too, as a tail can bend only so far from the body it hangs from.
     */
    public void follow(double hx, double hy, double hz, float yaw, float pitch) {
        follow(hx, hy, hz, yaw, pitch, null);
    }

    /**
     * As {@link #follow(double, double, double, float, float)}, with each segment steering round what {@code room}
     * says it can't go through: where the way it is pulled is blocked it tries straighter, then to either side and up
     * and down within its bend limit, then curled harder, up to three times its limit, then any way at all, and takes
     * the first clear one; if none is, the way it was pulled.
     */
    public void follow(double hx, double hy, double hz, float yaw, float pitch, Room room) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        follow(hx, hy, hz, Math.sin(y) * Math.cos(p), Math.sin(p), -Math.cos(y) * Math.cos(p), room);
    }

    /** Whether a segment can lie from one point to another: for chains that keep out of blocks. */
    @FunctionalInterface
    public interface Room {

        boolean clear(int segment, double ax, double ay, double az, double bx, double by, double bz);
    }

    private void follow(double hx, double hy, double hz, double backX, double backY, double backZ) {
        follow(hx, hy, hz, backX, backY, backZ, null);
    }

    private void follow(double hx, double hy, double hz, double backX, double backY, double backZ, Room room) {
        x[0] = hx;
        y[0] = hy;
        z[0] = hz;
        for (int i = 1; i <= segments; i++) {
            double dx = x[i] - x[i - 1];
            double dy = y[i] - y[i - 1];
            double dz = z[i] - z[i - 1];
            if (i >= 2 || !Double.isNaN(backX)) {
                // Keep the joint at i - 1 from folding: the bent direction is pulled toward the straight one, which
                // for the first segment is straight behind the head.
                double px = i >= 2 ? x[i - 1] - x[i - 2] : backX;
                double py = i >= 2 ? y[i - 1] - y[i - 2] : backY;
                double pz = i >= 2 ? z[i - 1] - z[i - 2] : backZ;
                double pl = Math.sqrt(px * px + py * py + pz * pz);
                double dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (pl > 1e-9 && dl > 1e-9) {
                    double cos = (px * dx + py * dy + pz * dz) / (pl * dl);
                    if (cos < maxBendCos) {
                        double[] limited = limit(px / pl, py / pl, pz / pl, dx / dl, dy / dl, dz / dl);
                        dx = limited[0];
                        dy = limited[1];
                        dz = limited[2];
                    }
                }
            }
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length < 1e-9) {
                continue;
            }
            dx /= length;
            dy /= length;
            dz /= length;
            if (room != null && !room.clear(
                i,
                x[i - 1],
                y[i - 1],
                z[i - 1],
                x[i - 1] + dx * lengths[i - 1],
                y[i - 1] + dy * lengths[i - 1],
                z[i - 1] + dz * lengths[i - 1])) {
                double[] way = steer(i, dx, dy, dz, backX, backY, backZ, room);
                dx = way[0];
                dy = way[1];
                dz = way[2];
            }
            x[i] = x[i - 1] + dx * lengths[i - 1];
            y[i] = y[i - 1] + dy * lengths[i - 1];
            z[i] = z[i - 1] + dz * lengths[i - 1];
        }
        if (straighten > 0) ease(backX, backY, backZ, room);
    }

    /**
     * Eases every segment a share of the way toward straight behind the one ahead, the first behind the head when it
     * has a heading, or toward the ways it rests along, and keeps that only if the whole chain is then clear: easing
     * one
     * segment clear of a wall can drag the next into it.
     */
    private void ease(double backX, double backY, double backZ, Room room) {
        double[] ex = x.clone(), ey = y.clone(), ez = z.clone();
        for (int i = 1; i <= segments; i++) {
            double px = restX != null ? restX[i - 1] : i >= 2 ? ex[i - 1] - ex[i - 2] : backX;
            double py = restX != null ? restY[i - 1] : i >= 2 ? ey[i - 1] - ey[i - 2] : backY;
            double pz = restX != null ? restZ[i - 1] : i >= 2 ? ez[i - 1] - ez[i - 2] : backZ;
            double dx = ex[i] - ex[i - 1], dy = ey[i] - ey[i - 1], dz = ez[i] - ez[i - 1];
            double pl = Math.sqrt(px * px + py * py + pz * pz), dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dl < 1e-9) continue;
            dx /= dl;
            dy /= dl;
            dz /= dl;
            // Without a heading the first segment keeps its way: pl is NaN.
            if (pl > 1e-9) {
                dx += (px / pl - dx) * straighten;
                dy += (py / pl - dy) * straighten;
                dz += (pz / pl - dz) * straighten;
                double sl = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (sl < 1e-9) continue;
                dx /= sl;
                dy /= sl;
                dz /= sl;
            }
            ex[i] = ex[i - 1] + dx * lengths[i - 1];
            ey[i] = ey[i - 1] + dy * lengths[i - 1];
            ez[i] = ez[i - 1] + dz * lengths[i - 1];
            if (room != null && !room.clear(i, ex[i - 1], ey[i - 1], ez[i - 1], ex[i], ey[i], ez[i])) return;
        }
        System.arraycopy(ex, 0, x, 0, ex.length);
        System.arraycopy(ey, 0, y, 0, ey.length);
        System.arraycopy(ez, 0, z, 0, ez.length);
    }

    /** The first clear way for segment {@code i} near straight on, or the way it was pulled, {@code dx, dy, dz}. */
    private double[] steer(int i, double dx, double dy, double dz, double backX, double backY, double backZ,
        Room room) {
        double px = i >= 2 ? x[i - 1] - x[i - 2] : backX, py = i >= 2 ? y[i - 1] - y[i - 2] : backY,
            pz = i >= 2 ? z[i - 1] - z[i - 2] : backZ;
        double pl = Math.sqrt(px * px + py * py + pz * pz);
        if (Double.isNaN(pl) || pl < 1e-9) {
            return new double[] { dx, dy, dz };
        }
        px /= pl;
        py /= pl;
        pz /= pl;
        double bend = Math.acos(maxBendCos), half = bend / 2;
        double[][] ways = { unit(dx + px, dy + py, dz + pz), { px, py, pz }, turned(px, py, pz, half),
            turned(px, py, pz, -half), turned(px, py, pz, bend), turned(px, py, pz, -bend),
            unit(px, py + Math.sin(half), pz), unit(px, py - Math.sin(half), pz) };
        for (double[] way : ways) {
            if (way != null && room.clear(
                i,
                x[i - 1],
                y[i - 1],
                z[i - 1],
                x[i - 1] + way[0] * lengths[i - 1],
                y[i - 1] + way[1] * lengths[i - 1],
                z[i - 1] + way[2] * lengths[i - 1])) {
                return way;
            }
        }
        // None within its bend limit, as a long body turning on the spot by a wall swings its tail at it: it curls
        // harder, up to three times its limit, the way it is pulled first, rather than lie through the wall. Its limit
        // straightens it again once it has room.
        double side = px * dz - pz * dx < 0 ? -1 : 1;
        for (double more = bend * 1.5; more <= Math.min(bend * 3, Math.PI * .85) + 1e-9; more += bend / 2) {
            for (double s : new double[] { side, -side }) {
                double[] way = turned(px, py, pz, s * more);
                if (clear(i, way, room)) {
                    return way;
                }
            }
        }
        // Still none, as with its root backed into a corner: any way that is clear at all, the nearest to straight on
        // first, doubled back along itself if it must, then slanted up or down.
        for (double more = Math.min(bend * 3, Math.PI * .85) + bend / 2; more < Math.PI + bend / 2; more += bend / 2) {
            for (double s : new double[] { side, -side }) {
                double[] way = turned(px, py, pz, s * Math.min(more, Math.PI));
                if (clear(i, way, room)) {
                    return way;
                }
            }
        }
        for (double rise : new double[] { 1, -1 }) {
            for (int eighth = 0; eighth < 8; eighth++) {
                double[] level = turned(px, 0, pz, side * eighth * Math.PI / 4);
                double[] way = unit(level[0], rise * Math.hypot(level[0], level[2]), level[2]);
                if (way != null && clear(i, way, room)) {
                    return way;
                }
            }
        }
        return new double[] { dx, dy, dz };
    }

    private boolean clear(int i, double[] way, Room room) {
        return room.clear(
            i,
            x[i - 1],
            y[i - 1],
            z[i - 1],
            x[i - 1] + way[0] * lengths[i - 1],
            y[i - 1] + way[1] * lengths[i - 1],
            z[i - 1] + way[2] * lengths[i - 1]);
    }

    /** A direction turned about the vertical by an angle, radians. */
    private static double[] turned(double x, double y, double z, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return new double[] { x * cos - z * sin, y, x * sin + z * cos };
    }

    private static double[] unit(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        return length < 1e-9 ? null : new double[] { x / length, y / length, z / length };
    }

    /** The direction at most the bend limit away from {@code along}, in the plane toward {@code wanted}. */
    private double[] limit(double ax, double ay, double az, double wx, double wy, double wz) {
        // The part of the wanted direction perpendicular to the straight one.
        double dot = ax * wx + ay * wy + az * wz;
        double ox = wx - ax * dot;
        double oy = wy - ay * dot;
        double oz = wz - az * dot;
        double ol = Math.sqrt(ox * ox + oy * oy + oz * oz);
        if (ol < 1e-9) {
            return new double[] { ax, ay, az };
        }
        double sin = Math.sqrt(1 - maxBendCos * maxBendCos);
        return new double[] { ax * maxBendCos + ox / ol * sin, ay * maxBendCos + oy / ol * sin,
            az * maxBendCos + oz / ol * sin };
    }

    public double x(int i) {
        return x[i];
    }

    public double y(int i) {
        return y[i];
    }

    public double z(int i) {
        return z[i];
    }

    /** The yaw segment {@code i} faces, toward the segment ahead of it. */
    public float yaw(int i) {
        int ahead = Math.max(0, i - 1);
        int self = Math.max(1, i);
        return (float) (Math.toDegrees(Math.atan2(z[ahead] - z[self], x[ahead] - x[self])) - 90.0);
    }

    public float pitch(int i) {
        int ahead = Math.max(0, i - 1);
        int self = Math.max(1, i);
        double dx = x[ahead] - x[self];
        double dz = z[ahead] - z[self];
        return (float) -Math.toDegrees(Math.atan2(y[ahead] - y[self], Math.sqrt(dx * dx + dz * dz)));
    }
}
