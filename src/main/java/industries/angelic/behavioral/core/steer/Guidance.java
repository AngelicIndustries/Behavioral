package industries.angelic.behavioral.core.steer;

import industries.angelic.behavioral.core.motion.Angles;

/**
 * Pursuit as a guidance law, after Brighton et al. (2017, 2019): falcons intercept by proportional navigation,
 * turning at a rate proportional to how fast the line of sight to the prey rotates, which leads a crossing target
 * instead of chasing its tail; hawks in clutter mix in a pursuit term that turns them toward the prey's bearing.
 * Plain pursuit is {@code navigation = 0, pursuit = 1}. One instance per chase; it remembers the last line of sight.
 */
public final class Guidance {

    private final double navigation;
    private final double pursuit;
    private double lastBearing = Double.NaN;

    /**
     * @param navigation N, the proportional navigation gain; 3 is typical of missiles and falcons
     * @param pursuit    the share of the bearing error turned each tick, 0 to 1
     */
    public Guidance(double navigation, double pursuit) {
        this.navigation = navigation;
        this.pursuit = pursuit;
    }

    public static Guidance proportional() {
        return new Guidance(3, 0);
    }

    public static Guidance pursuit() {
        return new Guidance(0, 1);
    }

    /** Hawk-like: proportional navigation with a little pursuit, for erratic prey up close. */
    public static Guidance mixed() {
        return new Guidance(2.5, 0.1);
    }

    /**
     * The heading to steer to this tick, in degrees of yaw.
     *
     * @param heading the pursuer's current heading
     */
    public float steer(double x, double z, float heading, double targetX, double targetZ) {
        float bearing = Angles.yawToward(targetX - x, targetZ - z);
        if (Double.isNaN(lastBearing)) {
            // No line-of-sight rate yet: start by heading at the target.
            lastBearing = bearing;
            return bearing;
        }
        float turn = (float) (navigation * Angles.difference((float) lastBearing, bearing)
            + pursuit * Angles.difference(heading, bearing));
        lastBearing = bearing;
        return heading + turn;
    }

    /** Forgets the line of sight, e.g. when the target changes. */
    public void reset() {
        lastBearing = Double.NaN;
    }
}
