package industries.angelic.behavioral.testmob;

import industries.angelic.behavioral.core.decide.Activity;
import industries.angelic.behavioral.core.decide.ActivitySelector;
import industries.angelic.behavioral.core.decide.Consideration;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.act.RandomWalk;

/** The test serpent slithers about in a correlated random walk; the body is all it is for. */
public final class TestSerpentBehavior {

    public static final Behavior<EntityTestSerpent> BEHAVIOR = Behavior
        .builder(
            ActivitySelector.of(
                "mind",
                Activity.<EntityTestSerpent>named("slither")
                    .score(Consideration.constant(1f))
                    .retryAfter(0)
                    .run(
                        Nodes.action(
                            "walk",
                            p -> new RandomWalk<EntityTestSerpent>(p, 1.0f, 8f, 100, 200, Ground.walker())))))
        .walk(WalkProfile.DEFAULT.withTurnRate(8f))
        .build();

    private TestSerpentBehavior() {}
}
