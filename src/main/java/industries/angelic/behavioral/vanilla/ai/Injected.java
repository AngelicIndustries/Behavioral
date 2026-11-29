package industries.angelic.behavioral.vanilla.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.world.World;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.decide.GoalSelector;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.host.HelperWishes;

/**
 * Goals other mods add to a vanilla mob, run beside its port. A native port stands in for the goals vanilla's
 * constructor adds; anything more in the mob's own task lists was put there by another mod, usually when the mob
 * joined the world, and would otherwise be dropped. To tell them apart, a spare mob of the same class is built once
 * and its goals counted by class; goals past those counts are the injected ones. Each runs as a {@link ForeignGoal}
 * at its own priority, with its own mutex bits as flags, after the port's goals.
 */
public final class Injected {

    private static final Map<Class<?>, Map<Class<?>, Integer>> VANILLA = new ConcurrentHashMap<>();
    /** Mob classes and lists whose injected goals were logged, so each is named once. */
    private static final java.util.Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private Injected() {}

    /** The injected goals of the mob's {@code tasks}, for {@link GoalSelector#withExtras}. */
    public static <E extends EntityLiving> Function<Agent<E>, List<GoalSelector.Extra<E>>> tasks() {
        return agent -> find(agent.host(), false);
    }

    /** The injected goals of the mob's {@code targetTasks}. */
    public static <E extends EntityLiving> Function<Agent<E>, List<GoalSelector.Extra<E>>> targetTasks() {
        return agent -> find(agent.host(), true);
    }

    private static <E extends EntityLiving> List<GoalSelector.Extra<E>> find(E entity, boolean targets) {
        Map<Class<?>, Integer> vanilla = VANILLA
            .computeIfAbsent(entity.getClass(), type -> count(type, entity.worldObj));
        if (vanilla == null) {
            return Collections.emptyList();
        }
        Map<Class<?>, Integer> remaining = new HashMap<>(vanilla);
        List<GoalSelector.Extra<E>> found = new ArrayList<>();
        List<String> injectedClasses = new ArrayList<>();
        EntityAITasks tasks = targets ? entity.targetTasks : entity.tasks;
        // Target goals and goals keep separate counts: the key carries which list it came from.
        for (Object o : tasks.taskEntries) {
            EntityAITasks.EntityAITaskEntry entry = (EntityAITasks.EntityAITaskEntry) o;
            Class<?> key = key(entry.action.getClass(), targets);
            int left = remaining.getOrDefault(key, 0);
            if (left > 0) {
                remaining.put(key, left - 1);
                continue;
            }
            EntityAIBase action = entry.action;
            injectedClasses.add(
                action.getClass()
                    .getName());
            String name = "injected." + action.getClass()
                .getSimpleName()
                .replace("EntityAI", "")
                .toLowerCase(Locale.ROOT) + "." + found.size();
            found.add(
                new GoalSelector.Extra<>(
                    entry.priority,
                    action.getMutexBits(),
                    name,
                    path -> new ForeignGoal<>(path, action)));
        }
        if (!found.isEmpty() && LOGGED.add(
            entity.getClass()
                .getName() + (targets ? " targetTasks" : " tasks"))) {
            Behavioral.LOG.info(
                "{} has goals other mods added to its {}, which run beside its port: {}",
                entity.getClass()
                    .getSimpleName(),
                targets ? "targetTasks" : "tasks",
                injectedClasses);
        }
        return found;
    }

    /** Builds a spare mob of the class and counts its goals by class, or returns null if it can't be built. */
    private static Map<Class<?>, Integer> count(Class<?> type, World world) {
        try {
            EntityLiving spare = (EntityLiving) type.getConstructor(World.class)
                .newInstance(world);
            Map<Class<?>, Integer> counts = new HashMap<>();
            for (boolean targets : new boolean[] { false, true }) {
                for (Object o : (targets ? spare.targetTasks : spare.tasks).taskEntries) {
                    counts
                        .merge(key(((EntityAITasks.EntityAITaskEntry) o).action.getClass(), targets), 1, Integer::sum);
                }
            }
            return counts;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Behavioral.LOG.warn("Can't tell {}'s own goals from injected ones; injected goals won't run", type, e);
            return null;
        }
    }

    /** Target goals count apart from goals of the same class; a marker subclass stands for "in targetTasks". */
    private static Class<?> key(Class<?> type, boolean targets) {
        return targets ? TargetKey.of(type) : type;
    }

    /** Distinct keys for classes counted in {@code targetTasks}. */
    private static final class TargetKey {

        private static final Map<Class<?>, Class<?>> KEYS = new ConcurrentHashMap<>();

        static Class<?> of(Class<?> type) {
            // A goal class never doubles as its own target key, so an array class of it serves as the marker.
            return KEYS.computeIfAbsent(
                type,
                t -> java.lang.reflect.Array.newInstance(t, 0)
                    .getClass());
        }
    }

    /**
     * A vanilla {@code EntityAIBase} run as a goal: its own start, continue, update and reset, its mutex bits as
     * flags. What it tells the vanilla helpers becomes this goal's requests for the channels its flags claim; a goal
     * that claims movement also keeps the vanilla navigator going, as the AI tick it no longer runs in would.
     */
    public static final class ForeignGoal<E extends EntityLiving> extends Goal<E> {

        private final EntityAIBase action;

        public ForeignGoal(String path, EntityAIBase action) {
            super(path);
            this.action = action;
        }

        @Override
        public int flags() {
            return action.getMutexBits();
        }

        @Override
        public boolean canStart(Agent<E> agent) {
            return action.shouldExecute();
        }

        @Override
        public boolean canContinue(Agent<E> agent) {
            return action.continueExecuting();
        }

        @Override
        public boolean isInterruptible() {
            return action.isInterruptible();
        }

        @Override
        protected void onStart(Agent<E> agent) {
            action.startExecuting();
        }

        @Override
        protected void update(Agent<E> agent) {
            E entity = agent.host();
            action.updateTask();
            int flags = action.getMutexBits();
            if ((flags & GoalSelector.Flags.MOVE) != 0) {
                entity.getNavigator()
                    .onUpdateNavigation();
                Move move = HelperWishes.move(entity);
                if (move != null) {
                    request(agent, Walker.MOVE, move);
                }
            }
            if ((flags & GoalSelector.Flags.LOOK) != 0) {
                Look look = HelperWishes.look(entity);
                if (look != null) {
                    request(agent, Walker.LOOK, look);
                }
            }
        }

        @Override
        protected void onHalt(Agent<E> agent) {
            action.resetTask();
            if ((action.getMutexBits() & GoalSelector.Flags.MOVE) != 0) {
                agent.host()
                    .getNavigator()
                    .clearPathEntity();
            }
        }
    }
}
