package industries.angelic.behavioral.vanilla;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Blocks;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.Parity;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;

/** The zombie port against vanilla zombies in the same scenarios, and on its own. */
public final class ZombieGameTests {

    private ZombieGameTests() {}

    @GameTest(timeout = 400, description = "a replaced zombie chases and hits a player 20 blocks away")
    public static void chasesAndHitsAPlayer(TestContext t) {
        t.replace(VanillaReplacements.ZOMBIE);
        EntityZombie zombie = t.spawn(EntityZombie::new, -10, 0);
        TestPlayer player = t.player("Victim", 10, 0)
            .undying();
        t.always(
            "no foreign writes",
            () -> t.brain(zombie)
                .foreignWrites() == 0);
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(zombie), "the zombie isn't replaced"))
            .waitUntil("the player is hit", player::wasHurt, 380)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a goal another mod gives zombies runs in the port: here, avoiding golems")
    public static void injectedGoalsRun(TestContext t) {
        t.replace(VanillaReplacements.ZOMBIE);
        t.replace(VanillaReplacements.IRON_GOLEM);
        net.minecraft.entity.monster.EntityIronGolem golem = t
            .spawn(net.minecraft.entity.monster.EntityIronGolem::new, 0, 0);
        Hosts.setNoAI(golem, true);
        EntityZombie zombie = t.spawn(EntityZombie::new, 4, 0);
        zombie.setCurrentItemOrArmor(4, new net.minecraft.item.ItemStack(net.minecraft.init.Items.diamond_helmet));
        // Keep vanilla's random refuge choices reproducible across mod lists and test order.
        zombie.getRNG()
            .setSeed(0L);
        // What a mod would add when the zombie joins the world.
        zombie.tasks.addTask(
            1,
            new net.minecraft.entity.ai.EntityAIAvoidEntity(
                zombie,
                net.minecraft.entity.monster.EntityIronGolem.class,
                10.0F,
                1.0D,
                1.2D));
        boolean[] ran = { false };
        t.always("watching", () -> {
            if (Hosts.isReplaced(zombie)) {
                for (String leaf : t.brain(zombie)
                    .agent()
                    .runningLeaves()) {
                    ran[0] |= leaf.contains("injected.avoidentity");
                }
            }
            return true;
        });
        t.sequence()
            // Vanilla's avoid goal plans to random heights and gives up on most tries, so it gets away slowly.
            .waitUntil("the zombie moves away from the golem", () -> zombie.getDistanceToEntity(golem) > 6, 280)
            .then(() -> t.check(ran[0], "the injected goal never ran"))
            .then(
                () -> t.check(
                    t.brain(zombie)
                        .foreignWrites() == 0,
                    "foreign writes"))
            .succeed();
    }

    @GameTest(timeout = 100, description = "turning the replacement on switches a running vanilla zombie over")
    public static void switchesOverWhenTurnedOn(TestContext t) {
        EntityZombie zombie = t.spawn(EntityZombie::new, 0, 0);
        t.sequence()
            .waitTicks(5)
            .then(() -> t.check(!Hosts.isReplaced(zombie), "replaced while the replacement was off"))
            .then(() -> {
                t.replace(VanillaReplacements.ZOMBIE);
                Hosts.reresolve(EntityZombie.class);
            })
            .waitTicks(2)
            .then(() -> t.check(Hosts.isReplaced(zombie), "still vanilla after turning the replacement on"))
            .then(
                () -> t.check(
                    t.brain(zombie)
                        .agent()
                        .currentTick() > 0,
                    "the new brain didn't run"))
            .succeed();
    }

    @GameTest(timeout = 500, description = "a replaced zombie walks around a wall to reach a player behind it")
    public static void goesAroundAWall(TestContext t) {
        t.replace(VanillaReplacements.ZOMBIE);
        t.fill(0, 0, -8, 0, 2, 8, Blocks.stonebrick);
        EntityZombie zombie = t.spawn(EntityZombie::new, -6, 0);
        TestPlayer player = t.player("Victim", 6, 0)
            .undying();
        t.sequence()
            // The wall hides the player, so tell the zombie who to go for, as being hurt would.
            .then(() -> zombie.setAttackTarget(player.entity()))
            .waitUntil("the player is hit", player::wasHurt, 480)
            .succeed();
    }

    @GameTest(
        timeout = 700,
        description = "replaced and vanilla zombies take as long to reach a player and hit as often")
    public static void chaseMatchesVanilla(TestContext t) {
        t.replace(VanillaReplacements.ZOMBIE);
        int[] lanes = t.lanes(6, 20);
        List<TestPlayer> players = new ArrayList<>();
        List<EntityZombie> zombies = new ArrayList<>();
        boolean[] vanilla = new boolean[lanes.length];
        for (int i = 0; i < lanes.length; i++) {
            vanilla[i] = i % 2 == 0;
            if (vanilla[i]) {
                zombies.add(t.spawnVanilla(EntityZombie::new, -18, lanes[i]));
            } else {
                zombies.add(t.spawn(EntityZombie::new, -18, lanes[i]));
            }
            players.add(
                t.player("Lane" + i, 18, lanes[i])
                    .undying());
        }
        Parity reach = t.parity("ticks to first hit");
        Parity hits = t.parity("hits in the 200 ticks after");
        Parity inReach = t.parity("ticks within reach after the first hit");
        Parity distance = t.parity("mean distance after the first hit");
        Parity attacking = t.parity("ticks with the attack goal running after the first hit");
        Parity attempts = t.parity("attack attempts in the 200 ticks after");
        int[] attemptsAtFirstHit = new int[lanes.length];
        int[] reachTicks = new int[lanes.length];
        double[] distanceSum = new double[lanes.length];
        int[] samples = new int[lanes.length];
        int[] attackTicks = new int[lanes.length];
        int[] hitsBefore = new int[lanes.length];
        t.always("measuring", () -> {
            for (int i = 0; i < lanes.length; i++) {
                TestPlayer player = players.get(i);
                EntityZombie zombie = zombies.get(i);
                if (!player.wasHurt()) {
                    attemptsAtFirstHit[i] = player.attacks();
                    continue;
                }
                double d = zombie
                    .getDistanceSq(player.entity().posX, player.entity().boundingBox.minY, player.entity().posZ);
                if (d <= zombie.width * 2.0F * zombie.width * 2.0F + player.entity().width) {
                    reachTicks[i]++;
                }
                distanceSum[i] += Math.sqrt(d);
                samples[i]++;
                if (vanilla[i] ? VanillaProbe.isRunning(zombie, "EntityAIAttackOnCollide")
                    : t.brain(zombie)
                        .agent()
                        .runningLeaves()
                        .stream()
                        .anyMatch(leaf -> leaf.endsWith("/attackPlayer"))) {
                    attackTicks[i]++;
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
                    double meanDistance = distanceSum[i] / Math.max(1, samples[i]);
                    if (vanilla[i]) {
                        reach.vanilla(player.firstHitTick());
                        hits.vanilla(player.hits() - hitsBefore[i]);
                        inReach.vanilla(reachTicks[i]);
                        distance.vanilla(meanDistance);
                        attacking.vanilla(attackTicks[i]);
                        attempts.vanilla(player.attacks() - attemptsAtFirstHit[i]);
                    } else {
                        reach.port(player.firstHitTick());
                        hits.port(player.hits() - hitsBefore[i]);
                        inReach.port(reachTicks[i]);
                        distance.port(meanDistance);
                        attacking.port(attackTicks[i]);
                        attempts.port(player.attacks() - attemptsAtFirstHit[i]);
                    }
                }
                inReach.report();
                distance.report();
                attacking.report();
                attempts.report();
                reach.check(20, 0.2);
                hits.check(2, 0.25);
            })
            .succeed();
    }

    @GameTest(timeout = 1300, description = "replaced and vanilla zombies wander about as far")
    public static void wanderingMatchesVanilla(TestContext t) {
        t.replace(VanillaReplacements.ZOMBIE);
        // A creative player keeps the zombies from going idle but isn't a target.
        t.player("Watcher", 0, 0)
            .gameMode(WorldSettings.GameType.CREATIVE);
        List<EntityZombie> vanilla = new ArrayList<>();
        List<EntityZombie> port = new ArrayList<>();
        double[] walked = new double[16];
        double[][] last = new double[16][];
        List<EntityZombie> all = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            double angle = Math.PI * 2 * i / 16;
            double x = Math.cos(angle) * 14;
            double z = Math.sin(angle) * 14;
            EntityZombie zombie = i % 2 == 0 ? t.spawnVanilla(EntityZombie::new, x, z)
                : t.spawn(EntityZombie::new, x, z);
            (i % 2 == 0 ? vanilla : port).add(zombie);
            all.add(zombie);
        }
        t.always("tracking", () -> {
            for (int i = 0; i < all.size(); i++) {
                EntityZombie zombie = all.get(i);
                if (last[i] != null) {
                    double dx = zombie.posX - last[i][0];
                    double dz = zombie.posZ - last[i][1];
                    walked[i] += Math.sqrt(dx * dx + dz * dz);
                }
                last[i] = new double[] { zombie.posX, zombie.posZ };
            }
            return true;
        });
        Parity distance = t.parity("blocks walked in 60 s");
        t.sequence()
            .waitTicks(1200)
            .then(() -> {
                for (int i = 0; i < all.size(); i++) {
                    if (i % 2 == 0) {
                        distance.vanilla(walked[i]);
                    } else {
                        distance.port(walked[i]);
                    }
                }
                distance.check(4, 0.5);
            })
            .succeed();
    }
}
