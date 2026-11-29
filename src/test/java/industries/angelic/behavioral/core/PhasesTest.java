package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import industries.angelic.behavioral.core.node.Phases;
import industries.angelic.behavioral.core.node.StateMachine;
import industries.angelic.behavioral.core.trace.Trace;

public class PhasesTest {

    private final Probe.Probes probes = new Probe.Probes();
    private double health = 1.0;
    private int summons;

    @Test
    public void phasesMoveOnAsHealthFallsAndNeverBack() {
        StateMachine<TestBody> phases = Phases.<TestBody>by("boss", agent -> health)
            .phase("calm", probes.action("orbit"))
            .below(0.66, "angry", probes.action("charge"), agent -> summons++)
            .below(0.33, "desperate", probes.action("frenzy"), null)
            .build();
        Agent<TestBody> agent = new Agent<>(new TestBody(), phases, 1L, Trace.NONE);
        agent.tick();
        StateMachine.Inspectable machine = (StateMachine.Inspectable) agent.rootTask();
        assertEquals("calm", machine.currentState());
        health = 0.5;
        agent.tick();
        agent.tick();
        assertEquals("angry", machine.currentState());
        assertEquals(1, summons);
        health = 0.9;
        agent.tick();
        assertEquals("angry", machine.currentState());
        assertEquals(1, summons);
    }

    @Test
    public void aBigHitSkipsPhases() {
        StateMachine<TestBody> phases = Phases.<TestBody>by("boss", agent -> health)
            .phase("calm", probes.action("orbit"))
            .below(0.66, "angry", probes.action("charge"), agent -> summons++)
            .below(0.33, "desperate", probes.action("frenzy"), null)
            .build();
        Agent<TestBody> agent = new Agent<>(new TestBody(), phases, 1L, Trace.NONE);
        agent.tick();
        health = 0.1;
        agent.tick();
        agent.tick();
        assertEquals("desperate", ((StateMachine.Inspectable) agent.rootTask()).currentState());
        assertEquals("skipped the summoning phase", 0, summons);
    }
}
