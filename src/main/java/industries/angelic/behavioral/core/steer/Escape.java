package industries.angelic.behavioral.core.steer;

import java.util.Random;

/**
 * When and where prey runs. Flight initiation follows Ydenberg and Dill (1986): fleeing is an economic choice, so
 * the distance at which prey flees grows with how fast and how directly the threat approaches, and shrinks while the
 * prey has something to lose by leaving, such as food. Once it flees it keeps going until the threat is clearly
 * farther, like a Schmitt trigger. The direction follows Domenici et al. (2011): escape headings spread over a
 * sector on either side rather than straight away, which keeps the prey unpredictable and stops it from running
 * into the wall behind it. Immutable.
 */
public final class Escape {

    private final double baseDistance;
    private final double speedGain;
    private final double directnessGain;
    private final double investmentDiscount;
    private final double release;
    private final float minAngle;
    private final float maxAngle;

    /**
     * @param baseDistance       flight distance for a threat standing still, blocks
     * @param speedGain          how much each block per tick of approach speed widens it, relative
     * @param directnessGain     how much a threat heading straight at the prey widens it, relative
     * @param investmentDiscount how much full investment (feeding, guarding young) narrows it, 0 to 1
     * @param release            the threat must be this many times the flight distance away to stop fleeing
     * @param minAngle           the escape sector, degrees from the threat's bearing: 180 is straight away
     */
    public Escape(double baseDistance, double speedGain, double directnessGain, double investmentDiscount,
        double release, float minAngle, float maxAngle) {
        if (baseDistance <= 0 || release < 1 || minAngle < 0 || maxAngle > 180 || minAngle > maxAngle) {
            throw new IllegalArgumentException("Invalid escape parameters");
        }
        this.baseDistance = baseDistance;
        this.speedGain = speedGain;
        this.directnessGain = directnessGain;
        this.investmentDiscount = investmentDiscount;
        this.release = release;
        this.minAngle = minAngle;
        this.maxAngle = maxAngle;
    }

    /** A deer-like default: 8 blocks, doubled by a sprint straight at it, escaping 120 to 180 degrees off. */
    public static Escape grazer() {
        return new Escape(8, 3.0, 0.5, 0.4, 1.5, 120f, 180f);
    }

    /**
     * The flight initiation distance now.
     *
     * @param approachSpeed how fast the threat closes in, blocks per tick; negative when it moves away
     * @param directness    the cosine between the threat's heading and its line to the prey, -1 to 1
     * @param investment    what the prey would give up by leaving, 0 to 1
     */
    public double flightDistance(double approachSpeed, double directness, double investment) {
        double speed = Math.max(0, approachSpeed);
        double aim = Math.max(0, directness);
        double invested = Math.max(0, Math.min(1, investment));
        return baseDistance * (1 + speedGain * speed)
            * (1 + directnessGain * aim)
            * (1 - investmentDiscount * invested);
    }

    /** Whether to flee, given whether the prey already is: starts inside the flight distance, ends past release. */
    public boolean shouldFlee(boolean fleeing, double distance, double flightDistance) {
        return distance < (fleeing ? flightDistance * release : flightDistance);
    }

    /**
     * An escape heading in degrees of yaw, sampled from the sector on a random side of the threat's bearing.
     *
     * @param bearingToThreat the yaw from the prey toward the threat
     */
    public float heading(float bearingToThreat, Random random) {
        float off = minAngle + random.nextFloat() * (maxAngle - minAngle);
        return bearingToThreat + (random.nextBoolean() ? off : -off);
    }
}
