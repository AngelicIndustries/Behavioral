package industries.angelic.behavioral.compat.nimble;

import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.init.Blocks;

import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.entity.Detail;
import industries.angelic.behavioral.gametest.CrowdCost;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;

/** Nimble Spiders' spiders on their brain, run with {@code -PwithNimble}. */
public final class ClimbingSpiderGameTests {

    private ClimbingSpiderGameTests() {}

    private static void night(TestContext t) {
        long time = t.world()
            .getWorldTime();
        t.world()
            .setWorldTime(18000);
        t.onEnd(
            () -> t.world()
                .setWorldTime(time));
    }

    /** A player on a tower of {@code height} blocks. */
    private static TestPlayer onTower(TestContext t, int height) {
        t.fill(3, 0, -1, 5, height - 1, 1, Blocks.stone);
        TestPlayer player = t.player("Perched", 4, 0)
            .undying();
        player.entity()
            .setPosition(t.x(4), t.y(height), t.z(0));
        return player;
    }

    private static void bites(TestContext t, EntitySpider spider, TestPlayer player, double height) {
        double[] top = new double[1];
        t.always("no foreign writes", () -> {
            top[0] = Math.max(top[0], spider.posY - t.y(0));
            Brain<?> brain = t.brain(spider);
            return brain != null && brain.foreignWrites() == 0;
        });
        t.sequence()
            .waitUntil("the player is bitten", player::wasHurt, 700)
            .then(() -> t.check(top[0] > height, "it only got " + top[0] + " up"))
            .succeed();
    }

    @GameTest(timeout = 800, description = "a spider climbs a tower and bites the player on it")
    public static void climbsATower(TestContext t) {
        night(t);
        TestPlayer player = onTower(t, 6);
        bites(t, t.spawn(EntitySpider::new, -5, 0), player, 4);
    }

    @GameTest(timeout = 800, description = "a cave spider climbs a tower and bites the player on it")
    public static void caveSpiderClimbsATower(TestContext t) {
        night(t);
        TestPlayer player = onTower(t, 6);
        bites(t, t.spawn(EntityCaveSpider::new, -5, 0), player, 4);
    }

    @GameTest(timeout = 800, description = "a spider still climbs while its brain thinks every fourth tick")
    public static void climbsInLessDetail(TestContext t) {
        night(t);
        t.levelsOfDetail();
        int full = Detail.fullRange, near = Detail.nearRange;
        double budget = Detail.budgetMillis;
        t.onEnd(() -> {
            Detail.fullRange = full;
            Detail.nearRange = near;
            Detail.budgetMillis = budget;
        });
        Detail.fullRange = Detail.nearRange = 0;
        Detail.budgetMillis = 1e-6;
        TestPlayer player = onTower(t, 10);
        EntitySpider spider = t.spawn(EntitySpider::new, -5, 0);
        // The tower's edge hides them from below.
        spider.setAttackTarget(player.entity());
        int[] far = new int[1];
        t.always("counting", () -> {
            if (t.brain(spider)
                .detail() == Detail.FAR) far[0]++;
            return true;
        });
        t.sequence()
            .waitUntil("the player is bitten", player::wasHurt, 700)
            .then(() -> t.check(far[0] > 20, "it thought less often for only " + far[0] + " ticks"))
            .succeed();
    }

    @GameTest(timeout = 1000, description = "a spider crosses the ceiling and drops on a player on an island")
    public static void dropsFromTheCeiling(TestContext t) {
        night(t);
        // A wall and a roof lead over the island, whose own sides hang in the air.
        t.fill(-7, 0, -3, -7, 9, 3, Blocks.stone);
        t.fill(-7, 9, -3, 4, 9, 3, Blocks.stone);
        t.fill(1, 4, -1, 3, 4, 1, Blocks.stone);
        TestPlayer player = t.player("Islander", 2, 0)
            .undying();
        player.entity()
            .setPosition(t.x(2), t.y(5), t.z(0));
        bites(t, t.spawn(EntitySpider::new, -4, 0), player, 7);
    }

    @GameTest(timeout = 300, description = "a spider leaves players alone in daylight")
    public static void ignoresPlayersInDaylight(TestContext t) {
        t.spawn(EntitySpider::new, -5, 0);
        TestPlayer player = t.player("Bystander", 5, 0);
        t.sequence()
            .waitTicks(250)
            .then(() -> t.check(!player.wasHurt(), "the spider attacked in daylight"))
            .succeed();
    }

    @GameTest(timeout = CrowdCost.TIMEOUT, description = "a hundred spiders against as many vanilla zombies")
    public static void crowdAgainstZombies(TestContext t) {
        night(t);
        CrowdCost.check(t, 100, 4, EntitySpider::new);
    }

    @GameTest(
        timeout = CrowdCost.TIMEOUT,
        description = "a hundred spiders cost no more than on Nimble Spiders' own AI")
    public static void crowdAgainstTheirOwnAi(TestContext t) {
        night(t);
        CrowdCost.check(t, 100, 1.1, i -> EntitySpider::new, i -> EntitySpider::new);
    }
}
