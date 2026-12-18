package industries.angelic.behavioral.testmob;

import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.init.Blocks;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.entity.body.Tail;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;

/** The multipart body on the test serpent. */
public final class SerpentGameTests {

    private SerpentGameTests() {}

    @GameTest(description = "a tail rooted close to a bank curls along it even on placement and after a jump")
    public static void tailByAWall(TestContext t) {
        EntityTestSerpent mob = t.spawn(EntityTestSerpent::new, 0, 0);
        mob.rotationYaw = 0;
        t.fill(-20, 0, -1, 20, 9, -1, Blocks.stone);
        Tail tail = new Tail(0, 0, 5, new double[] { 2.4, 1.9, 1.6 }, 35);
        double bank = t.z(0) - .5;
        for (double dx : new double[] { 0, 0, 12, 12 }) {
            tail.update(mob, t.x(dx), t.y(5), bank + .25);
            for (int i = 1; i <= tail.segments(); i++) {
                t.check(tail.z(i, 1) >= bank, "joint " + i + " went through the bank");
                t.check(tail.z(i, 0) >= bank, "interpolation starts behind the bank");
                t.check(Math.abs(tail.x(i, 0) - tail.x(i, 1)) < 1, "interpolated across a jump");
            }
        }
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 300, description = "a serpent's segments trail it at their spacing")
    public static void segmentsTrailTheHead(TestContext t) {
        EntityTestSerpent serpent = t.spawn(EntityTestSerpent::new, 0, 0);
        t.player("Watcher", 0, 18)
            .gameMode(WorldSettings.GameType.CREATIVE);
        t.always("spacing", () -> {
            EntityDragonPart[] parts = serpent.body()
                .parts();
            for (int i = 1; i < parts.length; i++) {
                double d = parts[i].getDistanceToEntity(parts[i - 1]);
                if (Math.abs(d - 0.8) > 0.05) {
                    return false;
                }
            }
            return true;
        });
        double[] start = new double[3];
        t.sequence()
            .then(() -> {
                start[0] = serpent.posX;
                start[2] = serpent.posZ;
            })
            .waitTicks(200)
            .then(() -> {
                double moved = Math.hypot(serpent.posX - start[0], serpent.posZ - start[2]);
                t.check(moved > 3, "the serpent hardly moved: " + moved);
            })
            .succeed();
    }

    @GameTest(timeout = 100, description = "hitting a serpent's tail hurts the serpent, for half damage")
    public static void tailHitsHurtTheSerpent(TestContext t) {
        EntityTestSerpent serpent = t.spawn(EntityTestSerpent::new, 0, 0);
        TestPlayer player = t.player("Hunter", 0, 4);
        float[] before = new float[1];
        t.sequence()
            .waitTicks(5)
            .then(() -> {
                serpent.setNoAI(true);
                EntityDragonPart tail = serpent.body()
                    .parts()[7];
                boolean found = false;
                for (Object o : t.world()
                    .getEntitiesWithinAABBExcludingEntity(null, tail.boundingBox.expand(0.1, 0.1, 0.1))) {
                    found |= o == tail;
                }
                t.check(found, "the world doesn't find the tail");
                before[0] = serpent.getHealth();
                player.attack(tail);
            })
            .waitTicks(2)
            .then(() -> {
                float lost = before[0] - serpent.getHealth();
                // A bare hand does 1; the tail takes half.
                t.check(Math.abs(lost - 0.5f) < 1e-3, "the serpent lost " + lost);
            })
            .succeed();
    }
}
