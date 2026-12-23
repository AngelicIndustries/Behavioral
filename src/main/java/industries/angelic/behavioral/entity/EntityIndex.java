package industries.angelic.behavioral.entity;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import industries.angelic.behavioral.entity.body.MultipartRegistry;

/**
 * A world's entities by class, as an entity component system keeps its archetypes. A search for villagers among a
 * thousand zombies goes through the villagers there are, where vanilla goes through every entity of every chunk
 * nearby. {@link industries.angelic.behavioral.mixins.early.minecraft.MixinWorld} keeps it and asks it for all mods.
 */
public final class EntityIndex {

    /** With more candidates than this, looking through the chunks nearby is likely cheaper. */
    private static final int FEW = 32;

    /** Whether other bodies may be stopped by an entity of a class, as by a boat. */
    private static final ClassValue<Boolean> SOLID = overriding("getBoundingBox", "func_70046_E");
    /** Whether a class is stopped by entities others walk through, as a minecart is. */
    private static final ClassValue<Boolean> STOPPED = overriding("getCollisionBox", "func_70114_g");

    private final Set<Entity> solid = Collections.newSetFromMap(new IdentityHashMap<>());
    /** Entities that can have parts but had none when last asked; one is asked again at every move. */
    private final List<Entity> partless = new ArrayList<>();
    private int asked;
    private final Map<Class<?>, List<Entity>> byClass = new HashMap<>();
    /** For each class asked for, the lists of the classes that extend it. */
    private final Map<Class<?>, List<List<Entity>>> matching = new HashMap<>();

    public void add(Entity entity) {
        List<Entity> same = byClass.get(entity.getClass());
        if (same == null) {
            byClass.put(entity.getClass(), same = new ArrayList<>());
            matching.clear();
        }
        same.add(entity);
        if (SOLID.get(entity.getClass())) solid.add(entity);
        else if (MultipartRegistry.hasParts(entity.getClass()) && !settled(entity)) partless.add(entity);
    }

    /** Whether it has parts, which tell whether it is solid. */
    private boolean settled(Entity entity) {
        Entity[] parts = entity.getParts();
        if (parts == null) return false;
        for (Entity part : parts) {
            if (part != null && SOLID.get(part.getClass())) {
                solid.add(entity);
                break;
            }
        }
        return true;
    }

    public void remove(Entity entity) {
        solid.remove(entity);
        partless.removeIf(other -> other == entity);
        List<Entity> same = byClass.get(entity.getClass());
        if (same == null) return;
        // By identity: a respawned player equals the one who died.
        for (int i = same.size() - 1; i >= 0; i--) {
            if (same.get(i) == entity) {
                same.set(i, same.get(same.size() - 1));
                same.remove(same.size() - 1);
                return;
            }
        }
    }

    /** Whether any entity here could stop a mover, so whether its movement has to look for one. */
    public boolean mayStop(Entity mover) {
        if (!partless.isEmpty()) {
            asked = (asked + 1) % partless.size();
            if (settled(partless.get(asked))) partless.remove(asked);
        }
        return !solid.isEmpty() || STOPPED.get(mover.getClass());
    }

    private static ClassValue<Boolean> overriding(String... names) {
        List<String> wanted = Arrays.asList(names);
        return new ClassValue<Boolean>() {

            @Override
            protected Boolean computeValue(Class<?> type) {
                try {
                    for (Class<?> c = type; c != Entity.class && c != null; c = c.getSuperclass()) {
                        for (Method method : c.getDeclaredMethods()) {
                            if (wanted.contains(method.getName())) return true;
                        }
                    }
                    return false;
                } catch (LinkageError e) {
                    // A method names a class that isn't there, such as a client's: assume it does.
                    return true;
                }
            }
        };
    }

    /** What the chunks would find, or null when there are too many candidates for this to be the quicker way. */
    public List<Entity> find(World world, Class<?> type, AxisAlignedBB box, IEntitySelector selector) {
        List<List<Entity>> lists = matching.get(type);
        if (lists == null) {
            lists = new ArrayList<>();
            for (Map.Entry<Class<?>, List<Entity>> entry : byClass.entrySet()) {
                if (type.isAssignableFrom(entry.getKey())) lists.add(entry.getValue());
            }
            matching.put(type, lists);
        }
        int count = 0;
        for (int i = 0; i < lists.size(); i++) {
            count += lists.get(i)
                .size();
        }
        if (count > FEW) return null;
        List<Entity> found = new ArrayList<>();
        for (int i = 0; i < lists.size(); i++) {
            List<Entity> list = lists.get(i);
            for (int j = 0; j < list.size(); j++) {
                Entity entity = list.get(j);
                if (entity.addedToChunk && entity.boundingBox.intersectsWith(box)
                    && world.blockExists(entity.chunkCoordX << 4, 64, entity.chunkCoordZ << 4)
                    && (selector == null || selector.isEntityApplicable(entity))) found.add(entity);
            }
        }
        return found;
    }
}
