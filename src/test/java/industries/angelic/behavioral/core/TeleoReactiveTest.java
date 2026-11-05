package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.TeleoReactive;
import industries.angelic.behavioral.core.trace.Trace;

public class TeleoReactiveTest {

    private final Probe.Probes probes = new Probe.Probes();
    private boolean fed;
    private boolean atFood;
    private boolean seesFood;

    /** Eat if at the food, walk to it if it can be seen, otherwise search. */
    private Agent<TestBody> feeder() {
        return new Agent<>(
            new TestBody(),
            TeleoReactive.<TestBody>named("feed")
                .goal(a -> fed)
                .rule("eat", a -> atFood, probes.action("chew"))
                .rule("approach", a -> seesFood, probes.action("walk"))
                .otherwise("search", probes.action("look"))
                .build(),
            1L,
            Trace.NONE);
    }

    @Test
    public void theFirstApplicableRuleRunsAndSwitchingHaltsThePreviousAction() {
        Agent<TestBody> agent = feeder();
        agent.tick();
        assertEquals(1, probes.get("look").ticks);

        seesFood = true;
        agent.tick();
        assertEquals(1, probes.get("look").halts);
        assertEquals(1, probes.get("walk").ticks);

        // Pushed away from the food: the program simply falls back to the earlier rule.
        atFood = true;
        agent.tick();
        atFood = false;
        agent.tick();
        assertEquals(2, probes.get("walk").starts);
        assertEquals(1, probes.get("chew").halts);
    }

    @Test
    public void reachingTheGoalSucceedsAndHaltsTheAction() {
        Agent<TestBody> agent = feeder();
        atFood = true;
        assertEquals(Status.RUNNING, agent.tick());
        fed = true;
        assertEquals(Status.SUCCESS, agent.tick());
        assertEquals(1, probes.get("chew").halts);
    }

    @Test
    public void anActionThatSucceedsHandsBackToTheRules() {
        Agent<TestBody> agent = feeder();
        seesFood = true;
        probes.get("walk")
            .returning(Status.SUCCESS);

        assertEquals(Status.RUNNING, agent.tick());
        assertEquals(Status.RUNNING, agent.tick());
        assertEquals(2, probes.get("walk").starts);
    }

    @Test
    public void aFailingActionFailsTheProgram() {
        Agent<TestBody> agent = feeder();
        probes.get("look")
            .returning(Status.FAILURE);

        assertEquals(Status.FAILURE, agent.tick());
    }
}
