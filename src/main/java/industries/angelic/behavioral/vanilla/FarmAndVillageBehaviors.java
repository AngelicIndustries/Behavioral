package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntitySheep;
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
import industries.angelic.behavioral.vanilla.ai.AvoidEntity;
import industries.angelic.behavioral.vanilla.ai.EatGrass;
import industries.angelic.behavioral.vanilla.ai.FollowOwner;
import industries.angelic.behavioral.vanilla.ai.FollowParent;
import industries.angelic.behavioral.vanilla.ai.HurtByTarget;
import industries.angelic.behavioral.vanilla.ai.LeapAtTarget;
import industries.angelic.behavioral.vanilla.ai.LookIdle;
import industries.angelic.behavioral.vanilla.ai.Mate;
import industries.angelic.behavioral.vanilla.ai.MoveTowardsRestriction;
import industries.angelic.behavioral.vanilla.ai.NearestAttackableTarget;
import industries.angelic.behavioral.vanilla.ai.Ocelot;
import industries.angelic.behavioral.vanilla.ai.OwnerTargets;
import industries.angelic.behavioral.vanilla.ai.Panic;
import industries.angelic.behavioral.vanilla.ai.RunAroundLikeCrazy;
import industries.angelic.behavioral.vanilla.ai.Sit;
import industries.angelic.behavioral.vanilla.ai.Tempt;
import industries.angelic.behavioral.vanilla.ai.VanillaAi;
import industries.angelic.behavioral.vanilla.ai.Village;
import industries.angelic.behavioral.vanilla.ai.Wander;
import industries.angelic.behavioral.vanilla.ai.WatchClosest;

/** The sheep, ocelot, horse, iron golem and snow golem, as vanilla adds their goals. */
public final class FarmAndVillageBehaviors {

    static final NavProfile DRY = NavProfile.WALKER.avoidingWater(true);

    public static final Behavior<EntitySheep> SHEEP = Behavior.builder(
        VanillaAi.<EntitySheep>tasks()
            .add(1, Flags.MOVE, "panic", p -> new Panic<>(p, DRY, 1.25D))
            .add(2, Flags.MOVE | Flags.LOOK, "mate", p -> new Mate<>(p, DRY, 1.0D))
            .add(3, Flags.MOVE | Flags.LOOK, "tempt", p -> new Tempt<>(p, DRY, 1.1D, Items.wheat, false))
            .add(4, 0, "followParent", p -> new FollowParent<>(p, DRY, 1.1D))
            .add(5, Flags.MOVE | Flags.LOOK | Flags.JUMP, "eatGrass", EatGrass::new)
            .add(6, Flags.MOVE, "wander", p -> new Wander<>(p, DRY, 1.0D))
            .add(7, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 6.0F))
            .add(8, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new))
        .walk(WalkProfile.VANILLA)
        .build();

    /**
     * The ocelot sneaks while tempted or stalking and sprints when fleeing close or pouncing. Vanilla sets that from
     * its move helper's speed in its mob tick; here a sensor clears both each tick and the goals set them.
     */
    public static final Behavior<EntityOcelot> OCELOT = Behavior.builder(
        Nodes.parallel(
            "ai",
            VanillaAi.<EntityOcelot>targetTasks()
                .add(
                    1,
                    Flags.MOVE,
                    "huntChickens",
                    p -> new OwnerTargets.NonTamed<>(p, DRY, EntityChicken.class, 750, false)),
            VanillaAi.<EntityOcelot>tasks()
                .add(2, Flags.MOVE | Flags.JUMP, "sit", Sit::new)
                .add(3, Flags.MOVE | Flags.LOOK, "tempt", p -> new Tempt<EntityOcelot>(p, DRY, 0.6D, Items.fish, true) {

                    @Override
                    protected void update(Agent<EntityOcelot> agent) {
                        agent.host()
                            .setSneaking(true);
                        super.update(agent);
                    }
                })
                .add(
                    4,
                    Flags.MOVE,
                    "avoidPlayers",
                    p -> new AvoidEntity<EntityOcelot>(p, DRY, EntityPlayer.class, 16.0F, 0.8D, 1.33D) {

                        @Override
                        protected void update(Agent<EntityOcelot> agent) {
                            EntityPlayer near = agent.host().worldObj.getClosestPlayerToEntity(agent.host(), 7.0D);
                            agent.host()
                                .setSprinting(near != null);
                            super.update(agent);
                        }
                    })
                .add(5, Flags.MOVE | Flags.LOOK, "followOwner", p -> new FollowOwner<>(p, DRY, 1.0D, 10.0F, 5.0F))
                .add(6, Flags.MOVE | Flags.JUMP, "sitOnBlock", p -> new Ocelot.SitOnBlock(p, DRY, 1.33D))
                .add(7, Flags.MOVE | Flags.JUMP, "leap", p -> new LeapAtTarget<>(p, 0.3F))
                .add(8, Flags.MOVE | Flags.LOOK, "attack", p -> new Ocelot.Attack(p, DRY))
                .add(9, Flags.MOVE | Flags.LOOK, "mate", p -> new Mate<>(p, DRY, 0.8D))
                .add(10, Flags.MOVE, "wander", p -> new Wander<>(p, DRY, 0.8D))
                .add(11, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 10.0F))))
        .walk(WalkProfile.VANILLA)
        .withoutMobTick()
        .sensor(agent -> {
            agent.host()
                .setSneaking(false);
            agent.host()
                .setSprinting(false);
        })
        .sensor(VanillaAi::mirrorTarget)
        .build();

    public static final Behavior<EntityHorse> HORSE = Behavior.builder(
        VanillaAi.<EntityHorse>tasks()
            .add(1, Flags.MOVE, "panic", p -> new Panic<>(p, DRY, 1.2D))
            .add(1, Flags.MOVE, "buck", p -> new RunAroundLikeCrazy(p, DRY, 1.2D))
            .add(2, Flags.MOVE | Flags.LOOK, "mate", p -> new Mate<>(p, DRY, 1.0D))
            .add(4, 0, "followParent", p -> new FollowParent<>(p, DRY, 1.0D))
            .add(6, Flags.MOVE, "wander", p -> new Wander<>(p, DRY, 0.7D))
            .add(7, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 6.0F))
            .add(8, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new))
        .walk(WalkProfile.VANILLA)
        .build();

    public static final Behavior<EntityIronGolem> IRON_GOLEM = Behavior.builder(
        Nodes.parallel(
            "ai",
            VanillaAi.<EntityIronGolem>targetTasks()
                .add(1, Flags.MOVE, "defendVillage", p -> new Village.Defend(p, DRY))
                .add(2, Flags.MOVE, "hurtBy", p -> new HurtByTarget<>(p, DRY, false))
                .add(
                    3,
                    Flags.MOVE,
                    "nearestMonster",
                    p -> new NearestAttackableTarget<>(p, DRY, EntityLiving.class, 0, false, true, IMob.mobSelector)),
            VanillaAi.<EntityIronGolem>tasks()
                .add(1, Flags.MOVE | Flags.LOOK, "attack", p -> new AttackOnCollide<>(p, DRY, null, 1.0D, true))
                .add(2, Flags.MOVE, "moveTowardsTarget", p -> new Village.MoveTowardsTarget<>(p, DRY, 0.9D, 32.0F))
                .add(3, Flags.MOVE, "patrolVillage", p -> new Village.MoveThrough<>(p, DRY, 0.6D, true))
                .add(4, Flags.MOVE, "moveTowardsRestriction", p -> new MoveTowardsRestriction<>(p, DRY, 1.0D))
                .add(5, Flags.MOVE | Flags.LOOK, "offerFlower", Village.OfferFlower::new)
                .add(6, Flags.MOVE, "wander", p -> new Wander<>(p, DRY, 0.6D))
                .add(7, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 6.0F))
                .add(8, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new)))
        .walk(WalkProfile.VANILLA)
        .sensor(VanillaAi::mirrorTarget)
        .build();

    public static final Behavior<EntitySnowman> SNOW_GOLEM = Behavior.builder(
        Nodes.parallel(
            "ai",
            VanillaAi.<EntitySnowman>targetTasks()
                .add(
                    1,
                    Flags.MOVE,
                    "nearestMonster",
                    p -> new NearestAttackableTarget<>(p, DRY, EntityLiving.class, 0, true, false, IMob.mobSelector)),
            VanillaAi.<EntitySnowman>tasks()
                .add(1, Flags.MOVE | Flags.LOOK, "throw", p -> new ArrowAttack<>(p, DRY, 1.25D, 20, 20, 10.0F))
                .add(2, Flags.MOVE, "wander", p -> new Wander<>(p, DRY, 1.0D))
                .add(3, Flags.LOOK, "watchPlayer", p -> new WatchClosest<>(p, EntityPlayer.class, 6.0F))
                .add(4, Flags.MOVE | Flags.LOOK, "lookIdle", LookIdle::new)))
        .walk(WalkProfile.VANILLA)
        .sensor(VanillaAi::mirrorTarget)
        .build();

    private FarmAndVillageBehaviors() {}
}
