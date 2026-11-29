package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Memory;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.trace.Trace;
import industries.angelic.behavioral.core.trace.TraceEvent;
import industries.angelic.behavioral.core.trace.TraceRecorder;

public class MemoryTest {

    private static final Key<Integer> HUNGER = Key.of("hunger", Integer.class, Persistence.PERSIST);
    private static final Key<String> TARGET = Key.of("target", String.class, Persistence.REDERIVE);
    private static final Key<Integer> LUNGE_STEP = Key.of("lungeStep", Integer.class, Persistence.TRANSIENT);

    private final Memory memory = new Memory(Trace.NONE);

    @Test
    public void entriesAreTypedAndRememberWhenTheyWereWritten() {
        memory.advance(10);
        memory.set(HUNGER, 3);
        memory.advance(25);

        assertEquals(Integer.valueOf(3), memory.get(HUNGER));
        assertEquals(10, memory.writtenAt(HUNGER));
        assertEquals(15, memory.age(HUNGER));
        assertEquals(Long.MAX_VALUE, memory.age(TARGET));
        assertEquals(-1, memory.writtenAt(TARGET));
        assertEquals("none", memory.get(TARGET, "none"));
    }

    @Test
    public void entriesSetForAWhileExpire() {
        Key<Boolean> scared = Key.of("scared", Boolean.class, Persistence.TRANSIENT);
        memory.advance(100);
        memory.setFor(scared, true, 40);
        assertEquals(40, memory.expiresIn(scared));
        memory.advance(139);
        assertTrue(memory.has(scared));
        memory.advance(140);
        assertFalse(memory.has(scared));
    }

    @Test
    public void aPlainWriteClearsTheExpiry() {
        Key<Boolean> scared = Key.of("scared", Boolean.class, Persistence.TRANSIENT);
        memory.advance(0);
        memory.setFor(scared, true, 10);
        memory.set(scared, true);
        memory.advance(50);
        assertTrue(memory.has(scared));
        assertEquals(Long.MAX_VALUE, memory.expiresIn(scared));
    }

    @Test
    public void entriesWithALifetimeAreForgottenUnlessRenewed() {
        Key<String> attacker = Key.of("attacker", String.class, Persistence.REDERIVE)
            .forgetAfter(5);
        TraceRecorder trace = new TraceRecorder(10);
        Memory recorded = new Memory(trace);
        trace.beginTick(1);
        recorded.advance(1);
        recorded.set(attacker, "player");
        trace.end();

        for (long tick = 2; tick <= 5; tick++) {
            recorded.advance(tick);
        }
        assertTrue(recorded.has(attacker));
        recorded.set(attacker, "player");
        for (long tick = 6; tick <= 9; tick++) {
            recorded.advance(tick);
        }
        assertTrue(recorded.has(attacker));

        trace.beginTick(10);
        recorded.advance(10);
        trace.end();
        assertFalse(recorded.has(attacker));
        assertEquals(
            "forgotten after 5 ticks",
            trace.last()
                .find(TraceEvent.Kind.MEMORY_WRITTEN, "attacker")
                .detail());
    }

    @Test
    public void settingNullRemovesTheEntry() {
        memory.set(TARGET, "player");
        memory.set(TARGET, null);

        assertFalse(memory.has(TARGET));
        assertNull(memory.get(TARGET));
    }

    @Test
    public void keysWithTheSameNameAreSeparateSlots() {
        Key<Integer> lungeStep = Key.of("step", Integer.class, Persistence.TRANSIENT);
        Key<Integer> sonarStep = Key.of("step", Integer.class, Persistence.TRANSIENT);
        memory.set(lungeStep, 1);
        memory.set(sonarStep, 2);

        assertEquals(Integer.valueOf(1), memory.get(lungeStep));
        assertEquals(Integer.valueOf(2), memory.get(sonarStep));
    }

    @Test(expected = IllegalStateException.class)
    public void persistedKeysNeedUniqueNames() {
        memory.set(HUNGER, 1);
        memory.set(Key.of("hunger", Integer.class, Persistence.PERSIST), 2);
    }

    @Test(expected = IllegalArgumentException.class)
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public void valuesMustMatchTheKeyType() {
        memory.set((Key) HUNGER, "starving");
    }

    @Test
    public void sensorsUpdateMemoryBeforeTheTreeDecides() {
        Agent<TestBody> agent = new Agent<>(
            new TestBody(),
            Nodes.condition(
                "hasTarget",
                a -> a.memory()
                    .has(TARGET)),
            1L,
            Trace.NONE);
        agent.addSensor(
            a -> a.memory()
                .set(TARGET, "player"));

        assertEquals(Status.SUCCESS, agent.tick());
        assertEquals(
            1,
            agent.memory()
                .writtenAt(TARGET));
    }

    @Test(expected = IllegalStateException.class)
    public void sensorsCannotMoveTheBody() {
        Agent<TestBody> agent = new Agent<>(new TestBody(), Nodes.condition("idle", a -> true), 1L, Trace.NONE);
        agent.actuation()
            .bind(TestBody.YAW, value -> {});
        agent.addSensor(
            a -> a.actuation()
                .submit(TestBody.YAW, "sensor", 0, 90f));
        agent.tick();
    }

    @Test
    public void resetForgetsEverythingThatIsNotPersisted() {
        Agent<TestBody> agent = new Agent<>(
            new TestBody(),
            Nodes.condition("idle", a -> a.host().threatened),
            1L,
            Trace.NONE);
        assertEquals(Status.FAILURE, agent.tick());
        agent.memory()
            .set(HUNGER, 3);
        agent.memory()
            .set(TARGET, "player");
        agent.memory()
            .set(LUNGE_STEP, 2);

        agent.reset("reload");

        assertTrue(
            agent.memory()
                .has(HUNGER));
        assertFalse(
            agent.memory()
                .has(TARGET));
        assertFalse(
            agent.memory()
                .has(LUNGE_STEP));
        Map<String, Object> persisted = new LinkedHashMap<>();
        agent.memory()
            .forEachPersisted((key, value) -> persisted.put(key.name(), value));
        assertEquals(1, persisted.size());
        assertEquals(3, persisted.get("hunger"));
    }
}
