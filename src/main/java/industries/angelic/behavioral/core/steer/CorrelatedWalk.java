package industries.angelic.behavioral.core.steer;

import java.util.Random;

/**
 * Kareiva and Shigesada's (1983) correlated random walk: steps of constant length, each turning from the last by an
 * angle drawn from a normal distribution, so a walker keeps roughly to its heading and drifts off it over time, as
 * grazing animals and foraging insects do. Their expected squared displacement is what the walk is checked against.
 */
public final class CorrelatedWalk {

    private CorrelatedWalk() {}

    /** The next heading, in degrees: the last plus a turn with standard deviation {@code sigma} degrees. */
    public static float turn(float heading, float sigma, Random random) {
        return heading + (float) random.nextGaussian() * sigma;
    }

    /** The mean cosine of a normal turn with standard deviation {@code sigma} degrees: {@code exp(-s^2 / 2)}. */
    public static double meanCosine(double sigma) {
        double s = Math.toRadians(sigma);
        return Math.exp(-s * s / 2);
    }

    /**
     * The expected squared distance from the start after {@code n} steps of length {@code step} (Kareiva and
     * Shigesada 1983, for turns with zero mean sine): {@code n l^2 (1+c)/(1-c) - 2 l^2 c (1-c^n)/(1-c)^2}.
     */
    public static double expectedSquaredDisplacement(int n, double step, double sigma) {
        double c = meanCosine(sigma);
        double l2 = step * step;
        if (c >= 1) {
            return n * n * l2;
        }
        return n * l2 * (1 + c) / (1 - c) - 2 * l2 * c * (1 - Math.pow(c, n)) / ((1 - c) * (1 - c));
    }
}
