package industries.angelic.behavioral.entity.body;

/**
 * Where a body is and how it is turned, for asking where its parts would be: its position, its heading and pitch,
 * its head's turn from that heading, and its lift, a pose of its own such as how high a long neck holds its head.
 */
public final class BodyPose {

    public final double x;
    public final double y;
    public final double z;
    /** Minecraft yaw, degrees. */
    public final float yaw;
    public final float pitch;
    /** The head's turn from {@link #yaw}, degrees. */
    public final float headYaw;
    public final float lift;

    public BodyPose(double x, double y, double z, float yaw, float pitch, float headYaw, float lift) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.headYaw = headYaw;
        this.lift = lift;
    }

    public BodyPose moved(double dx, double dy, double dz) {
        return new BodyPose(x + dx, y + dy, z + dz, yaw, pitch, headYaw, lift);
    }

    public BodyPose withYaw(float yaw) {
        return new BodyPose(x, y, z, yaw, pitch, headYaw, lift);
    }

    public BodyPose withPitch(float pitch) {
        return new BodyPose(x, y, z, yaw, pitch, headYaw, lift);
    }

    public BodyPose withHeadYaw(float headYaw) {
        return new BodyPose(x, y, z, yaw, pitch, headYaw, lift);
    }

    public BodyPose withLift(float lift) {
        return new BodyPose(x, y, z, yaw, pitch, headYaw, lift);
    }
}
