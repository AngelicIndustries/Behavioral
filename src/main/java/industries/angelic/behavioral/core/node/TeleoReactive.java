package industries.angelic.behavioral.core.node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

import industries.angelic.behavioral.core.Agent;

/**
 * An ordered list of condition-action rules (Nilsson's teleo-reactive programs). Every tick the goal is checked
 * first; if it holds, the program succeeds. Otherwise the first rule whose condition holds runs its action, halting
 * whichever action ran before. An action that succeeds hands control back to the rules, so the program keeps going
 * until the goal holds. It fails when an action fails or no rule applies.
 *
 * <p>
 * Write the rules so each action makes an earlier condition true. The program then recovers from disturbances, such
 * as being pushed back a step, without special cases.
 */
public final class TeleoReactive<H> extends Node<H> {

    private final Predicate<Agent<H>> goal;
    private final List<Rule<H>> rules;

    private TeleoReactive(String name, Predicate<Agent<H>> goal, List<Rule<H>> rules) {
        super(name);
        this.goal = goal;
        this.rules = rules;
    }

    public static <H> Builder<H> named(String name) {
        return new Builder<>(name);
    }

    @Override
    protected Task<H> createTask(String path) {
        return new ProgramTask(path);
    }

    private final class ProgramTask extends Task<H> {

        private final List<Task<H>> actions = new ArrayList<>();
        private int active = -1;

        ProgramTask(String path) {
            super(path);
            for (Rule<H> rule : rules) {
                actions.add(rule.action.instantiate(path + "/" + rule.name));
            }
        }

        @Override
        public List<Task<H>> children() {
            return Collections.unmodifiableList(actions);
        }

        @Override
        protected Status onTick(Agent<H> agent) {
            if (goal != null && goal.test(agent)) {
                haltActive(agent);
                return Status.SUCCESS;
            }
            for (int i = 0; i < rules.size(); i++) {
                if (!rules.get(i).condition.test(agent)) {
                    continue;
                }
                if (i != active) {
                    haltActive(agent);
                    active = i;
                }
                int mark = agent.actuation()
                    .mark();
                Status status = actions.get(i)
                    .tick(agent);
                if (status == Status.FAILURE) {
                    agent.actuation()
                        .rollback(mark, rules.get(i).name + " failed");
                    active = -1;
                    return Status.FAILURE;
                }
                if (status == Status.SUCCESS) {
                    active = -1;
                }
                return Status.RUNNING;
            }
            haltActive(agent);
            return Status.FAILURE;
        }

        @Override
        protected void onHalt(Agent<H> agent) {
            haltActive(agent);
        }

        private void haltActive(Agent<H> agent) {
            if (active >= 0) {
                actions.get(active)
                    .halt(agent);
                active = -1;
            }
        }
    }

    private static final class Rule<H> {

        final String name;
        final Predicate<Agent<H>> condition;
        final Node<H> action;

        Rule(String name, Predicate<Agent<H>> condition, Node<H> action) {
            this.name = name;
            this.condition = condition;
            this.action = action;
        }
    }

    public static final class Builder<H> {

        private final String name;
        private Predicate<Agent<H>> goal;
        private final List<Rule<H>> rules = new ArrayList<>();
        private final Set<String> ruleNames = new HashSet<>();

        private Builder(String name) {
            this.name = name;
        }

        /** The condition the program is trying to make true. Without one the program runs until it fails. */
        public Builder<H> goal(Predicate<Agent<H>> goal) {
            this.goal = Objects.requireNonNull(goal, "goal");
            return this;
        }

        /** Rules are checked in the order they are added; put the ones closest to the goal first. */
        public Builder<H> rule(String ruleName, Predicate<Agent<H>> condition, Node<H> action) {
            if (ruleName == null || ruleName.isEmpty() || ruleName.indexOf('/') >= 0) {
                throw new IllegalArgumentException("Rule names must be non-empty and free of '/': " + ruleName);
            }
            if (!ruleNames.add(ruleName)) {
                throw new IllegalArgumentException(name + " has two rules named " + ruleName);
            }
            rules.add(
                new Rule<>(
                    ruleName,
                    Objects.requireNonNull(condition, "condition"),
                    Objects.requireNonNull(action, "action")));
            return this;
        }

        /** A last rule that always applies. */
        public Builder<H> otherwise(String ruleName, Node<H> action) {
            return rule(ruleName, agent -> true, action);
        }

        public TeleoReactive<H> build() {
            if (rules.isEmpty()) {
                throw new IllegalArgumentException(name + " needs at least one rule");
            }
            return new TeleoReactive<>(name, goal, Collections.unmodifiableList(new ArrayList<>(rules)));
        }
    }
}
