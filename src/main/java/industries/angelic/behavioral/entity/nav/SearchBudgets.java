package industries.angelic.behavioral.entity.nav;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.world.World;

import industries.angelic.behavioral.core.nav.SearchBudget;

/** One {@link SearchBudget} per world, shared by every navigator in it. */
public final class SearchBudgets {

    /** The default allowance: eight walkers searching at full speed at once. */
    public static final int DEFAULT_NODES_PER_TICK = 4000;

    private static final Map<World, SearchBudget> BUDGETS = new WeakHashMap<>();
    private static int nodesPerTick = DEFAULT_NODES_PER_TICK;

    private SearchBudgets() {}

    public static SearchBudget of(World world) {
        return BUDGETS.computeIfAbsent(world, w -> new SearchBudget(nodesPerTick));
    }

    /** Sets every world's allowance, 0 for no limit; budgets start over. */
    public static void setNodesPerTick(int nodes) {
        nodesPerTick = Math.max(0, nodes);
        BUDGETS.clear();
    }

    public static int nodesPerTick() {
        return nodesPerTick;
    }
}
