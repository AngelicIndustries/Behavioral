package industries.angelic.behavioral.testmob;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.passive.EntityPig;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;

/** The research primitives on the experimental pig: herding and economic fleeing. */
public final class HerdGameTests {

    private HerdGameTests() {}

    /** A pig driven by the experimental behaviour; vanilla pigs have a port of their own. */
    private static EntityPig pig(TestContext t, double dx, double dz) {
        EntityPig pig = t.spawn(EntityPig::new, dx, dz);
        Hosts.drive(pig, HerdPigBehavior.BEHAVIOR);
        return pig;
    }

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

    /**
     * The median distance from a pig to its nearest neighbour. The median, because these pigs sometimes walk off on
     * their own by design, and one straggler shouldn't decide whether the rest herded.
     */
    private static double nearestNeighbour(List<EntityPig> pigs) {
        List<Double> distances = new ArrayList<>();
        for (EntityPig pig : pigs) {
            double nearest = Double.MAX_VALUE;
            for (EntityPig other : pigs) {
                if (other != pig) {
                    nearest = Math.min(nearest, pig.getDistanceToEntity(other));
                }
            }
            distances.add(nearest);
        }
        java.util.Collections.sort(distances);
        int middle = distances.size() / 2;
        return distances.size() % 2 == 1 ? distances.get(middle)
            : (distances.get(middle - 1) + distances.get(middle)) / 2;
    }

    @GameTest(timeout = 700, description = "scattered experimental pigs gather into a herd")
    public static void pigsGatherIntoAHerd(TestContext t) {
        t.player("Watcher", 0, 22)
            .gameMode(WorldSettings.GameType.CREATIVE);
        List<EntityPig> pigs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            double angle = Math.PI * 2 * i / 10;
            pigs.add(pig(t, Math.cos(angle) * 9, Math.sin(angle) * 9));
        }
        double[] start = new double[2];
        t.sequence()
            .then(() -> {
                start[0] = spread(pigs);
                start[1] = nearestNeighbour(pigs);
            })
            .waitTicks(600)
            .then(() -> {
                double end = spread(pigs);
                double neighbour = nearestNeighbour(pigs);
                String report = String.format(
                    "herd spread %.1f to %.1f blocks, median nearest neighbour %.1f to %.1f blocks",
                    start[0],
                    end,
                    start[1],
                    neighbour);
                Behavioral.LOG.info("[gametest] {}", report);
                // Couzin's zones keep neighbours together but may leave two herds rather than one, so the check is
                // on neighbours, not on the spread around the centre.
                t.check(neighbour < start[1] * 0.5, report);
            })
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "a player heading straight at a pig spooks it from farther than one walking past")
    public static void directApproachesSpookFromFarther(TestContext t) {
        EntityPig direct = pig(t, -18, -14);
        EntityPig passing = pig(t, -18, 14);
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
