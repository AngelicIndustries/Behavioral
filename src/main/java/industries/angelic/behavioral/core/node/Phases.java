package industries.angelic.behavioral.core.node;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;

import industries.angelic.behavioral.core.Agent;

/**
 * Boss phases: a state machine that moves on, and never back, as a measure such as health falls past thresholds.
 * Each phase runs its own behaviour and can do something once on entering it, like summoning or changing arena. A
 * hit big enough to pass several thresholds goes straight to the last of them; the skipped phases' entry actions
 * don't run.
 *
 * <pre>
 * Phases.&lt;Lich&gt;by("phases", agent -&gt; health(agent))
 *     .phase("shield", shieldPhase)
 *     .below(0.66, "summon", summonPhase, agent -&gt; summonMinions(agent))
 *     .below(0.33, "melee", meleePhase, null)
 *     .build();
 * </pre>
 */
public final class Phases<H> {

    private final String name;
    private final ToDoubleFunction<Agent<H>> measure;
    private final List<String> names = new ArrayList<>();
    private final List<Node<H>> bodies = new ArrayList<>();
    private final List<Double> thresholds = new ArrayList<>();
    private final List<Consumer<Agent<H>>> entries = new ArrayList<>();

    private Phases(String name, ToDoubleFunction<Agent<H>> measure) {
        this.name = name;
        this.measure = measure;
    }

    /** @param measure what the thresholds compare against, typically health over max health */
    public static <H> Phases<H> by(String name, ToDoubleFunction<Agent<H>> measure) {
        return new Phases<>(name, measure);
    }

    /** The first phase. */
    public Phases<H> phase(String phaseName, Node<H> body) {
        if (!names.isEmpty()) {
            throw new IllegalStateException("The first phase comes first; add later ones with below()");
        }
        return add(phaseName, body, Double.POSITIVE_INFINITY, null);
    }

    /** The next phase, entered once the measure falls below {@code threshold}; {@code onEnter} may be null. */
    public Phases<H> below(double threshold, String phaseName, Node<H> body, Consumer<Agent<H>> onEnter) {
        if (names.isEmpty() || threshold >= thresholds.get(thresholds.size() - 1)) {
            throw new IllegalArgumentException("Thresholds must fall from phase to phase");
        }
        return add(phaseName, body, threshold, onEnter);
    }

    private Phases<H> add(String phaseName, Node<H> body, double threshold, Consumer<Agent<H>> onEnter) {
        names.add(phaseName);
        bodies.add(body);
        thresholds.add(threshold);
        entries.add(onEnter);
        return this;
    }

    public StateMachine<H> build() {
        StateMachine.Builder<H> machine = StateMachine.named(name);
        for (int i = 0; i < names.size(); i++) {
            final int index = i;
            machine.state(names.get(i), s -> {
                s.run(bodies.get(index));
                if (entries.get(index) != null) {
                    s.onEnter(entries.get(index));
                }
                // A big hit can skip phases: jump to the last one whose threshold the measure is under.
                for (int j = names.size() - 1; j > index; j--) {
                    double threshold = thresholds.get(j);
                    s.when("below " + threshold, agent -> measure.applyAsDouble(agent) < threshold, names.get(j));
                }
            });
        }
        return machine.initial(names.get(0))
            .build();
    }
}
