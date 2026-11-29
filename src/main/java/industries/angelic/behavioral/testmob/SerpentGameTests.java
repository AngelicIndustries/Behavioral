package industries.angelic.behavioral.testmob;

import net.minecraft.entity.boss.EntityDragonPart;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;

/** The multipart body on the test serpent. */
public final class SerpentGameTests {

    private SerpentGameTests() {}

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
