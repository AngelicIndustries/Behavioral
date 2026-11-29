package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.trace.Trace;

public class VariantTest {

    private final Probe.Probes probes = new Probe.Probes();
    private String form = "human";

    @Test
    public void changingTheVariantHaltsTheOldFormAndStartsTheNew() {
        Node<TestBody> werewolf = Nodes.variant("form", agent -> form, probes.action("human"), probes.action("wolf"));
        Agent<TestBody> agent = new Agent<>(new TestBody(), werewolf, 1L, Trace.NONE);
        agent.tick();
        agent.tick();
        assertEquals(2, probes.get("human").ticks);
        form = "wolf";
        agent.tick();
        assertEquals(1, probes.get("human").halts);
        assertEquals(1, probes.get("wolf").starts);
        form = "ghost";
        agent.tick();
        assertEquals("an unknown form halts the current one", 1, probes.get("wolf").halts);
    }
}
