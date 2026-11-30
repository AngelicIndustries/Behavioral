package industries.angelic.behavioral.core.motion;

/** How a walking body turns and moves. Immutable; the {@code with} methods return copies. */
public final class WalkProfile {

    public static final WalkProfile DEFAULT = new WalkProfile(20f, 30f, 90f, 10f, 40f, 75f);

    /**
     * Vanilla 1.7.10's move and look helpers: the body turns at most 30 degrees a tick and never slows down for a
     * turn; the head turns 10 degrees a tick by default and stays within 75 degrees of the body.
     */
    public static final WalkProfile VANILLA = new WalkProfile(30f, 179f, 180f, 10f, 40f, 75f, true, false);

    /**
     * An animal's walk, for mobs ported from modern versions or written anew: it turns as fast as its size allows,
     * about 37 degrees a tick for a body 0.45 wide like a roadrunner's down to 14 for an elephant's 3, and slows into
     * turns too tight for its speed instead of running circles around a spot. It steps up blocks in its way.
     * {@link #withTurnRate} sets a turn rate of its own for a mob nimbler or clumsier than its size.
     */
    public static final WalkProfile NATURAL = new WalkProfile(30f, 179f, 180f, 10f, 40f, 75f, true, true, true, true);

    private final float turnRate;
    private final float fullSpeedWithin;
    private final float stopBeyond;
    private final float headYawRate;
    private final float headPitchRate;
    private final float maxHeadOffset;
    private final boolean floats;
    private final boolean jumpsWhenBlocked;
    private final boolean scalesWithBody;
    private final boolean slowsIntoTurns;

    private WalkProfile(float turnRate, float fullSpeedWithin, float stopBeyond, float headYawRate, float headPitchRate,
        float maxHeadOffset) {
        this(turnRate, fullSpeedWithin, stopBeyond, headYawRate, headPitchRate, maxHeadOffset, true, true);
    }

    private WalkProfile(float turnRate, float fullSpeedWithin, float stopBeyond, float headYawRate, float headPitchRate,
        float maxHeadOffset, boolean floats, boolean jumpsWhenBlocked) {
        this(
            turnRate,
            fullSpeedWithin,
            stopBeyond,
            headYawRate,
            headPitchRate,
            maxHeadOffset,
            floats,
            jumpsWhenBlocked,
            false,
            false);
    }

    private WalkProfile(float turnRate, float fullSpeedWithin, float stopBeyond, float headYawRate, float headPitchRate,
        float maxHeadOffset, boolean floats, boolean jumpsWhenBlocked, boolean scalesWithBody, boolean slowsIntoTurns) {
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
        this.scalesWithBody = scalesWithBody;
        this.slowsIntoTurns = slowsIntoTurns;
    }

    /** Maximum body turn in degrees per tick. */
    public float turnRate() {
        return turnRate;
    }

    /** Maximum body turn in degrees per tick for a body this wide: {@link #turnRate()}, or one from its size. */
    public float turnRate(float bodyWidth) {
        if (!scalesWithBody) {
            return turnRate;
        }
        return Math.max(8f, Math.min(45f, 25f / (float) Math.sqrt(Math.max(0.1f, bodyWidth))));
    }

    /** Whether the body slows down for a point too close beside it to reach at full speed. */
    public boolean slowsIntoTurns() {
        return slowsIntoTurns;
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

    /** A turn rate of its own, whatever the body's size. */
    public WalkProfile withTurnRate(float degreesPerTick) {
        return new WalkProfile(
            degreesPerTick,
            fullSpeedWithin,
            stopBeyond,
            headYawRate,
            headPitchRate,
            maxHeadOffset,
            floats,
            jumpsWhenBlocked,
            false,
            slowsIntoTurns);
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
            jumpsWhenBlocked,
            scalesWithBody,
            slowsIntoTurns);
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
            jumpsWhenBlocked,
            scalesWithBody,
            slowsIntoTurns);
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
            jumpsWhenBlocked,
            scalesWithBody,
            slowsIntoTurns);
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
