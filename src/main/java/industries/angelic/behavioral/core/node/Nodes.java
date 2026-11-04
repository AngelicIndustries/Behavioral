package industries.angelic.behavioral.core.node;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

import industries.angelic.behavioral.core.Agent;

/** Factory methods for the built-in nodes. */
public final class Nodes {

    private Nodes() {}

    /**
     * Ticks children from the first every tick and fails as soon as one fails. Earlier children are re-checked each
     * tick, so put conditions first and at most one long-running action last; use
     * {@link #sequenceWithMemory} for multi-step actions.
     */
    @SafeVarargs
    public static <H> Node<H> sequence(String name, Node<H>... children) {
        return new Sequence<>(name, Arrays.asList(children));
    }

    /**
     * Ticks children from the first every tick and returns the first status that isn't FAILURE. A higher-priority
     * child that starts running halts a lower one. Requests made by a child that fails are discarded.
     */
    @SafeVarargs
    public static <H> Node<H> fallback(String name, Node<H>... children) {
        return new Fallback<>(name, Arrays.asList(children));
    }

    /** Runs children one after another, resuming at the current child instead of re-checking earlier ones. */
    @SafeVarargs
    public static <H> Node<H> sequenceWithMemory(String name, Node<H>... children) {
        return new MemorySequence<>(name, Arrays.asList(children));
    }

    /** SUCCESS when the test passes, FAILURE otherwise. Never runs. */
    public static <H> Node<H> condition(String name, Predicate<Agent<H>> test) {
        Objects.requireNonNull(test, "test");
        return new Node<H>(name) {

            @Override
            protected Task<H> createTask(String path) {
                return new Task<H>(path) {

                    @Override
                    protected Status onTick(Agent<H> agent) {
                        return test.test(agent) ? Status.SUCCESS : Status.FAILURE;
                    }
                };
            }
        };
    }

    /** A leaf whose per-agent task is made by {@code factory}, which receives the task's path. */
    public static <H> Node<H> action(String name, Function<String, ? extends Task<H>> factory) {
        Objects.requireNonNull(factory, "factory");
        return new Node<H>(name) {

            @Override
            protected Task<H> createTask(String path) {
                return factory.apply(path);
            }
        };
    }

    private static final class Sequence<H> extends Composite<H> {

        Sequence(String name, List<Node<H>> children) {
            super(name, children);
        }

        @Override
        protected Task<H> createTask(String path) {
            return new CompositeTask<H>(path, instantiateChildren(path)) {

                @Override
                protected Status onTick(Agent<H> agent) {
                    for (int i = 0; i < children.size(); i++) {
                        Status status = children.get(i)
                            .tick(agent);
                        if (status != Status.SUCCESS) {
                            haltAfter(i, agent);
                            return status;
                        }
                    }
                    return Status.SUCCESS;
                }
            };
        }
    }

    private static final class Fallback<H> extends Composite<H> {

        Fallback(String name, List<Node<H>> children) {
            super(name, children);
        }

        @Override
        protected Task<H> createTask(String path) {
            return new CompositeTask<H>(path, instantiateChildren(path)) {

                @Override
                protected Status onTick(Agent<H> agent) {
                    for (int i = 0; i < children.size(); i++) {
                        Task<H> child = children.get(i);
                        int mark = agent.actuation()
                            .mark();
                        Status status = child.tick(agent);
                        if (status == Status.FAILURE) {
                            agent.actuation()
                                .rollback(mark, child.path() + " failed");
                            continue;
                        }
                        haltAfter(i, agent);
                        return status;
                    }
                    return Status.FAILURE;
                }
            };
        }
    }

    private static final class MemorySequence<H> extends Composite<H> {

        MemorySequence(String name, List<Node<H>> children) {
            super(name, children);
        }

        @Override
        protected Task<H> createTask(String path) {
            return new CompositeTask<H>(path, instantiateChildren(path)) {

                private int current;

                @Override
                protected void onStart(Agent<H> agent) {
                    current = 0;
                }

                @Override
                protected Status onTick(Agent<H> agent) {
                    while (current < children.size()) {
                        Status status = children.get(current)
                            .tick(agent);
                        if (status != Status.SUCCESS) {
                            return status;
                        }
                        current++;
                    }
                    return Status.SUCCESS;
                }
            };
        }
    }
}
