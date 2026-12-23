package industries.angelic.behavioral.gametest;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.IntFunction;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.host.Hosts;

/**
 * What a crowd costs the server, next to a crowd of as many vanilla mobs in the same run, so a busy machine slows both.
 * Both stand around a player they may fight, thinking every tick. Crowds take turns, and each counts at its cheapest.
 */
public final class CrowdCost {

    /** The timeout a test needs. */
    public static final int TIMEOUT = 2000;
    private static final int ROUNDS = 4;
    private static final int SETTLE_TICKS = 40;
    private static final int PHASE_TICKS = 160;

    private CrowdCost() {}

    /** Passes when {@code n} of a mob cost at most {@code most} times what as many vanilla zombies do. */
    public static void check(TestContext t, int n, double most, Function<World, ? extends EntityLiving> mob) {
        check(t, n, most, i -> mob, i -> CrowdCost::zombie);
    }

    /** The same for mixed crowds, by each mob's place in them; the vanilla ones keep vanilla AI. */
    public static void check(TestContext t, int n, double most,
        IntFunction<Function<World, ? extends EntityLiving>> mobs,
        IntFunction<Function<World, ? extends EntityLiving>> vanilla) {
        t.withoutTraces();
        t.player("Crowded", 0, 0)
            .undying();
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        List<EntityLiving> crowd = new ArrayList<>();
        double[] best = { Double.MAX_VALUE, Double.MAX_VALUE };
        long[] started = new long[1];
        double[] worstThought = new double[1];
        int side = (int) Math.ceil(Math.sqrt(n));
        TestContext.Sequence sequence = t.sequence();
        for (int phase = 0; phase < ROUNDS * 2; phase++) {
            boolean warm = phase >= 2;
            int which = phase % 2;
            sequence.then(() -> {
                for (int i = 0; i < n; i++) {
                    double x = (i % side + 0.5) * 36.0 / side - 18, z = (i / side + 0.5) * 36.0 / side - 18;
                    crowd.add(which == 0 ? t.spawnVanilla(vanilla.apply(i), x, z) : t.spawn(mobs.apply(i), x, z));
                }
            })
                .waitTicks(SETTLE_TICKS)
                .then(() -> started[0] = threads.getCurrentThreadCpuTime())
                .waitTicks(PHASE_TICKS)
                .then(() -> {
                    double millis = (threads.getCurrentThreadCpuTime() - started[0]) / 1e6 / PHASE_TICKS;
                    if (warm) best[which] = Math.min(best[which], millis);
                    for (EntityLiving mob : crowd) {
                        Brain<?> brain = Hosts.brainOf(mob);
                        // Without this a mob whose brain never registered would pass as cheap as vanilla's.
                        t.check(
                            (brain != null) == (which == 1),
                            mob.getCommandSenderName() + (which == 1 ? " has no brain" : " isn't on vanilla AI"));
                        if (warm && brain != null) {
                            worstThought[0] = Math.max(worstThought[0], brain.peakNanos() / 1e6);
                        }
                        mob.setDead();
                    }
                    crowd.clear();
                })
                .waitTicks(2);
        }
        sequence.then(() -> {
            String report = String.format(
                Locale.ROOT,
                "a crowd of %d costs %.2f times vanilla's: %.3f ms a tick against %.3f, slowest single thought %.2f ms",
                n,
                best[1] / best[0],
                best[1],
                best[0],
                worstThought[0]);
            Behavioral.LOG.info("[gametest] {}", report);
            t.check(best[1] <= best[0] * most, report + ", allowed " + most);
        })
            .succeed();
    }

    /** A zombie that doesn't burn in the test's daylight. */
    public static EntityZombie zombie(World world) {
        EntityZombie zombie = new EntityZombie(world);
        zombie.setCurrentItemOrArmor(4, new ItemStack(Items.diamond_helmet));
        return zombie;
    }
}
