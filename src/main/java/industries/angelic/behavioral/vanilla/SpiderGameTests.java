package industries.angelic.behavioral.vanilla;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.init.Blocks;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.Parity;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;

/** The spider port against vanilla spiders, in roofed lanes so they are dark enough to hunt. */
public final class SpiderGameTests {

    private SpiderGameTests() {}

    private static int[] darkLanes(TestContext t, int count, int halfLength) {
        int[] lanes = t.lanes(count, halfLength);
        int edge = 3 * count;
        t.fill(-halfLength - 1, 3, -edge, halfLength + 1, 3, edge, Blocks.stonebrick);
        return lanes;
    }

    @GameTest(timeout = 400, description = "a replaced spider hunts in the dark and bites")
    public static void huntsInTheDark(TestContext t) {
        t.replace(VanillaReplacements.SPIDER);
        int[] lanes = darkLanes(t, 1, 10);
        EntitySpider spider = t.spawn(EntitySpider::new, -7, lanes[0]);
        TestPlayer player = t.player("Victim", 7, lanes[0])
            .undying();
        t.always(
            "no foreign writes",
            () -> t.brain(spider)
                .foreignWrites() == 0);
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(spider), "the spider isn't replaced"))
            .waitUntil("the player is bitten", player::wasHurt, 380)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a replaced spider leaves players alone in daylight")
    public static void ignoresPlayersInDaylight(TestContext t) {
        t.replace(VanillaReplacements.SPIDER);
        t.spawn(EntitySpider::new, -6, 0);
        TestPlayer player = t.player("Bystander", 6, 0);
        t.sequence()
            .waitTicks(250)
            .then(() -> t.check(!player.wasHurt(), "the spider attacked in daylight"))
            .succeed();
    }

    @GameTest(
        timeout = 700,
        description = "replaced and vanilla spiders take as long to reach a player and hit as often")
    public static void chaseMatchesVanilla(TestContext t) {
        t.replace(VanillaReplacements.SPIDER);
        int[] lanes = darkLanes(t, 6, 10);
        List<TestPlayer> players = new ArrayList<>();
        boolean[] vanilla = new boolean[lanes.length];
        for (int i = 0; i < lanes.length; i++) {
            vanilla[i] = i % 2 == 0;
            if (vanilla[i]) {
                t.spawnVanilla(EntitySpider::new, -7, lanes[i]);
            } else {
                t.spawn(EntitySpider::new, -7, lanes[i]);
            }
            players.add(
                t.player("Lane" + i, 7, lanes[i])
                    .undying());
        }
        Parity reach = t.parity("ticks to first hit");
        Parity hits = t.parity("hits in the 200 ticks after");
        Parity attempts = t.parity("attack attempts in the 200 ticks after");
        int[] attemptsAtFirstHit = new int[lanes.length];
        int[] hitsBefore = new int[lanes.length];
        t.always("measuring", () -> {
            for (int i = 0; i < lanes.length; i++) {
                if (!players.get(i)
                    .wasHurt()) {
                    attemptsAtFirstHit[i] = players.get(i)
                        .attacks();
                }
            }
            return true;
        });
        t.sequence()
            .waitUntil(
                "every player is hit",
                () -> players.stream()
                    .allMatch(TestPlayer::wasHurt),
                450)
            // Counted from here, so a lane hit early doesn't gather hits while the slowest catches up.
            .then(() -> {
                for (int i = 0; i < lanes.length; i++) {
                    hitsBefore[i] = players.get(i)
                        .hits();
                }
            })
            .waitTicks(200)
            .then(() -> {
                for (int i = 0; i < lanes.length; i++) {
                    TestPlayer player = players.get(i);
                    if (vanilla[i]) {
                        reach.vanilla(player.firstHitTick());
                        hits.vanilla(player.hits() - hitsBefore[i]);
                        attempts.vanilla(player.attacks() - attemptsAtFirstHit[i]);
                    } else {
                        reach.port(player.firstHitTick());
                        hits.port(player.hits() - hitsBefore[i]);
                        attempts.port(player.attacks() - attemptsAtFirstHit[i]);
                    }
                }
                attempts.report();
                reach.check(20, 0.25);
                hits.check(2, 0.25);
            })
            .succeed();
    }
}
