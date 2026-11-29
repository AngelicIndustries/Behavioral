package industries.angelic.behavioral.testmob;

import java.util.Random;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Activity;
import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.decide.Consideration;
import industries.angelic.behavioral.core.decide.Curve;
import industries.angelic.behavioral.core.decide.Hysteresis;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.StateMachine;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.core.tune.Param;
import industries.angelic.behavioral.core.tune.Tuning;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Senses;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.reflex.LeaveLiquid;

/**
 * The test cow headbutts a player who hit it, flees from nearby players, and otherwise chooses between grazing,
 * walking and looking around. Hunger rises over time and drives grazing. It swims out of water by reflex.
 * Deliberately small; it exists to exercise the runtime.
 */
public final class TestCowBehavior {

    static final Key<EntityPlayer> THREAT = Key.of("threat", EntityPlayer.class, Persistence.REDERIVE);
    static final Key<Float> HUNGER = Key.of("hunger", Float.class, Persistence.PERSIST);
    static final Key<Integer> GRAZES = Key.of("grazes", Integer.class, Persistence.PERSIST);
    /** Who hurt the cow, remembered for ten seconds after the last hit. */
    static final Key<EntityLivingBase> ATTACKER = Key.of("attacker", EntityLivingBase.class, Persistence.REDERIVE)
        .forgetAfter(200);
    static final Key<Boolean> CHARGING = Key.of("charging", Boolean.class, Persistence.TRANSIENT);

    /** The numbers a designer may want to change, in {@code config/behavioral/behavioral/testcow.json}. */
    static final Tuning TUNING = Tuning.of("behavioral", "testcow");
    static final Param NOTICE_RANGE = TUNING.number("flee.notice", 7, 1, 32, "blocks");
    static final Param FORGET_RANGE = TUNING.number("flee.forget", 12, 1, 48, "blocks");
    static final Param FLEE_SPEED = TUNING.number("flee.speed", 1.6, 0.1, 4, "x speed");
    static final Param HEADBUTT_COOLDOWN = TUNING.integer("headbutt.cooldown", 40, 0, 1200, "ticks");
    static final Param GRAZE_INERTIA = TUNING.number("graze.inertia", 0.3, 0, 1, "score");
    private static final int HUNGER_INTERVAL = 20;
    /** Full hunger builds up over a minute. */
    private static final float HUNGER_PER_INTERVAL = HUNGER_INTERVAL / 1200f;
    /** Net of rising hunger, eating from the usual 0.3 down to sated takes about ten seconds. */
    private static final float EATEN_PER_TICK = 1f / 550f;
    private static final float SATED = 0.1f;
    private static final int MAX_GRAZE_TICKS = 400;
    private static final float CHARGE_SPEED = 2.2f;
    private static final double HIT_DISTANCE = 1.8;

    /** Wind up facing the attacker, charge, then stand a moment. Interrupted, it clears the charging flag. */
    private static final StateMachine<EntityTestCow> HEADBUTT = StateMachine.<EntityTestCow>named("butt")
        .state(
            "windup",
            s -> s.run(Nodes.action("aim", Aim::new))
                .after(15, "charge"))
        .state(
            "charge",
            s -> s.run(Nodes.action("dash", Dash::new))
                .onEnter(
                    a -> a.memory()
                        .set(CHARGING, true))
                .onExit(
                    a -> a.memory()
                        .remove(CHARGING))
                .onSuccess("recover")
                .onFailure(StateMachine.FAIL)
                .after(40, "recover"))
        .state("recover", s -> s.after(25, StateMachine.SUCCEED))
        .build();

    public static final Behavior<EntityTestCow> BEHAVIOR = Behavior
        .builder(
            ActivitySelector.of(
                "mind",
                Activity.<EntityTestCow>named("headbutt")
                    .rank(3)
                    .score(Consideration.has(ATTACKER))
                    // One headbutt per hit: a successful one answers the hit, and a short rest follows.
                    .consumes(ATTACKER)
                    .cooldown(HEADBUTT_COOLDOWN)
                    .retryAfter(100)
                    .resumable(false)
                    .run(HEADBUTT),
                Activity.<EntityTestCow>named("flee")
                    .rank(2)
                    .score(Consideration.has(THREAT))
                    .run(Nodes.action("run", Flee::new)),
                Activity.<EntityTestCow>named("graze")
                    .rank(1)
                    .score(Consideration.memory(HUNGER, Curve.linear(0.05, 0.45)))
                    .minTicks(40)
                    // A grazing cow keeps eating until sated rather than wandering off half-fed.
                    .inertia(GRAZE_INERTIA)
                    .run(Nodes.action("eat", Graze::new)),
                Activity.<EntityTestCow>named("walk")
                    .rank(1)
                    .score(Consideration.constant(0.35f))
                    .minTicks(40)
                    .inertia(0.15f)
                    .retryAfter(60)
                    .run(Nodes.action("wander", Walk::new)),
                Activity.<EntityTestCow>named("gaze")
                    .rank(1)
                    .score(Consideration.constant(0.2f))
                    .minTicks(30)
                    .inertia(0.15f)
                    .run(Nodes.action("look", Gaze::new))))
        .walk(WalkProfile.DEFAULT.withTurnRate(15f))
        .reflex(LeaveLiquid.reflex())
        .sense(
            Senses.<EntityTestCow>hurtBy(ATTACKER)
                .only(Senses::vulnerablePlayer))
        .sensor(TestCowBehavior::senseThreat)
        .sensor(TestCowBehavior::getHungry)
        .persist(HUNGER)
        .persist(GRAZES)
        .build();

    private TestCowBehavior() {}

    /** Notices a player within 7 blocks and keeps fleeing until they are 12 blocks away. */
    private static void senseThreat(Agent<EntityTestCow> agent) {
        EntityTestCow cow = agent.host();
        EntityPlayer current = agent.memory()
            .get(THREAT);
        if (current != null && !current.capabilities.disableDamage
            && Hysteresis.below(true, cow.getDistanceToEntity(current), NOTICE_RANGE.get(), FORGET_RANGE.get())) {
            return;
        }
        agent.memory()
            .set(THREAT, cow.worldObj.getClosestVulnerablePlayerToEntity(cow, NOTICE_RANGE.get()));
    }

    private static void getHungry(Agent<EntityTestCow> agent) {
        if (!agent.memory()
            .has(HUNGER)) {
            agent.memory()
                .set(HUNGER, 0.5f);
        } else if (agent.currentTick() % HUNGER_INTERVAL == 0) {
            setHunger(
                agent,
                agent.memory()
                    .get(HUNGER) + HUNGER_PER_INTERVAL);
        }
    }

    private static void setHunger(Agent<EntityTestCow> agent, float hunger) {
        float clamped = Math.max(0f, Math.min(1f, hunger));
        agent.memory()
            .set(HUNGER, Math.round(clamped * 1000f) / 1000f);
    }

    static final class Flee extends Task<EntityTestCow> {

        Flee(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntityTestCow> agent) {
            EntityPlayer threat = agent.memory()
                .get(THREAT);
            if (threat == null) {
                return Status.FAILURE;
            }
            EntityTestCow cow = agent.host();
            float away = Angles.yawToward(cow.posX - threat.posX, cow.posZ - threat.posZ);
            request(agent, Walker.MOVE, Move.heading(away, FLEE_SPEED.getFloat()));
            return Status.RUNNING;
        }
    }

    /** Turns to face the attacker with its head lowered. */
    static final class Aim extends Task<EntityTestCow> {

        Aim(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntityTestCow> agent) {
            EntityLivingBase attacker = agent.memory()
                .get(ATTACKER);
            if (attacker == null) {
                return Status.FAILURE;
            }
            request(agent, Walker.MOVE, Move.faceToward(attacker.posX, attacker.posY, attacker.posZ));
            request(agent, Walker.LOOK, Look.at(attacker.posX, attacker.posY, attacker.posZ));
            return Status.RUNNING;
        }
    }

    /** Runs at the attacker; on contact, hurts and throws them back, but only if the hit was accepted. */
    static final class Dash extends Task<EntityTestCow> {

        Dash(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<EntityTestCow> agent) {
            EntityLivingBase attacker = agent.memory()
                .get(ATTACKER);
            if (attacker == null) {
                return Status.FAILURE;
            }
            EntityTestCow cow = agent.host();
            if (cow.getDistanceToEntity(attacker) < HIT_DISTANCE) {
                if (attacker.attackEntityFrom(DamageSource.causeMobDamage(cow), 2f)) {
                    double dx = attacker.posX - cow.posX;
                    double dz = attacker.posZ - cow.posZ;
                    double length = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
                    attacker.addVelocity(dx / length * 0.8, 0.35, dz / length * 0.8);
                    attacker.velocityChanged = true;
                }
                return Status.SUCCESS;
            }
            request(agent, Walker.MOVE, Move.toward(attacker.posX, attacker.posY, attacker.posZ, CHARGE_SPEED));
            request(agent, Walker.LOOK, Look.at(attacker.posX, attacker.posY + attacker.getEyeHeight(), attacker.posZ));
            return Status.RUNNING;
        }
    }

    /** Stands with its head down, eating until sated, for at most 20 seconds. */
    static final class Graze extends Task<EntityTestCow> {

        private int ticksLeft;
        private float eaten;

        Graze(String path) {
            super(path);
        }

        @Override
        protected void onStart(Agent<EntityTestCow> agent) {
            ticksLeft = MAX_GRAZE_TICKS;
            eaten = 0f;
        }

        @Override
        protected Status onTick(Agent<EntityTestCow> agent) {
            EntityTestCow cow = agent.host();
            request(agent, Walker.LOOK, Look.direction(cow.rotationYaw, 55f));
            eaten += EATEN_PER_TICK;
            float hunger = agent.memory()
                .get(HUNGER, 0f) - eaten;
            if (--ticksLeft <= 0 || hunger <= SATED) {
                swallow(agent);
                agent.memory()
                    .set(
                        GRAZES,
                        agent.memory()
                            .get(GRAZES, 0) + 1);
                return Status.SUCCESS;
            }
            if (ticksLeft % HUNGER_INTERVAL == 0) {
                swallow(agent);
            }
            return Status.RUNNING;
        }

        @Override
        protected void onHalt(Agent<EntityTestCow> agent) {
            swallow(agent);
        }

        private void swallow(Agent<EntityTestCow> agent) {
            setHunger(
                agent,
                agent.memory()
                    .get(HUNGER, 0f) - eaten);
            eaten = 0f;
        }
    }

    /** A correlated random walk: keep the heading, nudge it a little every tick. Fails when stuck. */
    static final class Walk extends Task<EntityTestCow> {

        private int ticksLeft;
        private float heading;
        private int stuckTicks;

        Walk(String path) {
            super(path);
        }

        @Override
        protected void onStart(Agent<EntityTestCow> agent) {
            Random random = agent.random();
            ticksLeft = 80 + random.nextInt(80);
            heading = agent.host().rotationYaw + (random.nextFloat() - 0.5f) * 90f;
            stuckTicks = 0;
        }

        @Override
        protected Status onTick(Agent<EntityTestCow> agent) {
            EntityTestCow cow = agent.host();
            stuckTicks = cow.isCollidedHorizontally ? stuckTicks + 1 : 0;
            if (stuckTicks > 20) {
                return Status.FAILURE;
            }
            if (--ticksLeft <= 0) {
                return Status.SUCCESS;
            }
            heading += (float) agent.random()
                .nextGaussian() * 4f;
            request(agent, Walker.MOVE, Move.heading(heading, 1f));
            return Status.RUNNING;
        }
    }

    /** Stands and looks around. */
    static final class Gaze extends Task<EntityTestCow> {

        private int ticksLeft;
        private float gazeYaw;

        Gaze(String path) {
            super(path);
        }

        @Override
        protected void onStart(Agent<EntityTestCow> agent) {
            ticksLeft = 40 + agent.random()
                .nextInt(60);
            gazeYaw = agent.host().rotationYaw;
        }

        @Override
        protected Status onTick(Agent<EntityTestCow> agent) {
            if (--ticksLeft <= 0) {
                return Status.SUCCESS;
            }
            if (ticksLeft % 30 == 0) {
                gazeYaw = agent.host().rotationYaw + (agent.random()
                    .nextFloat() - 0.5f) * 140f;
            }
            request(agent, Walker.LOOK, Look.direction(gazeYaw, 0f));
            return Status.RUNNING;
        }
    }
}
