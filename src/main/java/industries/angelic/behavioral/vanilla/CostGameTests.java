package industries.angelic.behavioral.vanilla;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;

/** What ported mobs cost the server next to the same mobs on vanilla AI. */
public final class CostGameTests {

    private static final int PHASE_TICKS = 200;

    private CostGameTests() {}

    @GameTest(timeout = 1000, description = "a crowd of ported mobs costs the server about what vanilla's do")
    public static void portsCostAboutWhatVanillaDoes(TestContext t) {
        List<EntityLiving> crowd = new ArrayList<>();
        double[] mean = new double[4];
        TestContext.Sequence sequence = t.sequence();
        for (int phase = 0; phase < 4; phase++) {
            int index = phase;
            boolean vanilla = phase % 2 == 0;
            sequence.then(() -> {
                for (EntityLiving mob : crowd) {
                    mob.setDead();
                }
                crowd.clear();
                spawnCrowd(t, crowd, vanilla);
            })
                .waitTicks(PHASE_TICKS)
                .then(() -> mean[index] = meanTickMillis());
        }
        sequence.then(() -> {
            // The first two phases warm the JIT up; the last two are compared.
            String report = String.format(
                Locale.ROOT,
                "mean server tick with 90 mobs: vanilla %.3f ms, ported %.3f ms (warm-up %.3f / %.3f)",
                mean[2],
                mean[3],
                mean[0],
                mean[1]);
            Behavioral.LOG.info("[gametest] {}", report);
            t.check(mean[3] <= mean[2] * 1.5 + 0.5, report);
        })
            .succeed();
    }

    private static void spawnCrowd(TestContext t, List<EntityLiving> crowd, boolean vanilla) {
        for (int i = 0; i < 90; i++) {
            double dx = -18 + (i % 10) * 4;
            double dz = -18 + (i / 10) * 4;
            Function<World, ? extends EntityLiving> factory = i < 40 ? EntityCow::new
                : i < 60 ? EntityWolf::new : CostGameTests::helmetedZombie;
            crowd.add(vanilla ? t.spawnVanilla(factory, dx, dz) : t.spawn(factory, dx, dz));
        }
    }

    /** A zombie that doesn't burn in the test's daylight. */
    private static EntityZombie helmetedZombie(World world) {
        EntityZombie zombie = new EntityZombie(world);
        zombie.setCurrentItemOrArmor(4, new ItemStack(Items.diamond_helmet));
        return zombie;
    }

    private static double meanTickMillis() {
        long[] times = MinecraftServer.getServer().tickTimeArray;
        long total = 0;
        for (long time : times) {
            total += time;
        }
        return total / (double) times.length / 1e6;
    }
}
