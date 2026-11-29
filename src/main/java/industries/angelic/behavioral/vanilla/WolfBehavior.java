package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.AttackOnCollide;
import industries.angelic.behavioral.vanilla.ai.Beg;
import industries.angelic.behavioral.vanilla.ai.FollowOwner;
import industries.angelic.behavioral.vanilla.ai.HurtByTarget;
import industries.angelic.behavioral.vanilla.ai.LeapAtTarget;
import industries.angelic.behavioral.vanilla.ai.LookIdle;
import industries.angelic.behavioral.vanilla.ai.Mate;
import industries.angelic.behavioral.vanilla.ai.OwnerTargets;
import industries.angelic.behavioral.vanilla.ai.Sit;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/** The vanilla wolf's goals on Behavioral: a pet that sits, follows and defends its owner, and a sheep hunter. */
public final class WolfBehavior {

    /** {@code setAvoidsWater(true)}. */
    static final NavProfile NAV = NavProfile.WALKER.avoidingWater(true);

    public static final Behavior<EntityWolf> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                VanillaAi.<EntityWolf>targetTasks()
                    .add(1, Flags.MOVE, "ownerHurtBy", p -> new OwnerTargets.HurtByOwnersAttacker<>(p, NAV))
                    .add(2, Flags.MOVE, "ownerHurt", p -> new OwnerTargets.OwnersTarget<>(p, NAV))
                    .add(3, Flags.MOVE, "hurtBy", p -> new HurtByTarget<>(p, NAV, true))
                    .add(
                        4,
                        Flags.MOVE,
                        "huntSheep",
                        p -> new OwnerTargets.NonTamed<>(p, NAV, EntitySheep.class, 200, false)),
                VanillaAi.<EntityWolf>tasks()
                    .add(2, Flags.MOVE | Flags.JUMP, "sit", Sit::new)
                    .add(3, Flags.MOVE | Flags.JUMP, "leap", p -> new LeapAtTarget<>(p, 0.4F))
                    .add(4, Flags.MOVE | Flags.LOOK, "attack", p -> new AttackOnCollide<>(p, NAV, null, 1.0D, true))
                    .add(5, Flags.MOVE | Flags.LOOK, "followOwner", p -> new FollowOwner<>(p, NAV, 1.0D, 10.0F, 2.0F))
                    .add(6, Flags.MOVE | Flags.LOOK, "mate", p -> new Mate<>(p, NAV, 1.0D))
                    .add(7, Flags.MOVE, "wander", p -> new Wander<>(p, NAV, 1.0D))
                    .add(8, Flags.LOOK, "beg", p -> new Beg(p, 8.0F))
                    .add(9, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 8.0F))
                    .add(9, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new)))
        .walk(WalkProfile.VANILLA)
        .sensor(VanillaAi::mirrorTarget)
        .build();

    private WolfBehavior() {}
}
