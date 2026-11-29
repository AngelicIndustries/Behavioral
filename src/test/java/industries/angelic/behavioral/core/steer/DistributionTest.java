package industries.angelic.behavioral.core.steer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

import industries.angelic.behavioral.core.motion.Angles;

/**
 * Statistical checks that the primitives taken from the literature produce the distributions they claim. Each uses
 * a fixed seed and a significance level of 0.001 or stricter, so a pass doesn't depend on luck.
 */
public class DistributionTest {

    @Test
    public void correlatedWalksSpreadAsKareivaAndShigesadaPredict() {
        Random random = new Random(11);
        int walks = 20000;
        int steps = 50;
        double step = 0.2;
        for (float sigma : new float[] { 10f, 30f, 60f }) {
            double sum = 0;
            double sumSquares = 0;
            for (int w = 0; w < walks; w++) {
                float heading = 0f;
                double x = 0;
                double z = 0;
                for (int i = 0; i < steps; i++) {
                    heading = CorrelatedWalk.turn(heading, sigma, random);
                    double yaw = Math.toRadians(heading);
                    x += -Math.sin(yaw) * step;
                    z += Math.cos(yaw) * step;
                }
                double r2 = x * x + z * z;
                sum += r2;
                sumSquares += r2 * r2;
            }
            double mean = sum / walks;
            double sd = Math.sqrt(sumSquares / walks - mean * mean);
            double expected = CorrelatedWalk.expectedSquaredDisplacement(steps, step, sigma);
            assertEquals("sigma " + sigma + ": mean squared displacement", expected, mean, 4 * sd / Math.sqrt(walks));
        }
    }

    @Test
    public void turnsAreNormallyDistributed() {
        Random random = new Random(5);
        int n = 20000;
        float sigma = 25f;
        double[] turns = new double[n];
        for (int i = 0; i < n; i++) {
            turns[i] = CorrelatedWalk.turn(0f, sigma, random);
        }
        Arrays.sort(turns);
        // Kolmogorov-Smirnov against N(0, sigma); the critical D at 0.001 is 1.95 / sqrt(n).
        double d = 0;
        for (int i = 0; i < n; i++) {
            double cdf = normalCdf(turns[i] / sigma);
            d = Math.max(d, Math.max(Math.abs(cdf - (double) i / n), Math.abs(cdf - (double) (i + 1) / n)));
        }
        assertTrue("KS distance " + d, d < 1.95 / Math.sqrt(n));
    }

    @Test
    public void escapeHeadingsAreUniformOverTheSector() {
        Escape escape = Escape.grazer();
        Random random = new Random(3);
        int n = 30000;
        int bins = 6;
        int[] counts = new int[bins];
        int left = 0;
        for (int i = 0; i < n; i++) {
            float off = Angles.difference(0f, escape.heading(0f, random));
            double away = Math.abs(off);
            assertTrue("in the sector: " + off, away >= 119.9 && away <= 180.01);
            counts[Math.min(bins - 1, (int) ((away - 120) / 60 * bins))]++;
            if (off > 0) {
                left++;
            }
        }
        // Chi-squared against uniform; the critical value for 5 degrees of freedom at 0.001 is 20.5.
        double expected = (double) n / bins;
        double chi2 = 0;
        for (int count : counts) {
            chi2 += (count - expected) * (count - expected) / expected;
        }
        assertTrue("chi-squared " + chi2 + " over " + Arrays.toString(counts), chi2 < 20.5);
        // Both sides equally: within 3.3 standard deviations of half, about 0.001.
        double sd = Math.sqrt(n * 0.25);
        assertTrue("left " + left + " of " + n, Math.abs(left - n / 2.0) < 3.3 * sd);
    }

    /** The standard normal CDF, by the Abramowitz and Stegun 7.1.26 approximation of erf (error below 1.5e-7). */
    private static double normalCdf(double x) {
        double t = 1 / (1 + 0.3275911 * Math.abs(x) / Math.sqrt(2));
        double poly = t * (0.254829592 + t * (-0.284496736 + t * (1.421413741 + t * (-1.453152027 + t * 1.061405429))));
        double erf = 1 - poly * Math.exp(-x * x / 2);
        return x >= 0 ? (1 + erf) / 2 : (1 - erf) / 2;
    }
}
