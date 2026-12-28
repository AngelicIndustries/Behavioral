package industries.angelic.behavioral.entity.body;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * Multipart bodies whose hitboxes reach past their parent's own box. Vanilla only offers a parent's parts to a
 * projectile or the crosshair when the parent's box meets the query, so Behavioral's mixins also look for registered
 * parents within their reach and add the parts that meet it.
 */
public final class MultipartRegistry {

    private static final List<Entry<?>> ENTRIES = new CopyOnWriteArrayList<>();

    private static volatile Function<Entity, AxisAlignedBB> bounds = entity -> entity instanceof PartBounds bounded
        ? bounded.partBounds()
        : null;

    private static final ClassValue<Boolean> HAS_PARTS = new ClassValue<Boolean>() {

        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                for (Class<?> c = type; c != Entity.class; c = c.getSuperclass()) {
                    for (Method method : c.getDeclaredMethods()) {
                        if (method.getParameterTypes().length == 0 && (method.getName()
                            .equals("getParts")
                            || method.getName()
                                .equals("func_70021_al")))
                            return true;
                    }
                }
                return false;
            } catch (LinkageError e) {
                // A signature names a class this side lacks: ask each entity instead.
                return true;
            }
        }
    };

    /** Only the server's thread sets it. */
    private static boolean ownBoxesOnly;

    private MultipartRegistry() {}

    /** Runs a search, on the server's thread, that has no use for parts, as for mobs to push: nothing pushes a part. */
    public static void withoutDistantParts(Runnable search) {
        boolean previous = ownBoxesOnly;
        ownBoxesOnly = true;
        try {
            search.run();
        } finally {
            ownBoxesOnly = previous;
        }
    }

    public static boolean searchesParts(World world) {
        return world.isRemote || !ownBoxesOnly;
    }

    /** Whether entities of this class can have parts: whether it overrides {@code getParts}. */
    public static boolean hasParts(Class<?> type) {
        return HAS_PARTS.get(type);
    }

    /**
     * Register once at initialization for parents that cannot implement PartBounds directly.
     * Return an enclosing box for every part in getParts(), or null to scan the parts individually.
     */
    public static synchronized <T> void registerBounds(Class<T> owner, Function<T, AxisAlignedBB> lookup) {
        Objects.requireNonNull(owner);
        Objects.requireNonNull(lookup);
        Function<Entity, AxisAlignedBB> previous = bounds;
        bounds = entity -> owner.isInstance(entity) ? lookup.apply(owner.cast(entity)) : previous.apply(entity);
    }

    /** A null result means the parent has no broad-phase bounds for this pose. */
    public static AxisAlignedBB partBounds(Entity entity) {
        return bounds.apply(entity);
    }

    /**
     * @param reach how far the parts can be from the parent's box, in blocks
     * @param parts the parent's parts that can be hit now
     */
    public static <T extends Entity> void register(Class<T> parent, double reach,
        Function<T, Iterable<? extends Entity>> parts) {
        if (!(reach >= 0 && Double.isFinite(reach))) throw new IllegalArgumentException("Invalid part reach");
        ENTRIES.add(new Entry<>(Objects.requireNonNull(parent), reach, Objects.requireNonNull(parts)));
    }

    /** Adds to {@code into} the registered parts within {@code bounds} that {@code accept} takes. */
    public static void addParts(World world, AxisAlignedBB bounds, List<Entity> into,
        java.util.function.Predicate<Entity> accept) {
        for (Entry<?> entry : ENTRIES) entry.addParts(world, bounds, into, accept);
    }

    private static final class Entry<T extends Entity> {

        private final Class<T> parent;
        private final double reach;
        private final Function<T, Iterable<? extends Entity>> parts;

        Entry(Class<T> parent, double reach, Function<T, Iterable<? extends Entity>> parts) {
            this.parent = parent;
            this.reach = reach;
            this.parts = parts;
        }

        void addParts(World world, AxisAlignedBB bounds, List<Entity> into,
            java.util.function.Predicate<Entity> accept) {
            for (Object o : world.getEntitiesWithinAABB(parent, bounds.expand(reach, reach, reach))) {
                AxisAlignedBB all = partBounds((Entity) o);
                if (all != null && !all.intersectsWith(bounds)) continue;
                for (Entity part : parts.apply(parent.cast(o)))
                    if (part.boundingBox.intersectsWith(bounds) && !into.contains(part) && accept.test(part))
                        into.add(part);
            }
        }
    }
}
