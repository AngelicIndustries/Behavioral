package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.AttackOnCollide;
import industries.angelic.behavioral.vanilla.ai.Doors;
import industries.angelic.behavioral.vanilla.ai.HurtByTarget;
import industries.angelic.behavioral.vanilla.ai.LookIdle;
import industries.angelic.behavioral.vanilla.ai.MoveTowardsRestriction;
import industries.angelic.behavioral.vanilla.ai.NearestAttackableTarget;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Village;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/**
 * The vanilla zombie's goals, as {@code EntityZombie} adds them, on Behavioral, including breaking doors on hard
 * difficulty for the zombies that spawned able to.
 */
public final class ZombieBehavior {

    /** {@code setBreakDoors(true)}: paths through closed wooden doors. */
    static final NavProfile NAV = NavProfile.of(
        Ground.walker()
            .withDoors(true, true));

    public static final Behavior<EntityZombie> BEHAVIOR = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                VanillaAi.<EntityZombie>targetTasks()
                    .add(1, Flags.MOVE, "hurtBy", p -> new HurtByTarget<>(p, NAV, true))
                    .add(
                        2,
                        Flags.MOVE,
                        "nearestPlayer",
                        p -> new NearestAttackableTarget<>(p, NAV, EntityPlayer.class, 0, true))
                    .add(
                        2,
                        Flags.MOVE,
                        "nearestVillager",
                        p -> new NearestAttackableTarget<>(p, NAV, EntityVillager.class, 0, false)),
                VanillaAi.<EntityZombie>tasks()
                    .add(1, 0, "breakDoor", p -> new Doors.Break<>(p, EntityZombie::func_146072_bX))
                    .add(
                        2,
                        Flags.MOVE | Flags.LOOK,
                        "attackPlayer",
                        p -> new AttackOnCollide<>(p, NAV, EntityPlayer.class, 1.0D, false))
                    .add(
                        4,
                        Flags.MOVE | Flags.LOOK,
                        "attackVillager",
                        p -> new AttackOnCollide<>(p, NAV, EntityVillager.class, 1.0D, true))
                    .add(5, Flags.MOVE, "moveTowardsRestriction", p -> new MoveTowardsRestriction<>(p, NAV, 1.0D))
                    .add(6, Flags.MOVE, "moveThroughVillage", p -> new Village.MoveThrough<>(p, NAV, 1.0D, false))
                    .add(7, Flags.MOVE, "wander", p -> new Wander<>(p, NAV, 1.0D))
                    .add(8, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 8.0F))
                    .add(8, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new)))
        .walk(WalkProfile.VANILLA)
        .sensor(VanillaAi::mirrorTarget)
        .build();

    private ZombieBehavior() {}
}
