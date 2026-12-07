package industries.angelic.behavioral.core.steer;

/**
 * The body of a serpent, centipede or train of segments: each segment follows the one before it at a fixed
 * spacing, like FABRIK's forward pass with the head as the moving end, and no joint bends more than a set angle, so
 * a turning head drags its body through the same curve instead of folding it. The head is moved by the mob's motor;
 * the chain only places the rest. Positions are segment centres. One instance per body.
 */
public final class Chain {

    private final int segments;
    private final double spacing;
    private final double maxBendCos;
    private final double[] x;
    private final double[] y;
    private final double[] z;

    /**
     * @param segments how many segments follow the head
     * @param spacing  distance between neighbouring centres, blocks
     * @param maxBend  the most a joint may bend, degrees; 180 for no limit
     */
    public Chain(int segments, double spacing, double maxBend) {
        if (segments < 1 || spacing <= 0 || maxBend <= 0 || maxBend > 180) {
            throw new IllegalArgumentException("Invalid chain");
        }
        this.segments = segments;
        this.spacing = spacing;
        this.maxBendCos = Math.cos(Math.toRadians(maxBend));
        this.x = new double[segments + 1];
        this.y = new double[segments + 1];
        this.z = new double[segments + 1];
    }

    /** A chain where this one is now, to try a move on without moving this one. */
    public Chain copy() {
        Chain copy = new Chain(segments, spacing, Math.toDegrees(Math.acos(maxBendCos)));
        System.arraycopy(x, 0, copy.x, 0, x.length);
        System.arraycopy(y, 0, copy.y, 0, y.length);
        System.arraycopy(z, 0, copy.z, 0, z.length);
        return copy;
    }

    public int segments() {
        return segments;
    }

    /** Lays the chain out straight behind the head, along the yaw it faces (Minecraft yaw, degrees). */
    public void reset(double hx, double hy, double hz, float yaw) {
        double dx = Math.sin(Math.toRadians(yaw));
        double dz = -Math.cos(Math.toRadians(yaw));
        for (int i = 0; i <= segments; i++) {
            x[i] = hx + dx * spacing * i;
            y[i] = hy;
            z[i] = hz + dz * spacing * i;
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
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        follow(hx, hy, hz, Math.sin(y) * Math.cos(p), Math.sin(p), -Math.cos(y) * Math.cos(p));
    }

    private void follow(double hx, double hy, double hz, double backX, double backY, double backZ) {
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
            x[i] = x[i - 1] + dx / length * spacing;
            y[i] = y[i - 1] + dy / length * spacing;
            z[i] = z[i - 1] + dz / length * spacing;
        }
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
