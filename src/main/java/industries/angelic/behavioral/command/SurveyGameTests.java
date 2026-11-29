package industries.angelic.behavioral.command;

import java.io.File;
import java.util.List;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;

/** The porting survey, checked on vanilla's mobs, whose answers are known. */
public final class SurveyGameTests {

    private SurveyGameTests() {}

    private static Survey.Row row(List<Survey.Row> rows, String name) {
        for (Survey.Row row : rows) {
            if (row.name.equals(name)) {
                return row;
            }
        }
        throw new AssertionError("no row for " + name);
    }

    @GameTest(timeout = 20, description = "the porting survey tells vanilla's mobs apart correctly")
    public static void surveySortsVanillaMobs(TestContext t) {
        t.sequence()
            .then(() -> {
                File out = new File(
                    t.world()
                        .getSaveHandler()
                        .getWorldDirectory(),
                    "behavioral-survey-test.csv");
                List<Survey.Row> rows;
                try {
                    rows = Survey.run(t.world(), out);
                } catch (java.io.IOException e) {
                    throw new RuntimeException(e);
                }
                Behavioral.LOG.info("[gametest] survey: {}", Survey.summary(rows));
                Survey.Row dragon = row(rows, "EnderDragon");
                t.check(dragon.ownUpdate && dragon.parts > 0, "the dragon's own update and parts weren't found");
                Survey.Row zombie = row(rows, "Zombie");
                t.check("ported".equals(zombie.route), "the zombie isn't shown as ported: " + zombie.route);
                t.check(
                    "new".equals(zombie.ai) && zombie.goals.contains(":EntityAIWander"),
                    "zombie goals: " + zombie.goals);
                Survey.Row bat = row(rows, "Bat");
                t.check(bat.overrides.contains("updateAITasks"), "the bat's own AI tick wasn't found");
                Survey.Row spider = row(rows, "Spider");
                t.check("old".equals(spider.ai), "the spider isn't old AI");
                Survey.Row giant = row(rows, "Giant");
                t.check(!giant.route.equals("ported"), "the giant has no port, but: " + giant.route);
                t.check(out.length() > 0, "nothing written");
                out.delete();
            })
            .succeed();
    }
}
