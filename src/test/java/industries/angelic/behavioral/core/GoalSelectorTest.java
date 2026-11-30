package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

import org.junit.Test;

import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.decide.GoalSelector;
import industries.angelic.behavioral.core.trace.Trace;

public class GoalSelectorTest {

    private static final int MOVE = GoalSelector.Flags.MOVE;
    private static final int LOOK = GoalSelector.Flags.LOOK;

    private final Map<String, TestGoal> goals = new HashMap<>();

    private final class TestGoal extends Goal<TestBody> {

        BooleanSupplier start = () -> true;
        BooleanSupplier keep = () -> true;
        boolean interruptible = true;
        Channel<Float> requests;
        int starts;
        int halts;
        int updates;
        boolean everyTick = true;

        TestGoal(String path) {
            super(path);
            goals.put(path.substring(path.lastIndexOf('/') + 1), this);
        }

        @Override
        public boolean canStart(Agent<TestBody> agent) {
            return start.getAsBoolean();
        }

        @Override
        public boolean canContinue(Agent<TestBody> agent) {
            return keep.getAsBoolean();
        }

        @Override
        public boolean isInterruptible() {
            return interruptible;
        }

        @Override
        public boolean ticksBetweenChecks() {
            return everyTick;
        }

        @Override
        protected void onStart(Agent<TestBody> agent) {
            starts++;
        }

        @Override
        protected void update(Agent<TestBody> agent) {
            updates++;
            if (requests != null) {
                request(agent, requests, 1f);
            }
        }

        @Override
        protected void onHalt(Agent<TestBody> agent) {
            halts++;
        }
    }

    private static int flagOf(Channel<?> channel) {
        return channel == TestBody.SPEED ? MOVE : channel == TestBody.YAW ? LOOK : 0;
    }

    private Agent<TestBody> agent(GoalSelector<TestBody> selector) {
        Agent<TestBody> agent = new Agent<>(new TestBody(), selector, 1L, Trace.NONE);
        agent.actuation()
            .bind(TestBody.SPEED, v -> {});
        agent.actuation()
            .bind(TestBody.YAW, v -> {});
        return agent;
    }

    private GoalSelector<TestBody> selector() {
        return GoalSelector.of("goals", GoalSelectorTest::flagOf);
    }

    @Test
    public void startsOnlyEveryThirdTickButContinuesEveryTick() {
        boolean[] ready = { false };
        Agent<TestBody> agent = agent(selector().add(1, MOVE, "walk", TestGoal::new));
        agent.tick();
        TestGoal walk = goals.get("walk");
        walk.start = () -> ready[0];
        assertEquals(1, walk.starts);
        walk.keep = () -> false;
        agent.tick();
        assertEquals("checked continue on an off tick", 1, walk.halts);
        walk.keep = () -> true;
        ready[0] = true;
        agent.tick();
        assertEquals(1, walk.starts);
        agent.tick();
        assertEquals("started on tick 4", 2, walk.starts);
    }

    @Test
    public void modernCadenceChecksAndTicksEveryOtherTick() {
        Agent<TestBody> agent = agent(
            selector().add(1, MOVE, "walk", TestGoal::new)
                .add(2, LOOK, "watch", TestGoal::new)
                .modern());
        agent.tick();
        TestGoal walk = goals.get("walk"), watch = goals.get("watch");
        walk.everyTick = false;
        assertEquals(1, walk.updates);
        assertEquals(1, watch.updates);
        walk.keep = () -> false;
        agent.tick();
        assertEquals("no continue check between checks", 0, walk.halts);
        assertEquals("waits for the next check to tick", 1, walk.updates);
        assertEquals("ticks every tick", 2, watch.updates);
        walk.start = () -> false;
        agent.tick();
        assertEquals(1, walk.halts);
        assertEquals(3, watch.updates);
    }

    @Test
    public void extrasFoundAtRunTimeJoinAndTakePriority() {
        int[] asked = { 0 };
        Agent<TestBody> agent = agent(
            selector().add(5, MOVE, "wander", TestGoal::new)
                .withExtras((a, declared) -> {
                    asked[0]++;
                    return new GoalSelector.Found<>(
                        java.util.Collections
                            .singletonList(new GoalSelector.Extra<TestBody>(1, MOVE, "flee", TestGoal::new)),
                        java.util.Collections.emptyList());
                }));
        agent.tick();
        // As in vanilla, the declared goal is checked first and starts; the extra one, more important and sharing
        // its flag, starts after it and stops it at the next evaluation.
        assertEquals(1, goals.get("flee").starts);
        assertEquals(1, goals.get("wander").starts);
        for (int i = 0; i < 3; i++) {
            agent.tick();
        }
        assertEquals(1, goals.get("wander").halts);
        assertEquals(0, goals.get("flee").halts);
        goals.get("flee").keep = () -> false;
        goals.get("flee").start = () -> false;
        for (int i = 0; i < 3; i++) {
            agent.tick();
        }
        assertEquals(2, goals.get("wander").starts);
        assertEquals("extras are looked for once", 1, asked[0]);
    }

    @Test
    public void extrasCanBeTurnedOffByName() {
        Agent<TestBody> agent = agent(
            selector().add(5, MOVE, "wander", TestGoal::new)
                .withExtras(
                    (a, declared) -> new GoalSelector.Found<>(
                        java.util.Collections
                            .singletonList(new GoalSelector.Extra<TestBody>(1, MOVE, "flee", TestGoal::new)),
                        java.util.Collections.emptyList())));
        agent.memory()
            .set(ActivitySelector.DISABLED, "flee");
        agent.tick();
        assertEquals(0, goals.get("flee").starts);
        assertEquals(1, goals.get("wander").starts);
    }

    @Test
    public void declaredGoalsCanBeKeptOffForGood() {
        Agent<TestBody> agent = agent(
            selector().add(5, MOVE, "eat", TestGoal::new)
                .add(6, LOOK, "watch", TestGoal::new)
                .withExtras(
                    (a, declared) -> new GoalSelector.Found<>(
                        java.util.Collections.emptyList(),
                        java.util.Collections.singletonList(declared.get(0)))));
        for (int i = 0; i < 7; i++) {
            agent.tick();
        }
        assertEquals(0, goals.get("eat").starts);
        assertEquals(1, goals.get("watch").starts);
    }

    @Test
    public void goalsWithDisjointFlagsRunTogether() {
        Agent<TestBody> agent = agent(
            selector().add(7, MOVE, "wander", TestGoal::new)
                .add(8, LOOK, "watch", TestGoal::new));
        agent.tick();
        assertEquals(1, goals.get("wander").updates);
        assertEquals(1, goals.get("watch").updates);
    }

    @Test
    public void higherPriorityInterruptsOnTheNextEvaluation() {
        boolean[] threat = { false };
        Agent<TestBody> agent = agent(
            selector().add(2, MOVE | LOOK, "attack", TestGoal::new)
                .add(7, MOVE, "wander", TestGoal::new));
        TestGoal attack = goals.get("attack");
        attack.start = () -> threat[0];
        agent.tick();
        TestGoal wander = goals.get("wander");
        assertEquals(1, wander.starts);
        threat[0] = true;
        agent.tick();
        agent.tick();
        assertEquals(0, attack.starts);
        agent.tick();
        assertEquals(1, attack.starts);
        assertEquals(1, wander.halts);
        assertEquals(1, wander.starts);
    }

    @Test
    public void equalOrLowerPriorityCantInterrupt() {
        Agent<TestBody> agent = agent(
            selector().add(8, LOOK, "watch", TestGoal::new)
                .add(8, MOVE | LOOK, "lookIdle", TestGoal::new)
                .add(9, LOOK, "stare", TestGoal::new));
        for (int i = 0; i < 10; i++) {
            agent.tick();
        }
        assertEquals(1, goals.get("watch").starts);
        assertEquals(0, goals.get("lookIdle").starts);
        assertEquals(0, goals.get("stare").starts);
    }

    @Test
    public void nonInterruptibleGoalsKeepRunning() {
        Agent<TestBody> agent = agent(
            selector().add(1, MOVE, "flee", TestGoal::new)
                .add(5, MOVE, "eat", TestGoal::new));
        TestGoal flee = goals.get("flee");
        TestGoal eat = goals.get("eat");
        flee.start = () -> false;
        eat.interruptible = false;
        agent.tick();
        flee.start = () -> true;
        for (int i = 0; i < 6; i++) {
            agent.tick();
        }
        assertEquals(0, flee.starts);
        assertEquals(0, eat.halts);
    }

    @Test
    public void aStoppedGoalCanRestartInTheSameEvaluation() {
        Agent<TestBody> agent = agent(selector().add(1, MOVE, "walk", TestGoal::new));
        agent.tick();
        TestGoal walk = goals.get("walk");
        agent.tick();
        agent.tick();
        walk.keep = () -> false;
        // Tick 4 evaluates: vanilla resets the goal and starts it again at once if it can start.
        walk.start = () -> true;
        agent.tick();
        assertEquals(1, walk.halts);
        assertEquals(2, walk.starts);
    }

    @Test
    public void goalsMayOnlyRequestTheChannelsTheyClaim() {
        Agent<TestBody> agent = agent(selector().add(1, MOVE, "walk", TestGoal::new));
        try {
            agent.tick();
            goals.get("walk").requests = TestBody.SPEED;
            agent.tick();
            goals.get("walk").requests = TestBody.YAW;
            agent.tick();
            fail("requested an unclaimed channel");
        } catch (IllegalStateException expected) {
            assertTrue(
                expected.getMessage()
                    .contains("without claiming"));
        }
    }

    @Test
    public void offSwitchesStopGoals() {
        Agent<TestBody> agent = agent(selector().add(1, MOVE, "walk", TestGoal::new));
        agent.tick();
        TestGoal walk = goals.get("walk");
        agent.memory()
            .set(ActivitySelector.DISABLED, ActivitySelector.toggled(null, "walk"));
        agent.tick();
        assertEquals(1, walk.halts);
        for (int i = 0; i < 6; i++) {
            agent.tick();
        }
        assertEquals(1, walk.starts);
        assertFalse(walk.isRunning());
    }
}
