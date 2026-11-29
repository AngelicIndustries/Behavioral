package industries.angelic.behavioral.core.steer;

/**
 * Aiming a projectile at a moving target: where to point so that a shot at a given speed meets the target, with
 * vanilla-style gravity and drag per tick. Solves by iterating on the flight time, which converges for anything a
 * mob would shoot at. Minecraft-free.
 */
public final class Ballistics {

    private Ballistics() {}

    /** The result: a velocity to launch with, and how many ticks the shot takes. */
    public static final class Solution {

        public final double vx;
        public final double vy;
        public final double vz;
        public final int ticks;

        Solution(double vx, double vy, double vz, int ticks) {
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.ticks = ticks;
        }
    }

    /**
     * @param speed   launch speed, blocks per tick (an arrow at full draw is 3, a fireball's acceleration differs)
     * @param gravity blocks per tick squared, subtracted each tick (arrows 0.05, none for fireballs)
     * @param drag    velocity multiplier each tick (arrows 0.99)
     * @return null if the target can't be reached at this speed
     */
    public static Solution aim(double sx, double sy, double sz, double tx, double ty, double tz, double tvx, double tvy,
        double tvz, double speed, double gravity, double drag) {
        int ticks = Math.max(1, (int) Math.round(distance(sx, sy, sz, tx, ty, tz) / speed));
        Solution best = null;
        for (int iteration = 0; iteration < 8; iteration++) {
            // Where the target will be, then the launch velocity that reaches it in that time.
            double px = tx + tvx * ticks;
            double py = ty + tvy * ticks;
            double pz = tz + tvz * ticks;
            double travel = travelFactor(drag, ticks);
            double fall = fallDistance(gravity, drag, ticks);
            double vx = (px - sx) / travel;
            double vy = (py - sy + fall) / travel;
            double vz = (pz - sz) / travel;
            double needed = Math.sqrt(vx * vx + vy * vy + vz * vz);
            best = new Solution(vx, vy, vz, ticks);
            // Too fast needed: the shot takes longer; too slow: shorter.
            int next = Math.max(1, (int) Math.round(ticks * needed / speed));
            if (next == ticks) {
                break;
            }
            ticks = next;
        }
        double length = Math.sqrt(best.vx * best.vx + best.vy * best.vy + best.vz * best.vz);
        if (length > speed * 1.05 || length < 1e-9) {
            return length < 1e-9 ? null : scaled(best, speed / length);
        }
        return scaled(best, speed / length);
    }

    private static Solution scaled(Solution s, double factor) {
        return new Solution(s.vx * factor, s.vy * factor, s.vz * factor, s.ticks);
    }

    /** How far a unit velocity carries in {@code ticks} under drag. */
    static double travelFactor(double drag, int ticks) {
        if (Math.abs(1 - drag) < 1e-9) {
            return ticks;
        }
        return (1 - Math.pow(drag, ticks)) / (1 - drag);
    }

    /** How far gravity pulls a shot down in {@code ticks} under drag, the way entities apply both each tick. */
    static double fallDistance(double gravity, double drag, int ticks) {
        double velocity = 0;
        double fallen = 0;
        for (int i = 0; i < ticks; i++) {
            velocity = velocity * drag + gravity;
            fallen += velocity;
        }
        return fallen;
    }

    private static double distance(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
