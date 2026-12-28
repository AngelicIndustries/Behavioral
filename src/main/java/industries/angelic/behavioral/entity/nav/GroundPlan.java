package industries.angelic.behavioral.entity.nav;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.EntityLiving;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.nav.Search;
import industries.angelic.behavioral.core.nav.SearchBudget;
import industries.angelic.behavioral.core.nav.Voxel;

/**
 * Walkers asking the same question in one tick can expand one frontier. The first caller each tick spends its
 * allowance. Any other can take over if it leaves. No reference to a navigator, entity or follower is shared.
 * Only ordinary point searches qualify. Their start depends on the rounded cell, their goal on the exact point.
 */
final class GroundPlan {

    private static WeakReference<Batch> latest = new WeakReference<>(null);

    private static final class Batch {

        final World world;
        final long tick;
        final long revision = WorldTerrain.revision();
        final Map<GroundPlan, GroundPlan> plans = new HashMap<>();

        Batch(World world, long tick) {
            this.world = world;
            this.tick = tick;
        }
    }

    private final Ground ground;
    private final long start;
    private final double x, y, z, within, range, weight;
    private final int limit, slice;
    private final SearchBudget budget;

    Search search;
    double settled;
    long revision;
    long asked = Long.MIN_VALUE;
    int waited;

    private GroundPlan(EntityLiving mob, NavProfile profile, Ground ground, SearchBudget budget, double x, double y,
        double z, double within) {
        this.ground = ground;
        this.budget = budget;
        start = cell(mob, ground);
        this.x = x;
        this.y = y;
        this.z = z;
        this.within = within;
        range = profile.range(mob);
        weight = profile.weight();
        limit = profile.maxNodes();
        slice = profile.nodesPerTick();
    }

    static GroundPlan join(EntityLiving mob, NavProfile profile, Ground ground, SearchBudget budget, double x, double y,
        double z, double within) {
        Batch batch = latest.get();
        long tick = mob.worldObj.getTotalWorldTime();
        if (batch == null || batch.world != mob.worldObj
            || batch.tick != tick
            || batch.revision != WorldTerrain.revision()) {
            batch = new Batch(mob.worldObj, tick);
            latest = new WeakReference<>(batch);
        }
        GroundPlan plan = new GroundPlan(mob, profile, ground, budget, x, y, z, within);
        GroundPlan other = batch.plans.putIfAbsent(plan, plan);
        return other == null ? plan : other;
    }

    /** Recheck a body that waited for a grant. It may have been pushed, resized or moved to another world. */
    boolean matches(EntityLiving mob, NavProfile profile, Ground sized, SearchBudget current) {
        // Resizing alternately for large and small walkers can return a new Ground with the same settings.
        return budget == current && sized.footprint() == ground.footprint()
            && sized.height() == ground.height()
            && start == cell(mob, ground)
            && range == profile.range(mob);
    }

    private static long cell(EntityLiving mob, Ground ground) {
        double half = ground.footprint() / 2.0;
        return Voxel.pack(
            Voxel.block(mob.posX - half + 0.5),
            Voxel.block(mob.boundingBox.minY + 0.5),
            Voxel.block(mob.posZ - half + 0.5));
    }

    @Override
    public int hashCode() {
        int h = 31 * Long.hashCode(start) + System.identityHashCode(ground);
        return 31 * (31 * h + Double.hashCode(x)) + Double.hashCode(z);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof GroundPlan)) return false;
        GroundPlan p = (GroundPlan) other;
        return p.ground == ground && p.start == start
            && Double.compare(x, p.x) == 0
            && Double.compare(z, p.z) == 0
            && p.y == y
            && p.within == within
            && p.range == range
            && p.weight == weight
            && p.limit == limit
            && p.slice == slice
            && p.budget == budget;
    }
}
