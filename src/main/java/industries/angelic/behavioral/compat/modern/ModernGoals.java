package industries.angelic.behavioral.compat.modern;

import java.util.EnumSet;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.decide.GoalSelector;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;

/**
 * Modern goal selectors on Behavioral. Modern goals don't request channels themselves; they tell the shared
 * {@link Controls}, which {@link #controls()} turns into requests once a tick, so put it after the selectors:
 *
 * <pre>
 * Nodes.parallel("ai", targetSelector, goalSelector, ModernGoals.controls())
 * </pre>
 *
 * Goals run at modern's cadence: they are checked and ticked every other tick, but for goals that
 * {@link ModernGoal#requiresUpdateEveryTick require every tick}, so ported delays and chances keep their meaning. The
 * one difference from modern Minecraft is that a mob's custom move control is replaced by its motor.
 */
public final class ModernGoals {

    private ModernGoals() {}

    /**
     * {@code goal}, starting only while {@code condition} holds: a modern mob's anonymous subclass with
     * {@code canUse() { return condition && super.canUse(); }}. The mob's type comes from where it is used:
     * {@code add(1, "melee", p -> ModernGoals.onlyWhen(mob -> !mob.isChild(), new MeleeAttackGoal<>(p, NAV, 1, true)))}.
     */
    public static <E extends EntityLiving> ModernGoal<E> onlyWhen(java.util.function.Predicate<? super E> condition,
        ModernGoal<E> goal) {
        return goal.onlyWhen(condition);
    }

    /** {@link #onlyWhen}, gating {@code canContinueToUse} too. */
    public static <E extends EntityLiving> ModernGoal<E> onlyWhile(java.util.function.Predicate<? super E> condition,
        ModernGoal<E> goal) {
        return goal.onlyWhile(condition);
    }

    /** A {@code goalSelector}, checking goals every tick. */
    public static <E extends EntityLiving> Builder<E> goalSelector() {
        return new Builder<>(
            GoalSelector.<E>of("goalSelector", channel -> 0)
                .modern());
    }

    /** A {@code targetSelector}. */
    public static <E extends EntityLiving> Builder<E> targetSelector() {
        return new Builder<>(
            GoalSelector.<E>of("targetSelector", channel -> 0)
                .modern());
    }

    /** Adds goals in priority order. */
    public static final class Builder<E extends EntityLiving> {

        private GoalSelector<E> selector;

        private Builder(GoalSelector<E> selector) {
            this.selector = selector;
        }

        /** {@code addGoal(priority, goal)}; the goal sets its flags in its constructor, as modern goals do. */
        public Builder<E> add(int priority, String name, Function<String, ? extends ModernGoal<E>> goal) {
            selector = selector.add(priority, 0, name, goal);
            return this;
        }

        /**
         * Another Behavioral goal, such as a vanilla port, with its flags. Its own move and look requests win over
         * the controls'.
         */
        public Builder<E> add(int priority, EnumSet<Flag> flags, String name,
            Function<String, ? extends Goal<E>> goal) {
            selector = selector.add(priority, Flag.bits(flags), name, goal);
            return this;
        }

        public GoalSelector<E> build() {
            return selector;
        }
    }

    /** The node that turns the controls' wishes into move and look requests each tick. */
    public static <E extends EntityLiving> Node<E> controls() {
        return controls(mob -> false);
    }

    /**
     * The controls, holding the mob still while {@code still} holds, as originals do in {@code travel} while the mob
     * sits or rests: its path is dropped, so goals walking it end, and it neither moves nor jumps. It still looks.
     */
    public static <E extends EntityLiving> Node<E> controls(Predicate<? super E> still) {
        return controls(still, Double.NaN);
    }

    /**
     * The controls, with the distance a wanted position counts as reached within, for an original whose move control
     * arrives at its own distance, such as the spectre's 0.3 blocks, rather than within its body's size.
     */
    public static <E extends EntityLiving> Node<E> controls(Predicate<? super E> still, double arrival) {
        return Nodes.action("controls", path -> new ControlsTask<>(path, still, arrival));
    }

    static final class ControlsTask<E extends EntityLiving> extends Task<E> {

        private final Predicate<? super E> still;
        private final double arrival;

        ControlsTask(String path, Predicate<? super E> still, double arrival) {
            super(path);
            this.still = still;
            this.arrival = arrival;
        }

        @Override
        protected Status onTick(Agent<E> agent) {
            Controls controls = agent.memory()
                .get(Controls.KEY);
            if (controls != null) {
                controls.flush(this, agent, still.test(agent.host()), arrival);
            }
            return Status.RUNNING;
        }

        <R> void submit(Agent<? extends EntityLiving> agent, Channel<R> channel, R value) {
            @SuppressWarnings("unchecked")
            Agent<E> own = (Agent<E>) agent;
            request(own, channel, value);
        }
    }
}
