package industries.angelic.behavioral.entity.nav;

import java.util.function.Function;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Cell;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;
import industries.angelic.behavioral.host.Hosts;

/** Paths for bodies that can't turn on the spot, and for big bodies that keep off walls. */
public final class LongBodyGameTests {

    /** Minecraft yaw facing +x. */
    private static final float EAST = -90;

    private LongBodyGameTests() {}

    /** A behaviour whose only node is a task made per mob. */
    private static <E extends EntityLiving> Behavior<E> just(Function<String, Task<E>> task) {
        return Behavior.<E>builder(Nodes.action("test", task::apply))
            .build();
    }

    /**
     * A pig zombie facing {@code yaw} that goes to a point with a navigator on {@code nav}, arriving facing
     * {@code goalYaw} or any way.
     */
    private static EntityPigZombie walker(TestContext t, NavProfile nav, double x, double z, float yaw, double goalX,
        double goalZ, float goalYaw, int[] arrived) {
        EntityPigZombie mob = t.spawn(EntityPigZombie::new, x, z);
        mob.setLocationAndAngles(mob.posX, mob.posY, mob.posZ, yaw, 0);
        mob.rotationYawHead = mob.renderYawOffset = mob.prevRotationYaw = yaw;
        Hosts.drive(mob, just(path -> new Task<EntityPigZombie>(path) {

            private final Navigator navigator = new Navigator(nav);

            @Override
            protected void onStart(Agent<EntityPigZombie> agent) {
                if (Float.isNaN(goalYaw)) {
                    navigator.goTo(t.x(goalX), t.y(0), t.z(goalZ), 1.0);
                } else {
                    navigator.goTo(t.x(goalX), t.y(0), t.z(goalZ), 1.0, goalYaw);
                }
            }

            @Override
            protected Status onTick(Agent<EntityPigZombie> agent) {
                if (navigator.update(agent, path()) == Navigator.State.ARRIVED && arrived[0] == 0) {
                    arrived[0] = (int) t.tick() + 1;
                }
                Move move = navigator.move(1.0f);
                if (move != null) {
                    request(agent, Walker.MOVE, move);
                }
                return Status.RUNNING;
            }
        }));
        return mob;
    }

    private static float off(float yaw, float from) {
        return Math.abs(MathHelper.wrapAngleTo180_float(yaw - from));
    }

    /** Block coordinates of a spot in the test, for placing with metadata. */
    private static int bx(TestContext t, int dx) {
        return MathHelper.floor_double(t.x(dx));
    }

    private static int bz(TestContext t, int dz) {
        return MathHelper.floor_double(t.z(dz));
    }

    @GameTest(
        timeout = 20,
        description = "a plant that says it lets mobs through but has a tall collision box counts as a fence")
    public static void tallPlantsStandInTheWay(TestContext t) {
        World world = t.world();
        int y = MathHelper.floor_double(t.y(0));
        world.setBlock(bx(t, 0), y, bz(t, 1), Blocks.log, 3, 2);
        // Grown, facing the jungle log south of it
        world.setBlock(bx(t, 0), y, bz(t, 0), Blocks.cocoa, 8, 2);
        world.setBlock(bx(t, 2), y, bz(t, 0), Blocks.carpet, 0, 2);
        world.setBlock(bx(t, 4), y, bz(t, 0), Blocks.flower_pot, 0, 2);
        world.setBlock(bx(t, 6), y, bz(t, 0), Blocks.tallgrass, 1, 2);
        t.check(
            WorldTerrain.classify(world, bx(t, 0), y, bz(t, 0)) == Cell.FENCE,
            "a grown cocoa pod is " + WorldTerrain.classify(world, bx(t, 0), y, bz(t, 0)));
        t.check(
            WorldTerrain.classify(world, bx(t, 2), y, bz(t, 0)) == Cell.OPEN,
            "a carpet is " + WorldTerrain.classify(world, bx(t, 2), y, bz(t, 0)));
        t.check(
            WorldTerrain.classify(world, bx(t, 4), y, bz(t, 0)) == Cell.OPEN,
            "a flower pot is " + WorldTerrain.classify(world, bx(t, 4), y, bz(t, 0)));
        t.check(
            WorldTerrain.classify(world, bx(t, 6), y, bz(t, 0)) == Cell.OPEN,
            "tall grass is " + WorldTerrain.classify(world, bx(t, 6), y, bz(t, 0)));
        t.sequence()
            .succeed();
    }

    @GameTest(timeout = 400, description = "a walker goes round a wall rather than into the cocoa pod in its only gap")
    public static void goesRoundAPlantInTheWay(TestContext t) {
        t.player("Watcher", 0, 20)
            .gameMode(WorldSettings.GameType.CREATIVE);
        World world = t.world();
        int y = MathHelper.floor_double(t.y(0));
        for (int dz = -4; dz <= 4; dz++) for (int dy = 0; dy <= 2; dy++) {
            if (dz != 0) world.setBlock(bx(t, 3), y + dy, bz(t, dz), Blocks.log, 3, 2);
        }
        world.setBlock(bx(t, 3), y, bz(t, 0), Blocks.cocoa, 8, 2);
        int[] arrived = new int[1];
        EntityPigZombie mob = walker(t, NavProfile.WALKER, 0, 0, EAST, 6, 0, Float.NaN, arrived);
        t.always(
            "it keeps out of the pod's cell",
            () -> !(mob.posX > t.x(2.5) && mob.posX < t.x(3.5) && Math.abs(mob.posZ - t.z(0)) < 0.5));
        t.sequence()
            .waitUntil("it arrived", () -> arrived[0] > 0, 380)
            .succeed();
    }

    @GameTest(timeout = 400, description = "a body that turns wide comes round to a point behind it in a loop")
    public static void loopsRoundToAPointBehind(TestContext t) {
        t.player("Watcher", 0, 20)
            .gameMode(WorldSettings.GameType.CREATIVE);
        int[] arrived = new int[1];
        EntityPigZombie mob = walker(t, NavProfile.WALKER.turning(4, false), 0, 0, EAST, -8, 0, Float.NaN, arrived);
        double[] widest = new double[1];
        t.always("tracking", () -> {
            widest[0] = Math.max(widest[0], Math.abs(mob.posZ - t.z(0)));
            return true;
        });
        t.sequence()
            .waitUntil("it arrived", () -> arrived[0] > 0, 380)
            .then(() -> {
                Behavioral.LOG.info("[gametest] loop {} blocks wide, arrived at tick {}", widest[0], arrived[0]);
                // A turning circle of radius 4 takes it at least about that far out to the side.
                t.check(widest[0] >= 3, "it turned nearly on the spot: only " + widest[0] + " blocks out");
            })
            .succeed();
    }

    @GameTest(timeout = 400, description = "a body that turns wide backs out of a dead end too narrow to turn in")
    public static void backsOutOfADeadEnd(TestContext t) {
        t.player("Watcher", 0, 20)
            .gameMode(WorldSettings.GameType.CREATIVE);
        // A corridor three wide along +x, closed at x 8.
        t.fill(-8, 0, -2, 8, 1, -2, Blocks.stonebrick);
        t.fill(-8, 0, 2, 8, 1, 2, Blocks.stonebrick);
        t.fill(8, 0, -1, 8, 1, 1, Blocks.stonebrick);
        int[] arrived = new int[1];
        EntityPigZombie mob = walker(t, NavProfile.WALKER.turning(4, true), 5, 0, EAST, -5, 0, Float.NaN, arrived);
        t.always("it keeps facing the dead end", () -> off(mob.rotationYaw, EAST) <= 60);
        t.sequence()
            .waitUntil("it arrived", () -> arrived[0] > 0, 380)
            .succeed();
    }

    @GameTest(
        timeout = 400,
        description = "a body that turns wide but can turn on the spot turns round in a dead end too narrow to loop in")
    public static void turnsOnTheSpotInADeadEnd(TestContext t) {
        t.player("Watcher", 0, 20)
            .gameMode(WorldSettings.GameType.CREATIVE);
        // A corridor three wide along +x, closed at x 8.
        t.fill(-8, 0, -2, 8, 1, -2, Blocks.stonebrick);
        t.fill(-8, 0, 2, 8, 1, 2, Blocks.stonebrick);
        t.fill(8, 0, -1, 8, 1, 1, Blocks.stonebrick);
        int[] arrived = new int[1];
        EntityPigZombie mob = walker(
            t,
            NavProfile.WALKER.turning(4, false)
                .spinning(),
            5,
            0,
            EAST,
            -5,
            0,
            Float.NaN,
            arrived);
        t.sequence()
            .waitUntil("it arrived", () -> arrived[0] > 0, 380)
            .then(() -> t.check(off(mob.rotationYaw, 90) <= 45, "it came out facing " + mob.rotationYaw))
            .succeed();
    }

    @GameTest(timeout = 400, description = "a body that turns wide arrives facing the way it was asked to")
    public static void arrivesFacingTheWayAsked(TestContext t) {
        t.player("Watcher", 0, 20)
            .gameMode(WorldSettings.GameType.CREATIVE);
        int[] arrived = new int[1];
        float west = 90;
        EntityPigZombie mob = walker(t, NavProfile.WALKER.turning(3, false), -6, 0, EAST, 4, 0, west, arrived);
        t.sequence()
            .waitUntil("it arrived", () -> arrived[0] > 0, 380)
            .then(() -> t.check(off(mob.rotationYaw, west) <= 35, "it arrived facing " + mob.rotationYaw))
            .succeed();
    }

    @GameTest(
        timeout = 400,
        description = "a body that wants room keeps to the middle of a corridor, a plain one hugs the wall")
    public static void roomKeepsToTheMiddle(TestContext t) {
        t.player("Watcher", 0, 20)
            .gameMode(WorldSettings.GameType.CREATIVE);
        // Two corridors seven wide along +x; each walker starts and ends by its north wall.
        t.fill(-14, 0, -9, 14, 1, -9, Blocks.stonebrick);
        t.fill(-14, 0, -1, 14, 1, -1, Blocks.stonebrick);
        t.fill(-14, 0, 1, 14, 1, 1, Blocks.stonebrick);
        t.fill(-14, 0, 9, 14, 1, 9, Blocks.stonebrick);
        int[] plainArrived = new int[1];
        int[] roomyArrived = new int[1];
        EntityPigZombie plain = walker(t, NavProfile.WALKER, -12, -8, EAST, 12, -8, Float.NaN, plainArrived);
        EntityPigZombie roomy = walker(
            t,
            NavProfile.WALKER.roomy(3, 0, 1),
            -12,
            2,
            EAST,
            12,
            2,
            Float.NaN,
            roomyArrived);
        double[] out = new double[2];
        t.always("tracking", () -> {
            out[0] = Math.max(out[0], plain.posZ - t.z(-8));
            out[1] = Math.max(out[1], roomy.posZ - t.z(2));
            return true;
        });
        t.sequence()
            .waitUntil("both arrived", () -> plainArrived[0] > 0 && roomyArrived[0] > 0, 380)
            .then(() -> {
                Behavioral.LOG.info("[gametest] off the wall: plain {}, roomy {}", out[0], out[1]);
                t.check(out[0] < 1, "the plain walker left its wall by " + out[0]);
                t.check(out[1] >= 2, "the roomy walker kept within " + out[1] + " of its wall");
            })
            .succeed();
    }
}
