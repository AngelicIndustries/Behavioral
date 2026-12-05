package industries.angelic.behavioral.compat.alexsmobs;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.init.Blocks;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAIFindWater;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAILeaveWater;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAIRandomSwimming;
import industries.angelic.behavioral.compat.alexsmobs.goal.AnimalAISwimBottom;
import industries.angelic.behavioral.compat.alexsmobs.goal.BottomFeederAIWander;
import industries.angelic.behavioral.compat.alexsmobs.goal.SemiAquaticAIRandomSwimming;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.BreathAirGoal;
import industries.angelic.behavioral.compat.modern.goal.FloatGoal;
import industries.angelic.behavioral.compat.modern.goal.RandomSwimmingGoal;
import industries.angelic.behavioral.compat.modern.goal.TryFindWaterGoal;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Either;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.SteerMotor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.Parity;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.testmob.EntityTestFish;

/**
 * Alex's Mobs' shared water goals and the modern ones they build on: fish on a swimmer's motor in a pool 8 deep, and
 * a semi-aquatic pig going in and out of a pond.
 */
public final class AlexsMobsWaterGameTests {

    static final NavProfile SWIM = NavProfile.of(Free.swimmer());
    static final NavProfile AMPHIBIOUS = NavProfile.of(Either.of(Ground.walker(), Free.swimmer()));
    private static final int DEPTH = 8;

    private AlexsMobsWaterGameTests() {}

    static Behavior<EntityTestFish> fish(ModernGoals.Builder<EntityTestFish> goals) {
        return Behavior.builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityTestFish>targetSelector()
                    .build(),
                goals.build(),
                ModernGoals.controls()))
            .motor(SteerMotor.of(SteerMotor.Profile.SWIMMER))
            .build();
    }

    /** An open pool 23 blocks across and {@link #DEPTH} deep, walled with glass a block higher, on the arena floor. */
    static void pool(TestContext t) {
        t.fill(-12, 0, -12, 12, DEPTH, 12, Blocks.glass);
        t.fill(-11, 0, -11, 11, DEPTH - 1, 11, Blocks.water);
        t.fill(-11, DEPTH, -11, 11, DEPTH, 11, Blocks.air);
        t.player("Watcher", 0, 0)
            .gameMode(WorldSettings.GameType.CREATIVE)
            .entity()
            .setPosition(t.x(0), t.y(DEPTH + 1), t.z(0));
    }

    static List<EntityTestFish> school(TestContext t, int count, double dy) {
        List<EntityTestFish> fish = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            fish.add(t.spawnAt(EntityTestFish::new, Math.cos(angle) * 6, dy, Math.sin(angle) * 6, false));
        }
        return fish;
    }

    /** Per mob: blocks swum, ticks out of water, sum of heights above the floor, highest height. */
    static double[][] track(TestContext t, List<? extends EntityLiving> mobs) {
        double[][] stats = new double[mobs.size()][4];
        double[][] last = new double[mobs.size()][];
        t.always("tracking", () -> {
            for (int i = 0; i < mobs.size(); i++) {
                EntityLiving mob = mobs.get(i);
                if (last[i] != null) {
                    stats[i][0] += Math.sqrt(mob.getDistanceSq(last[i][0], last[i][1], last[i][2]));
                }
                last[i] = new double[] { mob.posX, mob.posY, mob.posZ };
                if (!mob.isInWater()) {
                    stats[i][1]++;
                }
                double height = mob.posY - t.y(0);
                stats[i][2] += height;
                stats[i][3] = Math.max(stats[i][3], height);
            }
            return true;
        });
        return stats;
    }

    static <G extends ModernGoal<EntityTestFish>> void drive(List<EntityTestFish> fish, Function<String, G> goal) {
        for (EntityTestFish one : fish) {
            Hosts.drive(
                one,
                fish(
                    ModernGoals.<EntityTestFish>goalSelector()
                        .add(4, "swim", goal)));
        }
    }

    @GameTest(
        timeout = 500,
        description = "a fish on AquaticMotor, as Alex's Mobs' sharks swim, turns slowly and swims along its heading to a point")
    public static void aquaticSwimmersTurnSlowly(TestContext t) {
        pool(t);
        // A shark's swim: the probe fish is slow and, under vanilla's water, sinks, so it goes fast along the floor.
        EntityTestFish fish = t.spawnAt(EntityTestFish::new, -8, 1, -8, false);
        double x = t.x(8), y = t.y(1), z = t.z(8);
        float[] lastYaw = { Float.NaN };
        float[] fastest = new float[1];
        t.always("tracking", () -> {
            if (!Float.isNaN(lastYaw[0])) fastest[0] = Math.max(
                fastest[0],
                Math.abs(net.minecraft.util.MathHelper.wrapAngleTo180_float(fish.rotationYaw - lastYaw[0])));
            lastYaw[0] = fish.rotationYaw;
            return true;
        });
        t.sequence()
            .then(
                () -> Hosts.drive(
                    fish,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityTestFish>goalSelector()
                                .add(1, "goTo", p -> new ModernGoal<EntityTestFish>(p, SWIM) {

                                    @Override
                                    public boolean canUse() {
                                        return true;
                                    }

                                    @Override
                                    public void tick() {
                                        navigation().moveTo(x, y, z, 3.0D);
                                    }
                                })
                                .build(),
                            ModernGoals.controls()))
                        .motor(industries.angelic.behavioral.entity.AquaticMotor.of(1.0F))
                        .build()))
            .waitUntil("the fish gets there", () -> fish.getDistanceSq(x, y, z) < 4, 480)
            .then(() -> t.check(fastest[0] <= 3.01F, "the fish turned " + fastest[0] + " degrees in a tick"))
            .succeed();
    }

    @GameTest(
        timeout = 500,
        description = "a fish on DolphinMotor, as dolphins and Alex's Mobs' orcas swim, turns at most 10 degrees a tick and dives to a point")
    public static void dolphinSwimmersTurnAndDive(TestContext t) {
        pool(t);
        // The probe fish is slow and sinks under vanilla's water, so it is sent fast.
        EntityTestFish fish = t.spawnAt(EntityTestFish::new, -8, 6, -8, false);
        double x = t.x(8), y = t.y(1), z = t.z(8);
        float[] lastYaw = { Float.NaN };
        float[] fastest = new float[1];
        t.always("tracking", () -> {
            if (!Float.isNaN(lastYaw[0])) fastest[0] = Math.max(
                fastest[0],
                Math.abs(net.minecraft.util.MathHelper.wrapAngleTo180_float(fish.rotationYaw - lastYaw[0])));
            lastYaw[0] = fish.rotationYaw;
            return true;
        });
        t.sequence()
            .then(
                () -> Hosts.drive(
                    fish,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityTestFish>goalSelector()
                                .add(1, "goTo", p -> new ModernGoal<EntityTestFish>(p, SWIM) {

                                    @Override
                                    public boolean canUse() {
                                        return true;
                                    }

                                    @Override
                                    public void tick() {
                                        navigation().moveTo(x, y, z, 10.0D);
                                    }
                                })
                                .build(),
                            ModernGoals.controls()))
                        .motor(
                            industries.angelic.behavioral.entity.DolphinMotor
                                .of(industries.angelic.behavioral.entity.DolphinMotor.Profile.dolphin()))
                        .build()))
            .waitUntil("the fish gets there", () -> fish.getDistanceSq(x, y, z) < 4, 480)
            .then(() -> t.check(fastest[0] <= 10.01F, "the fish turned " + fastest[0] + " degrees in a tick"))
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "a drifting fish on AquaticMotor launched with a heading turns toward it at the motor's rate")
    public static void aquaticSwimmersTurnTowardALaunchHeading(TestContext t) {
        pool(t);
        EntityTestFish fish = t.spawnAt(EntityTestFish::new, 0, 3, 0, false);
        float heading = net.minecraft.util.MathHelper.wrapAngleTo180_float(fish.rotationYaw + 150f);
        boolean[] driving = new boolean[1];
        // Its own brain may turn it before the drive takes over, so turns count from then on.
        float[] lastYaw = { Float.NaN };
        float[] fastest = new float[1];
        t.always("tracking", () -> {
            if (!Float.isNaN(lastYaw[0])) fastest[0] = Math.max(
                fastest[0],
                Math.abs(net.minecraft.util.MathHelper.wrapAngleTo180_float(fish.rotationYaw - lastYaw[0])));
            if (!Float.isNaN(lastYaw[0]) || driving[0]) lastYaw[0] = fish.rotationYaw;
            return true;
        });
        t.sequence()
            .then(
                () -> Hosts.drive(
                    fish,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityTestFish>goalSelector()
                                .add(1, "drift", p -> new ModernGoal<EntityTestFish>(p, SWIM) {

                                    @Override
                                    public boolean canUse() {
                                        return true;
                                    }

                                    @Override
                                    public void tick() {
                                        moveControl().launch(fish.motionX, fish.motionY, fish.motionZ, heading);
                                    }
                                })
                                .build(),
                            ModernGoals.controls()))
                        .motor(industries.angelic.behavioral.entity.AquaticMotor.of(1.0F))
                        .build()))
            .then(() -> driving[0] = true)
            .waitUntil(
                "it faces the heading",
                () -> Math.abs(net.minecraft.util.MathHelper.wrapAngleTo180_float(fish.rotationYaw - heading)) < 1f,
                200)
            .then(() -> t.check(fastest[0] <= 3.01F, "the fish turned " + fastest[0] + " degrees in a tick"))
            .succeed();
    }

    @GameTest(timeout = 300, description = "a fish on AquaticMotor asked only to face a heading turns to it in place")
    public static void aquaticSwimmersTurnToFace(TestContext t) {
        pool(t);
        EntityTestFish fish = t.spawnAt(EntityTestFish::new, 0, 3, 0, false);
        float heading = net.minecraft.util.MathHelper.wrapAngleTo180_float(fish.rotationYaw + 120f);
        double[] start = new double[2];
        t.sequence()
            .then(
                () -> Hosts.drive(
                    fish,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityTestFish>goalSelector()
                                .add(1, "face", p -> new ModernGoal<EntityTestFish>(p, SWIM) {

                                    @Override
                                    public boolean canUse() {
                                        return true;
                                    }

                                    @Override
                                    public void tick() {
                                        moveControl().face(heading, 0f);
                                    }
                                })
                                .build(),
                            ModernGoals.controls()))
                        .motor(industries.angelic.behavioral.entity.AquaticMotor.of(1.0F, 15.0F))
                        .build()))
            .then(() -> {
                start[0] = fish.posX;
                start[1] = fish.posZ;
            })
            .waitUntil(
                "it faces the heading",
                () -> Math.abs(net.minecraft.util.MathHelper.wrapAngleTo180_float(fish.rotationYaw - heading)) < 1f,
                100)
            .then(
                () -> t.check(
                    Math.hypot(fish.posX - start[0], fish.posZ - start[1]) < .5,
                    "the fish swam off while turning"))
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "a fish on a backing AquaticMotor turns its back to where it goes and swims there backward")
    public static void aquaticSwimmersBackTowardAPoint(TestContext t) {
        pool(t);
        EntityTestFish fish = t.spawnAt(EntityTestFish::new, -3, 3, 0, false);
        double goalX = t.x(3), goalZ = t.z(0);
        double[] start = new double[1];
        t.sequence()
            .then(
                () -> Hosts.drive(
                    fish,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityTestFish>goalSelector()
                                .add(1, "back", p -> new ModernGoal<EntityTestFish>(p, SWIM) {

                                    {
                                        setFlags(
                                            java.util.EnumSet
                                                .of(industries.angelic.behavioral.compat.modern.Flag.MOVE));
                                    }

                                    @Override
                                    public boolean canUse() {
                                        return true;
                                    }

                                    @Override
                                    public void tick() {
                                        moveControl().setWantedPosition(goalX, fish.posY, goalZ, 2.0D);
                                    }
                                })
                                .build(),
                            ModernGoals.controls()))
                        .motor(
                            industries.angelic.behavioral.entity.AquaticMotor
                                .backingWhile(1.0F, 15.0F, mob -> true, 15.0F))
                        .build()))
            .then(() -> start[0] = Math.abs(fish.posX - goalX))
            .waitUntil("it gets within two blocks", () -> Math.abs(fish.posX - goalX) < 2, 250)
            .then(() -> {
                // Facing away from the point east of it is facing west, yaw 90.
                float away = net.minecraft.util.MathHelper.wrapAngleTo180_float(fish.rotationYaw - 90f);
                t.check(Math.abs(away) < 30, "it faces " + fish.rotationYaw + ", not away from where it went");
            })
            .succeed();
    }

    @GameTest(timeout = 700, description = "fish on RandomSwimmingGoal swim about the pool and stay in the water")
    public static void randomSwimmingSwims(TestContext t) {
        pool(t);
        List<EntityTestFish> fish = school(t, 4, 3);
        double[][] stats = track(t, fish);
        t.sequence()
            .then(() -> drive(fish, p -> new RandomSwimmingGoal<>(p, SWIM, 1.0D, 10)))
            .waitTicks(600)
            .then(() -> {
                for (int i = 0; i < fish.size(); i++) {
                    double[] one = stats[i];
                    t.check(one[0] > 15, "a fish swam only " + Math.round(one[0]) + " blocks");
                    // A fish at the open surface may break it for a moment; beaching is what counts.
                    t.check(one[1] <= 20, "a fish was out of the water for " + (int) one[1] + " ticks");
                    t.check(
                        fish.get(i)
                            .isInWater(),
                        "a fish ended out of the water");
                }
            })
            .succeed();
    }

    @GameTest(timeout = 900, description = "fish on AnimalAISwimBottom keep 1 to 3 blocks above the floor")
    public static void swimBottomStaysLow(TestContext t) {
        pool(t);
        List<EntityTestFish> low = school(t, 4, 3);
        List<EntityTestFish> free = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            free.add(t.spawnAt(EntityTestFish::new, -4.5 + i * 3, 3, 0, false));
        }
        double[][] lowStats = track(t, low);
        double[][] freeStats = track(t, free);
        int ticks = 700;
        t.sequence()
            .then(() -> {
                drive(low, p -> new AnimalAISwimBottom<>(p, SWIM, 1.0D, 10));
                drive(free, p -> new RandomSwimmingGoal<>(p, SWIM, 1.0D, 10));
            })
            // Measured once the fish have left where they were put.
            .waitTicks(100)
            .then(() -> {
                for (double[][] stats : new double[][][] { lowStats, freeStats }) {
                    for (double[] one : stats) {
                        one[2] = 0;
                    }
                }
            })
            .waitTicks(ticks)
            .then(() -> {
                double lowMean = meanHeight(lowStats, ticks);
                Parity height = t.parity("mean height above the floor, free swimmers against bottom swimmers");
                for (int i = 0; i < low.size(); i++) {
                    height.vanilla(freeStats[i][2] / ticks);
                    height.port(lowStats[i][2] / ticks);
                }
                height.report();
                // Their spots are 1 to 3 blocks up, 2 on average; the rest is the swim between them.
                t.check(lowMean < 2.75, String.format("bottom swimmers averaged %.2f blocks up", lowMean));
            })
            .succeed();
    }

    static double meanHeight(double[][] stats, int ticks) {
        double sum = 0;
        for (double[] one : stats) {
            sum += one[2] / ticks;
        }
        return sum / stats.length;
    }

    @GameTest(timeout = 700, description = "fish on BottomFeederAIWander keep to the floor of the pool")
    public static void bottomFeederKeepsToFloor(TestContext t) {
        pool(t);
        List<EntityTestFish> fish = school(t, 3, 3);
        double[][] stats = track(t, fish);
        t.sequence()
            .then(() -> drive(fish, p -> new BottomFeederAIWander<>(p, SWIM, 1.0D, 10, 10, 8)))
            .waitTicks(100)
            .then(() -> {
                for (double[] one : stats) {
                    one[2] = 0;
                }
            })
            .waitTicks(500)
            .then(() -> {
                double mean = meanHeight(stats, 500);
                t.check(mean < 1.5, String.format("bottom feeders averaged %.2f blocks up", mean));
            })
            .succeed();
    }

    @GameTest(
        timeout = 700,
        description = "fish on AnimalAIRandomSwimming swim about, come up to the surface and stay in")
    public static void randomSwimmingSurfaces(TestContext t) {
        pool(t);
        List<EntityTestFish> fish = school(t, 4, 2);
        double[][] stats = track(t, fish);
        t.sequence()
            .then(() -> drive(fish, p -> new AnimalAIRandomSwimming<>(p, SWIM, 1.0D, 10, 8)))
            .waitTicks(600)
            .then(() -> {
                int surfaced = 0;
                for (double[] one : stats) {
                    t.check(one[0] > 15, "a fish swam only " + Math.round(one[0]) + " blocks");
                    if (one[3] > DEPTH - 2) {
                        surfaced++;
                    }
                }
                t.check(surfaced >= 2, "only " + surfaced + " of 4 fish came up to the surface");
            })
            .succeed();
    }

    @GameTest(timeout = 300, description = "a fish stranded beside a pond on TryFindWaterGoal hops back in")
    public static void tryFindWaterHopsIn(TestContext t) {
        t.fill(2, -2, -3, 8, -1, 3, Blocks.water);
        t.player("Watcher", -6, 0);
        EntityTestFish fish = t.spawn(EntityTestFish::new, 0, 0);
        t.sequence()
            .then(
                () -> Hosts.drive(
                    fish,
                    fish(
                        ModernGoals.<EntityTestFish>goalSelector()
                            .add(1, "findWater", p -> new TryFindWaterGoal<>(p, SWIM)))))
            .waitUntil("the fish is in the water", fish::isInWater, 280)
            .succeed();
    }

    @GameTest(timeout = 400, description = "an air-breathing swimmer low on air on BreathAirGoal comes up and breathes")
    public static void breathAirSurfaces(TestContext t) {
        pool(t);
        EntityTestFish fish = t.spawnAt(EntityTestFish::new, 0, 1, 0, false);
        t.sequence()
            .then(() -> {
                fish.breathesAir = true;
                fish.setAir(100);
                Hosts.drive(
                    fish,
                    fish(
                        ModernGoals.<EntityTestFish>goalSelector()
                            .add(0, "breathe", p -> new BreathAirGoal<>(p, SWIM))
                            .add(4, "swim", p -> new RandomSwimmingGoal<>(p, SWIM, 1.0D, 10))));
            })
            .waitUntil("the swimmer has its breath back", () -> fish.getAir() >= 280, 380)
            .then(() -> t.check(fish.getHealth() == fish.getMaxHealth(), "the swimmer drowned a little"))
            .succeed();
    }

    /** A semi-aquatic mob's wishes, switched by the test. */
    static final class Wishes implements SemiAquatic {

        boolean enter;
        boolean leave;

        @Override
        public boolean shouldEnterWater() {
            return enter;
        }

        @Override
        public boolean shouldLeaveWater() {
            return leave;
        }

        @Override
        public boolean shouldStopMoving() {
            return false;
        }

        @Override
        public int getWaterSearchRange() {
            return 14;
        }
    }

    @GameTest(
        timeout = 1600,
        description = "a semi-aquatic pig on AnimalAIFindWater and AnimalAILeaveWater goes into a pond and out again")
    public static void semiAquaticGoesInAndOut(TestContext t) {
        t.fill(3, -2, -4, 9, -1, 4, Blocks.water);
        t.player("Watcher", -8, 0);
        EntityPig pig = t.spawn(EntityPig::new, -3, 0);
        Wishes wishes = new Wishes();
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    pig,
                    AlexsMobsGameTests.brain(
                        ModernGoals.<EntityPig>goalSelector()
                            .add(0, "float", p -> new FloatGoal<>(p, AMPHIBIOUS))
                            .add(1, "findWater", p -> new AnimalAIFindWater<>(p, AMPHIBIOUS, mob -> wishes))
                            .add(1, "leaveWater", p -> new AnimalAILeaveWater<>(p, AMPHIBIOUS, mob -> wishes))));
                wishes.enter = true;
            })
            // Each leg within twice the slowest seen, 379 ticks: the goals pick their spots at random.
            .waitUntil("the pig is in the pond", pig::isInWater, 760)
            .then(() -> {
                wishes.enter = false;
                wishes.leave = true;
            })
            .waitUntil("the pig is out on dry land", () -> !pig.isInWater() && pig.onGround, 760)
            .succeed();
    }

    @GameTest(
        timeout = 700,
        description = "a sinking pig on AnimalAIFindWater and BottomFeederAIWander walks down into a deep pool and along its floor")
    public static void sinkersWalkThePoolFloor(TestContext t) {
        pool(t);
        // On the pool's rim.
        EntityPig pig = t.spawnAt(EntityPig::new, -12, DEPTH + 1, 0, false);
        NavProfile sinking = NavProfile.of(
            Ground.walker()
                .sinking(true));
        Wishes wishes = new Wishes();
        wishes.enter = true;
        // Where it reached the floor, its greatest and summed height over the floor, and the ticks summed.
        double[] floor = { 0, 0, -1, 0, 0 };
        t.sequence()
            .then(
                () -> Hosts.drive(
                    pig,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityPig>goalSelector()
                                .add(1, "findWater", p -> new AnimalAIFindWater<>(p, sinking, mob -> wishes))
                                .add(
                                    3,
                                    "wander",
                                    p -> new BottomFeederAIWander<>(p, sinking, 1.0D, 1, 50, 5, mob -> wishes))
                                .build(),
                            ModernGoals.controls()))
                        .walk(WalkProfile.NATURAL.sinking())
                        .build()))
            .waitUntil("the pig is on the pool floor", () -> pig.isInWater() && pig.posY < t.y(1), 400)
            .then(() -> {
                floor[0] = pig.posX;
                floor[1] = pig.posZ;
                t.always("keeping to the floor", () -> {
                    floor[2] = Math.max(floor[2], pig.posY - t.y(0));
                    floor[3] += pig.posY - t.y(0);
                    floor[4]++;
                    return true;
                });
            })
            // It walks about a fortieth of a block a tick under water.
            .waitTicks(200)
            .then(() -> {
                // A bump against the wall makes it hop, which water turns into a short swim up; it keeps low.
                double mean = floor[3] / Math.max(1, floor[4]);
                t.check(
                    mean < 0.4 && floor[2] < 2.0,
                    String.format("the pig kept %.2f blocks off the floor, rising to %.2f", mean, floor[2]));
                t.check(
                    AlexsMobsGameTests.horizontal(pig, floor[0], floor[1]) > 1.0,
                    "the pig stood still on the floor");
            })
            .succeed();
    }

    @GameTest(
        timeout = 500,
        description = "a semi-aquatic pig on an amphibious motor swims about under water on SemiAquaticAIRandomSwimming")
    public static void semiAquaticDives(TestContext t) {
        pool(t);
        EntityPig diver = t.spawnAt(EntityPig::new, -3, 4, 0, false);
        EntityPig paddler = t.spawnAt(EntityPig::new, 3, 4, 0, false);
        List<EntityPig> pigs = new ArrayList<>();
        pigs.add(diver);
        pigs.add(paddler);
        double[][] stats = track(t, pigs);
        int[] under = new int[2];
        t.always("counting time under water", () -> {
            for (int i = 0; i < 2; i++) {
                if (pigs.get(i)
                    .isInsideOfMaterial(net.minecraft.block.material.Material.water)) {
                    under[i]++;
                }
            }
            return true;
        });
        Wishes wishes = new Wishes();
        wishes.enter = true;
        t.sequence()
            .then(() -> {
                for (EntityPig pig : pigs) {
                    ModernGoals.Builder<EntityPig> goals = ModernGoals.<EntityPig>goalSelector()
                        .add(0, "breathe", p -> new BreathAirGoal<>(p, AMPHIBIOUS))
                        .add(4, "swim", p -> new SemiAquaticAIRandomSwimming<>(p, AMPHIBIOUS, 1.0D, 10, mob -> wishes));
                    Behavior.Builder<EntityPig> brain = Behavior
                        .builder(
                            Nodes.parallel(
                                "ai",
                                ModernGoals.<EntityPig>targetSelector()
                                    .build(),
                                goals.build(),
                                ModernGoals.controls()))
                        .walk(WalkProfile.NATURAL);
                    if (pig == diver) {
                        brain.motor(SwitchMotor.amphibious(SteerMotor.Profile.SWIMMER));
                    }
                    Hosts.drive(pig, brain.build());
                }
            })
            .waitTicks(400)
            .then(() -> {
                Parity share = t.parity("share of ticks with the eyes under water");
                share.vanilla(under[1] / 400.0);
                share.port(under[0] / 400.0);
                share.report();
                t.check(stats[0][0] > 15, "the diver swam only " + Math.round(stats[0][0]) + " blocks");
                t.check(under[0] > 200, "the diver was under water for only " + under[0] + " of 400 ticks");
                t.check(diver.getHealth() >= diver.getMaxHealth() - 2, "the diver drowned");
            })
            .succeed();
    }

    /**
     * An amphibious body idling on a pond floor must settle on one motor, not trade the walker's float impulse and the
     * swimmer's rest back and forth every tick as the bottom comes and goes under it.
     */
    @GameTest(timeout = 200, description = "an amphibious pig idling on a pond floor settles on one motor")
    public static void amphibiousBodiesSettleOnTheBottom(TestContext t) {
        pool(t);
        EntityPig pig = t.spawnAt(EntityPig::new, 0, 0, 0, false);
        boolean[] swimming = new boolean[1];
        int[] flips = new int[1];
        int[] ticks = new int[1];
        t.sequence()
            .then(
                () -> Hosts.drive(
                    pig,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityPig>goalSelector()
                                .build(),
                            ModernGoals.controls()))
                        .walk(WalkProfile.NATURAL)
                        .motor(SwitchMotor.amphibious(SteerMotor.Profile.SWIMMER))
                        .build()))
            .waitUntil("it idles for five seconds", () -> {
                boolean now = pig.isInWater() && !pig.onGround;
                if (ticks[0] > 0 && now != swimming[0]) flips[0]++;
                swimming[0] = now;
                return ++ticks[0] >= 100;
            }, 110)
            .then(() -> t.check(flips[0] <= 10, "its motor switched " + flips[0] + " times in 100 ticks"))
            .succeed();
    }
}
