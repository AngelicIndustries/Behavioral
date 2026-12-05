package industries.angelic.behavioral.entity;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.util.DamageSource;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.vanilla.VanillaReplacements;

public final class DetailGameTests {

    private static long thoughts(TestContext t, EntityCow cow) {
        return t.brain(cow)
            .agent()
            .currentTick();
    }

    private static EntityCow cow(TestContext t) {
        t.levelsOfDetail();
        t.replace(VanillaReplacements.COW);
        return t.spawn(EntityCow::new, 0, 0);
    }

    @GameTest(
        timeout = 400,
        description = "a brain thinks every tick near a player, every fourth tick 70 blocks off and once a second 150 off")
    public static void farBrainsThinkLess(TestContext t) {
        EntityCow cow = cow(t);
        TestPlayer player = t.player("Watcher", 5, 0);
        long[] mark = new long[1];
        t.sequence()
            .waitTicks(30)
            .then(() -> mark[0] = thoughts(t, cow))
            .waitTicks(40)
            .then(() -> {
                long n = thoughts(t, cow) - mark[0];
                t.check(n >= 38, "5 blocks off, it thought " + n + " times in 40 ticks");
                player.entity()
                    .setPositionAndUpdate(t.x(70), t.y(0), t.z(0));
            })
            // Past the next distance check, which comes once a second.
            .waitTicks(30)
            .then(() -> mark[0] = thoughts(t, cow))
            .waitTicks(40)
            .then(() -> {
                long n = thoughts(t, cow) - mark[0];
                t.check(n >= 8 && n <= 12, "70 blocks off, it thought " + n + " times in 40 ticks, not about 10");
                player.entity()
                    .setPositionAndUpdate(t.x(150), t.y(0), t.z(0));
            })
            .waitTicks(30)
            .then(() -> mark[0] = thoughts(t, cow))
            .waitTicks(60)
            .then(() -> {
                long n = thoughts(t, cow) - mark[0];
                t.check(n >= 2 && n <= 4, "150 blocks off, it thought " + n + " times in 60 ticks, not about 3");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a far brain thinks every tick while it is hurt")
    public static void hurtBrainsThinkEveryTick(TestContext t) {
        EntityCow cow = cow(t);
        t.player("Watcher", 70, 0);
        long[] mark = new long[1];
        t.sequence()
            .waitTicks(30)
            .then(() -> {
                cow.attackEntityFrom(DamageSource.generic, 1);
                mark[0] = thoughts(t, cow);
            })
            .waitTicks(8)
            .then(() -> {
                long n = thoughts(t, cow) - mark[0];
                t.check(n >= 7, "hurt, it thought " + n + " times in 8 ticks");
            })
            .succeed();
    }

    @GameTest(timeout = 200, description = "a dormant brain's mob doesn't walk on blind between its thoughts")
    public static void dormantMobsStandStill(TestContext t) {
        EntityCow cow = cow(t);
        t.player("Watcher", 150, 0);
        t.sequence()
            .waitTicks(30)
            .then(
                () -> t.check(
                    t.brain(cow)
                        .detail() == Detail.DORMANT,
                    "150 blocks off, it isn't dormant but " + t.brain(cow)
                        .detail()))
            // As if it had decided to walk on its last thought.
            .then(() -> cow.moveForward = 1)
            .waitUntil("it stops walking", () -> cow.moveForward == 0, 21)
            .succeed();
    }

    @GameTest(timeout = 600, description = "a far brain's mob moves only as its motor drives it, between thoughts too")
    public static void farBrainsHaveNoForeignWrites(TestContext t) {
        EntityCow cow = cow(t);
        t.player("Watcher", 60, 0);
        t.always(
            "nothing but its motor turns or moves it",
            () -> t.brain(cow)
                .foreignWrites() == 0);
        t.always(
            "its brain runs",
            () -> !t.brain(cow)
                .hasFailed());
        t.sequence()
            .waitTicks(500)
            .succeed();
    }

    /** The server's mean tick time over its last 100 ticks, in milliseconds. */
    private static double meanTickMillis() {
        long[] times = net.minecraft.server.MinecraftServer.getServer().tickTimeArray;
        long sum = 0;
        for (long time : times) sum += time;
        return sum / (double) times.length / 1e6;
    }

    @GameTest(
        timeout = 600,
        description = "a crowd of 300 far from the only player costs the server less with levels of detail on")
    public static void farCrowdsCostLess(TestContext t) {
        t.levelsOfDetail();
        t.replace(VanillaReplacements.COW);
        for (int i = 0; i < 300; i++) t.spawn(EntityCow::new, (i % 20) - 10, (i / 20) - 8);
        t.player("Watcher", 70, 0);
        double[] millis = new double[2];
        t.sequence()
            .then(() -> Detail.enabled = false)
            .waitTicks(140)
            .then(() -> millis[0] = meanTickMillis())
            .then(() -> Detail.enabled = true)
            .waitTicks(140)
            .then(() -> millis[1] = meanTickMillis())
            .then(() -> {
                industries.angelic.behavioral.Behavioral.LOG.info(
                    "[gametest] 300 cows 70 blocks from the player: {} ms a tick thinking every tick, {} ms with levels of detail",
                    String.format(java.util.Locale.ROOT, "%.2f", millis[0]),
                    String.format(java.util.Locale.ROOT, "%.2f", millis[1]));
                t.check(
                    millis[1] < millis[0],
                    "levels of detail cost more: " + millis[1] + " against " + millis[0] + " ms");
            })
            .succeed();
    }
}
