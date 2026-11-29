package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.ArrowAttack;
import industries.angelic.behavioral.vanilla.ai.AttackOnCollide;
import industries.angelic.behavioral.vanilla.ai.HurtByTarget;
import industries.angelic.behavioral.vanilla.ai.LookIdle;
import industries.angelic.behavioral.vanilla.ai.NearestAttackableTarget;
import industries.angelic.behavioral.vanilla.ai.Sun;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/**
 * The vanilla skeleton's goals on Behavioral. Vanilla swaps its combat goal whenever its held item changes; here both
 * are listed and each only starts with the right item in hand.
 */
public final class SkeletonBehavior {

    static final NavProfile NAV = NavProfile.WALKER;

    public static final Behavior<EntitySkeleton> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                VanillaAi.<EntitySkeleton>targetTasks()
                    .add(1, Flags.MOVE, "hurtBy", p -> new HurtByTarget<>(p, NAV, false))
                    .add(
                        2,
                        Flags.MOVE,
                        "nearestPlayer",
                        p -> new NearestAttackableTarget<>(p, NAV, EntityPlayer.class, 0, true)),
                VanillaAi.<EntitySkeleton>tasks()
                    .add(2, 0, "restrictSun", Sun.Restrict::new)
                    .add(3, Flags.MOVE, "fleeSun", p -> new Sun.Flee<>(p, NAV, 1.0D))
                    .add(4, Flags.MOVE | Flags.LOOK, "shoot", Shoot::new)
                    .add(4, Flags.MOVE | Flags.LOOK, "melee", Melee::new)
                    .add(5, Flags.MOVE, "wander", p -> new Wander<>(p, NAV, 1.0D))
                    .add(6, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 8.0F))
                    .add(6, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new)))
        .walk(WalkProfile.VANILLA)
        .sensor(VanillaAi::mirrorTarget)
        .build();

    private SkeletonBehavior() {}

    private static boolean hasBow(EntitySkeleton skeleton) {
        return skeleton.getHeldItem() != null && skeleton.getHeldItem()
            .getItem() == Items.bow;
    }

    private static final class Shoot extends ArrowAttack<EntitySkeleton> {

        Shoot(String path) {
            super(path, NAV, 1.0D, 20, 60, 15.0F);
        }

        @Override
        public boolean canStart(Agent<EntitySkeleton> agent) {
            return hasBow(agent.host()) && super.canStart(agent);
        }
    }

    private static final class Melee extends AttackOnCollide<EntitySkeleton> {

        Melee(String path) {
            super(path, NAV, EntityPlayer.class, 1.2D, false);
        }

        @Override
        public boolean canStart(Agent<EntitySkeleton> agent) {
            return !hasBow(agent.host()) && super.canStart(agent);
        }
    }
}
