package industries.angelic.behavioral.vanilla.ai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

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
 * Goals other mods add to a vanilla mob, run beside its port, and vanilla goals other mods take away, kept off in
 * it. A native port stands in for the goals vanilla's constructor adds. To tell those apart from the rest of the
 * mob's own task lists, a spare mob of the class is built once and its goals counted by class. For each class, the
 * first entries, as many as vanilla adds or the port has goals standing for it (the zombie's door breaking is only
 * added to some zombies), are the port's; entries past those are injected, and run as {@link ForeignGoal}s at their
 * own priority, with their own mutex bits as flags, after the port's goals. A class with fewer entries than vanilla
 * adds was removed by another mod, usually to put its own goal in its place, and that many of the port's goals
 * standing for it are kept off; goals vanilla itself adds or removes by state, like the skeleton's combat goals,
 * don't count.
 */
public final class Injected {

    private static final Map<Class<?>, Map<Class<?>, Integer>> VANILLA = new ConcurrentHashMap<>();
    /** Mob classes and lists already logged, so each is named once. */
    private static final java.util.Set<String> LOGGED = ConcurrentHashMap.newKeySet();
    /**
     * Vanilla goals vanilla itself adds or takes away by state, so a spare mob's count says nothing about removals:
     * the skeleton's melee and bow goals follow its held item, and only some zombies can break doors.
     */
    private static final java.util.Set<Class<?>> STATEFUL = new java.util.HashSet<>(
        java.util.Arrays.asList(
            net.minecraft.entity.ai.EntityAIAttackOnCollide.class,
            net.minecraft.entity.ai.EntityAIArrowAttack.class,
            net.minecraft.entity.ai.EntityAIBreakDoor.class));
    /** The vanilla goal each port goal class stands for. */
    private static final Map<Class<?>, Class<?>> COUNTERPARTS = new HashMap<>();

    static {
        counterpart(Wander.class, net.minecraft.entity.ai.EntityAIWander.class);
        counterpart(LookIdle.class, net.minecraft.entity.ai.EntityAILookIdle.class);
        counterpart(WatchClosest.class, net.minecraft.entity.ai.EntityAIWatchClosest.class);
        counterpart(Panic.class, net.minecraft.entity.ai.EntityAIPanic.class);
        counterpart(Tempt.class, net.minecraft.entity.ai.EntityAITempt.class);
        counterpart(Mate.class, net.minecraft.entity.ai.EntityAIMate.class);
        counterpart(FollowParent.class, net.minecraft.entity.ai.EntityAIFollowParent.class);
        counterpart(EatGrass.class, net.minecraft.entity.ai.EntityAIEatGrass.class);
        counterpart(AvoidEntity.class, net.minecraft.entity.ai.EntityAIAvoidEntity.class);
        counterpart(AttackOnCollide.class, net.minecraft.entity.ai.EntityAIAttackOnCollide.class);
        counterpart(ArrowAttack.class, net.minecraft.entity.ai.EntityAIArrowAttack.class);
        counterpart(LeapAtTarget.class, net.minecraft.entity.ai.EntityAILeapAtTarget.class);
        counterpart(MoveTowardsRestriction.class, net.minecraft.entity.ai.EntityAIMoveTowardsRestriction.class);
        counterpart(FollowOwner.class, net.minecraft.entity.ai.EntityAIFollowOwner.class);
        counterpart(Sit.class, net.minecraft.entity.ai.EntityAISit.class);
        counterpart(Beg.class, net.minecraft.entity.ai.EntityAIBeg.class);
        counterpart(CreeperSwell.class, net.minecraft.entity.ai.EntityAICreeperSwell.class);
        counterpart(HurtByTarget.class, net.minecraft.entity.ai.EntityAIHurtByTarget.class);
        counterpart(NearestAttackableTarget.class, net.minecraft.entity.ai.EntityAINearestAttackableTarget.class);
        counterpart(ControlledByPlayer.class, net.minecraft.entity.ai.EntityAIControlledByPlayer.class);
        counterpart(RunAroundLikeCrazy.class, net.minecraft.entity.ai.EntityAIRunAroundLikeCrazy.class);
        counterpart(Village.MoveThrough.class, net.minecraft.entity.ai.EntityAIMoveThroughVillage.class);
        counterpart(Village.MoveTowardsTarget.class, net.minecraft.entity.ai.EntityAIMoveTowardsTarget.class);
        counterpart(Village.OfferFlower.class, net.minecraft.entity.ai.EntityAILookAtVillager.class);
        counterpart(Village.Defend.class, net.minecraft.entity.ai.EntityAIDefendVillage.class);
        counterpart(OwnerTargets.HurtByOwnersAttacker.class, net.minecraft.entity.ai.EntityAIOwnerHurtByTarget.class);
        counterpart(OwnerTargets.OwnersTarget.class, net.minecraft.entity.ai.EntityAIOwnerHurtTarget.class);
        counterpart(OwnerTargets.NonTamed.class, net.minecraft.entity.ai.EntityAITargetNonTamed.class);
        counterpart(Doors.Open.class, net.minecraft.entity.ai.EntityAIOpenDoor.class);
        counterpart(Doors.Break.class, net.minecraft.entity.ai.EntityAIBreakDoor.class);
        counterpart(Villagers.TradePlayer.class, net.minecraft.entity.ai.EntityAITradePlayer.class);
        counterpart(Villagers.LookAtTradePlayer.class, net.minecraft.entity.ai.EntityAILookAtTradePlayer.class);
        counterpart(Villagers.MoveIndoors.class, net.minecraft.entity.ai.EntityAIMoveIndoors.class);
        counterpart(Villagers.RestrictOpenDoor.class, net.minecraft.entity.ai.EntityAIRestrictOpenDoor.class);
        counterpart(Villagers.Mate.class, net.minecraft.entity.ai.EntityAIVillagerMate.class);
        counterpart(Villagers.FollowGolem.class, net.minecraft.entity.ai.EntityAIFollowGolem.class);
        counterpart(Villagers.Play.class, net.minecraft.entity.ai.EntityAIPlay.class);
        counterpart(Sun.Restrict.class, net.minecraft.entity.ai.EntityAIRestrictSun.class);
        counterpart(Sun.Flee.class, net.minecraft.entity.ai.EntityAIFleeSun.class);
        counterpart(Ocelot.SitOnBlock.class, net.minecraft.entity.ai.EntityAIOcelotSit.class);
        counterpart(Ocelot.Attack.class, net.minecraft.entity.ai.EntityAIOcelotAttack.class);
    }

    private Injected() {}

    private static void counterpart(Class<?> port, Class<?> vanilla) {
        COUNTERPARTS.put(port, vanilla);
    }

    /** The vanilla goal class a port goal stands for, or null; subclasses of port goals stand for the same. */
    static Class<?> counterpartOf(Class<?> port) {
        for (Class<?> c = port; c != null && c != Object.class; c = c.getSuperclass()) {
            Class<?> vanilla = COUNTERPARTS.get(c);
            if (vanilla != null) {
                return vanilla;
            }
        }
        return null;
    }

    /** For the mob's {@code tasks}, for {@link GoalSelector#withExtras}. */
    public static <E extends EntityLiving> BiFunction<Agent<E>, List<Goal<E>>, GoalSelector.Found<E>> tasks() {
        return (agent, declared) -> find(agent.host(), false, declared);
    }

    /** For the mob's {@code targetTasks}. */
    public static <E extends EntityLiving> BiFunction<Agent<E>, List<Goal<E>>, GoalSelector.Found<E>> targetTasks() {
        return (agent, declared) -> find(agent.host(), true, declared);
    }

    private static <E extends EntityLiving> GoalSelector.Found<E> find(E entity, boolean targets,
        List<Goal<E>> declared) {
        Map<Class<?>, Integer> counted = VANILLA
            .computeIfAbsent(entity.getClass(), type -> count(type, entity.worldObj));
        if (counted == null) {
            return GoalSelector.Found.nothing();
        }
        // The spare's counts for this list only.
        Map<Class<?>, Integer> vanilla = new HashMap<>();
        for (Map.Entry<Class<?>, Integer> e : counted.entrySet()) {
            boolean target = e.getKey()
                .isArray();
            if (target == targets) {
                vanilla.put(
                    target ? e.getKey()
                        .getComponentType() : e.getKey(),
                    e.getValue());
            }
        }
        Map<Class<?>, Integer> ported = new HashMap<>();
        for (Goal<E> goal : declared) {
            Class<?> counterpart = counterpartOf(goal.getClass());
            if (counterpart != null) {
                ported.merge(counterpart, 1, Integer::sum);
            }
        }
        EntityAITasks tasks = targets ? entity.targetTasks : entity.tasks;
        Map<Class<?>, Integer> present = new HashMap<>();
        Map<Class<?>, Integer> covered = new HashMap<>();
        List<GoalSelector.Extra<E>> added = new ArrayList<>();
        List<String> injectedClasses = new ArrayList<>();
        for (Object o : tasks.taskEntries) {
            EntityAITasks.EntityAITaskEntry entry = (EntityAITasks.EntityAITaskEntry) o;
            EntityAIBase action = entry.action;
            Class<?> type = action.getClass();
            // Et Futurum substitutes its door goal on join. That goal reads the
            // vanilla navigator, which has no path when Behavioral is walking.
            if (type.getName()
                .equals("ganymedes01.etfuturum.entities.ai.EntityAIOpenCustomDoor")
                && ported.containsKey(net.minecraft.entity.ai.EntityAIOpenDoor.class))
                type = net.minecraft.entity.ai.EntityAIOpenDoor.class;
            present.merge(type, 1, Integer::sum);
            int share = Math.max(vanilla.getOrDefault(type, 0), ported.getOrDefault(type, 0));
            if (covered.getOrDefault(type, 0) < share) {
                covered.merge(type, 1, Integer::sum);
                continue;
            }
            injectedClasses.add(type.getName());
            String name = "injected." + type.getSimpleName()
                .replace("EntityAI", "")
                .toLowerCase(Locale.ROOT) + "." + added.size();
            added.add(
                new GoalSelector.Extra<>(
                    entry.priority,
                    action.getMutexBits(),
                    name,
                    path -> new ForeignGoal<>(path, action)));
        }
        // Vanilla goals another mod took away: keep that many of the port's stand-ins off, the last ones first.
        List<Goal<E>> suppressed = new ArrayList<>();
        List<String> removedClasses = new ArrayList<>();
        for (Map.Entry<Class<?>, Integer> e : vanilla.entrySet()) {
            if (STATEFUL.contains(e.getKey())) {
                continue;
            }
            int missing = e.getValue() - present.getOrDefault(e.getKey(), 0);
            for (int i = declared.size() - 1; i >= 0 && missing > 0; i--) {
                Goal<E> goal = declared.get(i);
                if (counterpartOf(goal.getClass()) == e.getKey() && !suppressed.contains(goal)) {
                    suppressed.add(goal);
                    removedClasses.add(
                        e.getKey()
                            .getName());
                    missing--;
                }
            }
        }
        if ((!added.isEmpty() || !suppressed.isEmpty()) && LOGGED.add(
            entity.getClass()
                .getName() + (targets ? " targetTasks" : " tasks"))) {
            Behavioral.LOG.info(
                "{} {}: goals other mods added, which run beside its port: {}; vanilla goals they removed, whose port goals stay off: {}",
                entity.getClass()
                    .getSimpleName(),
                targets ? "targetTasks" : "tasks",
                injectedClasses,
                removedClasses);
        }
        return new GoalSelector.Found<>(added, suppressed);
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
