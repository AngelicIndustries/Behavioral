package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.ArrowAttack;
import industries.angelic.behavioral.vanilla.ai.HurtByTarget;
import industries.angelic.behavioral.vanilla.ai.LookIdle;
import industries.angelic.behavioral.vanilla.ai.NearestAttackableTarget;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/**
 * The vanilla witch's goals on Behavioral: throwing a potion every three seconds within 10 blocks, wandering and
 * looking about. Which potion it throws, and drinking its own, stay in the witch's mob code.
 */
public final class WitchBehavior {

    static final NavProfile NAV = NavProfile.WALKER;

    public static final Behavior<EntityWitch> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                VanillaAi.<EntityWitch>targetTasks()
                    .add(1, Flags.MOVE, "hurtBy", p -> new HurtByTarget<>(p, NAV, false))
                    .add(
                        2,
                        Flags.MOVE,
                        "nearestPlayer",
                        p -> new NearestAttackableTarget<>(p, NAV, EntityPlayer.class, 0, true)),
                VanillaAi.<EntityWitch>tasks()
                    .add(2, Flags.MOVE | Flags.LOOK, "throw", p -> new ArrowAttack<>(p, NAV, 1.0D, 60, 60, 10.0F))
                    .add(2, Flags.MOVE, "wander", p -> new Wander<>(p, NAV, 1.0D))
                    .add(3, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 8.0F))
                    .add(3, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new)))
        .walk(WalkProfile.VANILLA)
        .sensor(VanillaAi::mirrorTarget)
        .build();

    private WitchBehavior() {}
}
