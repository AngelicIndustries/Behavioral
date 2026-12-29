package industries.angelic.behavioral.core.motion;

import java.util.Locale;

/**
 * A locomotion request: which way the body should go and how fast. Speed is a multiplier of the mob's movement speed
 * attribute, like the speed modifiers of vanilla and modern goals; zero turns in place. Walkers use the horizontal
 * part; flyers and swimmers also the vertical one. A request can also ask to strafe sideways and to jump now.
 * Immutable.
 */
public final class Move {

    private final boolean towardPoint;
    private final float yaw;
    private final float pitch;
    private final double x;
    private final double y;
    private final double z;
    private final float speed;
    private final float strafe;

    private enum Jump {
        NONE,
        FLOAT,
        JUMP
    }

    private final Jump jump;
    private final float facing;
    private final double launchX;
    private final double launchY;
    private final double launchZ;
    private final float forwardInput;
    private final boolean arriving;
    private final boolean planned;

    private Move(boolean towardPoint, float yaw, float pitch, double x, double y, double z, float speed, float strafe,
        Jump jump) {
        this(
            towardPoint,
            yaw,
            pitch,
            x,
            y,
            z,
            speed,
            strafe,
            jump,
            Float.NaN,
            Double.NaN,
            0,
            0,
            Float.NaN,
            false,
            false);
    }

    private Move(boolean towardPoint, float yaw, float pitch, double x, double y, double z, float speed, float strafe,
        Jump jump, float facing, double launchX, double launchY, double launchZ, float forwardInput, boolean arriving,
        boolean planned) {
        if (speed < 0f || Float.isNaN(speed) || Float.isNaN(strafe)) {
            throw new IllegalArgumentException("Speed must be zero or positive: " + speed);
        }
        this.towardPoint = towardPoint;
        this.yaw = yaw;
        this.pitch = pitch;
        this.x = x;
        this.y = y;
        this.z = z;
        this.speed = speed;
        this.strafe = strafe;
        this.jump = jump;
        this.facing = facing;
        this.launchX = launchX;
        this.launchY = launchY;
        this.launchZ = launchZ;
        this.forwardInput = forwardInput;
        this.arriving = arriving;
        this.planned = planned;
    }

    public static Move heading(float yaw, float speed) {
        return new Move(false, yaw, 0f, 0, 0, 0, speed, 0f, Jump.NONE);
    }

    /** A heading in three dimensions, for flyers and swimmers; pitch is negative going up. */
    public static Move heading(float yaw, float pitch, float speed) {
        return new Move(false, yaw, pitch, 0, 0, 0, speed, 0f, Jump.NONE);
    }

    /** The heading is recomputed from the body's position when the request is committed. */
    public static Move toward(double x, double y, double z, float speed) {
        return new Move(true, 0f, 0f, x, y, z, speed, 0f, Jump.NONE);
    }

    /**
     * Sets the body's velocity this tick instead of steering it, for leaps and lunges: vanilla's spider leap is
     * {@code launch(dx / d * 0.4 + motionX * 0.2, 0.4, ...)}. The body keeps its yaw.
     */
    public static Move launch(double motionX, double motionY, double motionZ) {
        return launch(motionX, motionY, motionZ, Float.NaN);
    }

    /** A launch that also turns the body toward {@code facing}; see {@link #facing}. */
    public static Move launch(double motionX, double motionY, double motionZ, float facing) {
        return new Move(
            false,
            0f,
            0f,
            0,
            0,
            0,
            0f,
            0f,
            Jump.NONE,
            facing,
            motionX,
            motionY,
            motionZ,
            Float.NaN,
            false,
            false);
    }

    /**
     * Modern's strafe ({@code MoveControl.strafe}): the body walks at {@code speed} times its movement speed with these
     * inputs, forward (backward if negative) and to the left (right if negative), as raw as modern sets them, while
     * it turns to face {@code facing}.
     */
    public static Move inputs(float forward, float left, float speed, float facing) {
        return new Move(
            false,
            facing,
            0f,
            0,
            0,
            0,
            speed,
            left,
            Jump.NONE,
            facing,
            Double.NaN,
            0,
            0,
            forward,
            false,
            false);
    }

    public static Move face(float yaw) {
        return heading(yaw, 0f);
    }

    public static Move faceToward(double x, double y, double z) {
        return toward(x, y, z, 0f);
    }

    /** The same request, also strafing at this multiple of the movement speed; positive is to the left. */
    public Move strafing(float strafe) {
        return new Move(
            towardPoint,
            yaw,
            pitch,
            x,
            y,
            z,
            speed,
            strafe,
            jump,
            facing,
            launchX,
            launchY,
            launchZ,
            forwardInput,
            arriving,
            planned);
    }

    /** The same request, also jumping this tick, e.g. a slime's hop or a leap. */
    public Move jumping() {
        return withJump(Jump.JUMP);
    }

    /** A swim stroke. Walking motors regulate lift at the waterline. Other motors see the usual jump. */
    public Move floating() {
        return jump == Jump.JUMP ? this : withJump(Jump.FLOAT);
    }

    /** The same request without its jump, to repeat it on later ticks without hopping each time. */
    public Move withoutJump() {
        return withJump(Jump.NONE);
    }

    private Move withJump(Jump next) {
        if (jump == next) return this;
        return new Move(
            towardPoint,
            yaw,
            pitch,
            x,
            y,
            z,
            speed,
            strafe,
            next,
            facing,
            launchX,
            launchY,
            launchZ,
            forwardInput,
            arriving,
            planned);
    }

    /**
     * The same request, on the tick the body gets where it was sent: a flight controller brakes rather than pushes on,
     * as Alex's Mobs' does on arrival.
     */
    public Move arriving() {
        return new Move(
            towardPoint,
            yaw,
            pitch,
            x,
            y,
            z,
            speed,
            strafe,
            jump,
            facing,
            launchX,
            launchY,
            launchZ,
            forwardInput,
            true,
            planned);
    }

    /**
     * The same request, as a point of a planned path: the planner found the body fits there, at that height, so a motor
     * that otherwise keeps its own depth or height, as one that keeps a swimmer hidden under the surface, may take the
     * point's.
     */
    public Move planned() {
        return new Move(
            towardPoint,
            yaw,
            pitch,
            x,
            y,
            z,
            speed,
            strafe,
            jump,
            facing,
            launchX,
            launchY,
            launchZ,
            forwardInput,
            arriving,
            true);
    }

    /** Whether the point is one of a planned path; see {@link #planned()}. */
    public boolean isPlanned() {
        return planned;
    }

    /** Whether the body gets where it was sent this tick; see {@link #arriving()}. */
    public boolean isArriving() {
        return arriving;
    }

    /** Whether this request gives the inputs themselves; see {@link #inputs}. */
    public boolean isInputs() {
        return !Float.isNaN(forwardInput);
    }

    /** The forward input of an {@link #inputs} request. */
    public float forwardInput() {
        return forwardInput;
    }

    /** Whether this request sets the velocity; see {@link #launch}. */
    public boolean isLaunch() {
        return !Double.isNaN(launchX);
    }

    public double launchX() {
        return launchX;
    }

    public double launchY() {
        return launchY;
    }

    public double launchZ() {
        return launchZ;
    }

    /**
     * The same request, but the body faces {@code yaw} while it moves, e.g. backing away from a target or a ghast
     * drifting while it watches its prey. Motors that can't move sideways ignore it.
     */
    public Move facing(float yaw) {
        return new Move(
            towardPoint,
            this.yaw,
            pitch,
            x,
            y,
            z,
            speed,
            strafe,
            jump,
            yaw,
            launchX,
            launchY,
            launchZ,
            forwardInput,
            arriving,
            planned);
    }

    /** Whether {@link #facing} was set. */
    public boolean hasFacing() {
        return !Float.isNaN(facing);
    }

    public float facingYaw() {
        return facing;
    }

    /** The yaw this request asks for, given where the body is. */
    public float yawFrom(double bodyX, double bodyZ) {
        return towardPoint ? Angles.yawToward(x - bodyX, z - bodyZ) : yaw;
    }

    /** The pitch this request asks for, given where the body is. */
    public float pitchFrom(double bodyX, double bodyY, double bodyZ) {
        return towardPoint ? Angles.pitchToward(x - bodyX, y - bodyY, z - bodyZ) : pitch;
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

    public float strafe() {
        return strafe;
    }

    public boolean jump() {
        return jump != Jump.NONE;
    }

    public boolean isFloating() {
        return jump == Jump.FLOAT;
    }

    @Override
    public String toString() {
        if (isLaunch()) {
            return String.format(Locale.ROOT, "launch (%.2f, %.2f, %.2f)", launchX, launchY, launchZ);
        }
        String where = towardPoint ? String.format(Locale.ROOT, "toward (%.1f, %.1f, %.1f)", x, y, z)
            : pitch == 0f ? String.format(Locale.ROOT, "heading %.1f", yaw)
                : String.format(Locale.ROOT, "heading %.1f pitch %.1f", yaw, pitch);
        String text = speed == 0f ? "face " + where : where + String.format(Locale.ROOT, " x%.2f", speed);
        if (strafe != 0f) {
            text += String.format(Locale.ROOT, " strafe %.2f", strafe);
        }
        if (arriving) {
            text += " arriving";
        }
        return isFloating() ? text + " float" : jump() ? text + " jump" : text;
    }
}
