package industries.angelic.behavioral.entity.nav;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.EntityLiving;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.nav.Goal;
import industries.angelic.behavioral.core.nav.Mobility;
import industries.angelic.behavioral.core.nav.PathFollower;
import industries.angelic.behavioral.core.nav.Search;

/** Coalesce identical point requests made in the same world tick. No paths are cached across ticks. */
final class GroundRoutes {

    private static final ThreadLocal<Map<World, GroundRoutes>> WORLDS = ThreadLocal.withInitial(WeakHashMap::new);
    private final Map<Key, WeakReference<Plan>> plans = new HashMap<>();
    private long tick;

    // Same immutable mobility instance, same dimensions, search parameters and exact endpoints.
    private static final class Key {

        final Mobility rules;
        final double[] parameters;

        Key(Mobility rules, double... parameters) {
            this.rules = rules;
            this.parameters = parameters;
        }

        @Override
        public int hashCode() {
            return 31 * rules.hashCode() + Arrays.hashCode(parameters);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && rules == key.rules && Arrays.equals(parameters, key.parameters);
        }
    }

    static final class Plan {

        private final double x, startY, z, range;
        private final float width, height;
        Search search;
        Mobility mobility;
        Goal goal;
        double y;
        long steppedAt = Long.MIN_VALUE;
        int waited;
        private PathFollower.Lookahead first;
        private long resultTick;

        PathFollower.Lookahead firstStep(long now) {
            if (first == null || resultTick != now) {
                first = new PathFollower.Lookahead();
                resultTick = now;
            }
            return first;
        }

        Plan(EntityLiving body, double range) {
            this.range = range;
            x = body.posX;
            startY = body.boundingBox.minY;
            z = body.posZ;
            width = body.width;
            height = body.height;
        }

        boolean matches(EntityLiving body, NavProfile profile) {
            return body.posX == x && body.boundingBox.minY == startY
                && body.posZ == z
                && body.width == width
                && body.height == height
                && profile.range(body) == range;
        }
    }

    static Plan request(EntityLiving body, NavProfile profile, double x, double y, double z, double radius) {
        GroundRoutes routes = WORLDS.get()
            .computeIfAbsent(body.worldObj, w -> new GroundRoutes());
        long now = body.worldObj.getTotalWorldTime();
        if (routes.tick != now) {
            routes.tick = now;
            routes.plans.clear();
        }
        Key key = new Key(
            profile.mobility(),
            profile.range(body),
            profile.maxNodes(),
            profile.nodesPerTick(),
            profile.weight(),
            body.width,
            body.height,
            body.posX,
            body.boundingBox.minY,
            body.posZ,
            x,
            y,
            z,
            radius);
        WeakReference<Plan> ref = routes.plans.get(key);
        Plan plan = ref == null ? null : ref.get();
        if (plan == null) {
            plan = new Plan(body, profile.range(body));
            routes.plans.put(key, new WeakReference<>(plan));
        }
        return plan;
    }
}
