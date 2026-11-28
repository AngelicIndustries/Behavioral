package industries.angelic.behavioral.core.motion;

/** How a walking body turns and moves. Immutable; the {@code with} methods return copies. */
public final class WalkProfile {

    public static final WalkProfile DEFAULT = new WalkProfile(20f, 30f, 90f, 10f, 40f, 75f);

    /**
     * Vanilla 1.7.10's move and look helpers: the body turns at most 30 degrees a tick and never slows down for a
     * turn; the head turns 10 degrees a tick by default and stays within 75 degrees of the body.
     */
    public static final WalkProfile VANILLA = new WalkProfile(30f, 179f, 180f, 10f, 40f, 75f, true, false);

    private final float turnRate;
    private final float fullSpeedWithin;
    private final float stopBeyond;
    private final float headYawRate;
    private final float headPitchRate;
    private final float maxHeadOffset;
    private final boolean floats;
    private final boolean jumpsWhenBlocked;

    private WalkProfile(float turnRate, float fullSpeedWithin, float stopBeyond, float headYawRate, float headPitchRate,
        float maxHeadOffset) {
        this(turnRate, fullSpeedWithin, stopBeyond, headYawRate, headPitchRate, maxHeadOffset, true, true);
    }

    private WalkProfile(float turnRate, float fullSpeedWithin, float stopBeyond, float headYawRate, float headPitchRate,
        float maxHeadOffset, boolean floats, boolean jumpsWhenBlocked) {
        if (turnRate <= 0f || headYawRate <= 0f || headPitchRate <= 0f) {
            throw new IllegalArgumentException("Turn rates must be positive");
        }
        if (fullSpeedWithin < 0f || stopBeyond <= fullSpeedWithin || stopBeyond > 180f) {
            throw new IllegalArgumentException("Need 0 <= fullSpeedWithin < stopBeyond <= 180");
        }
        if (maxHeadOffset < 0f || maxHeadOffset > 180f) {
            throw new IllegalArgumentException("maxHeadOffset must be within [0, 180]");
        }
        this.turnRate = turnRate;
        this.fullSpeedWithin = fullSpeedWithin;
        this.stopBeyond = stopBeyond;
        this.headYawRate = headYawRate;
        this.headPitchRate = headPitchRate;
        this.maxHeadOffset = maxHeadOffset;
        this.floats = floats;
        this.jumpsWhenBlocked = jumpsWhenBlocked;
    }

    /** Maximum body turn in degrees per tick. */
    public float turnRate() {
        return turnRate;
    }

    public float headYawRate() {
        return headYawRate;
    }

    public float headPitchRate() {
        return headPitchRate;
    }

    /** How far the head may turn away from the body. */
    public float maxHeadOffset() {
        return maxHeadOffset;
    }

    /**
     * Whether a walking body jumps when it bumps into a block. Vanilla's move helper doesn't; it only jumps toward a
     * path point above the feet.
     */
    public boolean jumpsWhenBlocked() {
        return jumpsWhenBlocked;
    }

    /** Whether the body keeps its head above water and lava by jumping, like vanilla's swimming goal. */
    public boolean floats() {
        return floats;
    }

    public WalkProfile withTurnRate(float degreesPerTick) {
        return new WalkProfile(
            degreesPerTick,
            fullSpeedWithin,
            stopBeyond,
            headYawRate,
            headPitchRate,
            maxHeadOffset,
            floats,
            jumpsWhenBlocked);
    }

    /** Full speed while the heading error is within {@code fullSpeedWithin}, none beyond {@code stopBeyond}. */
    public WalkProfile withAlignment(float fullSpeedWithin, float stopBeyond) {
        return new WalkProfile(
            turnRate,
            fullSpeedWithin,
            stopBeyond,
            headYawRate,
            headPitchRate,
            maxHeadOffset,
            floats,
            jumpsWhenBlocked);
    }

    public WalkProfile withHead(float yawRate, float pitchRate, float maxOffset) {
        return new WalkProfile(
            turnRate,
            fullSpeedWithin,
            stopBeyond,
            yawRate,
            pitchRate,
            maxOffset,
            floats,
            jumpsWhenBlocked);
    }

    /** For bodies without vanilla's swimming goal, which sink. */
    public WalkProfile sinking() {
        return new WalkProfile(
            turnRate,
            fullSpeedWithin,
            stopBeyond,
            headYawRate,
            headPitchRate,
            maxHeadOffset,
            false,
            jumpsWhenBlocked);
    }

    /**
     * The share of the requested speed to use while the body still faces {@code headingError} degrees away from
     * where it wants to go. A body far off its heading turns in place instead of walking sideways or backwards.
     */
    public float forwardFactor(float headingError) {
        float error = Math.abs(Angles.wrap(headingError));
        if (error <= fullSpeedWithin) {
            return 1f;
        }
        if (error >= stopBeyond) {
            return 0f;
        }
        return 1f - (error - fullSpeedWithin) / (stopBeyond - fullSpeedWithin);
    }
}
