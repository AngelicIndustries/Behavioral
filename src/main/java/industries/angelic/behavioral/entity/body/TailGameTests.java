package industries.angelic.behavioral.entity.body;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.steer.Chain;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.host.Hosts;

/** A tail that follows its body's path steers round blocks rather than cutting through them. */
public final class TailGameTests {

    private TailGameTests() {}

    @GameTest(
        timeout = 120,
        description = "a tail carried round a corner steers round a pillar inside the turn that a plain chain cuts through")
    public static void steersRoundACorner(TestContext t) {
        t.player("Watcher", 0, -14)
            .gameMode(WorldSettings.GameType.CREATIVE);
        // At the middle of a tight quarter turn from heading south to heading east, which a long tail cuts across.
        t.fill(2, 0, -2, 2, 1, -2, Blocks.stone);
        EntityCow cow = t.spawn(EntityCow::new, 0, -10);
        Hosts.drive(
            cow,
            Behavior.builder(Nodes.parallel("ai", ModernGoals.<EntityCow>controls()))
                .build());
        Tail tail = new Tail(.5, .5, 2.5, new double[] { .3, .3, .3 }, 40);
        Chain plain = new Chain(3, 2.5, 40);
        int[] tick = new int[1];
        boolean[] plainHit = new boolean[1];
        t.always("the tail stays out of the pillar", () -> {
            // South to (0, -2), round a quarter circle of radius 2 to (2, 0), then east, a quarter block a tick.
            int n = tick[0]++;
            double x, z;
            float yaw;
            if (n < 32) {
                x = 0;
                z = -10 + n * .25;
                yaw = 0;
            } else if (n < 45) {
                double a = (n - 32) / 12.0 * Math.PI / 2;
                x = 2 - 2 * Math.cos(a);
                z = -2 + 2 * Math.sin(a);
                yaw = (float) -Math.toDegrees(a);
            } else {
                x = 2 + (n - 44) * .25;
                z = 0;
                yaw = -90;
            }
            cow.setLocationAndAngles(t.x(x), t.y(0), t.z(z), yaw, 0);
            cow.rotationYawHead = cow.renderYawOffset = yaw;
            tail.update(cow);
            double yr = Math.toRadians(yaw);
            double ax = cow.posX + Math.sin(yr) * .5, az = cow.posZ - Math.cos(yr) * .5;
            if (n == 0) plain.reset(ax, cow.posY + .5, az, yaw);
            else plain.follow(ax, cow.posY + .5, az, yaw, 0);
            for (int i = 1; i <= 3; i++) {
                double px = plain.x(i), py = plain.y(i), pz = plain.z(i);
                if (!cow.worldObj
                    .func_147461_a(
                        AxisAlignedBB.getBoundingBox(px - .29, py - .29, pz - .29, px + .29, py + .29, pz + .29))
                    .isEmpty()) plainHit[0] = true;
            }
            boolean[] clear = { true };
            tail.parts(new BodyPose(cow.posX, cow.posY, cow.posZ, yaw, 0, 0, 0), null, new BodyShape.Parts() {

                @Override
                public void add(double a, double b, double c, double d, double e, double f) {
                    if (!cow.worldObj
                        .func_147461_a(
                            AxisAlignedBB.getBoundingBox(
                                cow.posX + a + .02,
                                cow.posY + b + .02,
                                cow.posZ + c + .02,
                                cow.posX + d - .02,
                                cow.posY + e - .02,
                                cow.posZ + f - .02))
                        .isEmpty()) clear[0] = false;
                }

                @Override
                public void none() {}
            });
            return clear[0];
        });
        t.sequence()
            .waitTicks(70)
            .then(() -> t.check(plainHit[0], "a plain chain never reached the pillar, so the scene tests nothing"))
            .succeed();
    }

    @GameTest(
        timeout = 260,
        description = "a tail left bent behind a still body eases straight, except where a block stands in the way")
    public static void straightensBehindAStillBody(TestContext t) {
        t.player("Watcher", 0, -14)
            .gameMode(WorldSettings.GameType.CREATIVE);
        // Straight behind the second body, a wall its tail can't swing into.
        t.fill(-6, 0, 3, 6, 3, 3, Blocks.stone);
        EntityCow free = t.spawn(EntityCow::new, -8, -6), walled = t.spawn(EntityCow::new, 0, 0);
        for (EntityCow cow : new EntityCow[] { free, walled }) Hosts.drive(
            cow,
            Behavior.builder(Nodes.parallel("ai", ModernGoals.<EntityCow>controls()))
                .build());
        Tail freeTail = new Tail(.5, .5, 1, new double[] { .3, .3, .3 }, 40),
            walledTail = new Tail(.5, .5, 1, new double[] { .3, .3, .3 }, 40);
        int[] tick = new int[1];
        t.always("the walled tail stays out of the wall", () -> {
            // Each turns on the spot from facing south to facing north, so its tail trails round to one side, then
            // holds still.
            int n = tick[0]++;
            float yaw = Math.min(n, 30) * 6f;
            for (EntityCow cow : new EntityCow[] { free, walled }) {
                cow.setLocationAndAngles(cow.posX, cow.posY, cow.posZ, yaw, 0);
                cow.rotationYawHead = cow.renderYawOffset = yaw;
            }
            freeTail.update(free);
            walledTail.update(walled);
            for (int i = 1; i <= 3; i++) {
                double x = walledTail.x(i), y = walledTail.y(i), z = walledTail.z(i);
                if (!walled.worldObj
                    .func_147461_a(AxisAlignedBB.getBoundingBox(x - .25, y - .25, z - .25, x + .25, y + .25, z + .25))
                    .isEmpty()) return false;
            }
            return true;
        });
        t.sequence()
            .waitTicks(31)
            .then(
                () -> t.check(
                    Math.abs(freeTail.x(3) - freeTail.x(0)) > 1,
                    "the turn left its tail straight, so the scene tests nothing"))
            .waitTicks(200)
            .then(() -> {
                // Facing north, straight behind is south: along +z from where it starts.
                t.check(
                    Math.abs(freeTail.x(3) - freeTail.x(0)) < .3 && freeTail.z(3) - freeTail.z(0) > 2.8,
                    "its tail still lies " + (freeTail.x(3) - freeTail.x(0)) + " to the side");
                t.check(walledTail.z(3) - walledTail.z(0) < 2.5, "the walled tail lies straight through the wall");
            })
            .succeed();
    }
}
