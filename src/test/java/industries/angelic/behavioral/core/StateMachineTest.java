package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import industries.angelic.behavioral.core.node.StateMachine;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.trace.TraceEvent;
import industries.angelic.behavioral.core.trace.TraceRecord;
import industries.angelic.behavioral.core.trace.TraceRecorder;

public class StateMachineTest {

    private final Probe.Probes probes = new Probe.Probes();
    private final Map<String, Integer> calls = new HashMap<>();
    private final TraceRecorder trace = new TraceRecorder(100);
    private boolean blocked;
    private boolean hurt;

    private void count(String what) {
        calls.merge(what, 1, Integer::sum);
    }

    private int calls(String what) {
        return calls.getOrDefault(what, 0);
    }

    private Agent<TestBody> agent(StateMachine<TestBody> machine) {
        return new Agent<>(new TestBody(), machine, 1L, trace);
    }

    private List<Status> tick(Agent<TestBody> agent, int ticks) {
        List<Status> statuses = new ArrayList<>();
        for (int i = 0; i < ticks; i++) {
            statuses.add(agent.tick());
        }
        return statuses;
    }

    private List<String> decisions() {
        List<String> details = new ArrayList<>();
        for (TraceRecord record : trace.records()) {
            for (TraceEvent event : record.events(TraceEvent.Kind.DECISION)) {
                details.add(event.detail());
            }
        }
        return details;
    }

    @Test
    public void timersMoveThroughTheStates() {
        Agent<TestBody> agent = agent(
            StateMachine.<TestBody>named("butt")
                .state("windup", s -> s.after(3, "charge"))
                .state("charge", s -> s.after(2, StateMachine.SUCCEED))
                .build());

        List<Status> statuses = tick(agent, 6);

        assertEquals(Status.SUCCESS, statuses.get(5));
        for (int i = 0; i < 5; i++) {
            assertEquals(Status.RUNNING, statuses.get(i));
        }
        assertEquals(
            java.util.Arrays
                .asList("enter windup", "windup -> charge (after 3 ticks)", "charge -> done (after 2 ticks)"),
            decisions());
    }

    @Test
    public void enterAndExitRunOncePerVisit() {
        Agent<TestBody> agent = agent(
            StateMachine.<TestBody>named("butt")
                .state(
                    "windup",
                    s -> s.onEnter(a -> count("enter windup"))
                        .onExit(a -> count("exit windup"))
                        .after(2, "charge"))
                .state(
                    "charge",
                    s -> s.onEnter(a -> count("enter charge"))
                        .onExit(a -> count("exit charge"))
                        .after(2, StateMachine.SUCCEED))
                .build());

        tick(agent, 5);

        assertEquals(1, calls("enter windup"));
        assertEquals(1, calls("exit windup"));
        assertEquals(1, calls("enter charge"));
        assertEquals(1, calls("exit charge"));
    }

    @Test
    public void bodyOutcomesChooseTheNextState() {
        Agent<TestBody> agent = agent(
            StateMachine.<TestBody>named("butt")
                .state(
                    "charge",
                    s -> s.run(probes.action("dash"))
                        .onSuccess("recover")
                        .onFailure(StateMachine.FAIL))
                .state("recover", s -> s.after(1, StateMachine.SUCCEED))
                .build());
        Probe dash = probes.get("dash");

        agent.tick();
        dash.returning(Status.SUCCESS);
        assertEquals(Status.RUNNING, agent.tick());
        assertTrue(decisions().contains("charge -> recover (succeeded)"));
        // Recover's one-tick timer fires on the next tick.
        assertEquals(Status.SUCCESS, agent.tick());
    }

    @Test
    public void unhandledFailureFailsTheMachineAfterLeavingTheState() {
        Agent<TestBody> agent = agent(
            StateMachine.<TestBody>named("butt")
                .state(
                    "charge",
                    s -> s.run(probes.action("dash"))
                        .onExit(a -> count("exit charge")))
                .build());
        probes.get("dash")
            .returning(Status.FAILURE);

        assertEquals(Status.FAILURE, agent.tick());
        assertEquals(1, calls("exit charge"));
    }

    @Test
    public void haltRunsTheExitActionAndHaltsTheBody() {
        Agent<TestBody> agent = agent(
            StateMachine.<TestBody>named("butt")
                .state(
                    "charge",
                    s -> s.run(probes.action("dash"))
                        .onEnter(a -> count("enter charge"))
                        .onExit(a -> count("exit charge")))
                .build());
        tick(agent, 3);

        agent.halt("pushed into water");

        assertEquals(1, probes.get("dash").halts);
        assertEquals(1, calls("exit charge"));
        assertTrue(decisions().contains("exit charge (halted)"));
        agent.tick();
        assertEquals(2, calls("enter charge"));
    }

    @Test
    public void conditionsAreCheckedInOrder() {
        Agent<TestBody> agent = agent(
            StateMachine.<TestBody>named("butt")
                .state(
                    "charge",
                    s -> s.when("hurt", a -> hurt, "flinch")
                        .when("blocked", a -> blocked, "recover"))
                .state("flinch", s -> s.after(5, StateMachine.FAIL))
                .state("recover", s -> s.after(5, StateMachine.SUCCEED))
                .build());
        agent.tick();
        hurt = true;
        blocked = true;
        agent.tick();

        assertTrue(decisions().contains("charge -> flinch (hurt)"));
    }

    @Test
    public void successWithoutATransitionWaitsWithoutRerunningTheBody() {
        Agent<TestBody> agent = agent(
            StateMachine.<TestBody>named("butt")
                .state(
                    "aim",
                    s -> s.run(probes.action("turn"))
                        .after(5, StateMachine.SUCCEED))
                .build());
        Probe turn = probes.get("turn")
            .returning(Status.SUCCESS);

        List<Status> statuses = tick(agent, 6);

        assertEquals(1, turn.ticks);
        assertEquals(Status.SUCCESS, statuses.get(5));
    }

    @Test
    public void machineReportsItsStateForInspection() {
        Agent<TestBody> agent = agent(
            StateMachine.<TestBody>named("butt")
                .state("windup", s -> s.after(3, "charge"))
                .state("charge", s -> s.after(10, StateMachine.SUCCEED))
                .build());
        tick(agent, 5);

        StateMachine.Inspectable machine = (StateMachine.Inspectable) agent.rootTask();
        assertEquals("charge", machine.currentState());
        assertEquals(1, machine.ticksInState(agent.currentTick()));
    }

    @Test(expected = IllegalArgumentException.class)
    public void unknownTargetsAreRejected() {
        StateMachine.<TestBody>named("butt")
            .state("windup", s -> s.after(5, "chrage"))
            .build();
    }
}
