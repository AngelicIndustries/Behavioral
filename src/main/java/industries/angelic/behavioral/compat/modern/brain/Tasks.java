package industries.angelic.behavioral.compat.modern.brain;

import static industries.angelic.behavioral.compat.modern.brain.MemoryStatus.REGISTERED;
import static industries.angelic.behavioral.compat.modern.brain.MemoryStatus.VALUE_ABSENT;
import static industries.angelic.behavioral.compat.modern.brain.MemoryStatus.VALUE_PRESENT;
import static industries.angelic.behavioral.compat.modern.brain.ModernTask.conditions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.Navigator;
import industries.angelic.behavioral.vanilla.ai.RandomPositions;

/** The common modern brain tasks, named after vanilla's {@code Behavior} classes. */
public final class Tasks {

    private Tasks() {}

    /**
     * {@code MoveToTargetSink}: walks to the walk target by path, following an entity target as it moves, and
     * forgets the target once there. One it can't reach is dropped, with the tick noted in
     * {@link Memories#CANT_REACH_WALK_TARGET_SINCE}. Goes in the core activity.
     */
    public static class MoveToTargetSink<E extends EntityLiving> extends ModernTask<E> {

        private final Navigator navigator;
        private Targets.Walk walking;

        public MoveToTargetSink(NavProfile nav) {
            super(
                conditions(Memories.WALK_TARGET, VALUE_PRESENT, Memories.CANT_REACH_WALK_TARGET_SINCE, REGISTERED),
                150,
                250);
            this.navigator = new Navigator(nav);
        }

        @Override
        protected void start(Agent<E> agent, long now) {
            go(agent);
        }

        @Override
        protected boolean canStillUse(Agent<E> agent, long now) {
            return agent.memory()
                .has(Memories.WALK_TARGET);
        }

        @Override
        protected void tick(Agent<E> agent, long now) {
            Targets.Walk target = agent.memory()
                .get(Memories.WALK_TARGET);
            if (target != walking) {
                go(agent);
            }
            if (!walking.position()
                .isValid(agent.host())) {
                agent.memory()
                    .remove(Memories.WALK_TARGET);
                return;
            }
            Navigator.State state = navigator.update(agent, name());
            if (state == Navigator.State.ARRIVED) {
                agent.memory()
                    .remove(Memories.WALK_TARGET);
                agent.memory()
                    .remove(Memories.CANT_REACH_WALK_TARGET_SINCE);
                return;
            }
            if (state == Navigator.State.FAILED || state == Navigator.State.UNREACHABLE) {
                if (!agent.memory()
                    .has(Memories.CANT_REACH_WALK_TARGET_SINCE)) {
                    agent.memory()
                        .set(Memories.CANT_REACH_WALK_TARGET_SINCE, now);
                }
                agent.memory()
                    .remove(Memories.WALK_TARGET);
                return;
            }
            Move move = navigator.move(walking.speed());
            if (move != null) {
                request(agent, Walker.MOVE, move);
            }
        }

        @Override
        protected void stop(Agent<E> agent, long now) {
            navigator.stop();
            walking = null;
        }

        private void go(Agent<E> agent) {
            walking = agent.memory()
                .get(Memories.WALK_TARGET);
            Targets.Position position = walking.position();
            if (position.entity() != null) {
                navigator.follow(position.entity(), Math.max(1.0, walking.closeEnough()));
            } else {
                navigator.goTo(position.x(), position.y(), position.z(), Math.max(0.5, walking.closeEnough()));
            }
        }
    }

    /** {@code LookAtTargetSink}: looks at the look target while there is one, then forgets it. Goes in core. */
    public static class LookAtTargetSink<E extends EntityLiving> extends ModernTask<E> {

        public LookAtTargetSink() {
            super(conditions(Memories.LOOK_TARGET, VALUE_PRESENT), 45, 90);
        }

        @Override
        protected boolean canStillUse(Agent<E> agent, long now) {
            Targets.Position target = agent.memory()
                .get(Memories.LOOK_TARGET);
            return target != null && target.isValid(agent.host());
        }

        @Override
        protected void tick(Agent<E> agent, long now) {
            Targets.Position target = agent.memory()
                .get(Memories.LOOK_TARGET);
            request(
                agent,
                Walker.LOOK,
                Look.at(target.x(), target.eyeY(), target.z())
                    .withRates(
                        30.0F,
                        agent.host()
                            .getVerticalFaceSpeed()));
        }

        @Override
        protected void stop(Agent<E> agent, long now) {
            agent.memory()
                .remove(Memories.LOOK_TARGET);
        }
    }

    /** {@code RandomStroll}: sets a walk target at a random spot up to 10 blocks off. */
    public static class RandomStroll<E extends EntityCreature> extends ModernTask<E> {

        private final float speed;

        public RandomStroll(float speed) {
            super(conditions(Memories.WALK_TARGET, VALUE_ABSENT));
            this.speed = speed;
        }

        @Override
        protected void start(Agent<E> agent, long now) {
            Vec3 spot = RandomPositions.anywhere(agent.host(), 10, 7);
            if (spot != null) {
                agent.memory()
                    .set(
                        Memories.WALK_TARGET,
                        new Targets.Walk(Targets.Position.at(spot.xCoord, spot.yCoord, spot.zCoord), speed, 0));
            }
        }
    }

    /** {@code DoNothing}: idles for a while, as the quiet choice in a {@link RunOne}. */
    public static class DoNothing<E> extends ModernTask<E> {

        public DoNothing(int minDuration, int maxDuration) {
            super(Collections.emptyMap(), minDuration, maxDuration);
        }

        @Override
        protected boolean canStillUse(Agent<E> agent, long now) {
            return true;
        }
    }

    /**
     * {@code RunOne}: on start picks one of its tasks at random by weight among those that can start, and runs it
     * until it stops.
     */
    public static class RunOne<E> extends ModernTask<E> {

        private final List<ModernTask<E>> options = new ArrayList<>();
        private final List<Integer> weights = new ArrayList<>();
        private ModernTask<E> chosen;

        public RunOne() {
            super(Collections.emptyMap(), Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2);
        }

        public RunOne<E> or(int weight, ModernTask<E> task) {
            options.add(task);
            weights.add(weight);
            return this;
        }

        @Override
        protected List<ModernTask<E>> children() {
            return options;
        }

        @Override
        protected boolean checkExtraStartConditions(Agent<E> agent) {
            return !options.isEmpty();
        }

        @Override
        protected void start(Agent<E> agent, long now) {
            List<Integer> order = new ArrayList<>();
            List<Integer> remaining = new ArrayList<>(weights);
            int total = 0;
            for (int weight : remaining) {
                total += weight;
            }
            // Weighted shuffle: draw without replacement, then try them in that order.
            List<Integer> indices = new ArrayList<>();
            for (int i = 0; i < options.size(); i++) {
                indices.add(i);
            }
            while (!indices.isEmpty() && total > 0) {
                int roll = agent.random()
                    .nextInt(total);
                for (int i = 0; i < indices.size(); i++) {
                    int weight = remaining.get(i);
                    if (roll < weight) {
                        order.add(indices.remove(i));
                        total -= remaining.remove(i);
                        break;
                    }
                    roll -= weight;
                }
            }
            chosen = null;
            for (int index : order) {
                ModernTask<E> option = options.get(index);
                if (option.tryStart(agent, now)) {
                    chosen = option;
                    break;
                }
            }
        }

        @Override
        protected boolean canStillUse(Agent<E> agent, long now) {
            return chosen != null && chosen.state() == State.RUNNING;
        }

        @Override
        protected void tick(Agent<E> agent, long now) {
            chosen.tickOrStop(agent, now);
        }

        @Override
        protected void stop(Agent<E> agent, long now) {
            if (chosen != null && chosen.state() == State.RUNNING) {
                chosen.doStop(agent, now);
            }
            chosen = null;
        }

        @Override
        protected boolean timedOut(long now) {
            return false;
        }
    }

    /**
     * {@code SetEntityLookTarget}, with vanilla's usual {@code RunSometimes} folded in: now and then looks at the
     * nearest entity within range that passes the test.
     */
    public static class SetEntityLookTarget<E extends EntityLiving> extends ModernTask<E> {

        private final Predicate<EntityLivingBase> test;
        private final double range;
        private final float chance;
        private EntityLivingBase found;

        public SetEntityLookTarget(Predicate<EntityLivingBase> test, double range, float chance) {
            super(conditions(Memories.LOOK_TARGET, VALUE_ABSENT, Memories.NEAREST_LIVING_ENTITIES, VALUE_PRESENT));
            this.test = test;
            this.range = range;
            this.chance = chance;
        }

        @Override
        protected boolean checkExtraStartConditions(Agent<E> agent) {
            if (agent.random()
                .nextFloat() >= chance) {
                return false;
            }
            found = null;
            for (EntityLivingBase entity : agent.memory()
                .get(Memories.NEAREST_LIVING_ENTITIES)) {
                if (test.test(entity) && agent.host()
                    .getDistanceSqToEntity(entity) <= range * range) {
                    found = entity;
                    return true;
                }
            }
            return false;
        }

        @Override
        protected void start(Agent<E> agent, long now) {
            agent.memory()
                .set(Memories.LOOK_TARGET, Targets.Position.of(found));
        }
    }

    /**
     * {@code AnimalPanic}: while it remembers being hurt, runs to random spots up to 5 blocks off at {@code speed},
     * for five or six seconds, dropping any attack.
     */
    public static class AnimalPanic<E extends EntityCreature> extends ModernTask<E> {

        private final float speed;

        public AnimalPanic(float speed) {
            super(conditions(Memories.HURT_BY_ENTITY, VALUE_PRESENT), 100, 120);
            this.speed = speed;
        }

        @Override
        protected boolean canStillUse(Agent<E> agent, long now) {
            return true;
        }

        @Override
        protected void start(Agent<E> agent, long now) {
            agent.memory()
                .set(Memories.IS_PANICKING, true);
            agent.memory()
                .remove(Memories.ATTACK_TARGET);
        }

        @Override
        protected void tick(Agent<E> agent, long now) {
            if (agent.memory()
                .has(Memories.WALK_TARGET)) {
                return;
            }
            E mob = agent.host();
            EntityLivingBase cause = agent.memory()
                .get(Memories.HURT_BY_ENTITY);
            Vec3 spot = cause != null
                ? RandomPositions.awayFrom(mob, 5, 4, Vec3.createVectorHelper(cause.posX, cause.posY, cause.posZ))
                : RandomPositions.anywhere(mob, 5, 4);
            if (spot != null) {
                agent.memory()
                    .set(
                        Memories.WALK_TARGET,
                        new Targets.Walk(Targets.Position.at(spot.xCoord, spot.yCoord, spot.zCoord), speed, 0));
            }
        }

        @Override
        protected void stop(Agent<E> agent, long now) {
            agent.memory()
                .remove(Memories.IS_PANICKING);
        }
    }

    /** {@code StartAttacking}: picks an attack target with {@code finder} when it has none. */
    public static class StartAttacking<E extends EntityLiving> extends ModernTask<E> {

        private final Function<Agent<E>, EntityLivingBase> finder;

        public StartAttacking(Function<Agent<E>, EntityLivingBase> finder) {
            super(conditions(Memories.ATTACK_TARGET, VALUE_ABSENT));
            this.finder = finder;
        }

        @Override
        protected void start(Agent<E> agent, long now) {
            agent.memory()
                .set(Memories.ATTACK_TARGET, finder.apply(agent));
        }
    }

    /** {@code StopAttackingIfTargetInvalid}: drops a target that died, left, or got farther than its follow range. */
    public static class StopAttackingIfTargetInvalid<E extends EntityLiving> extends ModernTask<E> {

        public StopAttackingIfTargetInvalid() {
            super(conditions(Memories.ATTACK_TARGET, VALUE_PRESENT));
        }

        @Override
        protected void start(Agent<E> agent, long now) {
            E mob = agent.host();
            EntityLivingBase target = agent.memory()
                .get(Memories.ATTACK_TARGET);
            double range = NavProfile.WALKER.range(mob);
            if (!target.isEntityAlive() || target.worldObj != mob.worldObj
                || mob.getDistanceSqToEntity(target) > range * range) {
                agent.memory()
                    .remove(Memories.ATTACK_TARGET);
            }
        }
    }

    /**
     * {@code SetWalkTargetFromAttackTargetIfTargetOutOfReach}: walks at the attack target until within reach and in
     * sight, looking at it.
     */
    public static class SetWalkTargetFromAttackTarget<E extends EntityLiving> extends ModernTask<E> {

        private final float speed;

        public SetWalkTargetFromAttackTarget(float speed) {
            super(
                conditions(
                    Memories.ATTACK_TARGET,
                    VALUE_PRESENT,
                    Memories.WALK_TARGET,
                    REGISTERED,
                    Memories.LOOK_TARGET,
                    REGISTERED));
            this.speed = speed;
        }

        @Override
        protected void start(Agent<E> agent, long now) {
            E mob = agent.host();
            EntityLivingBase target = agent.memory()
                .get(Memories.ATTACK_TARGET);
            agent.memory()
                .set(Memories.LOOK_TARGET, Targets.Position.of(target));
            if (MeleeAttack.inReach(mob, target) && mob.getEntitySenses()
                .canSee(target)) {
                agent.memory()
                    .remove(Memories.WALK_TARGET);
            } else {
                agent.memory()
                    .set(Memories.WALK_TARGET, new Targets.Walk(Targets.Position.of(target), speed, 0));
            }
        }
    }

    /** {@code MeleeAttack}: hits the attack target when in reach and sight, then cools down. */
    public static class MeleeAttack<E extends EntityLiving> extends ModernTask<E> {

        private final int cooldown;

        public MeleeAttack(int cooldown) {
            super(
                conditions(
                    Memories.ATTACK_TARGET,
                    VALUE_PRESENT,
                    Memories.ATTACK_COOLING_DOWN,
                    VALUE_ABSENT,
                    Memories.LOOK_TARGET,
                    REGISTERED));
            this.cooldown = cooldown;
        }

        /** Vanilla's melee reach: twice the mob's width, plus the target's. */
        static boolean inReach(EntityLiving mob, EntityLivingBase target) {
            double reach = mob.width * 2.0F * mob.width * 2.0F + target.width;
            return mob.getDistanceSq(target.posX, target.boundingBox.minY, target.posZ) <= reach;
        }

        @Override
        protected boolean checkExtraStartConditions(Agent<E> agent) {
            E mob = agent.host();
            EntityLivingBase target = agent.memory()
                .get(Memories.ATTACK_TARGET);
            return inReach(mob, target) && mob.getEntitySenses()
                .canSee(target);
        }

        @Override
        protected void start(Agent<E> agent, long now) {
            E mob = agent.host();
            EntityLivingBase target = agent.memory()
                .get(Memories.ATTACK_TARGET);
            agent.memory()
                .set(Memories.LOOK_TARGET, Targets.Position.of(target));
            mob.swingItem();
            mob.attackEntityAsMob(target);
            agent.memory()
                .setFor(Memories.ATTACK_COOLING_DOWN, true, cooldown);
        }
    }

    /** Keys and statuses for a task's entry conditions, for tasks written outside this class. */
    public static Map<Key<?>, MemoryStatus> when(Object... keysAndStatuses) {
        return conditions(keysAndStatuses);
    }
}
