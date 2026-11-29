package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;

import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.FollowParent;
import industries.angelic.behavioral.vanilla.ai.LookIdle;
import industries.angelic.behavioral.vanilla.ai.Mate;
import industries.angelic.behavioral.vanilla.ai.Panic;
import industries.angelic.behavioral.vanilla.ai.Tempt;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/** The vanilla cow's goals on Behavioral: panic, breed, follow wheat and parents, wander, look about. */
public final class CowBehavior {

    /** {@code setAvoidsWater(true)}. */
    static final NavProfile NAV = NavProfile.WALKER.avoidingWater(true);

    public static final Behavior<EntityCow> BEHAVIOR = Behavior.builder(
        VanillaAi.<EntityCow>tasks()
            .add(1, Flags.MOVE, "panic", p -> new Panic<>(p, NAV, 2.0D))
            .add(2, Flags.MOVE | Flags.LOOK, "mate", p -> new Mate<>(p, NAV, 1.0D))
            .add(3, Flags.MOVE | Flags.LOOK, "tempt", p -> new Tempt<>(p, NAV, 1.25D, Items.wheat, false))
            .add(4, 0, "followParent", p -> new FollowParent<>(p, NAV, 1.25D))
            .add(5, Flags.MOVE, "wander", p -> new Wander<>(p, NAV, 1.0D))
            .add(6, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 6.0F))
            .add(7, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new))
        .walk(WalkProfile.VANILLA)
        .build();

    private CowBehavior() {}
}
