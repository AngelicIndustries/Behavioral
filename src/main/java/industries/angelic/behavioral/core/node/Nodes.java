package industries.angelic.behavioral.core.node;

import java.util.Arrays;
import java.util.Collections;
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

    /**
     * Ticks every child every tick, in order, like vanilla goals with compatible mutex bits running side by side:
     * typically one selector for the legs and one for the head. Channel arbitration settles what they both ask for.
     * RUNNING while any child runs, SUCCESS once all have succeeded in the same tick, FAILURE otherwise. A child that
     * finished starts afresh on the next tick.
     */
    @SafeVarargs
    public static <H> Node<H> parallel(String name, Node<H>... children) {
        return new Parallel<>(name, Arrays.asList(children));
    }

    /**
     * Runs the child named by {@code variant}, for mobs that change what they are mid-life: a tamed beast, a
     * transformed werewolf, a horse turned unicorn. When the variant changes, the old child is halted and the new one
     * starts. FAILURE when the variant names no child.
     */
    @SafeVarargs
    public static <H> Node<H> variant(String name, Function<Agent<H>, String> variant, Node<H>... children) {
        return new Variant<>(name, variant, Arrays.asList(children));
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

    /** SUCCESS when the child fails and FAILURE when it succeeds. A failed child's requests are discarded. */
    public static <H> Node<H> invert(String name, Node<H> child) {
        return new Decorator<H>(name, child) {

            @Override
            protected Task<H> createTask(String path) {
                return new DecoratorTask<H>(path, child.instantiate(path)) {

                    @Override
                    protected Status onTick(Agent<H> agent) {
                        int mark = agent.actuation()
                            .mark();
                        Status status = this.child.tick(agent);
                        if (status == Status.FAILURE) {
                            agent.actuation()
                                .rollback(mark, this.child.path() + " failed");
                            return Status.SUCCESS;
                        }
                        return status == Status.SUCCESS ? Status.FAILURE : Status.RUNNING;
                    }
                };
            }
        };
    }

    /** After the child finishes, either way, fails without ticking it for {@code ticks} ticks. */
    public static <H> Node<H> cooldown(String name, int ticks, Node<H> child) {
        requirePositive(ticks, "ticks");
        return new Decorator<H>(name, child) {

            @Override
            protected Task<H> createTask(String path) {
                return new DecoratorTask<H>(path, child.instantiate(path)) {

                    private long readyAt;

                    @Override
                    protected Status onTick(Agent<H> agent) {
                        long now = agent.currentTick();
                        if (now < readyAt) {
                            return Status.FAILURE;
                        }
                        Status status = this.child.tick(agent);
                        if (status != Status.RUNNING) {
                            readyAt = now + ticks;
                        }
                        return status;
                    }
                };
            }
        };
    }

    /** Halts the child and fails once it has run for {@code ticks} ticks. */
    public static <H> Node<H> timeout(String name, int ticks, Node<H> child) {
        requirePositive(ticks, "ticks");
        return new Decorator<H>(name, child) {

            @Override
            protected Task<H> createTask(String path) {
                return new DecoratorTask<H>(path, child.instantiate(path)) {

                    private long startedAt;

                    @Override
                    protected void onStart(Agent<H> agent) {
                        startedAt = agent.currentTick();
                    }

                    @Override
                    protected Status onTick(Agent<H> agent) {
                        if (agent.currentTick() - startedAt >= ticks) {
                            this.child.halt(agent);
                            return Status.FAILURE;
                        }
                        return this.child.tick(agent);
                    }
                };
            }
        };
    }

    /** Restarts a failed child until it has failed {@code attempts} times in one run. */
    public static <H> Node<H> retry(String name, int attempts, Node<H> child) {
        requirePositive(attempts, "attempts");
        return new Decorator<H>(name, child) {

            @Override
            protected Task<H> createTask(String path) {
                return new DecoratorTask<H>(path, child.instantiate(path)) {

                    private int failures;

                    @Override
                    protected void onStart(Agent<H> agent) {
                        failures = 0;
                    }

                    @Override
                    protected Status onTick(Agent<H> agent) {
                        int mark = agent.actuation()
                            .mark();
                        Status status = this.child.tick(agent);
                        if (status == Status.FAILURE && ++failures < attempts) {
                            agent.actuation()
                                .rollback(mark, this.child.path() + " failed, retrying");
                            return Status.RUNNING;
                        }
                        return status;
                    }
                };
            }
        };
    }

    private static void requirePositive(int value, String what) {
        if (value <= 0) {
            throw new IllegalArgumentException(what + " must be positive");
        }
    }

    private abstract static class Decorator<H> extends Node<H> {

        Decorator(String name, Node<H> child) {
            super(name);
            Objects.requireNonNull(child, "child");
        }
    }

    private abstract static class DecoratorTask<H> extends Task<H> {

        final Task<H> child;

        DecoratorTask(String path, Task<H> child) {
            super(path);
            this.child = child;
        }

        @Override
        public List<Task<H>> children() {
            return Collections.singletonList(child);
        }

        @Override
        protected void onHalt(Agent<H> agent) {
            child.halt(agent);
        }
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

    private static final class Parallel<H> extends Composite<H> {

        Parallel(String name, List<Node<H>> children) {
            super(name, children);
        }

        @Override
        protected Task<H> createTask(String path) {
            return new CompositeTask<H>(path, instantiateChildren(path)) {

                @Override
                protected Status onTick(Agent<H> agent) {
                    boolean running = false;
                    boolean allSucceeded = true;
                    for (Task<H> child : children) {
                        int mark = agent.actuation()
                            .mark();
                        Status status = child.tick(agent);
                        if (status == Status.FAILURE) {
                            agent.actuation()
                                .rollback(mark, child.path() + " failed");
                        }
                        running |= status == Status.RUNNING;
                        allSucceeded &= status == Status.SUCCESS;
                    }
                    return running ? Status.RUNNING : allSucceeded ? Status.SUCCESS : Status.FAILURE;
                }
            };
        }
    }

    private static final class Variant<H> extends Composite<H> {

        private final Function<Agent<H>, String> variant;
        private final List<String> names;

        Variant(String name, Function<Agent<H>, String> variant, List<Node<H>> children) {
            super(name, children);
            this.variant = Objects.requireNonNull(variant, "variant");
            List<String> childNames = new java.util.ArrayList<>();
            for (Node<H> child : children) {
                childNames.add(child.name());
            }
            this.names = childNames;
        }

        @Override
        protected Task<H> createTask(String path) {
            return new CompositeTask<H>(path, instantiateChildren(path)) {

                private int current = -1;

                @Override
                protected Status onTick(Agent<H> agent) {
                    int chosen = names.indexOf(variant.apply(agent));
                    if (chosen != current && current >= 0) {
                        children.get(current)
                            .halt(agent);
                    }
                    current = chosen;
                    if (chosen < 0) {
                        return Status.FAILURE;
                    }
                    return children.get(chosen)
                        .tick(agent);
                }

                @Override
                protected void onHalt(Agent<H> agent) {
                    super.onHalt(agent);
                    current = -1;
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
