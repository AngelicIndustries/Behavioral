package industries.angelic.behavioral.core.motion;

import java.util.Locale;

/** A head request: look at a point, or in a fixed direction. */
public final class Look {

    private final boolean atPoint;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;

    private Look(boolean atPoint, double x, double y, double z, float yaw, float pitch) {
        this.atPoint = atPoint;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public static Look at(double x, double y, double z) {
        return new Look(true, x, y, z, 0f, 0f);
    }

    public static Look direction(float yaw, float pitch) {
        return new Look(false, 0, 0, 0, yaw, pitch);
    }

    public float yawFrom(double eyeX, double eyeZ) {
        return atPoint ? Angles.yawToward(x - eyeX, z - eyeZ) : yaw;
    }

    public float pitchFrom(double eyeX, double eyeY, double eyeZ) {
        return atPoint ? Angles.pitchToward(x - eyeX, y - eyeY, z - eyeZ) : pitch;
    }

    @Override
    public String toString() {
        return atPoint ? String.format(Locale.ROOT, "at (%.1f, %.1f, %.1f)", x, y, z)
            : String.format(Locale.ROOT, "yaw %.1f pitch %.1f", yaw, pitch);
    }
}
