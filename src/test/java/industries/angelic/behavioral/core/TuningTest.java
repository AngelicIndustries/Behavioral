package industries.angelic.behavioral.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import industries.angelic.behavioral.core.decide.Activity;
import industries.angelic.behavioral.core.tune.Param;
import industries.angelic.behavioral.core.tune.Relation;
import industries.angelic.behavioral.core.tune.Tuning;

public class TuningTest {

    @Test
    public void valuesAreTakenAndProblemsReportedNotIgnored() {
        Tuning tuning = Tuning.of("test", "deer" + System.nanoTime());
        Param speed = tuning.number("flee.speed", 1.6, 0.5, 3, "x speed");
        Param cooldown = tuning.integer("kick.cooldown", 40, 0, 200, "ticks");
        Map<String, Object> values = new HashMap<>();
        values.put("flee.speed", 2.5);
        values.put("kick.cooldown", 500);
        values.put("flee.sped", 2.0);
        values.put("kick.cooldownn", "soon");
        List<String> problems = tuning.apply(values);
        assertEquals(2.5, speed.get(), 1e-9);
        assertEquals("out of range keeps the default", 40, cooldown.getInt());
        assertEquals(3, problems.size());
        assertTrue(
            problems.stream()
                .anyMatch(p -> p.contains("outside")));
        assertTrue(
            problems.stream()
                .anyMatch(p -> p.contains("unknown parameter flee.sped")));
    }

    @Test
    public void wholeNumbersStayWhole() {
        Tuning tuning = Tuning.of("test", "elk" + System.nanoTime());
        Param cooldown = tuning.integer("cooldown", 40, 0, 200, "ticks");
        Map<String, Object> values = new HashMap<>();
        values.put("cooldown", 12.5);
        assertEquals(
            1,
            tuning.apply(values)
                .size());
        assertEquals(40, cooldown.getInt());
    }

    @Test
    public void applyingStartsFromTheDefaults() {
        Tuning tuning = Tuning.of("test", "moose" + System.nanoTime());
        Param speed = tuning.number("speed", 1, 0, 5, "x");
        Map<String, Object> values = new HashMap<>();
        values.put("speed", 3);
        tuning.apply(values);
        assertEquals(3, speed.get(), 1e-9);
        tuning.apply(new HashMap<>());
        assertEquals("a value removed from the file goes back to its default", 1, speed.get(), 1e-9);
    }

    @Test
    public void activitiesReadTheirParametersLive() {
        Tuning tuning = Tuning.of("test", "yak" + System.nanoTime());
        Param inertia = tuning.number("graze.inertia", 0.3, 0, 1, "score");
        Param cooldown = tuning.integer("graze.cooldown", 40, 0, 200, "ticks");
        Activity<TestBody> graze = Activity.<TestBody>named("graze")
            .inertia(inertia)
            .cooldown(cooldown)
            .run(new Probe.Probes().action("eat"));
        assertEquals(0.3f, graze.inertia(), 1e-6f);
        Map<String, Object> values = new HashMap<>();
        values.put("graze.inertia", 0.8);
        values.put("graze.cooldown", 10);
        tuning.apply(values);
        assertEquals(0.8f, graze.inertia(), 1e-6f);
        assertEquals(10, graze.cooldown());
    }

    @Test
    public void relationsAreReplacedAddedToAndTakenFrom() {
        Tuning tuning = Tuning.of("test", "shark" + System.nanoTime());
        Relation hunts = tuning.relation("hunts", "player", "Villager");
        Relation flees = tuning.relation("flees", "#boss");
        Map<String, Object> values = new HashMap<>();
        values.put("hunts+", Arrays.asList("#water", "player"));
        values.put("hunts-", Arrays.asList("Villager"));
        values.put("flees", Arrays.asList("Wolf"));
        values.put("hunts", "player");
        List<String> problems = tuning.apply(values);
        assertEquals("a list replaces, then + and - change it", Arrays.asList("player", "#water"), hunts.entries());
        assertEquals(Arrays.asList("Wolf"), flees.entries());
        assertEquals(1, problems.size());
        assertTrue(
            problems.get(0)
                .contains("must be a list"));
        tuning.reset();
        assertEquals(Arrays.asList("player", "Villager"), hunts.entries());
    }

    @Test
    public void anEntryAfterABangLeavesOut() {
        Tuning tuning = Tuning.of("test", "eel" + System.nanoTime());
        Relation hunts = tuning.relation("hunts", "#animal", "!Cow");
        assertTrue(hunts.matches(selector -> selector.equals("#animal")));
        assertTrue(!hunts.matches(selector -> selector.equals("#animal") || selector.equals("Cow")));
        assertTrue(!hunts.matches(selector -> false));
    }
}
