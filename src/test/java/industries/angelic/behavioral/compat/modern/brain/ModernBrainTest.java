package industries.angelic.behavioral.compat.modern.brain;

import static industries.angelic.behavioral.compat.modern.brain.MemoryStatus.VALUE_ABSENT;
import static industries.angelic.behavioral.compat.modern.brain.MemoryStatus.VALUE_PRESENT;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.trace.Trace;

public class ModernBrainTest {

    private static final Key<Boolean> SCARED = Key.of("scared", Boolean.class, Persistence.TRANSIENT);
    private static final Key<String> FOOD = Key.of("food", String.class, Persistence.TRANSIENT);

    /** A stand-in for a mob. */
    private static final class Body {

        long dayTime;
    }

    private final List<String> log = new ArrayList<>();

    /** A task that logs its start and stop, lasting {@code ticks} or stopping at once. */
    private final class Logged extends ModernTask<Body> {

        private final String name;
        private final boolean lasting;

        Logged(String name, Map<Key<?>, MemoryStatus> conditions, int ticks, boolean lasting) {
            super(conditions, ticks, ticks);
            this.name = name;
            this.lasting = lasting;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        protected boolean canStillUse(Agent<Body> agent, long now) {
            return lasting;
        }

        @Override
        protected void start(Agent<Body> agent, long now) {
            log.add("start " + name);
        }

        @Override
        protected void stop(Agent<Body> agent, long now) {
            log.add("stop " + name);
        }
    }

    private Logged task(String name, int ticks, boolean lasting, Object... conditions) {
        return new Logged(name, ModernTask.conditions(conditions), ticks, lasting);
    }

    private static Agent<Body> agent(Body body, java.util.function.Supplier<ModernBrain<Body>> brain) {
        return new Agent<>(body, Nodes.action("brain", p -> brain.get()), 3L, Trace.NONE);
    }

    private static ModernBrain<Body> brainOf(Agent<Body> agent) {
        return (ModernBrain<Body>) agent.rootTask();
    }

    @Test
    public void oneShotTasksStopTheTickTheyStartAndLastingOnesRunTheirDuration() {
        Agent<Body> agent = agent(
            new Body(),
            () -> ModernBrain.<Body>builder()
                .core(0, task("glance", 60, false), task("graze", 5, true))
                .build("brain"));
        agent.tick();
        assertEquals(java.util.Arrays.asList("start glance", "start graze", "stop glance"), log);
        log.clear();
        for (int i = 0; i < 6; i++) {
            agent.tick();
        }
        // The one-shot task starts again every tick; the lasting one runs out after its five ticks.
        assertTrue(log.contains("stop graze"));
        assertEquals(6, Collections.frequency(log, "start glance"));
    }

    @Test
    public void entryConditionsGateStarting() {
        Agent<Body> agent = agent(
            new Body(),
            () -> ModernBrain.<Body>builder()
                .core(0, task("flee", 100, true, SCARED, VALUE_PRESENT), task("eat", 100, true, SCARED, VALUE_ABSENT))
                .build("brain"));
        agent.tick();
        assertEquals(Collections.singletonList("start eat"), log);
        agent.memory()
            .set(SCARED, true);
        agent.tick();
        assertTrue(log.contains("start flee"));
    }

    @Test
    public void theFirstValidActivityRunsAndLeavingItErasesItsMemories() {
        Agent<Body> agent = agent(
            new Body(),
            () -> ModernBrain.<Body>builder()
                .activity("panic", 0, task("run", 100, true))
                .requires("panic", ModernTask.conditions(SCARED, VALUE_PRESENT))
                .erasesOnExit("panic", FOOD)
                .activity("idle", 0, task("stroll", 100, true))
                .startingWith("idle")
                .build("brain"));
        agent.tick();
        assertEquals("idle", brainOf(agent).activeActivity());
        assertEquals(Collections.singletonList("start stroll"), log);
        agent.memory()
            .set(SCARED, true);
        agent.tick();
        assertEquals("panic", brainOf(agent).activeActivity());
        agent.tick();
        assertTrue(log.contains("start run"));
        agent.memory()
            .set(FOOD, "dropped apple");
        agent.memory()
            .remove(SCARED);
        agent.tick();
        assertEquals("idle", brainOf(agent).activeActivity());
        assertFalse(
            agent.memory()
                .has(FOOD));
    }

    @Test
    public void aScheduleChoosesByTimeOfDay() {
        Body body = new Body();
        Schedule day = Schedule.of(10, "work", 9000, "meet", 12000, "rest");
        Agent<Body> agent = agent(
            body,
            () -> ModernBrain.<Body>builder()
                .activity("work", 0, task("work", 100, true))
                .activity("meet", 0, task("meet", 100, true))
                .activity("rest", 0, task("rest", 100, true))
                .choosing(ModernBrain.bySchedule(day, a -> a.host().dayTime))
                .build("brain"));
        body.dayTime = 2000;
        agent.tick();
        assertEquals("work", brainOf(agent).activeActivity());
        body.dayTime = 11000;
        agent.tick();
        assertEquals("meet", brainOf(agent).activeActivity());
        body.dayTime = 23999;
        agent.tick();
        assertEquals("rest", brainOf(agent).activeActivity());
        // Before the first keyframe of the day, the last one of the day before still holds.
        assertEquals("rest", day.activityAt(5));
        assertNull(
            Schedule.of()
                .activityAt(100));
    }

    @Test
    public void sensorsScanAtTheirRate() {
        int[] scans = { 0 };
        Agent<Body> agent = agent(
            new Body(),
            () -> ModernBrain.<Body>builder()
                .sensor(new ModernBrain.Sensor<Body>(20) {

                    @Override
                    protected void scan(Agent<Body> a) {
                        scans[0]++;
                    }
                })
                .build("brain"));
        for (int i = 0; i < 200; i++) {
            agent.tick();
        }
        assertTrue("scans " + scans[0], scans[0] >= 9 && scans[0] <= 11);
    }

    @Test(expected = IllegalStateException.class)
    public void aTaskBelongsToOneBrain() {
        Logged shared = task("shared", 10, true);
        ModernBrain.<Body>builder()
            .core(0, shared)
            .build("a");
        ModernBrain.<Body>builder()
            .core(0, shared)
            .build("b");
    }
}
