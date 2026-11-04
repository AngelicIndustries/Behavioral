package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.core.trace.Trace;
import industries.angelic.behavioral.core.trace.TraceEvent;
import industries.angelic.behavioral.core.trace.TraceRecorder;

public class ActuationTest {

    private final Probe.Probes probes = new Probe.Probes();
    private final TestBody body = new TestBody();
    private final List<Float> yawCommits = new ArrayList<>();
    private final List<Float> speedCommits = new ArrayList<>();

    private Agent<TestBody> agent(Node<TestBody> root, Trace trace) {
        Agent<TestBody> agent = new Agent<>(body, root, 1L, trace);
        agent.actuation()
            .bind(TestBody.YAW, yawCommits::add);
        agent.actuation()
            .bind(TestBody.SPEED, speedCommits::add);
        return agent;
    }

    @Test
    public void everyBoundChannelCommitsExactlyOncePerTick() {
        Agent<TestBody> agent = agent(probes.action("walk"), Trace.NONE);
        probes.get("walk")
            .requesting(TestBody.YAW, 0, 90f);

        agent.tick();
        agent.tick();
        agent.tick();

        assertEquals(Arrays.asList(90f, 90f, 90f), yawCommits);
        assertEquals(Arrays.asList(null, null, null), speedCommits);
    }

    @Test
    public void highestPriorityWinsAndTiesGoToTheFirstRequest() {
        Node<TestBody> root = Nodes.action("look", path -> new Task<TestBody>(path) {

            @Override
            protected Status onTick(Agent<TestBody> agent) {
                request(agent, TestBody.YAW, 1, 10f);
                request(agent, TestBody.YAW, 5, 20f);
                request(agent, TestBody.YAW, 5, 30f);
                return Status.RUNNING;
            }
        });
        agent(root, Trace.NONE).tick();

        assertEquals(Arrays.asList(20f), yawCommits);
    }

    @Test
    public void failedBranchLeavesNoRequests() {
        Node<TestBody> root = Nodes.fallback(
            "root",
            Nodes.sequence("attack", probes.action("aim"), Nodes.condition("inRange", a -> a.host().inRange)),
            probes.action("wander"));
        TraceRecorder trace = new TraceRecorder(4);
        Agent<TestBody> agent = agent(root, trace);
        probes.get("aim")
            .requesting(TestBody.YAW, 9, 90f)
            .returning(Status.SUCCESS);
        probes.get("wander")
            .requesting(TestBody.YAW, 0, 10f);

        agent.tick();
        body.inRange = true;
        agent.tick();

        // The aim request outranks wander, but its branch failed on the first tick.
        assertEquals(Arrays.asList(10f, 90f), yawCommits);
        assertNotNull(
            trace.records()
                .get(0)
                .find(TraceEvent.Kind.REQUEST_DISCARDED, "root/attack/aim"));
    }

    @Test
    public void failedRootCommitsNothing() {
        Node<TestBody> root = Nodes
            .sequence("root", probes.action("aim"), Nodes.condition("inRange", a -> a.host().inRange));
        Agent<TestBody> agent = agent(root, Trace.NONE);
        probes.get("aim")
            .requesting(TestBody.YAW, 0, 90f)
            .returning(Status.SUCCESS);

        assertEquals(Status.FAILURE, agent.tick());
        assertEquals(Arrays.asList((Float) null), yawCommits);
    }

    @Test(expected = IllegalStateException.class)
    public void aChannelHasExactlyOneWriter() {
        Agent<TestBody> agent = agent(probes.action("walk"), Trace.NONE);
        agent.actuation()
            .bind(TestBody.YAW, value -> {});
    }

    @Test(expected = IllegalStateException.class)
    public void requestsOutsideATickAreRejected() {
        Agent<TestBody> agent = agent(probes.action("walk"), Trace.NONE);
        agent.actuation()
            .submit(TestBody.YAW, "test", 0, 1f);
    }

    @Test(expected = IllegalStateException.class)
    public void requestsForAChannelNothingWritesAreRejected() {
        Channel<Float> pitch = Channel.highestPriority("pitch", Float.class);
        Agent<TestBody> agent = agent(probes.action("dive"), Trace.NONE);
        probes.get("dive")
            .requesting(pitch, 0, -30f);
        agent.tick();
    }

    @Test(expected = IllegalArgumentException.class)
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public void requestsMustMatchTheChannelType() {
        Node<TestBody> root = Nodes.action("confused", path -> new Task<TestBody>(path) {

            @Override
            protected Status onTick(Agent<TestBody> agent) {
                agent.actuation()
                    .submit((Channel) TestBody.YAW, path(), 0, "north");
                return Status.RUNNING;
            }
        });
        agent(root, Trace.NONE).tick();
    }
}
