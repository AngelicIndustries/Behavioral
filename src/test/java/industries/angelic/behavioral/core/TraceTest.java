package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.trace.TraceEvent;
import industries.angelic.behavioral.core.trace.TraceRecord;
import industries.angelic.behavioral.core.trace.TraceRecorder;
import industries.angelic.behavioral.core.trace.TraceSummary;

public class TraceTest {

    private final Probe.Probes probes = new Probe.Probes();
    private final TestBody body = new TestBody();

    private Agent<TestBody> fleeOrGraze(TraceRecorder trace) {
        Node<TestBody> root = Nodes.fallback(
            "root",
            Nodes.sequence("flee", Nodes.condition("threatened", a -> a.host().threatened), probes.action("run")),
            probes.action("graze"));
        Agent<TestBody> agent = new Agent<>(body, root, 1L, trace);
        agent.actuation()
            .bind(TestBody.YAW, value -> {});
        probes.get("run")
            .requesting(TestBody.YAW, 2, 180f);
        probes.get("graze")
            .requesting(TestBody.YAW, 0, 0f);
        return agent;
    }

    @Test
    public void traceExplainsWhyTheBodyTurned() {
        TraceRecorder trace = new TraceRecorder(8);
        Agent<TestBody> agent = fleeOrGraze(trace);
        agent.tick();
        body.threatened = true;
        agent.tick();

        TraceRecord last = trace.last();
        assertEquals(2, last.tick());
        assertNull(last.haltReason());
        assertEquals(
            "SUCCESS",
            last.find(TraceEvent.Kind.NODE_TICKED, "root/flee/threatened")
                .detail());
        assertEquals(
            "RUNNING",
            last.find(TraceEvent.Kind.NODE_TICKED, "root/flee/run")
                .detail());
        assertNotNull(last.find(TraceEvent.Kind.NODE_HALTED, "root/graze"));
        assertEquals(
            "root/flee/run = 180.0 @2",
            last.find(TraceEvent.Kind.CHANNEL_COMMITTED, "yaw")
                .detail());
    }

    @Test
    public void summaryShowsTheActiveLeavesAndCommits() {
        TraceRecorder trace = new TraceRecorder(8);
        Agent<TestBody> agent = fleeOrGraze(trace);
        agent.tick();
        body.threatened = true;
        agent.tick();

        assertEquals(
            Arrays.asList("tick 2", "running root/flee/run", "halted root/graze", "yaw: root/flee/run = 180.0 @2"),
            TraceSummary.lines(trace.last()));
    }

    @Test
    public void haltsBetweenTicksGetTheirOwnRecord() {
        TraceRecorder trace = new TraceRecorder(8);
        Agent<TestBody> agent = fleeOrGraze(trace);
        agent.tick();
        agent.halt("unload");

        TraceRecord last = trace.last();
        assertEquals("unload", last.haltReason());
        assertEquals(1, last.tick());
        assertNotNull(last.find(TraceEvent.Kind.NODE_HALTED, "root/graze"));
        assertTrue(
            last.toString()
                .startsWith("halt after tick 1 (unload)"));
    }

    @Test
    public void recorderKeepsOnlyTheNewestRecords() {
        TraceRecorder trace = new TraceRecorder(2);
        Agent<TestBody> agent = fleeOrGraze(trace);
        agent.tick();
        agent.tick();
        agent.tick();

        assertEquals(
            2,
            trace.records()
                .size());
        assertEquals(
            2,
            trace.records()
                .get(0)
                .tick());
        assertEquals(
            3,
            trace.last()
                .tick());
    }
}
