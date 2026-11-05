package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import industries.angelic.behavioral.core.decide.Activity;
import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.decide.Consideration;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.trace.TraceEvent;
import industries.angelic.behavioral.core.trace.TraceRecorder;

public class ActivitySelectorTest {

    private final Probe.Probes probes = new Probe.Probes();
    private final Map<String, Float> want = new HashMap<>();
    private final TraceRecorder trace = new TraceRecorder(500);
    private boolean startled;

    /** An activity scored by {@link #want}, running a probe of the same name. */
    private Activity.Builder<TestBody> activity(String name) {
        want.put(name, 0f);
        return Activity.<TestBody>named(name)
            .score(a -> want.get(name));
    }

    @SafeVarargs
    private final Agent<TestBody> agent(ActivitySelector.Choice choice, Activity<TestBody>... activities) {
        return new Agent<>(
            new TestBody(),
            ActivitySelector.of("root", activities)
                .choosing(choice),
            7L,
            trace);
    }

    private static String running(Agent<TestBody> agent) {
        List<String> leaves = agent.runningLeaves();
        return leaves.isEmpty() ? ""
            : leaves.get(0)
                .split("/")[1];
    }

    private void tickTimes(Agent<TestBody> agent, int ticks) {
        for (int i = 0; i < ticks; i++) {
            agent.tick();
        }
    }

    @Test
    public void higherRankPreemptsAtOnceAndZeroScoresAreNoOption() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("flee").rank(2)
                .run(probes.action("flee")),
            activity("graze").rank(1)
                .minTicks(100)
                .run(probes.action("graze")));
        want.put("graze", 0.5f);
        agent.tick();
        assertEquals("graze", running(agent));

        want.put("flee", 0.1f);
        agent.tick();
        assertEquals("flee", running(agent));
        assertEquals(1, probes.get("graze").halts);

        want.put("flee", 0f);
        want.put("graze", 0f);
        assertEquals(Status.FAILURE, agent.tick());
        assertEquals("", running(agent));
    }

    @Test
    public void sameRankChallengerWaitsForMinTicks() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("graze").minTicks(20)
                .run(probes.action("graze")),
            activity("walk").run(probes.action("walk")));
        want.put("graze", 0.5f);
        want.put("walk", 0.3f);
        agent.tick();
        want.put("walk", 0.9f);

        tickTimes(agent, 19);
        assertEquals("graze", running(agent));
        agent.tick();
        assertEquals("walk", running(agent));
    }

    @Test
    public void challengerMustBeatTheInertiaBonus() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("graze").minTicks(0)
                .inertia(0.1f)
                .run(probes.action("graze")),
            activity("walk").run(probes.action("walk")));
        want.put("graze", 0.5f);
        agent.tick();

        want.put("walk", 0.58f);
        tickTimes(agent, 5);
        assertEquals("graze", running(agent));

        want.put("walk", 0.61f);
        agent.tick();
        assertEquals("walk", running(agent));
    }

    @Test
    public void scoresOscillatingNearATieDoNotCauseDithering() {
        assertEquals(0, switchesWhileOscillating(0.1f, 20));
        // Without commitment the same scores switch nearly every tick, so the test can see dithering.
        assertTrue(switchesWhileOscillating(0f, 0) > 300);
    }

    private int switchesWhileOscillating(float inertia, int minTicks) {
        Probe.Probes local = new Probe.Probes();
        Map<String, Float> scores = new HashMap<>();
        Agent<TestBody> agent = new Agent<>(
            new TestBody(),
            ActivitySelector.of(
                "root",
                Activity.<TestBody>named("graze")
                    .score(a -> scores.get("graze"))
                    .inertia(inertia)
                    .minTicks(minTicks)
                    .run(local.action("graze")),
                Activity.<TestBody>named("walk")
                    .score(a -> scores.get("walk"))
                    .inertia(inertia)
                    .minTicks(minTicks)
                    .run(local.action("walk")))
                .choosing(ActivitySelector.Choice.BEST),
            7L,
            trace);
        int switches = 0;
        String last = null;
        for (int tick = 0; tick < 400; tick++) {
            float swing = tick % 2 == 0 ? 0.04f : -0.04f;
            scores.put("graze", 0.5f + swing);
            scores.put("walk", 0.5f - swing);
            agent.tick();
            String now = running(agent);
            if (last != null && !now.equals(last)) {
                switches++;
            }
            last = now;
        }
        return switches;
    }

    @Test
    public void interruptForcesAnEarlyRedecision() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("graze").minTicks(100)
                .interruptWhen("startled", a -> startled)
                .run(probes.action("graze")),
            activity("walk").run(probes.action("walk")));
        want.put("graze", 0.5f);
        agent.tick();
        want.put("walk", 0.9f);
        tickTimes(agent, 5);
        assertEquals("graze", running(agent));

        startled = true;
        agent.tick();
        assertEquals("walk", running(agent));
    }

    @Test
    public void activityInterruptedByAHigherRankIsResumed() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("flee").rank(2)
                .run(probes.action("flee")),
            activity("graze").rank(1)
                .minTicks(100)
                .run(probes.action("graze")),
            activity("walk").rank(1)
                .run(probes.action("walk")));
        want.put("graze", 0.6f);
        want.put("walk", 0.3f);
        agent.tick();
        want.put("walk", 0.65f);
        want.put("flee", 0.5f);
        agent.tick();
        assertEquals("flee", running(agent));

        want.put("flee", 0f);
        agent.tick();
        // Walk now scores higher, but the agent goes back to what it was doing.
        assertEquals("graze", running(agent));
        assertEquals(2, probes.get("graze").starts);
        assertTrue(
            trace.last()
                .events(TraceEvent.Kind.DECISION)
                .get(0)
                .detail()
                .startsWith("flee no longer applies, resume graze"));
    }

    @Test
    public void haltedSelectorResumesItsActivity() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("graze").run(probes.action("graze")),
            activity("walk").run(probes.action("walk")));
        want.put("graze", 0.6f);
        want.put("walk", 0.3f);
        agent.tick();
        want.put("walk", 0.65f);

        agent.halt("a reflex took over");
        agent.tick();

        assertEquals("graze", running(agent));
        assertEquals(2, probes.get("graze").starts);
    }

    @Test
    public void activityThatLosesInterestIsDroppedAndRetriedLater() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("chase").minTicks(0)
                .losesInterest(10, 10)
                .retryAfter(30)
                .run(probes.action("chase")),
            activity("walk").minTicks(0)
                .run(probes.action("walk")));
        want.put("chase", 0.9f);
        want.put("walk", 0.2f);

        tickTimes(agent, 15);
        assertEquals("chase", running(agent));
        tickTimes(agent, 6);
        assertEquals("walk", running(agent));
        tickTimes(agent, 28);
        assertEquals("walk", running(agent));
        tickTimes(agent, 3);
        assertEquals("chase", running(agent));
    }

    @Test
    public void failedActivityWaitsWhileTheNextStartsInTheSameTick() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("graze").retryAfter(10)
                .run(probes.action("graze")),
            activity("walk").minTicks(0)
                .run(probes.action("walk")));
        want.put("graze", 0.9f);
        want.put("walk", 0.2f);
        probes.get("graze")
            .returning(Status.FAILURE);

        assertEquals(Status.RUNNING, agent.tick());
        assertEquals("walk", running(agent));
        assertEquals(1, probes.get("walk").ticks);

        probes.get("graze")
            .returning(Status.RUNNING);
        tickTimes(agent, 9);
        assertEquals("walk", running(agent));
        tickTimes(agent, 2);
        assertEquals("graze", running(agent));
    }

    @Test
    public void requestsOfAFinishingActivityAreDiscarded() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("graze").run(probes.action("graze")),
            activity("walk").run(probes.action("walk")));
        List<Float> yaw = new ArrayList<>();
        agent.actuation()
            .bind(TestBody.YAW, yaw::add);
        want.put("graze", 0.9f);
        want.put("walk", 0.2f);
        probes.get("graze")
            .requesting(TestBody.YAW, 5, 10f)
            .returning(Status.SUCCESS);
        probes.get("walk")
            .requesting(TestBody.YAW, 0, 99f);

        agent.tick();

        assertEquals(99f, yaw.get(0), 0f);
        assertNotNull(
            trace.last()
                .find(TraceEvent.Kind.REQUEST_DISCARDED, "root/graze/graze"));
    }

    @Test
    public void weightedChoiceFollowsTheScores() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.WEIGHTED,
            activity("graze").resumable(false)
                .run(probes.action("graze")),
            activity("walk").resumable(false)
                .run(probes.action("walk")));
        want.put("graze", 0.75f);
        want.put("walk", 0.25f);
        int grazes = 0;
        int trials = 2000;
        for (int i = 0; i < trials; i++) {
            agent.tick();
            if (running(agent).equals("graze")) {
                grazes++;
            }
            agent.halt("next trial");
        }
        assertEquals(0.75, grazes / (double) trials, 0.04);
    }

    @Test
    public void activityTurnedOffStopsAndIsNeverChosen() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("flee").rank(2)
                .run(probes.action("flee")),
            activity("graze").run(probes.action("graze")));
        want.put("flee", 1f);
        want.put("graze", 0.5f);
        agent.tick();
        assertEquals("flee", running(agent));

        agent.memory()
            .set(ActivitySelector.DISABLED, "flee");
        agent.tick();
        assertEquals("graze", running(agent));
        assertTrue(
            trace.last()
                .events(TraceEvent.Kind.DECISION)
                .get(0)
                .detail()
                .startsWith("flee turned off, start graze | flee off, graze 0.50*"));

        agent.memory()
            .set(ActivitySelector.DISABLED, null);
        agent.tick();
        assertEquals("flee", running(agent));
    }

    private static final Key<String> HIT = Key.of("hit", String.class, Persistence.TRANSIENT);

    private Agent<TestBody> butter() {
        return agent(
            ActivitySelector.Choice.BEST,
            Activity.<TestBody>named("headbutt")
                .rank(2)
                .score(Consideration.has(HIT))
                .consumes(HIT)
                .run(probes.action("butt")),
            activity("graze").run(probes.action("graze")));
    }

    @Test
    public void successConsumesTheStimulus() {
        Agent<TestBody> agent = butter();
        want.put("graze", 0.5f);
        agent.memory()
            .set(HIT, "player");
        agent.tick();
        assertEquals("headbutt", running(agent));

        probes.get("butt")
            .returning(Status.SUCCESS);
        agent.tick();
        assertFalse(
            agent.memory()
                .has(HIT));
        assertEquals("graze", running(agent));
    }

    @Test
    public void failureKeepsTheStimulus() {
        Agent<TestBody> agent = butter();
        want.put("graze", 0.5f);
        agent.memory()
            .set(HIT, "player");
        agent.tick();
        probes.get("butt")
            .returning(Status.FAILURE);
        agent.tick();
        assertTrue(
            agent.memory()
                .has(HIT));
    }

    @Test
    public void aStimulusRenewedDuringTheResponseIsKept() {
        Agent<TestBody> agent = butter();
        want.put("graze", 0.5f);
        agent.memory()
            .set(HIT, "player");
        agent.tick();
        agent.tick();
        // Hit again while the headbutt runs.
        agent.memory()
            .set(HIT, "player");
        probes.get("butt")
            .returning(Status.SUCCESS);
        agent.tick();
        assertTrue(
            agent.memory()
                .has(HIT));
    }

    @Test
    public void togglingFlipsOneActivityAndKeepsTheRest() {
        String value = ActivitySelector.toggled(null, "flee");
        assertEquals("flee", value);
        value = ActivitySelector.toggled(value, "walk");
        assertEquals("flee,walk", value);
        value = ActivitySelector.toggled(value, "flee");
        assertEquals("walk", value);
        assertEquals(null, ActivitySelector.toggled(value, "walk"));
    }

    @Test
    public void viewShowsOptionsScoresAndRunTime() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("graze").rank(1)
                .run(probes.action("graze")),
            activity("walk").run(probes.action("walk")));
        want.put("graze", 0.5f);
        want.put("walk", 0.3f);
        agent.memory()
            .set(ActivitySelector.DISABLED, "walk");
        tickTimes(agent, 5);

        ActivitySelector.View view = ((ActivitySelector.Inspectable) agent.rootTask()).view(agent.currentTick());
        assertEquals("root", view.path);
        assertEquals(0, view.current);
        assertEquals(4, view.runningFor);
        assertEquals("graze", view.options.get(0).name);
        assertEquals(1, view.options.get(0).rank);
        assertEquals(0.5f, view.options.get(0).score, 0f);
        assertTrue(view.options.get(1).off);
    }

    @Test
    public void decisionTraceSaysWhyItSwitched() {
        Agent<TestBody> agent = agent(
            ActivitySelector.Choice.BEST,
            activity("graze").minTicks(2)
                .run(probes.action("graze")),
            activity("walk").run(probes.action("walk")));
        want.put("graze", 0.5f);
        agent.tick();
        want.put("walk", 0.9f);
        agent.tick();
        assertEquals(
            "keep graze (1/2 ticks) | graze 0.50*, walk 0.90",
            trace.last()
                .events(TraceEvent.Kind.DECISION)
                .get(0)
                .detail());
        agent.tick();
        assertEquals(
            "walk 0.90 beats graze 0.50+0.10 | graze 0.50, walk 0.90*",
            trace.last()
                .events(TraceEvent.Kind.DECISION)
                .get(0)
                .detail());
    }
}
