package industries.angelic.behavioral.vanilla;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.Parity;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.gametest.TestPlayer;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.host.LegacyAi;

/** Mobs running their own vanilla AI inside a brain, against plain vanilla mobs in the same scenarios. */
public final class LegacyGameTests {

    private LegacyGameTests() {}

    static EntitySkeleton archer(World world) {
        EntitySkeleton skeleton = new EntitySkeleton(world);
        skeleton.setCurrentItemOrArmor(0, new ItemStack(Items.bow));
        skeleton.setCombatTask();
        return skeleton;
    }

    /** A slime of size 2, so lanes don't differ by the random size. */
    static EntitySlime slime(World world) {
        EntitySlime slime = new EntitySlime(world);
        NBTTagCompound tag = new NBTTagCompound();
        slime.writeEntityToNBT(tag);
        tag.setInteger("Size", 1);
        slime.readEntityFromNBT(tag);
        return slime;
    }

    private static int[] darkLanes(TestContext t, int count, int halfLength) {
        int[] lanes = t.lanes(count, halfLength);
        t.fill(-halfLength - 1, 3, -3 * count, halfLength + 1, 3, 3 * count, Blocks.stonebrick);
        return lanes;
    }

    /** Vanilla and replaced mobs in alternate lanes, each with its own undying player; compares hits. */
    static <E extends EntityLiving> void laneDuel(TestContext t, Function<World, E> mob, int mobX, int playerX,
        int window, double absolute, double relative) {
        laneDuel(t, mob, mobX, playerX, window, absolute, relative, port -> {});
    }

    /** {@link #laneDuel}, with each mob of the port lanes set up by {@code port} after it spawns. */
    static <E extends EntityLiving> void laneDuel(TestContext t, Function<World, E> mob, int mobX, int playerX,
        int window, double absolute, double relative, java.util.function.Consumer<E> port) {
        int[] lanes = darkLanes(t, 8, 14);
        List<TestPlayer> players = new ArrayList<>();
        List<E> mobs = new ArrayList<>();
        for (int i = 0; i < lanes.length; i++) {
            if (i % 2 == 0) {
                mobs.add(t.spawnVanilla(mob, mobX, lanes[i]));
            } else {
                E ported = t.spawn(mob, mobX, lanes[i]);
                port.accept(ported);
                mobs.add(ported);
            }
            players.add(
                t.player("Lane" + i, playerX, lanes[i])
                    .undying());
        }
        t.always("no foreign writes", () -> {
            for (int i = 1; i < mobs.size(); i += 2) {
                if (t.brain(mobs.get(i))
                    .foreignWrites() > 0) {
                    return false;
                }
            }
            return true;
        });
        Parity first = t.parity("ticks to first hit");
        Parity hits = t.parity("hits in " + window + " ticks");
        t.sequence()
            .then(() -> t.check(Hosts.isReplaced(mobs.get(1)), "the bridged mob isn't replaced"))
            .waitTicks(window)
            .then(() -> {
                for (int i = 0; i < lanes.length; i++) {
                    TestPlayer player = players.get(i);
                    long firstHit = player.firstHitTick() < 0 ? window : player.firstHitTick();
                    if (i % 2 == 0) {
                        first.vanilla(firstHit);
                        hits.vanilla(player.hits());
                    } else {
                        first.port(firstHit);
                        hits.port(player.hits());
                    }
                }
                // Landing the first hit sooner than vanilla is no fault; hitting more or less often changes the fight.
                first.atMost(20, 0.25);
                hits.check(2, 0.25);
            })
            .succeed();
    }

    @GameTest(timeout = 500, description = "bridged witches throw potions as well as vanilla ones")
    public static void witchesThrowLikeVanilla(TestContext t) {
        laneDuel(
            t,
            EntityWitch::new,
            -6,
            6,
            400,
            20,
            0.25,
            witch -> Hosts.drive(witch, LegacyAi.<EntityWitch>behavior()));
    }

    @GameTest(timeout = 300, description = "a bridged bat keeps its own flight code, which lives in its AI tick")
    public static void ownAiTicksRun(TestContext t) {
        net.minecraft.entity.passive.EntityBat bat = t
            .spawnAt(net.minecraft.entity.passive.EntityBat::new, 0, 4, 0, false);
        double[] start = new double[3];
        double[] flown = { 0 };
        t.always("tracking", () -> {
            if (start[0] != 0) {
                flown[0] = Math.max(flown[0], Math.sqrt(bat.getDistanceSq(start[0], start[1], start[2])));
            }
            return true;
        });
        t.sequence()
            .then(() -> {
                Hosts.drive(bat, LegacyAi.<net.minecraft.entity.passive.EntityBat>behavior());
                start[0] = bat.posX;
                start[1] = bat.posY;
                start[2] = bat.posZ;
            })
            .waitTicks(200)
            .then(() -> t.check(flown[0] > 4, "the bat hardly flew: " + flown[0]))
            .then(
                () -> t.check(
                    t.brain(bat)
                        .foreignWrites() == 0,
                    "foreign writes"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "a bridged wither's heads, which live in its AI tick, shoot at a cow")
    public static void bridgedWithersShoot(TestContext t) {
        net.minecraft.entity.boss.EntityWither wither = t
            .spawnAt(net.minecraft.entity.boss.EntityWither::new, 0, 3, 0, false);
        EntityCow cow = t.spawn(EntityCow::new, 10, 0);
        Hosts.drive(wither, LegacyAi.<net.minecraft.entity.boss.EntityWither>behavior());
        t.sequence()
            .waitUntil(
                "a skull is in the air",
                () -> !t.world()
                    .getEntitiesWithinAABB(
                        net.minecraft.entity.projectile.EntityWitherSkull.class,
                        wither.boundingBox.expand(24, 24, 24))
                    .isEmpty(),
                280)
            .then(
                () -> Behavioral.LOG.info(
                    "[gametest] bridged wither: {} foreign writes, from its own flight code",
                    t.brain(wither)
                        .foreignWrites()))
            .succeed();
    }

    @GameTest(timeout = 300, description = "a bridged chicken names its running goals")
    public static void chickenRunsItsOwnGoals(TestContext t) {
        EntityChicken cow = t.spawn(EntityChicken::new, 0, 0);
        Hosts.drive(cow, LegacyAi.<EntityChicken>behavior());
        t.player("Watcher", 4, 0)
            .gameMode(WorldSettings.GameType.CREATIVE);
        t.sequence()
            .waitUntil(
                "a goal runs",
                () -> !LegacyAi.running(cow)
                    .isEmpty(),
                280)
            .then(
                () -> t.check(
                    t.brain(cow)
                        .foreignWrites() == 0,
                    "foreign writes"))
            .succeed();
    }

    @GameTest(timeout = 1300, description = "bridged chickens wander about as far as vanilla ones")
    public static void chickensWanderLikeVanilla(TestContext t) {
        chickensWander(t, chicken -> Hosts.drive(chicken, LegacyAi.<EntityChicken>behavior()));
    }

    /** Vanilla chickens and chickens set up by {@code port}, alternating round a ring; compares how far they walk. */
    static void chickensWander(TestContext t, java.util.function.Consumer<EntityChicken> port) {
        t.player("Watcher", 0, 0)
            .gameMode(WorldSettings.GameType.CREATIVE);
        List<EntityChicken> all = new ArrayList<>();
        // Wandering is heavy-tailed (some chickens hardly move, some walk far), so it takes many to compare.
        int count = 32;
        double[] walked = new double[count];
        double[][] last = new double[count][];
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            double x = Math.cos(angle) * 14;
            double z = Math.sin(angle) * 14;
            if (i % 2 == 0) {
                all.add(t.spawnVanilla(EntityChicken::new, x, z));
            } else {
                EntityChicken ported = t.spawn(EntityChicken::new, x, z);
                port.accept(ported);
                all.add(ported);
            }
        }
        t.always("tracking", () -> {
            for (int i = 0; i < all.size(); i++) {
                EntityChicken cow = all.get(i);
                if (last[i] != null) {
                    double dx = cow.posX - last[i][0];
                    double dz = cow.posZ - last[i][1];
                    walked[i] += Math.sqrt(dx * dx + dz * dz);
                }
                last[i] = new double[] { cow.posX, cow.posZ };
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
                distance.check(4, 0.4);
            })
            .succeed();
    }
}
