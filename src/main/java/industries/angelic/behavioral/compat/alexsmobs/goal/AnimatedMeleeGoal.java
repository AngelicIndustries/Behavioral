package industries.angelic.behavioral.compat.alexsmobs.goal;

import java.util.EnumSet;
import java.util.List;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;

import industries.angelic.behavioral.compat.alexsmobs.Animated;
import industries.angelic.behavioral.compat.modern.Flag;
import industries.angelic.behavioral.compat.modern.ModernGoal;
import industries.angelic.behavioral.entity.nav.NavProfile;

/**
 * The melee goal most Alex's Mobs mobs write for themselves: chase the target, start one of the attack animations
 * once within reach, and land the blow on the animation's {@code strikeTick} if the target is still within reach.
 * Subclasses change {@link #strike} for a blow of their own, or add to {@link #tick()} for leaps, stealth and the
 * like. Flags: move and look. It ticks every tick, so the blow lands on its tick, as Alex's Mobs mobs land it from
 * their own entity tick.
 */
public class AnimatedMeleeGoal<E extends EntityCreature & Animated<A>, A> extends ModernGoal<E> {

    protected final double speed;
    protected final A none;
    protected final List<A> attacks;
    protected final int strikeTick;

    /**
     * @param none       the mob's "no animation", such as Citadel's {@code NO_ANIMATION}
     * @param attacks    the attack animations, one picked at random for each blow
     * @param strikeTick the animation tick the blow lands on
     */
    public AnimatedMeleeGoal(String path, NavProfile nav, double speed, A none, List<A> attacks, int strikeTick) {
        super(path, nav);
        this.speed = speed;
        this.none = none;
        this.attacks = attacks;
        this.strikeTick = strikeTick;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        EntityLivingBase target = mob.getAttackTarget();
        return target != null && target.isEntityAlive();
    }

    @Override
    public void stop() {
        navigation().stop();
    }

    /** The squared distance a blow reaches, as modern's {@code MeleeAttackGoal}: twice the width, plus the target's. */
    protected double getAttackReachSqr(EntityLivingBase target) {
        return mob.width * 2.0F * mob.width * 2.0F + target.width;
    }

    @Override
    public void tick() {
        EntityLivingBase target = mob.getAttackTarget();
        if (target == null) {
            return;
        }
        lookControl().setLookAt(target, 30.0F, 30.0F);
        double distance = mob.getDistanceSq(target.posX, target.boundingBox.minY, target.posZ);
        A playing = mob.getAnimation();
        boolean attacking = attacks.contains(playing);
        if (attacking) {
            // Square up to the target while the blow winds up.
            moveControl().strafe(0, 0);
            if (mob.getAnimationTick() == strikeTick && distance <= getAttackReachSqr(target) * 1.5D) {
                strike(target);
            }
            return;
        }
        if (playing == none && distance <= getAttackReachSqr(target)) {
            mob.setAnimation(attacks.get(random().nextInt(attacks.size())));
            navigation().stop();
            return;
        }
        navigation().moveTo(target, speed);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    /** Lands the blow; by default the mob's own attack, with its attack damage. */
    protected void strike(EntityLivingBase target) {
        mob.attackEntityAsMob(target);
    }
}
