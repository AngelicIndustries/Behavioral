package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.AttackOnCollide;
import industries.angelic.behavioral.vanilla.ai.AvoidEntity;
import industries.angelic.behavioral.vanilla.ai.CreeperSwell;
import industries.angelic.behavioral.vanilla.ai.HurtByTarget;
import industries.angelic.behavioral.vanilla.ai.LookIdle;
import industries.angelic.behavioral.vanilla.ai.NearestAttackableTarget;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/** The vanilla creeper's goals on Behavioral: stalk, swell when close, keep away from cats. */
public final class CreeperBehavior {

    static final NavProfile NAV = NavProfile.WALKER;

    public static final Behavior<EntityCreeper> BEHAVIOR = Behavior.builder(
        Nodes.parallel(
            "ai",
            VanillaAi.<EntityCreeper>targetTasks()
                .add(
                    1,
                    Flags.MOVE,
                    "nearestPlayer",
                    p -> new NearestAttackableTarget<>(p, NAV, EntityPlayer.class, 0, true))
                .add(2, Flags.MOVE, "hurtBy", p -> new HurtByTarget<>(p, NAV, false)),
            VanillaAi.<EntityCreeper>tasks()
                .add(2, Flags.MOVE, "swell", CreeperSwell::new)
                .add(3, Flags.MOVE, "avoidCats", p -> new AvoidEntity<>(p, NAV, EntityOcelot.class, 6.0F, 1.0D, 1.2D))
                .add(4, Flags.MOVE | Flags.LOOK, "attack", p -> new AttackOnCollide<>(p, NAV, null, 1.0D, false))
                .add(5, Flags.MOVE, "wander", p -> new Wander<>(p, NAV, 0.8D))
                .add(6, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 8.0F))
                .add(6, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new)))
        .walk(WalkProfile.VANILLA)
        .sensor(VanillaAi::mirrorTarget)
        .build();

    private CreeperBehavior() {}
}
