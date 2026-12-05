package industries.angelic.behavioral.compat.alexsmobs;

import java.util.EnumSet;

import net.minecraft.init.Blocks;

import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Free;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.FlightMotor;
import industries.angelic.behavioral.entity.Motor;
import industries.angelic.behavioral.entity.SwitchMotor;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.host.Hosts;
import industries.angelic.behavioral.testmob.EntityTestBird;

/** Flight as Alex's Mobs' flyers and modern bees fly: {@link FlightMotor} and the flyers' navigation. */
public final class AlexsMobsFlightGameTests {

    private static final NavProfile AIR = NavProfile.of(Free.flyer());

    /** Sends the bird to a point: by its navigation, or once by its move control. */
    private static final class GoTo extends ModernGoal<EntityTestBird> {

        private final double x;
        private final double y;
        private final double z;
        private final boolean wanted;
        private boolean sent;

        GoTo(String path, NavProfile nav, double x, double y, double z, boolean wanted) {
            super(path, nav);
            this.x = x;
            this.y = y;
            this.z = z;
            this.wanted = wanted;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !sent;
        }

        @Override
        public boolean canContinueToUse() {
            return !wanted || moveControl().hasWanted();
        }

        @Override
        public void start() {
            sent = true;
            if (wanted) {
                moveControl().setWantedPosition(x, y, z, 1.0D);
            }
        }

        @Override
        public void tick() {
            if (!wanted) {
                navigation().moveTo(x, y, z, 1.0D);
            }
        }
    }

    private static Behavior<EntityTestBird> brain(NavProfile nav, Motor.Factory<EntityTestBird> motor, double x,
        double y, double z, boolean wanted) {
        return Behavior.builder(
            Nodes.parallel(
                "ai",
                ModernGoals.<EntityTestBird>goalSelector()
                    .add(1, "goTo", p -> new GoTo(p, nav, x, y, z, wanted))
                    .build(),
                ModernGoals.controls()))
            .walk(WalkProfile.NATURAL)
            .motor(motor)
            .build();
    }

    @GameTest(timeout = 400, description = "a hovering flyer, as a bee flies, follows an air path over a wall")
    public static void hoveringFlyersFlyPathsOverWalls(TestContext t) {
        t.fill(0, 0, -4, 0, 3, 4, Blocks.stone);
        EntityTestBird bird = t.spawn(EntityTestBird::new, -6, 0);
        bird.setFlying(true);
        double x = t.x(6.5), y = t.y(1), z = t.z(0.5);
        int[] grounded = new int[1];
        t.always("tracking", () -> {
            if (bird.onGround) {
                grounded[0]++;
            }
            return true;
        });
        t.sequence()
            .then(
                () -> Hosts
                    .drive(bird, brain(AIR, FlightMotor.of(FlightMotor.Profile.hovering(0.8F, 20F)), x, y, z, false)))
            .waitUntil("the bird is over the wall", () -> bird.getDistanceSq(x, y, z) < 2.25, 380)
            .then(() -> t.check(grounded[0] < 40, "the bird sat on the ground for " + grounded[0] + " ticks"))
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "a thrusting flyer, as Alex's Mobs' birds fly, holds a far wanted position until it gets there and brakes")
    public static void thrustingFlyersHoldWantedPositions(TestContext t) {
        EntityTestBird bird = t.spawn(EntityTestBird::new, -10, 0);
        bird.setFlying(true);
        bird.setPosition(bird.posX, bird.posY + 2, bird.posZ);
        double x = t.x(12), y = t.y(5), z = t.z(0);
        double[] fastest = new double[1];
        t.always("tracking", () -> {
            fastest[0] = Math.max(fastest[0], Math.sqrt(bird.motionX * bird.motionX + bird.motionZ * bird.motionZ));
            return true;
        });
        t.sequence()
            .then(
                () -> Hosts
                    .drive(bird, brain(AIR.direct(), FlightMotor.of(FlightMotor.Profile.thrust(1.0F)), x, y, z, true)))
            .waitTicks(25)
            .then(() -> t.check(bird.getDistanceSq(x, y, z) > 9, "the bird got there too soon for the test"))
            .waitUntil("the bird gets there", () -> bird.getDistanceSq(x, y, z) < 1.0, 250)
            .waitTicks(10)
            .then(() -> {
                double speed = Math.sqrt(bird.motionX * bird.motionX + bird.motionZ * bird.motionZ);
                t.check(fastest[0] > 0.3, "the bird flew at most " + fastest[0] + " blocks a tick");
                t.check(speed < fastest[0] / 2, "the bird didn't brake: " + speed + " blocks a tick");
                t.check(bird.getDistanceSq(x, y, z) < 16, "the bird drifted off");
            })
            .succeed();
    }

    @GameTest(
        timeout = 300,
        description = "a swaying thrusting flyer, as Alex's Mobs' farseer flies, rocks from side to side on its way and still gets there")
    public static void swayingFlyersRockOnTheirWay(TestContext t) {
        EntityTestBird swaying = t.spawn(EntityTestBird::new, -10, -5);
        EntityTestBird straight = t.spawn(EntityTestBird::new, -10, 5);
        double[] off = new double[2];
        for (EntityTestBird bird : new EntityTestBird[] { swaying, straight }) {
            bird.setFlying(true);
            bird.setPosition(bird.posX, bird.posY + 2, bird.posZ);
        }
        double y = t.y(4), swayingZ = swaying.posZ, straightZ = straight.posZ;
        t.always("tracking", () -> {
            off[0] = Math.max(off[0], Math.abs(swaying.posZ - swayingZ));
            off[1] = Math.max(off[1], Math.abs(straight.posZ - straightZ));
            return true;
        });
        t.sequence()
            .then(() -> {
                Hosts.drive(
                    swaying,
                    brain(
                        AIR.direct(),
                        FlightMotor.of(
                            FlightMotor.Profile.thrust(1.0F)
                                .swaying()),
                        t.x(12),
                        y,
                        swayingZ,
                        true));
                Hosts.drive(
                    straight,
                    brain(AIR.direct(), FlightMotor.of(FlightMotor.Profile.thrust(1.0F)), t.x(12), y, straightZ, true));
            })
            .waitUntil("the swaying bird gets there", () -> swaying.getDistanceSq(t.x(12), y, swayingZ) < 4, 250)
            .then(() -> {
                t.check(off[0] > 0.5, "the swaying bird strayed at most " + off[0] + " blocks across");
                t.check(off[1] < 0.1, "the straight bird strayed " + off[1] + " blocks across");
            })
            .succeed();
    }

    @GameTest(timeout = 300, description = "a flyer's navigation paths on foot and goes straight in the air")
    public static void flyersSwitchNavigationInTheAir(TestContext t) {
        EntityTestBird bird = t.spawn(EntityTestBird::new, -6, 0);
        double x = t.x(8), y = t.y(0), z = t.z(0);
        NavProfile nav = NavProfile.MODERN_WALKER.whenever(EntityTestBird::isFlying, AIR.direct());
        boolean[] seen = new boolean[4];
        t.sequence()
            .then(
                () -> Hosts.drive(
                    bird,
                    Behavior.builder(
                        Nodes.parallel(
                            "ai",
                            ModernGoals.<EntityTestBird>goalSelector()
                                .add(1, "probe", p -> new ModernGoal<EntityTestBird>(p, nav) {

                                    {
                                        setFlags(EnumSet.of(Flag.MOVE));
                                    }

                                    @Override
                                    public boolean canUse() {
                                        return true;
                                    }

                                    @Override
                                    public void tick() {
                                        navigation().moveTo(x, y, z, 1.0D);
                                        int base = mob.isFlying() ? 2 : 0;
                                        seen[base] |= navigation().isInProgress();
                                        seen[base + 1] |= moveControl().hasWanted();
                                    }
                                })
                                .build(),
                            ModernGoals.controls()))
                        .walk(WalkProfile.NATURAL)
                        .motor(
                            SwitchMotor.flying(
                                EntityTestBird::isFlying,
                                industries.angelic.behavioral.entity.SteerMotor.Profile.FLYER))
                        .build()))
            .waitTicks(20)
            .then(() -> bird.setFlying(true))
            .waitTicks(20)
            .then(() -> {
                t.check(seen[0], "on foot it had no path");
                t.check(!seen[1], "on foot it was sent straight");
                t.check(!seen[2], "in the air it kept a path");
                t.check(seen[3], "in the air it wasn't sent straight");
            })
            .succeed();
    }

    /**
     * A climbing hoverer's motor tilts its body and its look controller levels it again in the same tick, so the look
     * has the last word: the pitch stays level and steady, never flicking between the two. Mobs that should show the
     * motor's tilt use {@code headAlongBody()}.
     */
    @GameTest(timeout = 200, description = "a climbing hoverer's pitch is the look controller's, level and steady")
    public static void climbingFlyersPitchSteadily(TestContext t) {
        EntityTestBird bird = t.spawn(EntityTestBird::new, -4, 0);
        bird.setFlying(true);
        double x = t.x(4), y = t.y(9), z = t.z(0);
        float[] last = { Float.NaN, Float.NaN };
        int[] flips = new int[1];
        int[] ticks = new int[1];
        float[] peak = new float[1];
        t.always("tracking", () -> {
            float pitch = bird.rotationPitch;
            if (!Float.isNaN(last[1])) {
                float before = last[1] - last[0], now = pitch - last[1];
                if (Math.abs(before) > 1 && Math.abs(now) > 1 && Math.signum(before) != Math.signum(now)) flips[0]++;
            }
            last[0] = last[1];
            last[1] = pitch;
            peak[0] = Math.max(peak[0], Math.abs(pitch));
            return true;
        });
        t.sequence()
            .then(
                () -> Hosts.drive(
                    bird,
                    brain(AIR.direct(), FlightMotor.of(FlightMotor.Profile.hovering(0.8F, 20F)), x, y, z, true)))
            .waitUntil("it climbs for two seconds", () -> ++ticks[0] >= 40, 50)
            .then(() -> {
                t.check(flips[0] <= 2, "its pitch flicked back and forth " + flips[0] + " times");
                t.check(peak[0] <= 1, "its pitch reached " + peak[0] + " though nothing looked up");
                t.check(bird.posY > t.y(5), "it didn't climb");
            })
            .succeed();
    }
}
