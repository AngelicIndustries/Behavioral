package industries.angelic.behavioral.testmob;

import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityPig;

import industries.angelic.behavioral.core.decide.Activity;
import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.decide.Consideration;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.steer.Escape;
import industries.angelic.behavioral.core.steer.Flocking;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.act.Flee;
import industries.angelic.behavioral.entity.act.Herd;
import industries.angelic.behavioral.entity.act.Idle;
import industries.angelic.behavioral.entity.act.RandomWalk;
import industries.angelic.behavioral.entity.reflex.LeaveLiquid;

/**
 * An experimental pig made of the research primitives: it keeps with its herd by Couzin's zones, walks alone by a
 * correlated random walk, and flees players by an economic flight distance along sampled escape headings. A probe
 * for the primitives, not a vanilla port; off unless turned on.
 */
public final class HerdPigBehavior {

    static final Key<Entity> THREAT = Key.of("threat", Entity.class, Persistence.REDERIVE);
    static final Key<Float> FLIGHT_DISTANCE = Key.of("flightDistance", Float.class, Persistence.TRANSIENT);

    private static final Escape ESCAPE = Escape.grazer();
    private static final Flocking HERD = new Flocking(1.5, 4, 12, 270);
    private static final Ground GROUND = Ground.walker()
        .avoidingWater(true);

    public static final Behavior<EntityPig> BEHAVIOR = Behavior.builder(
        ActivitySelector.of(
            "mind",
            Activity.<EntityPig>named("flee")
                .rank(2)
                .score(Consideration.has(THREAT))
                .minTicks(0)
                .run(Nodes.action("run", p -> new Flee.Run<EntityPig>(p, ESCAPE, THREAT, 1.6f, 25, GROUND))),
            Activity.<EntityPig>named("herd")
                .rank(1)
                .score(Consideration.constant(0.6f))
                .minTicks(60)
                .retryAfter(60)
                .losesInterest(200, 100)
                .run(
                    Nodes.action("move", p -> new Herd<EntityPig>(p, HERD, e -> e instanceof EntityPig, 0.8f, GROUND))),
            Activity.<EntityPig>named("walk")
                .rank(1)
                .score(Consideration.constant(0.3f))
                .minTicks(40)
                .run(Nodes.action("stroll", p -> new RandomWalk<EntityPig>(p, 0.8f, 5f, 60, 140, GROUND))),
            Activity.<EntityPig>named("rest")
                .rank(1)
                .score(Consideration.constant(0.25f))
                .minTicks(40)
                .run(Nodes.action("stand", p -> new Idle<EntityPig>(p, 40, 120))))
            .choosing(ActivitySelector.Choice.WEIGHTED))
        .walk(WalkProfile.DEFAULT)
        .reflex(LeaveLiquid.reflex())
        .sensor(Flee.sense(ESCAPE, 32, THREAT, FLIGHT_DISTANCE, agent -> 0f))
        .build();

    private HerdPigBehavior() {}
}
