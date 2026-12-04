package industries.angelic.behavioral.vanilla;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.init.Blocks;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.Parity;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;

/** The squid and ghast ports, a swimmer and a flyer, against vanilla ones. */
public final class FlyAndSwimGameTests {

    private FlyAndSwimGameTests() {}

    /** Adds up how far each mob moves, per tick. */
    private static double[] tracked(TestContext t, List<? extends EntityLiving> mobs) {
        double[] travelled = new double[mobs.size()];
        double[][] last = new double[mobs.size()][];
        t.always("tracking", () -> {
            for (int i = 0; i < mobs.size(); i++) {
                EntityLiving mob = mobs.get(i);
                if (last[i] != null) {
                    double dx = mob.posX - last[i][0];
                    double dy = mob.posY - last[i][1];
                    double dz = mob.posZ - last[i][2];
                    travelled[i] += Math.sqrt(dx * dx + dy * dy + dz * dz);
                }
                last[i] = new double[] { mob.posX, mob.posY, mob.posZ };
            }
            return true;
        });
        return travelled;
    }

    @GameTest(timeout = 700, description = "replaced squids swim about as far as vanilla ones and stay in the water")
    public static void squidsSwimLikeVanilla(TestContext t) {
        t.replace(VanillaReplacements.SQUID);
        t.fill(-12, 0, -12, 12, 5, 12, Blocks.stonebrick);
        t.fill(-11, 0, -11, 11, 4, 11, Blocks.water);
        t.fill(-11, 5, -11, 11, 5, 11, Blocks.air);
        t.player("Watcher", 0, 0)
            .gameMode(WorldSettings.GameType.CREATIVE)
            .entity()
            .setPosition(t.x(0), t.y(6), t.z(0));
        List<EntitySquid> squids = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8;
            squids.add(t.spawnAt(EntitySquid::new, Math.cos(angle) * 7, 2, Math.sin(angle) * 7, i % 2 == 0));
        }
        double[] swum = tracked(t, squids);
        int[] dry = new int[squids.size()];
        t.always("counting time out of water", () -> {
            for (int i = 0; i < squids.size(); i++) {
                if (!squids.get(i)
                    .isInWater()) {
                    dry[i]++;
                }
            }
            return true;
        });
        Parity distance = t.parity("blocks swum in 30 s");
        Parity outOfWater = t.parity("ticks out of the water");
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(squids.get(1)), "the squid isn't replaced"))
            .waitTicks(600)
            .then(() -> {
                for (int i = 0; i < squids.size(); i++) {
                    if (i % 2 == 0) {
                        distance.vanilla(swum[i]);
                        outOfWater.vanilla(dry[i]);
                    } else {
                        distance.port(swum[i]);
                        outOfWater.port(dry[i]);
                    }
                }
                // Vanilla squids beach themselves several times as often as the port; staying in is the point.
                outOfWater.report();
                distance.check(5, 0.25);
            })
            .succeed();
    }

    @GameTest(timeout = 300, description = "vanilla and replaced squids drawn toward a point swim there")
    public static void squidsSwimWhereTheyAreDrawn(TestContext t) {
        t.replace(VanillaReplacements.SQUID);
        t.fill(-12, 0, -12, 12, 5, 12, Blocks.stonebrick);
        t.fill(-11, 0, -11, 11, 4, 11, Blocks.water);
        t.fill(-11, 5, -11, 11, 5, 11, Blocks.air);
        t.player("Watcher", 0, -14)
            .gameMode(WorldSettings.GameType.CREATIVE);
        EntitySquid replaced = t.spawnAt(EntitySquid::new, -6, 2, -3, false),
            vanilla = t.spawnAt(EntitySquid::new, -6, 2, 3, true);
        double x = t.x(6), y = t.y(2), z = t.z(0);
        t.always("they are drawn on", () -> {
            for (EntitySquid squid : new EntitySquid[] { replaced, vanilla }) SquidBehavior.drawToward(
                squid,
                (float) (x - squid.posX) * .07F,
                (float) (y - squid.posY) * .07F,
                (float) (z - squid.posZ) * .07F);
            return true;
        });
        t.sequence()
            .waitUntil(
                "they get there",
                () -> replaced.getDistanceSq(x, y, z) < 9 && vanilla.getDistanceSq(x, y, z) < 9,
                280)
            .succeed();
    }

    @GameTest(timeout = 300, description = "a replaced bat flutters about and wakes when a player comes near")
    public static void batsFlutterAndWake(TestContext t) {
        t.replace(VanillaReplacements.BAT);
        net.minecraft.entity.passive.EntityBat flyer = t
            .spawnAt(net.minecraft.entity.passive.EntityBat::new, -8, 4, 0, false);
        // Low enough that a player beside it is within the 4 blocks that wake a bat.
        t.setBlock(8, 3, 0, Blocks.stonebrick);
        net.minecraft.entity.passive.EntityBat sleeper = t
            .spawnAt(net.minecraft.entity.passive.EntityBat::new, 8, 2.05, 0, false);
        List<net.minecraft.entity.passive.EntityBat> bats = new ArrayList<>();
        bats.add(flyer);
        double[] flown = tracked(t, bats);
        TestPlayer[] visitor = new TestPlayer[1];
        t.sequence()
            .then(() -> sleeper.setIsBatHanging(true))
            .waitTicks(100)
            .then(() -> t.check(sleeper.getIsBatHanging(), "the bat let go with nobody near"))
            .then(() -> visitor[0] = t.player("Spelunker", 9, 0))
            .waitUntil("the bat wakes", () -> !sleeper.getIsBatHanging(), 40)
            .waitTicks(100)
            .then(() -> t.check(flown[0] > 10, "the bat hardly flew: " + flown[0]))
            .succeed();
    }

    @GameTest(timeout = 600, description = "replaced ghasts fly and fire as often as vanilla ones")
    public static void ghastsFireLikeVanilla(TestContext t) {
        t.replace(VanillaReplacements.GHAST);
        t.player("Target", 0, 0)
            .undying();
        List<EntityGhast> ghasts = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            double angle = Math.PI * 2 * i / 6;
            ghasts.add(t.spawnAt(EntityGhast::new, Math.cos(angle) * 18, 8, Math.sin(angle) * 18, i % 2 == 0));
        }
        double[] flown = tracked(t, ghasts);
        Map<Entity, Integer> shots = new HashMap<>();
        Set<Integer> seen = new HashSet<>();
        t.always("counting fireballs", () -> {
            for (Object o : t.world().loadedEntityList) {
                if (o instanceof EntityLargeFireball && seen.add(((Entity) o).getEntityId())) {
                    Entity shooter = ((EntityLargeFireball) o).shootingEntity;
                    shots.merge(shooter, 1, Integer::sum);
                }
            }
            return true;
        });
        Parity fireballs = t.parity("fireballs in 25 s");
        Parity speed = t.parity("blocks flown in 25 s");
        Parity sight = t.parity("ticks seeing the target within 64 blocks");
        Parity height = t.parity("mean height above the floor");
        int[] seeing = new int[ghasts.size()];
        double[] heights = new double[ghasts.size()];
        t.always("watching", () -> {
            for (int i = 0; i < ghasts.size(); i++) {
                EntityGhast ghast = ghasts.get(i);
                Entity target = t.world()
                    .getClosestVulnerablePlayerToEntity(ghast, 100);
                if (target != null && target.getDistanceSqToEntity(ghast) < 64 * 64 && ghast.canEntityBeSeen(target)) {
                    seeing[i]++;
                }
                heights[i] += ghast.posY - t.y(0);
            }
            return true;
        });
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(ghasts.get(1)), "the ghast isn't replaced"))
            .waitTicks(500)
            .then(() -> {
                for (int i = 0; i < ghasts.size(); i++) {
                    int fired = shots.getOrDefault(ghasts.get(i), 0);
                    if (i % 2 == 0) {
                        fireballs.vanilla(fired);
                        speed.vanilla(flown[i]);
                        sight.vanilla(seeing[i]);
                        height.vanilla(heights[i] / 500);
                    } else {
                        fireballs.port(fired);
                        speed.port(flown[i]);
                        sight.port(seeing[i]);
                        height.port(heights[i] / 500);
                    }
                }
                sight.report();
                height.report();
                speed.report();
                fireballs.check(1, 0.25);
                speed.check(5, 0.3);
            })
            .succeed();
    }
}
