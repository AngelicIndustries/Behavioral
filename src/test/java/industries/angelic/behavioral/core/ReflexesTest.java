package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

import industries.angelic.behavioral.core.decide.Activity;
import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.decide.Reflexes;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.trace.Trace;

public class ReflexesTest {

    private final Probe.Probes probes = new Probe.Probes();
    private boolean wet;
    private float walkScore = 0.3f;

    @Test
    public void reflexPreemptsTheBehaviourWhichThenResumesWhatItWasDoing() {
        Node<TestBody> mind = ActivitySelector.of(
            "mind",
            Activity.<TestBody>named("graze")
                .score(a -> 0.6f)
                .run(probes.action("eat")),
            Activity.<TestBody>named("walk")
                .score(a -> walkScore)
                .run(probes.action("wander")))
            .choosing(ActivitySelector.Choice.BEST);
        Node<TestBody> tree = Reflexes.wrap(
            mind,
            Collections.singletonList(
                Activity.<TestBody>named("leaveWater")
                    .rank(1)
                    .score(a -> wet ? 1f : 0f)
                    .run(probes.action("swim"))));
        Agent<TestBody> agent = new Agent<>(new TestBody(), tree, 1L, Trace.NONE);

        agent.tick();
        assertEquals("body/behave/mind/graze/eat", leaf(agent));

        wet = true;
        walkScore = 0.65f;
        agent.tick();
        assertEquals("body/leaveWater/swim", leaf(agent));
        assertEquals(1, probes.get("eat").halts);

        wet = false;
        agent.tick();
        assertEquals("body/behave/mind/graze/eat", leaf(agent));
    }

    @Test
    public void withoutReflexesTheBehaviourIsUnchanged() {
        Node<TestBody> behaviour = probes.action("graze");
        assertSame(behaviour, Reflexes.wrap(behaviour, Collections.<Activity<TestBody>>emptyList()));
    }

    @Test(expected = IllegalArgumentException.class)
    public void reflexesMustOutrankTheBehaviour() {
        Reflexes.wrap(
            probes.action("graze"),
            Collections.singletonList(
                Activity.<TestBody>named("leaveWater")
                    .rank(0)
                    .run(probes.action("swim"))));
    }

    private static String leaf(Agent<TestBody> agent) {
        List<String> leaves = agent.runningLeaves();
        return leaves.isEmpty() ? "" : leaves.get(0);
    }
}
