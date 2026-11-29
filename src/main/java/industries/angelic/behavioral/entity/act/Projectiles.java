package industries.angelic.behavioral.entity.act;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.projectile.EntityArrow;

import industries.angelic.behavioral.core.steer.Ballistics;

/**
 * Shooting at where a target will be rather than where it is, for any projectile entity: arrows, fireballs, a mod's
 * spit or spikes. The aim comes from {@link Ballistics}, with the target's velocity taken from its last move.
 */
public final class Projectiles {

    /** Vanilla arrows: gravity 0.05 and drag 0.99 per tick. */
    public static final double ARROW_GRAVITY = 0.05;
    public static final double ARROW_DRAG = 0.99;

    private Projectiles() {}

    /**
     * The launch velocity to hit {@code target}'s middle, or null if out of reach.
     *
     * @param fromY the height the shot starts at
     */
    public static Ballistics.Solution aim(EntityLiving shooter, double fromY, Entity target, double speed,
        double gravity, double drag) {
        return aim(shooter, fromY, target, speed, gravity, drag, true);
    }

    /**
     * Like {@link #aim(EntityLiving, double, Entity, double, double, double)}; without {@code lead}, at where the
     * target is now, the way vanilla mobs aim.
     */
    public static Ballistics.Solution aim(EntityLiving shooter, double fromY, Entity target, double speed,
        double gravity, double drag, boolean lead) {
        double motionX = lead ? target.posX - target.prevPosX : 0;
        double motionZ = lead ? target.posZ - target.prevPosZ : 0;
        return Ballistics.aim(
            shooter.posX,
            fromY,
            shooter.posZ,
            target.posX,
            target.boundingBox.minY + target.height * 0.5,
            target.posZ,
            motionX,
            0,
            motionZ,
            speed,
            gravity,
            drag);
    }

    /**
     * An arrow from the shooter's eyes, leading the target.
     *
     * @param inaccuracy vanilla's spread; skeletons use {@code 14 - difficulty * 4}
     * @return the arrow, already in the world, or null if the target is out of reach
     */
    public static EntityArrow arrow(EntityLiving shooter, Entity target, float speed, float inaccuracy, double damage) {
        return arrow(shooter, target, speed, inaccuracy, damage, true);
    }

    /** An arrow that leads the target, or with {@code lead} false aims at where it is now. */
    public static EntityArrow arrow(EntityLiving shooter, Entity target, float speed, float inaccuracy, double damage,
        boolean lead) {
        double fromY = shooter.posY + shooter.getEyeHeight() - 0.1;
        Ballistics.Solution aim = aim(shooter, fromY, target, speed, ARROW_GRAVITY, ARROW_DRAG, lead);
        if (aim == null) {
            return null;
        }
        EntityArrow arrow = new EntityArrow(shooter.worldObj);
        arrow.shootingEntity = shooter;
        arrow.canBePickedUp = 0;
        arrow.setLocationAndAngles(shooter.posX, fromY, shooter.posZ, shooter.rotationYaw, shooter.rotationPitch);
        arrow.setThrowableHeading(aim.vx, aim.vy, aim.vz, speed, inaccuracy);
        arrow.setDamage(damage);
        shooter.worldObj.spawnEntityInWorld(arrow);
        return arrow;
    }
}
