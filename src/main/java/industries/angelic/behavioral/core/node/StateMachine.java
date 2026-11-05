package industries.angelic.behavioral.core.node;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

import industries.angelic.behavioral.core.Agent;

/**
 * A choreographed sequence of states, such as wind-up, charge, recover (FRAMEWORK_BRIEF R6, Harel statecharts).
 *
 * <p>
 * Each state has optional enter and exit actions and an optional tree. Every tick the current state's timer and
 * condition transitions are checked in order, and the first that fires is taken. Then the state's tree is ticked;
 * when it finishes, the state's success or failure transition is taken. A failure without one fails the machine; a
 * success without one leaves the state waiting for a timer or condition. At most one transition is taken per tick,
 * and the new state's tree first runs on the next tick.
 *
 * <p>
 * The exit action always runs when a state is left: by a transition, when the machine finishes, and when the machine
 * is halted. Like a halt, enter and exit actions must not move the body; they are for bookkeeping and memory.
 */
public final class StateMachine<H> extends Node<H> {

    /** A transition target that finishes the machine with SUCCESS. */
    public static final String SUCCEED = "#succeed";
    /** A transition target that finishes the machine with FAILURE. */
    public static final String FAIL = "#fail";

    private final List<State<H>> states;
    private final int initial;

    /** Implemented by a machine's per-agent task, for inspection tools. */
    public interface Inspectable {

        /** The current state, or null when the machine isn't running. */
        String currentState();

        long ticksInState(long now);
    }

    private StateMachine(String name, List<State<H>> states, int initial) {
        super(name);
        this.states = states;
        this.initial = initial;
    }

    public static <H> Builder<H> named(String name) {
        return new Builder<>(name);
    }

    @Override
    protected Task<H> createTask(String path) {
        return new MachineTask(path);
    }

    private int indexOf(String state) {
        for (int i = 0; i < states.size(); i++) {
            if (states.get(i).name.equals(state)) {
                return i;
            }
        }
        return -1;
    }

    private final class MachineTask extends Task<H> implements Inspectable {

        private final List<Task<H>> bodies = new ArrayList<>();
        private int current = -1;
        private long enteredAt;
        private boolean bodyDone;

        MachineTask(String path) {
            super(path);
            for (State<H> state : states) {
                bodies.add(state.body == null ? null : state.body.instantiate(path + "/" + state.name));
            }
        }

        @Override
        public List<Task<H>> children() {
            List<Task<H>> children = new ArrayList<>();
            for (Task<H> body : bodies) {
                if (body != null) {
                    children.add(body);
                }
            }
            return Collections.unmodifiableList(children);
        }

        @Override
        public String currentState() {
            return current >= 0 ? states.get(current).name : null;
        }

        @Override
        public long ticksInState(long now) {
            return current >= 0 ? now - enteredAt : 0;
        }

        @Override
        protected void onStart(Agent<H> agent) {
            enter(agent, initial, "start");
        }

        @Override
        protected Status onTick(Agent<H> agent) {
            State<H> state = states.get(current);
            long inState = agent.currentTick() - enteredAt;
            for (Transition<H> transition : state.transitions) {
                if (transition.fires(agent, inState)) {
                    Status finished = go(agent, transition.target, transition.describe());
                    if (finished != null) {
                        return finished;
                    }
                    return Status.RUNNING;
                }
            }
            Task<H> body = bodies.get(current);
            if (body == null || bodyDone) {
                return Status.RUNNING;
            }
            int mark = agent.actuation()
                .mark();
            Status status = body.tick(agent);
            if (status == Status.RUNNING) {
                return Status.RUNNING;
            }
            if (status == Status.FAILURE) {
                agent.actuation()
                    .rollback(mark, body.path() + " failed");
            }
            String target = status == Status.SUCCESS ? state.onSuccess : state.onFailure;
            if (target == null) {
                if (status == Status.SUCCESS) {
                    bodyDone = true;
                    return Status.RUNNING;
                }
                target = FAIL;
            }
            Status finished = go(agent, target, status == Status.SUCCESS ? "succeeded" : "failed");
            return finished != null ? finished : Status.RUNNING;
        }

        @Override
        protected void onHalt(Agent<H> agent) {
            if (current >= 0) {
                leave(agent, "halted");
            }
        }

        /** Leaves the current state for {@code target}; returns the machine's result if the target finishes it. */
        private Status go(Agent<H> agent, String target, String why) {
            String from = states.get(current).name;
            leave(agent, why);
            if (target.equals(SUCCEED) || target.equals(FAIL)) {
                note(agent, from + " -> " + (target.equals(SUCCEED) ? "done" : "failed") + " (" + why + ")");
                return target.equals(SUCCEED) ? Status.SUCCESS : Status.FAILURE;
            }
            enter(agent, indexOf(target), from + " -> " + target + " (" + why + ")");
            return null;
        }

        private void enter(Agent<H> agent, int index, String why) {
            current = index;
            enteredAt = agent.currentTick();
            bodyDone = false;
            note(agent, why.equals("start") ? "enter " + states.get(index).name : why);
            State<H> state = states.get(index);
            if (state.onEnter != null) {
                state.onEnter.accept(agent);
            }
        }

        private void leave(Agent<H> agent, String why) {
            State<H> state = states.get(current);
            Task<H> body = bodies.get(current);
            if (body != null) {
                body.halt(agent);
            }
            current = -1;
            if (why.equals("halted")) {
                note(agent, "exit " + state.name + " (halted)");
            }
            if (state.onExit != null) {
                state.onExit.accept(agent);
            }
        }

        private void note(Agent<H> agent, String detail) {
            if (agent.trace()
                .enabled()) {
                agent.trace()
                    .decision(path(), detail);
            }
        }
    }

    private static final class State<H> {

        final String name;
        final Node<H> body;
        final Consumer<Agent<H>> onEnter;
        final Consumer<Agent<H>> onExit;
        final List<Transition<H>> transitions;
        final String onSuccess;
        final String onFailure;

        State(StateBuilder<H> builder) {
            this.name = builder.name;
            this.body = builder.body;
            this.onEnter = builder.onEnter;
            this.onExit = builder.onExit;
            this.transitions = Collections.unmodifiableList(new ArrayList<>(builder.transitions));
            this.onSuccess = builder.onSuccess;
            this.onFailure = builder.onFailure;
        }

        List<String> targets() {
            List<String> targets = new ArrayList<>();
            for (Transition<H> transition : transitions) {
                targets.add(transition.target);
            }
            if (onSuccess != null) {
                targets.add(onSuccess);
            }
            if (onFailure != null) {
                targets.add(onFailure);
            }
            return targets;
        }
    }

    private static final class Transition<H> {

        final String name;
        final int ticks;
        final Predicate<Agent<H>> condition;
        final String target;

        Transition(String name, int ticks, Predicate<Agent<H>> condition, String target) {
            this.name = name;
            this.ticks = ticks;
            this.condition = condition;
            this.target = Objects.requireNonNull(target, "target");
        }

        boolean fires(Agent<H> agent, long inState) {
            return condition == null ? inState >= ticks : condition.test(agent);
        }

        String describe() {
            return condition == null ? "after " + ticks + " ticks" : name;
        }
    }

    public static final class StateBuilder<H> {

        private final String name;
        private Node<H> body;
        private Consumer<Agent<H>> onEnter;
        private Consumer<Agent<H>> onExit;
        private final List<Transition<H>> transitions = new ArrayList<>();
        private String onSuccess;
        private String onFailure;

        private StateBuilder(String name) {
            this.name = name;
        }

        /** The tree that runs while in this state. */
        public StateBuilder<H> run(Node<H> body) {
            this.body = Objects.requireNonNull(body, "body");
            return this;
        }

        public StateBuilder<H> onEnter(Consumer<Agent<H>> action) {
            this.onEnter = Objects.requireNonNull(action, "action");
            return this;
        }

        public StateBuilder<H> onExit(Consumer<Agent<H>> action) {
            this.onExit = Objects.requireNonNull(action, "action");
            return this;
        }

        /** Goes to {@code target} once this state has lasted {@code ticks} ticks. */
        public StateBuilder<H> after(int ticks, String target) {
            if (ticks < 0) {
                throw new IllegalArgumentException("ticks can't be negative");
            }
            transitions.add(new Transition<>(null, ticks, null, target));
            return this;
        }

        /** Goes to {@code target} as soon as {@code condition} holds. */
        public StateBuilder<H> when(String name, Predicate<Agent<H>> condition, String target) {
            transitions.add(new Transition<>(name, 0, Objects.requireNonNull(condition, "condition"), target));
            return this;
        }

        public StateBuilder<H> onSuccess(String target) {
            this.onSuccess = Objects.requireNonNull(target, "target");
            return this;
        }

        public StateBuilder<H> onFailure(String target) {
            this.onFailure = Objects.requireNonNull(target, "target");
            return this;
        }
    }

    public static final class Builder<H> {

        private final String name;
        private final Map<String, State<H>> states = new LinkedHashMap<>();
        private String initial;

        private Builder(String name) {
            this.name = name;
        }

        public Builder<H> state(String stateName, Consumer<StateBuilder<H>> configure) {
            if (stateName == null || stateName.isEmpty() || stateName.indexOf('/') >= 0 || stateName.startsWith("#")) {
                throw new IllegalArgumentException("State names must be non-empty, free of '/' and not start with '#'");
            }
            if (states.containsKey(stateName)) {
                throw new IllegalArgumentException(name + " has two states named " + stateName);
            }
            StateBuilder<H> builder = new StateBuilder<>(stateName);
            configure.accept(builder);
            states.put(stateName, new State<>(builder));
            return this;
        }

        /** The state the machine starts in. Defaults to the first one added. */
        public Builder<H> initial(String stateName) {
            this.initial = stateName;
            return this;
        }

        public StateMachine<H> build() {
            if (states.isEmpty()) {
                throw new IllegalArgumentException(name + " needs at least one state");
            }
            for (State<H> state : states.values()) {
                for (String target : state.targets()) {
                    if (!target.equals(SUCCEED) && !target.equals(FAIL) && !states.containsKey(target)) {
                        throw new IllegalArgumentException(
                            "State " + state.name + " of " + name + " goes to unknown state " + target);
                    }
                }
            }
            List<State<H>> list = new ArrayList<>(states.values());
            String start = initial == null ? list.get(0).name : initial;
            int index = -1;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).name.equals(start)) {
                    index = i;
                }
            }
            if (index < 0) {
                throw new IllegalArgumentException(name + " starts in unknown state " + start);
            }
            return new StateMachine<>(name, Collections.unmodifiableList(list), index);
        }
    }
}
