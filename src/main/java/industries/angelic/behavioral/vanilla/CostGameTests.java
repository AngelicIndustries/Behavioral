package industries.angelic.behavioral.vanilla;

import java.util.function.Function;
import java.util.function.IntFunction;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.world.World;

import industries.angelic.behavioral.gametest.CrowdCost;
import industries.angelic.behavioral.gametest.GameTest;
import industries.angelic.behavioral.gametest.TestContext;

/** What ported mobs cost the server next to the same mobs on vanilla AI. */
public final class CostGameTests {

    private CostGameTests() {}

    @GameTest(
        timeout = CrowdCost.TIMEOUT,
        description = "a crowd of ported mobs costs the server about what vanilla's do")
    public static void portsCostAboutWhatVanillaDoes(TestContext t) {
        IntFunction<Function<World, ? extends EntityLiving>> crowd = i -> i < 40 ? EntityCow::new
            : i < 60 ? EntityWolf::new : CrowdCost::zombie;
        t.replace("minecraft.cow");
        t.replace("minecraft.wolf");
        t.replace("minecraft.zombie");
        CrowdCost.check(t, 90, 1.5, crowd, crowd);
    }

    @GameTest(timeout = CrowdCost.TIMEOUT, description = "a hundred ported zombies fight for what vanilla's cost")
    public static void zombiesFightForWhatVanillasCost(TestContext t) {
        t.replace("minecraft.zombie");
        CrowdCost.check(t, 100, 1.5, CrowdCost::zombie);
    }
}
