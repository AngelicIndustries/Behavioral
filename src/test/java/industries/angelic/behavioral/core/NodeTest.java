package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.trace.Trace;

public class NodeTest {

    private final Probe.Probes probes = new Probe.Probes();

    @Test(expected = IllegalArgumentException.class)
    public void siblingNamesMustBeUnique() {
        Nodes.fallback("root", probes.action("walk"), probes.action("walk"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void namesCannotContainTheSeparator() {
        probes.action("run/away");
    }

    @Test
    public void pathsFollowTheTree() {
        Nodes.fallback("root", Nodes.sequence("flee", probes.action("run")))
            .instantiate();

        assertEquals(
            "root/flee/run",
            probes.get("run")
                .path());
    }

    @Test
    public void agentsSharingADefinitionHaveSeparateState() {
        Node<TestBody> definition = probes.action("graze");
        Agent<TestBody> first = new Agent<>(new TestBody(), definition, 1L, Trace.NONE);
        Agent<TestBody> second = new Agent<>(new TestBody(), definition, 2L, Trace.NONE);

        first.tick();

        assertTrue(first.isRunning());
        assertFalse(second.isRunning());
    }
}
