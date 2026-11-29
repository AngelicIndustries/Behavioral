package industries.angelic.behavioral.testmob;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.passive.EntityPig;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;

/** The research primitives on the experimental pig: herding and economic fleeing. */
public final class HerdGameTests {

    public static final String PIG = "experimental.pig";

    private HerdGameTests() {}

    private static double spread(List<EntityPig> pigs) {
        double cx = 0;
        double cz = 0;
        for (EntityPig pig : pigs) {
            cx += pig.posX / pigs.size();
            cz += pig.posZ / pigs.size();
        }
        double sum = 0;
        for (EntityPig pig : pigs) {
            sum += Math.sqrt((pig.posX - cx) * (pig.posX - cx) + (pig.posZ - cz) * (pig.posZ - cz));
        }
        return sum / pigs.size();
    }

    @GameTest(timeout = 700, description = "scattered experimental pigs gather into a herd")
    public static void pigsGatherIntoAHerd(TestContext t) {
        t.replace(PIG);
        t.player("Watcher", 0, 22)
            .gameMode(WorldSettings.GameType.CREATIVE);
        List<EntityPig> pigs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            double angle = Math.PI * 2 * i / 10;
            pigs.add(t.spawn(EntityPig::new, Math.cos(angle) * 9, Math.sin(angle) * 9));
        }
        double[] start = new double[1];
        t.sequence()
            .then(() -> start[0] = spread(pigs))
            .waitTicks(600)
            .then(() -> {
                double end = spread(pigs);
                Behavioral.LOG.info(
                    "[gametest] herd spread {} to {} blocks",
                    String.format("%.1f", start[0]),
                    String.format("%.1f", end));
                t.check(
                    end < start[0] * 0.6,
                    String.format("the herd stayed apart: %.1f to %.1f blocks", start[0], end));
            })
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "a player heading straight at a pig spooks it from farther than one walking past")
    public static void directApproachesSpookFromFarther(TestContext t) {
        t.replace(PIG);
        EntityPig direct = t.spawn(EntityPig::new, -18, -14);
        EntityPig passing = t.spawn(EntityPig::new, -18, 14);
        TestPlayer straight = t.player("Straight", 8, -14);
        TestPlayer past = t.player("Past", 8, 21);
        double[] spooked = { 0, 0 };
        t.always("watching", () -> {
            if (spooked[0] == 0 && t.remembers(direct, "threat")) {
                spooked[0] = straight.distanceTo(direct);
            }
            if (spooked[1] == 0 && t.remembers(passing, "threat")) {
                spooked[1] = past.distanceTo(passing);
            }
            return true;
        });
        t.sequence()
            .then(() -> {
                t.turnOff(direct, "walk");
                t.turnOff(direct, "herd");
                t.turnOff(passing, "walk");
                t.turnOff(passing, "herd");
                straight.walkTo(t.x(-18), t.z(-14));
                past.walkTo(t.x(-24), t.z(21));
            })
            .waitUntil("the straight approach spooks its pig", () -> spooked[0] > 0, 250)
            .waitTicks(60)
            .then(() -> Behavioral.LOG.info("[gametest] spooked at {} straight, {} passing", spooked[0], spooked[1]))
            .then(
                () -> t.check(
                    spooked[0] > spooked[1] + 2,
                    String.format("straight %.1f blocks, past %.1f blocks", spooked[0], spooked[1])))
            .succeed();
    }
}
