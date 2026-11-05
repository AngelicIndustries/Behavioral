package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.trace.Trace;

public class DecoratorTest {

    private final Probe.Probes probes = new Probe.Probes();

    private Agent<TestBody> agent(Node<TestBody> root) {
        return new Agent<>(new TestBody(), root, 1L, Trace.NONE);
    }

    @Test
    public void invertSwapsTheOutcomeAndDropsAFailedChildsRequests() {
        Agent<TestBody> agent = agent(Nodes.invert("not", probes.action("aim")));
        List<Float> yaw = new ArrayList<>();
        agent.actuation()
            .bind(TestBody.YAW, yaw::add);
        Probe aim = probes.get("aim")
            .requesting(TestBody.YAW, 0, 45f);

        aim.returning(Status.FAILURE);
        assertEquals(Status.SUCCESS, agent.tick());
        aim.returning(Status.SUCCESS);
        assertEquals(Status.FAILURE, agent.tick());
        aim.returning(Status.RUNNING);
        assertEquals(Status.RUNNING, agent.tick());

        // Only the running tick keeps its request: a failed child's is discarded, and so is the
        // request of a child whose success makes the inverted root fail.
        assertEquals(Arrays.asList(null, null, 45f), yaw);
    }

    @Test
    public void cooldownSkipsTheChildAfterItFinishes() {
        Agent<TestBody> agent = agent(Nodes.cooldown("rest", 5, probes.action("bite")));
        Probe bite = probes.get("bite")
            .returning(Status.SUCCESS);

        assertEquals(Status.SUCCESS, agent.tick());
        for (int i = 0; i < 4; i++) {
            assertEquals(Status.FAILURE, agent.tick());
        }
        assertEquals(1, bite.ticks);
        assertEquals(Status.SUCCESS, agent.tick());
        assertEquals(2, bite.ticks);
    }

    @Test
    public void timeoutHaltsAChildThatRunsTooLong() {
        Agent<TestBody> agent = agent(Nodes.timeout("patience", 5, probes.action("wait")));
        Probe wait = probes.get("wait");

        for (int i = 0; i < 5; i++) {
            assertEquals(Status.RUNNING, agent.tick());
        }
        assertEquals(Status.FAILURE, agent.tick());
        assertEquals(1, wait.halts);
        assertFalse(wait.isRunning());
    }

    @Test
    public void retryRestartsAFailingChild() {
        Agent<TestBody> agent = agent(Nodes.retry("persist", 3, probes.action("jump")));
        Probe jump = probes.get("jump")
            .returning(Status.FAILURE);

        assertEquals(Status.RUNNING, agent.tick());
        assertEquals(Status.RUNNING, agent.tick());
        assertEquals(Status.FAILURE, agent.tick());
        assertEquals(3, jump.starts);
        assertEquals(Status.RUNNING, agent.tick());
    }
}
