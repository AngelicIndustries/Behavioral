package industries.angelic.behavioral.testmob;

import net.minecraft.init.Blocks;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;

/** In-world tests of the test cow, run with {@code /behavioral test testcow}. */
public final class TestCowGameTests {

    private TestCowGameTests() {}

    @GameTest(timeout = 260, description = "Left alone, nothing but the brain moves the cow")
    public static void idleCowHasNoForeignWrites(TestContext t) {
        EntityTestCow cow = t.spawn(EntityTestCow::new, 0, 0);
        t.always(
            "no foreign writes",
            () -> t.brain(cow)
                .foreignWrites() == 0);
        t.sequence()
            .waitTicks(200)
            .then(
                () -> t.check(
                    !t.activity(cow)
                        .isEmpty(),
                    "the cow should be doing something"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "A hit cow headbutts once, then calms down instead of fleeing")
    public static void hitCowHeadbuttsOnceWithoutFleeing(TestContext t) {
        EntityTestCow cow = t.spawn(EntityTestCow::new, 0, 0);
        TestPlayer player = t.player("Hitter", 2.5, 0);
        t.turnOff(cow, "flee");
        t.sequence()
            .waitTicks(10)
            .then(() -> player.attack(cow))
            .waitUntil(
                "the cow headbutts",
                () -> t.activity(cow)
                    .equals("headbutt"),
                20)
            .waitUntil("the headbutt hurts the player", player::wasHurt, 80)
            .waitUntil(
                "the headbutt ends",
                () -> !t.activity(cow)
                    .equals("headbutt"),
                120)
            .then(() -> t.check(!t.remembers(cow, "attacker"), "the headbutt should consume the attacker"))
            .waitTicks(60)
            .then(
                () -> t.check(
                    !t.activity(cow)
                        .equals("headbutt"),
                    "one hit should get one headbutt"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "A second hit right after a headbutt gets a second one")
    public static void secondHitStartsSecondHeadbutt(TestContext t) {
        EntityTestCow cow = t.spawn(EntityTestCow::new, 0, 0);
        TestPlayer player = t.player("Hitter", 2.5, 0);
        t.turnOff(cow, "flee");
        t.sequence()
            .waitTicks(10)
            .then(() -> player.attack(cow))
            .waitUntil(
                "the first headbutt",
                () -> t.activity(cow)
                    .equals("headbutt"),
                20)
            .waitUntil(
                "the first headbutt ends",
                () -> !t.activity(cow)
                    .equals("headbutt"),
                120)
            .then(() -> player.attack(cow))
            .waitUntil(
                "a second headbutt",
                () -> t.activity(cow)
                    .equals("headbutt"),
                80)
            .succeed();
    }

    @GameTest(timeout = 300, description = "A hit cow that may flee headbutts first, then flees")
    public static void hitCowHeadbuttsThenFlees(TestContext t) {
        EntityTestCow cow = t.spawn(EntityTestCow::new, 0, 0);
        TestPlayer player = t.player("Hitter", 2.5, 0);
        t.sequence()
            .waitTicks(10)
            .then(() -> player.attack(cow))
            .waitUntil(
                "the cow headbutts",
                () -> t.activity(cow)
                    .equals("headbutt"),
                20)
            .waitUntil("the headbutt hurts the player", player::wasHurt, 80)
            .waitUntil(
                "the cow flees after the headbutt",
                () -> t.activity(cow)
                    .equals("flee"),
                160)
            .succeed();
    }

    @GameTest(timeout = 300, description = "An unanswered hit is forgotten after ten seconds")
    public static void unansweredHitIsForgotten(TestContext t) {
        EntityTestCow cow = t.spawn(EntityTestCow::new, 0, 0);
        TestPlayer player = t.player("Hitter", 2.5, 0);
        t.turnOff(cow, "headbutt");
        t.turnOff(cow, "flee");
        t.sequence()
            .waitTicks(10)
            .then(() -> player.attack(cow))
            .waitUntil("the cow remembers the hit", () -> t.remembers(cow, "attacker"), 5)
            .waitTicks(190)
            .then(() -> t.check(t.remembers(cow, "attacker"), "the hit should be remembered for ten seconds"))
            .waitUntil("the hit is forgotten", () -> !t.remembers(cow, "attacker"), 20)
            .succeed();
    }

    @GameTest(timeout = 360, description = "The cow flees from a player who comes close, then calms down")
    public static void cowFleesFromAnApproachingPlayer(TestContext t) {
        EntityTestCow cow = t.spawn(EntityTestCow::new, 0, 0);
        TestPlayer player = t.player("Walker", 10, 0);
        t.sequence()
            .waitTicks(20)
            .then(
                () -> t.check(
                    !t.activity(cow)
                        .equals("flee"),
                    "a player 10 blocks away is no threat"))
            .then(() -> player.walkTo(cow))
            .waitUntil(
                "the cow flees",
                () -> t.activity(cow)
                    .equals("flee"),
                100)
            .then(player::stop)
            .waitUntil(
                "the cow calms down",
                () -> !t.activity(cow)
                    .equals("flee"),
                200)
            .then(() -> t.check(player.distanceTo(cow) > 12, "it should only calm down beyond 12 blocks"))
            .succeed();
    }

    @GameTest(timeout = 400, description = "A cow in deep water swims to the shore by reflex")
    public static void cowSwimsOutOfWater(TestContext t) {
        t.fill(-4, -2, -4, 4, -1, 4, Blocks.water);
        EntityTestCow cow = t.spawn(EntityTestCow::new, 0, 0);
        t.sequence()
            .waitUntil(
                "the reflex starts",
                () -> t.activity(cow)
                    .equals("leaveLiquid"),
                40)
            .waitUntil(
                "the cow is back on land",
                () -> !t.activity(cow)
                    .equals("leaveLiquid") && cow.onGround && !cow.isInWater(),
                300)
            .succeed();
    }
}
