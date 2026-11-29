package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.decide.GoalSelector.Flags;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.vanilla.ai.AvoidEntity;
import industries.angelic.behavioral.vanilla.ai.Doors;
import industries.angelic.behavioral.vanilla.ai.MoveTowardsRestriction;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Villagers;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/**
 * The vanilla villager's goals on Behavioral: fleeing zombies, trading, going indoors and shutting itself in at
 * night, opening doors, staying in the village, mating, children playing and taking golems' flowers, and looking
 * about. Village bookkeeping, trades and the home area stay in the villager's mob tick.
 */
public final class VillagerBehavior {

    /** {@code setBreakDoors(true)} and {@code setAvoidsWater(true)}: paths through doors it opens, around water. */
    static final NavProfile NAV = NavProfile.of(
        Ground.walker()
            .withDoors(true, true))
        .avoidingWater(true);

    public static final Behavior<EntityVillager> BEHAVIOR = Behavior.builder(
        VanillaAi.<EntityVillager>tasks()
            .add(1, Flags.MOVE, "avoidZombies", p -> new AvoidEntity<>(p, NAV, EntityZombie.class, 8.0F, 0.6D, 0.6D))
            .add(1, Flags.MOVE | Flags.JUMP, "trade", Villagers.TradePlayer::new)
            .add(1, Flags.LOOK, "lookAtCustomer", Villagers.LookAtTradePlayer::new)
            .add(2, Flags.MOVE, "moveIndoors", p -> new Villagers.MoveIndoors<>(p, NAV))
            .add(3, 0, "restrictOpenDoor", Villagers.RestrictOpenDoor::new)
            .add(4, 0, "openDoor", p -> new Doors.Open<>(p, true))
            .add(5, Flags.MOVE, "moveTowardsRestriction", p -> new MoveTowardsRestriction<>(p, NAV, 0.6D))
            .add(6, Flags.MOVE | Flags.LOOK, "mate", p -> new Villagers.Mate(p, NAV))
            .add(7, Flags.MOVE | Flags.LOOK, "followGolem", p -> new Villagers.FollowGolem(p, NAV))
            .add(8, Flags.MOVE, "play", p -> new Villagers.Play(p, NAV, 0.32D))
            .add(9, Flags.MOVE | Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 3.0F, 1.0F))
            .add(
                9,
                Flags.MOVE | Flags.LOOK,
                "watchVillager",
                p -> new WatchClosest<>(p, EntityVillager.class, 5.0F, 0.02F))
            .add(9, Flags.MOVE, "wander", p -> new Wander<>(p, NAV, 0.6D))
            .add(10, Flags.LOOK, "watchAnything", p -> new WatchClosest<>(p, EntityLiving.class, 8.0F)))
        .walk(WalkProfile.VANILLA)
        .build();

    private VillagerBehavior() {}
}
