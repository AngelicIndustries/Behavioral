package industries.angelic.behavioral.entity.body;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.compat.modern.Controls;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.host.Hosts;

/** Rigid bodies keep their parts out of blocks: turns, moves and the head. */
public final class BodyClearanceGameTests {

    private BodyClearanceGameTests() {}

    /** A part 0.6 blocks across, {@code reach} blocks out from the body's middle along a yaw. */
    private static void part(BodyShape.Parts out, float yaw, double reach, double low) {
        double x = -MathHelper.sin((float) Math.toRadians(yaw)) * reach,
            z = MathHelper.cos((float) Math.toRadians(yaw)) * reach;
        out.add(x - .3, low, z - .3, x + .3, low + .6, z + .3);
    }

    @GameTest(description = "A wing clipping a committed turn preserves rotation ownership")
    public static void wingTurn(TestContext t) {
        // A private type keeps the wing registration off ordinary cows.
        EntityCow flyer = new EntityCow(t.world()) {};
        WingFlight.<EntityCow>register((mob, pose, out) -> part(out, pose.yaw - 90, 5, .2), flyer.getClass());
        flyer.setPosition(t.x(0), t.y(2), t.z(0));
        flyer.rotationYaw = flyer.rotationYawHead = flyer.renderYawOffset = 0;
        t.setBlock(5, 2, 1, Blocks.stone);
        t.onEnd(() -> t.setBlock(5, 2, 1, Blocks.air));
        Brain<EntityCow> brain = Hosts.drive(
            flyer,
            Behavior.builder(Nodes.<EntityCow>condition("idle", a -> true))
                .fullDetail()
                .build());
        t.check(WingFlight.prepare(flyer), "initial wing blocked");
        flyer.ticksExisted++;
        flyer.rotationYaw = flyer.rotationYawHead = flyer.renderYawOffset = 4;
        brain.tick();
        t.check(flyer.rotationYaw == 4 && flyer.rotationYawHead == 4, "turn lost before travel");
        t.check(WingFlight.prepare(flyer), "lost lift instead of clipping turn");
        t.check(flyer.rotationYaw == 0 && flyer.rotationYawHead == 0, "wing passed through stone");
        brain.tick();
        t.check(brain.foreignWrites() == 0, "wing correction reported as a foreign turn");
        flyer.rotationYaw += 4;
        brain.tick();
        t.check(brain.foreignWrites() == 1, "missed a real four-degree turn");
        t.sequence()
            .succeed();
    }

    /** A tail 2.5 blocks behind. */
    private static final BodyShape<EntityCow> TAIL = (body, pose, out) -> part(out, pose.yaw + 180, 2.5, .2);

    /** A neck 2.5 blocks ahead, turning with the head. */
    private static final BodyShape<EntityCow> NECK = (body, pose, out) -> part(out, pose.yaw + pose.headYaw, 2.5, .6);

    private static Behavior<EntityCow> body(BodyShape<EntityCow> shape) {
        return Behavior.builder(Nodes.parallel("ai", ModernGoals.<EntityCow>controls()))
            .walk(WalkProfile.NATURAL)
            .body(shape)
            .build();
    }

    /** A cow facing south, driven by nothing but its controls, with a body of this shape from its first tick. */
    private static EntityCow cow(TestContext t, BodyShape<EntityCow> shape) {
        t.player("Watcher", 0, -12)
            .gameMode(WorldSettings.GameType.CREATIVE);
        EntityCow cow = t.spawn(EntityCow::new, 0, 0);
        cow.rotationYaw = cow.prevRotationYaw = cow.renderYawOffset = cow.rotationYawHead = 0f;
        Hosts.drive(cow, body(shape));
        return cow;
    }

    private static Controls controls(EntityCow cow) {
        return Controls.of(
            Hosts.brainOf(cow)
                .agent(),
            NavProfile.WALKER);
    }

    /** Whether the shape's parts are clear of blocks with the cow as it is now. */
    private static boolean clear(EntityCow cow, BodyShape<EntityCow> shape) {
        boolean[] clear = { true };
        BodyPose pose = new BodyPose(
            cow.posX,
            cow.posY,
            cow.posZ,
            cow.rotationYaw,
            cow.rotationPitch,
            Angles.difference(cow.rotationYaw, cow.rotationYawHead),
            0f);
        shape.parts(cow, pose, new BodyShape.Parts() {

            @Override
            public void add(double a, double b, double c, double d, double e, double f) {
                if (!cow.worldObj
                    .func_147461_a(
                        AxisAlignedBB.getBoundingBox(
                            pose.x + a + .01,
                            pose.y + b + .01,
                            pose.z + c + .01,
                            pose.x + d - .01,
                            pose.y + e - .01,
                            pose.z + f - .01))
                    .isEmpty()) clear[0] = false;
            }

            @Override
            public void none() {}
        });
        return clear[0];
    }

    @GameTest(timeout = 20, description = "the block scan bodies use finds the boxes vanilla's does, across chunks")
    public static void blockBoxesMatchVanilla(TestContext t) {
        World world = t.world();
        int ox = MathHelper.floor_double(t.x(0)), oy = MathHelper.floor_double(t.y(0)),
            oz = MathHelper.floor_double(t.z(0));
        // Full, partial, taller than a block, empty and liquid: placed without updates, so nothing pops off or flows.
        Block[] kinds = { Blocks.air, Blocks.air, Blocks.stone, Blocks.water, Blocks.fence, Blocks.stone_slab,
            Blocks.oak_stairs, Blocks.glass_pane, Blocks.cobblestone_wall, Blocks.cactus, Blocks.soul_sand,
            Blocks.tallgrass, Blocks.torch };
        Random random = new Random(7);
        for (int x = -10; x < 10; x++) for (int y = 0; y < 6; y++) for (int z = -10; z < 10; z++)
            world.setBlock(ox + x, oy + y, oz + z, kinds[random.nextInt(kinds.length)], 0, 2);
        t.onEnd(() -> {
            for (int x = -10; x < 10; x++) for (int y = 0; y < 6; y++)
                for (int z = -10; z < 10; z++) world.setBlock(ox + x, oy + y, oz + z, Blocks.air, 0, 2);
        });
        t.sequence()
            .then(() -> {
                List<AxisAlignedBB> ours = new ArrayList<>();
                for (int i = 0; i < 300; i++) {
                    double x = t.x(-11 + random.nextDouble() * 18), y = t.y(-1.5 + random.nextDouble() * 6),
                        z = t.z(-11 + random.nextDouble() * 18);
                    AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
                        x,
                        y,
                        z,
                        x + .1 + random.nextDouble() * 6,
                        y + .1 + random.nextDouble() * 4,
                        z + .1 + random.nextDouble() * 6);
                    List<String> vanilla = described(world.func_147461_a(box));
                    ours.clear();
                    boolean any = BlockBoxes.collect(world, box, ours, false);
                    t.check(
                        vanilla.equals(described(ours)),
                        "in " + box + " vanilla finds " + vanilla + ", the scan " + described(ours));
                    t.check(any == !vanilla.isEmpty(), "the scan says " + any + " in " + box);
                    ours.clear();
                    t.check(
                        BlockBoxes.collect(world, box, ours, true) == any,
                        "stopping at the first, the scan differs in " + box);
                }
            })
            .succeed();
    }

    private static List<String> described(List<?> boxes) {
        List<String> out = new ArrayList<>();
        for (Object o : boxes) out.add(o.toString());
        out.sort(null);
        return out;
    }

    @GameTest(
        timeout = 300,
        description = "a body whose tail would swing into a pillar the short way turns the long way round")
    public static void tailTurnsTheLongWay(TestContext t) {
        EntityCow cow = cow(t, TAIL);
        // North-east of it: the short turn west swings its tail through here.
        t.fill(1, 0, -2, 2, 1, -1, Blocks.stone);
        t.always("its tail stays out of the pillar", () -> clear(cow, TAIL));
        t.sequence()
            .waitUntil("its brain is up", () -> Hosts.brainOf(cow) != null, 20)
            .waitUntil("it faces west", () -> {
                controls(cow).move()
                    .face(90f, 0f);
                return Math.abs(Angles.difference(cow.rotationYaw, 90f)) < 1f;
            }, 250)
            .succeed();
    }

    @GameTest(
        timeout = 100,
        description = "a long-tailed body can tell which points it can turn to face and go straight to")
    public static void straightClearKnowsTheWay(TestContext t) {
        EntityCow cow = cow(t, TAIL);
        // North-east of it, as for the long turn; and a wall to its south.
        t.fill(1, 0, -2, 2, 1, -1, Blocks.stone);
        t.fill(-3, 0, 4, 3, 2, 4, Blocks.stone);
        t.sequence()
            .waitTicks(2)
            .then(() -> {
                BodyClearance<EntityCow> clearance = body(TAIL).clearance();
                t.check(
                    clearance.straightClear(cow, t.x(-5), t.y(0), t.z(0), 0, 1, 10),
                    "it can't turn the long way round to go west");
                t.check(
                    !clearance.straightClear(cow, t.x(0), t.y(0), t.z(8), 0, 1, 10),
                    "it thinks it can go through the wall");
                t.check(clearance.fitsAt(cow, clearance.pose(cow)), "it doesn't fit where it stands");
            })
            .succeed();
    }

    /** A tail 2.5 blocks behind, turning about a point halfway to it. */
    private static final BodyShape<EntityCow> PIVOTED_TAIL = new BodyShape<EntityCow>() {

        @Override
        public void parts(EntityCow body, BodyPose pose, Parts out) {
            TAIL.parts(body, pose, out);
        }

        @Override
        public double pivot(EntityCow body) {
            return 1.25;
        }
    };

    @GameTest(timeout = 200, description = "a body with a pivot turns about it, its position swinging round it")
    public static void turnsAboutItsPivot(TestContext t) {
        EntityCow cow = cow(t, PIVOTED_TAIL);
        double[] pivot = new double[2];
        t.sequence()
            .waitUntil("its brain is up", () -> Hosts.brainOf(cow) != null, 20)
            .then(() -> {
                pivot[0] = cow.posX + MathHelper.sin((float) Math.toRadians(cow.rotationYaw)) * 1.25;
                pivot[1] = cow.posZ - MathHelper.cos((float) Math.toRadians(cow.rotationYaw)) * 1.25;
            })
            .waitUntil("it faces west", () -> {
                controls(cow).move()
                    .face(90f, 0f);
                return Math.abs(Angles.difference(cow.rotationYaw, 90f)) < 1f;
            }, 150)
            .then(() -> {
                double x = cow.posX + MathHelper.sin((float) Math.toRadians(cow.rotationYaw)) * 1.25;
                double z = cow.posZ - MathHelper.cos((float) Math.toRadians(cow.rotationYaw)) * 1.25;
                t.check(
                    Math.hypot(x - pivot[0], z - pivot[1]) < .2,
                    "its pivot moved " + Math.hypot(x - pivot[0], z - pivot[1]));
                t.check(Math.hypot(cow.posX - t.x(0), cow.posZ - t.z(0)) > 1, "it turned about its position");
            })
            .succeed();
    }

    @GameTest(timeout = 300, description = "a body walking at a wall stops where its neck meets it")
    public static void neckStopsAtAWall(TestContext t) {
        EntityCow cow = cow(t, NECK);
        t.fill(-3, 0, 4, 3, 2, 4, Blocks.stone);
        t.always("its neck stays out of the wall", () -> clear(cow, NECK));
        t.sequence()
            .waitUntil("its brain is up", () -> Hosts.brainOf(cow) != null, 20)
            .then(
                () -> controls(cow).move()
                    .setWantedPosition(t.x(0), t.y(0), t.z(8), 1.0D))
            .waitTicks(80)
            .then(() -> {
                t.check(cow.posZ - t.z(0) > .3, "it never walked");
                t.check(cow.posZ - t.z(0) < 1.2, "it walked its neck into the wall");
            })
            .succeed();
    }

    @GameTest(
        timeout = 200,
        description = "a head whose neck would turn into a pillar to look at a player looks no further than clear")
    public static void headTurnsOnlyAsFarAsClear(TestContext t) {
        EntityCow cow = cow(t, NECK);
        // Between it and where it looks.
        t.fill(1, 0, 2, 1, 2, 2, Blocks.stone);
        t.always("its neck stays out of the pillar", () -> clear(cow, NECK));
        int[] looked = new int[1];
        t.sequence()
            .waitUntil("its brain is up", () -> Hosts.brainOf(cow) != null, 20)
            .waitUntil("it has looked a second", () -> {
                controls(cow).look()
                    .setLookAt(t.x(2), t.y(1), t.z(5));
                return ++looked[0] > 20;
            }, 40)
            .succeed();
    }
}
