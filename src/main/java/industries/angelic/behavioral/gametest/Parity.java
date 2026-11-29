package industries.angelic.behavioral.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import industries.angelic.behavioral.Behavioral;

/**
 * One measurement taken from vanilla mobs and from their Behavioral replacements in the same scenario, compared by
 * mean. A port passes when the means differ by no more than the largest of an absolute tolerance, a relative one,
 * and three standard errors of the difference, so noisy measurements need more trials rather than looser
 * tolerances. Three rather than two because a full run checks a few dozen measurements: at two, one of them would
 * fail by chance about every run. Each comparison is logged and written to {@code gametest-results/parity.txt}.
 */
public final class Parity {

    private final String name;
    private final List<Double> vanilla = new ArrayList<>();
    private final List<Double> port = new ArrayList<>();
    private String verdict = "not checked";

    Parity(String name) {
        this.name = name;
    }

    public void vanilla(double value) {
        vanilla.add(value);
    }

    public void port(double value) {
        port.add(value);
    }

    /** Fails the test unless the means are within {@code absolute}, or {@code relative} of the vanilla mean. */
    public void check(double absolute, double relative) {
        judge(absolute, relative, false);
    }

    /**
     * Like {@link #check}, but only a port that comes out higher fails: for measurements where lower is better,
     * such as ticks until a mob first lands a hit, where vanilla's misses are no part of what a port should copy.
     */
    public void atMost(double absolute, double relative) {
        judge(absolute, relative, true);
    }

    private void judge(double absolute, double relative, boolean lowerIsFine) {
        if (vanilla.isEmpty() || port.isEmpty()) {
            throw new GameTestFailure(name + ": no samples");
        }
        double v = mean(vanilla);
        double p = mean(port);
        double standardError = Math.sqrt(variance(vanilla) / vanilla.size() + variance(port) / port.size());
        double allowed = Math.max(Math.max(absolute, Math.abs(v) * relative), 3 * standardError);
        boolean pass = lowerIsFine ? p - v <= allowed : Math.abs(p - v) <= allowed;
        verdict = (pass ? "ok" : "OUT OF RANGE") + String.format(Locale.ROOT, ", allowed %.2f", allowed);
        Behavioral.LOG.info("[gametest] parity {}", summary());
        if (!pass) {
            throw new GameTestFailure(summary());
        }
    }

    /** Records the comparison without judging it, for measurements that only explain others. */
    public void report() {
        if (!vanilla.isEmpty() && !port.isEmpty()) {
            double v = mean(vanilla);
            double p = mean(port);
            verdict = String.format(Locale.ROOT, "for information, difference %.2f", p - v);
        }
        Behavioral.LOG.info("[gametest] parity {}", summary());
    }

    String summary() {
        return String
            .format(Locale.ROOT, "%s: vanilla %s, port %s, %s", name, describe(vanilla), describe(port), verdict);
    }

    private static String describe(List<Double> samples) {
        if (samples.isEmpty()) {
            return "none";
        }
        double mean = mean(samples);
        double variance = 0;
        for (double sample : samples) {
            variance += (sample - mean) * (sample - mean);
        }
        double sd = samples.size() > 1 ? Math.sqrt(variance / (samples.size() - 1)) : 0;
        StringBuilder values = new StringBuilder();
        for (double sample : samples) {
            values.append(values.length() == 0 ? "" : " ")
                .append(String.format(Locale.ROOT, "%.1f", sample));
        }
        return String.format(Locale.ROOT, "%.2f +- %.2f [%s]", mean, sd, values);
    }

    private static double variance(List<Double> samples) {
        if (samples.size() < 2) {
            return 0;
        }
        double mean = mean(samples);
        double sum = 0;
        for (double sample : samples) {
            sum += (sample - mean) * (sample - mean);
        }
        return sum / (samples.size() - 1);
    }

    private static double mean(List<Double> samples) {
        double sum = 0;
        for (double sample : samples) {
            sum += sample;
        }
        return sum / samples.size();
    }
}
