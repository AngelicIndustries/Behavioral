package industries.angelic.behavioral.core.motion;

/** Angle helpers in Minecraft's conventions: degrees, yaw 0 faces +Z, pitch is negative looking up. */
public final class Angles {

    private Angles() {}

    /** Wraps to [-180, 180). */
    public static float wrap(float degrees) {
        float wrapped = degrees % 360f;
        if (wrapped >= 180f) {
            wrapped -= 360f;
        } else if (wrapped < -180f) {
            wrapped += 360f;
        }
        return wrapped;
    }

    /** The signed shortest turn from {@code from} to {@code to}. */
    public static float difference(float from, float to) {
        return wrap(to - from);
    }

    /** Turns from {@code current} toward {@code target} by at most {@code maxStep}, the short way round. */
    public static float approach(float current, float target, float maxStep) {
        float delta = difference(current, target);
        if (delta > maxStep) {
            delta = maxStep;
        } else if (delta < -maxStep) {
            delta = -maxStep;
        }
        return current + delta;
    }

    /** The yaw that faces along (dx, dz). */
    public static float yawToward(double dx, double dz) {
        return (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
    }

    /** The pitch that faces along (dx, dy, dz). */
    public static float pitchToward(double dx, double dy, double dz) {
        return (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
    }
}
