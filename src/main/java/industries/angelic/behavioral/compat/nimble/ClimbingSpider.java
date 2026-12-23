package industries.angelic.behavioral.compat.nimble;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import cpw.mods.fml.common.Loader;
import industries.angelic.behavioral.compat.modern.ModernGoals;
import industries.angelic.behavioral.compat.modern.goal.LeapAtTargetGoal;
import industries.angelic.behavioral.compat.modern.goal.LookGoals;
import industries.angelic.behavioral.compat.modern.goal.RandomStrollGoal;
import industries.angelic.behavioral.compat.modern.goal.TargetGoals;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.host.Replacements;
import industries.angelic.nimblespiders.common.Config;
import industries.angelic.nimblespiders.common.entity.mob.SpiderClimber;

/** Nimble Spiders' spiders on a brain: they hunt as its own AI has them, over walls and ceilings. */
public final class ClimbingSpider {

    public static final String SPIDER = "nimblespiders.spider";
    public static final String CAVE_SPIDER = "nimblespiders.cave_spider";
    public static final String ANTI_SPIDER = "nimblespiders.anti_spider";

    private static final NavProfile NAV = NavProfile.MODERN_WALKER;

    public static final Behavior<EntityCreature> BEHAVIOR = Behavior.<EntityCreature>builder(
        Nodes.parallel(
            "ai",
            ModernGoals.<EntityCreature>targetSelector()
                .add(1, "hurtBy", p -> new TargetGoals.HurtBy<>(p, NAV, false))
                .add(2, "players", p -> new Prey<>(p, EntityPlayer.class))
                .add(3, "golems", p -> new Prey<>(p, EntityIronGolem.class))
                .build(),
            ModernGoals.<EntityCreature>goalSelector()
                .add(3, "leap", p -> ModernGoals.onlyWhen(ClimbingSpider::upright, new LeapAtTargetGoal<>(p, NAV, .4F)))
                .add(4, "attack", Attack::new)
                .add(5, "wander", p -> new RandomStrollGoal<>(p, NAV, .8))
                .add(6, "watch", p -> new LookGoals.LookAtPlayer<>(p, NAV, EntityPlayer.class, 8))
                .add(6, "lookAround", p -> new LookGoals.RandomLookAround<>(p, NAV))
                .build(),
            ModernGoals.controls()))
        .walk(WalkProfile.NATURAL)
        .ownHelpers()
        .build();

    private ClimbingSpider() {}

    /** Registers the spiders Nimble Spiders improves; false for those it leaves alone. */
    public static boolean register(Class<? extends EntityCreature> type, String name) {
        if (!Config.isEnabled(type)) return false;
        Replacements.register(name, type, BEHAVIOR, true);
        return true;
    }

    public static boolean registerSpider() {
        return register(EntitySpider.class, SPIDER);
    }

    public static boolean registerCaveSpider() {
        return register(EntityCaveSpider.class, CAVE_SPIDER);
    }

    /** AbyssalCraft's Anti-Spider, which Nimble Spiders has climb too. */
    public static void registerAntiSpider() {
        if (!Loader.isModLoaded("abyssalcraft")) return;
        try {
            register(
                Class.forName("com.shinoow.abyssalcraft.common.entity.anti.EntityAntiSpider")
                    .asSubclass(EntityCreature.class),
                ANTI_SPIDER);
        } catch (ClassNotFoundException e) {
            // A version of AbyssalCraft without it.
        }
    }

    /** A leap goes up in the world, so only from the floor. */
    private static boolean upright(EntityCreature spider) {
        SpiderClimber climber = SpiderClimber.get(spider);
        return climber == null || climber.isActive() && climber.orientationNormal.y > .9;
    }

    /** Hunts in the dark, as high as it does wide, and keeps an unseen target while it has a way to it. */
    private static final class Prey<T extends EntityLivingBase>
        extends TargetGoals.NearestAttackable<EntityCreature, T> {

        private int unseen;

        Prey(String path, Class<T> type) {
            super(path, NAV, type, 10, false, e -> true);
        }

        @Override
        public boolean canUse() {
            return mob.getBrightness(1) < .5F && super.canUse();
        }

        @Override
        protected boolean canAttack(EntityLivingBase target) {
            return canAttack(target, true);
        }

        @Override
        protected AxisAlignedBB getTargetSearchArea(double range) {
            return mob.boundingBox.expand(range, range, range);
        }

        @Override
        public void start() {
            super.start();
            unseen = 0;
        }

        @Override
        public boolean canContinueToUse() {
            if (!super.canContinueToUse()) return false;
            if (mob.getEntitySenses()
                .canSee(mob.getAttackTarget())) unseen = 0;
            else unseen++;
            return unseen <= reducedTickDelay(60) || navigation().isInProgress();
        }
    }

    private static final class Attack extends ClimbingMeleeGoal<EntityCreature> {

        Attack(String path) {
            super(path, NAV, 1);
        }

        @Override
        public boolean canContinueToUse() {
            if (mob.getBrightness(1) >= .5F && random().nextInt(100) == 0) {
                mob.setAttackTarget(null);
                return false;
            }
            return super.canContinueToUse();
        }

        @Override
        protected double getAttackReachSqr(EntityLivingBase target) {
            return 4 + target.width;
        }
    }
}
