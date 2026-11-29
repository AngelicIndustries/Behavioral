package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;

import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.ControlledByPlayer;
import industries.angelic.behavioral.vanilla.ai.FollowParent;
import industries.angelic.behavioral.vanilla.ai.LookIdle;
import industries.angelic.behavioral.vanilla.ai.Mate;
import industries.angelic.behavioral.vanilla.ai.Panic;
import industries.angelic.behavioral.vanilla.ai.Tempt;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/** The chicken and the pig, as vanilla adds their goals; the pig with its carrot-on-a-stick steering. */
public final class ChickenAndPigBehaviors {

    static final NavProfile NAV = NavProfile.WALKER;
    /** The pig's {@code setAvoidsWater(true)}. */
    static final NavProfile DRY = NavProfile.WALKER.avoidingWater(true);

    public static final Behavior<EntityChicken> CHICKEN = Behavior.builder(
        VanillaAi.<EntityChicken>tasks()
            .add(1, Flags.MOVE, "panic", p -> new Panic<>(p, NAV, 1.4D))
            .add(2, Flags.MOVE | Flags.LOOK, "mate", p -> new Mate<>(p, NAV, 1.0D))
            .add(3, Flags.MOVE | Flags.LOOK, "tempt", p -> new Tempt<>(p, NAV, 1.0D, Items.wheat_seeds, false))
            .add(4, 0, "followParent", p -> new FollowParent<>(p, NAV, 1.1D))
            .add(5, Flags.MOVE, "wander", p -> new Wander<>(p, NAV, 1.0D))
            .add(6, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 6.0F))
            .add(7, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new))
        .walk(WalkProfile.VANILLA)
        .build();

    public static final Behavior<EntityPig> PIG = Behavior.builder(
        VanillaAi.<EntityPig>tasks()
            .add(1, Flags.MOVE, "panic", p -> new Panic<>(p, DRY, 1.25D))
            .add(
                2,
                Flags.MOVE | Flags.LOOK | Flags.JUMP,
                "ridden",
                p -> new ControlledByPlayer<EntityPig>(p, 0.3F, EntityPig::getAIControlledByPlayer))
            .add(3, Flags.MOVE | Flags.LOOK, "mate", p -> new Mate<>(p, DRY, 1.0D))
            .add(4, Flags.MOVE | Flags.LOOK, "temptRod", p -> new Tempt<>(p, DRY, 1.2D, Items.carrot_on_a_stick, false))
            .add(4, Flags.MOVE | Flags.LOOK, "tempt", p -> new Tempt<>(p, DRY, 1.2D, Items.carrot, false))
            .add(5, 0, "followParent", p -> new FollowParent<>(p, DRY, 1.1D))
            .add(6, Flags.MOVE, "wander", p -> new Wander<>(p, DRY, 1.0D))
            .add(7, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 6.0F))
            .add(8, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new))
        .walk(WalkProfile.VANILLA)
        .build();

    private ChickenAndPigBehaviors() {}
}
