package industries.angelic.behavioral.core.motion;

import java.util.Locale;

/**
 * A locomotion request: which way the body should face and how fast it should go. Speed is a multiplier of the
 * mob's movement speed attribute, like the speed modifiers of vanilla and modern goals. Zero turns in place.
 */
public final class Move {

    private final boolean towardPoint;
    private final float yaw;
    private final double x;
    private final double y;
    private final double z;
    private final float speed;

    private Move(boolean towardPoint, float yaw, double x, double y, double z, float speed) {
        if (speed < 0f || Float.isNaN(speed)) {
            throw new IllegalArgumentException("Speed must be zero or positive: " + speed);
        }
        this.towardPoint = towardPoint;
        this.yaw = yaw;
        this.x = x;
        this.y = y;
        this.z = z;
        this.speed = speed;
    }

    public static Move heading(float yaw, float speed) {
        return new Move(false, yaw, 0, 0, 0, speed);
    }

    /** The heading is recomputed from the body's position when the request is committed. */
    public static Move toward(double x, double y, double z, float speed) {
        return new Move(true, 0f, x, y, z, speed);
    }

    public static Move face(float yaw) {
        return heading(yaw, 0f);
    }

    public static Move faceToward(double x, double y, double z) {
        return toward(x, y, z, 0f);
    }

    /** The yaw this request asks for, given where the body is. */
    public float yawFrom(double bodyX, double bodyZ) {
        return towardPoint ? Angles.yawToward(x - bodyX, z - bodyZ) : yaw;
    }

    public boolean isTowardPoint() {
        return towardPoint;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    public float speed() {
        return speed;
    }

    @Override
    public String toString() {
        String where = towardPoint ? String.format(Locale.ROOT, "toward (%.1f, %.1f, %.1f)", x, y, z)
            : String.format(Locale.ROOT, "heading %.1f", yaw);
        return speed == 0f ? "face " + where : where + String.format(Locale.ROOT, " x%.2f", speed);
    }
}
