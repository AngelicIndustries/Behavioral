package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.core.trace.Trace;

public class HaltContractTest {

    private final Probe.Probes probes = new Probe.Probes();
    private final TestBody body = new TestBody();

    private Agent<TestBody> fleeOrGraze() {
        Node<TestBody> root = Nodes.fallback(
            "root",
            Nodes.sequence("flee", Nodes.condition("threatened", a -> a.host().threatened), probes.action("run")),
            probes.action("graze"));
        return new Agent<>(body, root, 1L, Trace.NONE);
    }

    @Test
    public void preemptedActionIsHaltedExactlyOnce() {
        Agent<TestBody> agent = fleeOrGraze();
        agent.tick();
        body.threatened = true;
        agent.tick();
        agent.tick();

        Probe graze = probes.get("graze");
        Probe run = probes.get("run");
        assertEquals(1, graze.halts);
        assertFalse(graze.isRunning());
        assertEquals(1, run.starts);
        assertEquals(2, run.ticks);
        assertTrue(run.isRunning());
    }

    @Test
    public void actionStartsAFreshRunAfterBeingInterrupted() {
        Agent<TestBody> agent = fleeOrGraze();
        agent.tick();
        body.threatened = true;
        agent.tick();
        body.threatened = false;
        agent.tick();

        assertEquals(1, probes.get("run").halts);
        assertEquals(2, probes.get("graze").starts);
        assertTrue(
            probes.get("graze")
                .isRunning());
    }

    @Test
    public void finishedActionIsNeverHalted() {
        Agent<TestBody> agent = fleeOrGraze();
        probes.get("graze")
            .returning(Status.SUCCESS);
        agent.tick();
        body.threatened = true;
        agent.tick();

        assertEquals(0, probes.get("graze").halts);
    }

    @Test
    public void agentHaltStopsTheRunningPathOnce() {
        Agent<TestBody> agent = fleeOrGraze();
        agent.tick();
        agent.halt("unload");
        agent.halt("unload again");

        Probe graze = probes.get("graze");
        assertEquals(1, graze.halts);
        assertFalse(agent.isRunning());

        agent.tick();
        assertEquals(2, graze.starts);
    }

    @Test
    public void memorySequenceResumesWhereItWasAndRestartsAfterAHalt() {
        Agent<TestBody> agent = new Agent<>(
            body,
            Nodes.sequenceWithMemory("approach", probes.action("turn"), probes.action("walk")),
            1L,
            Trace.NONE);
        Probe turn = probes.get("turn")
            .returning(Status.SUCCESS);
        Probe walk = probes.get("walk");

        agent.tick();
        agent.tick();
        assertEquals(1, turn.ticks);
        assertEquals(2, walk.ticks);

        agent.halt("test");
        assertEquals(1, walk.halts);

        agent.tick();
        assertEquals(2, turn.ticks);
        assertEquals(2, walk.starts);
    }

    @Test(expected = IllegalStateException.class)
    public void haltCannotMoveTheBody() {
        Node<TestBody> root = Nodes.action("lunge", path -> new Task<TestBody>(path) {

            @Override
            protected Status onTick(Agent<TestBody> agent) {
                return Status.RUNNING;
            }

            @Override
            protected void onHalt(Agent<TestBody> agent) {
                request(agent, TestBody.YAW, 0f);
            }
        });
        Agent<TestBody> agent = new Agent<>(body, root, 1L, Trace.NONE);
        agent.actuation()
            .bind(TestBody.YAW, value -> {});
        agent.tick();
        agent.halt("interrupted");
    }
}
