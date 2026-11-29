package industries.angelic.behavioral.core.decide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.node.Node;

/**
 * One option for an {@link ActivitySelector}: what the agent could be doing, how much it wants to, and how firmly
 * it sticks with it once started. Immutable; build with {@link #named}.
 */
public final class Activity<H> {

    private final String name;
    private final int rank;
    private final Consideration<H> score;
    private final Node<H> body;
    private final java.util.function.DoubleSupplier inertia;
    private final java.util.function.IntSupplier minTicks;
    private final List<Interrupt<H>> interrupts;
    private final int interestAfter;
    private final int interestFadesOver;
    private final java.util.function.IntSupplier retryAfter;
    private final java.util.function.IntSupplier cooldown;
    private final boolean resumable;
    private final List<Key<?>> consumes;
    private final Predicate<Agent<H>> keepWhile;

    private Activity(Builder<H> builder, Node<H> body) {
        this.name = builder.name;
        this.rank = builder.rank;
        this.score = builder.score;
        this.body = body;
        this.inertia = builder.inertia;
        this.minTicks = builder.minTicks;
        this.interrupts = Collections.unmodifiableList(new ArrayList<>(builder.interrupts));
        this.interestAfter = builder.interestAfter;
        this.interestFadesOver = builder.interestFadesOver;
        this.retryAfter = builder.retryAfter;
        this.cooldown = builder.cooldown;
        this.resumable = builder.resumable;
        this.consumes = Collections.unmodifiableList(new ArrayList<>(builder.consumes));
        this.keepWhile = builder.keepWhile;
    }

    public static <H> Builder<H> named(String name) {
        return new Builder<>(name);
    }

    public String name() {
        return name;
    }

    public int rank() {
        return rank;
    }

    public Consideration<H> score() {
        return score;
    }

    public Node<H> body() {
        return body;
    }

    public float inertia() {
        return (float) inertia.getAsDouble();
    }

    public int minTicks() {
        return minTicks.getAsInt();
    }

    public List<Interrupt<H>> interrupts() {
        return interrupts;
    }

    /** The score multiplier after running for {@code ticks}: 1 at first, fading to 0 if interest is limited. */
    public float interest(long ticks) {
        if (interestFadesOver <= 0 || ticks <= interestAfter) {
            return 1f;
        }
        return Math.max(0f, 1f - (float) (ticks - interestAfter) / interestFadesOver);
    }

    public int retryAfter() {
        return retryAfter.getAsInt();
    }

    public int cooldown() {
        return cooldown.getAsInt();
    }

    public boolean isResumable() {
        return resumable;
    }

    /** Memory entries removed when this activity succeeds: the stimulus it answered. */
    /** The condition to keep running once started, or null to keep running while the score is above zero. */
    public Predicate<Agent<H>> keepWhile() {
        return keepWhile;
    }

    public List<Key<?>> consumes() {
        return consumes;
    }

    @Override
    public String toString() {
        return name;
    }

    /** A condition that forces a re-decision while this activity runs, even before its minimum time is up. */
    public static final class Interrupt<H> {

        private final String name;
        private final Predicate<Agent<H>> condition;

        Interrupt(String name, Predicate<Agent<H>> condition) {
            this.name = Objects.requireNonNull(name, "name");
            this.condition = Objects.requireNonNull(condition, "condition");
        }

        public String name() {
            return name;
        }

        public boolean fired(Agent<H> agent) {
            return condition.test(agent);
        }
    }

    public static final class Builder<H> {

        private final String name;
        private int rank;
        private Consideration<H> score = Consideration.constant(0.5f);
        private java.util.function.DoubleSupplier inertia = () -> 0.1;
        private java.util.function.IntSupplier minTicks = () -> 20;
        private final List<Interrupt<H>> interrupts = new ArrayList<>();
        private int interestAfter;
        private int interestFadesOver;
        private java.util.function.IntSupplier retryAfter = () -> 40;
        private java.util.function.IntSupplier cooldown = () -> 0;
        private boolean resumable = true;
        private final List<Key<?>> consumes = new ArrayList<>();
        private Predicate<Agent<H>> keepWhile;

        private Builder(String name) {
            if (name == null || name.isEmpty() || name.indexOf('/') >= 0) {
                throw new IllegalArgumentException("Activity names must be non-empty and free of '/': " + name);
            }
            this.name = name;
        }

        /** Hard priority: a candidate of a higher rank always pre-empts a lower one at once. Default 0. */
        public Builder<H> rank(int rank) {
            this.rank = rank;
            return this;
        }

        /** How much the agent wants this, from 0 to 1. Zero means it isn't an option right now. */
        public Builder<H> score(Consideration<H> score) {
            this.score = Objects.requireNonNull(score, "score");
            return this;
        }

        /** The bonus a same-rank challenger must beat while this runs. Default 0.1. */
        public Builder<H> inertia(float inertia) {
            if (inertia < 0f) {
                throw new IllegalArgumentException("Inertia can't be negative");
            }
            this.inertia = () -> inertia;
            return this;
        }

        /** {@link #inertia(float)} from a tunable parameter, read each time it matters. */
        public Builder<H> inertia(industries.angelic.behavioral.core.tune.Param inertia) {
            this.inertia = inertia::get;
            return this;
        }

        /** Ticks before a same-rank challenger is considered at all, unless an interrupt fires. Default 20. */
        public Builder<H> minTicks(int ticks) {
            if (ticks < 0) {
                throw new IllegalArgumentException("minTicks can't be negative");
            }
            this.minTicks = () -> ticks;
            return this;
        }

        public Builder<H> minTicks(industries.angelic.behavioral.core.tune.Param ticks) {
            this.minTicks = ticks::getInt;
            return this;
        }

        public Builder<H> interruptWhen(String name, Predicate<Agent<H>> condition) {
            interrupts.add(new Interrupt<>(name, condition));
            return this;
        }

        /**
         * Interest stays full for {@code afterTicks}, then fades to nothing over {@code fadeTicks}. An activity that
         * runs out of interest is dropped and waits {@link #retryAfter} ticks before it can be chosen again.
         */
        public Builder<H> losesInterest(int afterTicks, int fadeTicks) {
            if (afterTicks < 0 || fadeTicks <= 0) {
                throw new IllegalArgumentException("Need afterTicks >= 0 and fadeTicks > 0");
            }
            this.interestAfter = afterTicks;
            this.interestFadesOver = fadeTicks;
            return this;
        }

        /** Ticks to wait after failing or losing interest before it can be chosen again. Default 40. */
        public Builder<H> retryAfter(int ticks) {
            if (ticks < 0) {
                throw new IllegalArgumentException("retryAfter can't be negative");
            }
            this.retryAfter = () -> ticks;
            return this;
        }

        public Builder<H> retryAfter(industries.angelic.behavioral.core.tune.Param ticks) {
            this.retryAfter = ticks::getInt;
            return this;
        }

        /** Ticks to wait after finishing successfully before it can be chosen again. Default 0. */
        public Builder<H> cooldown(int ticks) {
            if (ticks < 0) {
                throw new IllegalArgumentException("cooldown can't be negative");
            }
            this.cooldown = () -> ticks;
            return this;
        }

        public Builder<H> cooldown(industries.angelic.behavioral.core.tune.Param ticks) {
            this.cooldown = ticks::getInt;
            return this;
        }

        /** Whether to come back to this after a higher rank interrupted it. Default true. */
        public Builder<H> resumable(boolean resumable) {
            this.resumable = resumable;
            return this;
        }

        /**
         * Removes {@code key} from memory when the activity succeeds, so one stimulus gets one response: a mob that
         * headbutts whoever hurt it consumes the memory of that hurt, and only a new hurt starts another headbutt.
         * An entry written again while the activity ran is kept, so a hit during the response isn't lost.
         */
        public Builder<H> consumes(Key<?> key) {
            consumes.add(Objects.requireNonNull(key, "key"));
            return this;
        }

        /**
         * Separates starting from continuing, like a vanilla goal's {@code shouldExecute} and
         * {@code continueExecuting}: the score only decides whether it starts, and once running it counts as scoring
         * 1 while {@code condition} holds. With an inertia of 1, activities of the same rank never interrupt it.
         */
        public Builder<H> keepWhile(Predicate<Agent<H>> condition) {
            this.keepWhile = condition;
            return this;
        }

        public Activity<H> run(Node<H> body) {
            return new Activity<>(this, Objects.requireNonNull(body, "body"));
        }
    }
}
