package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;

/** A brain-driven entity took damage that wasn't cancelled. */
public final class Hurt {

    public final DamageSource source;
    public final float amount;
    /** Who caused it: the attacker, or a projectile's shooter. Null for falls, fire and the like. */
    public final EntityLivingBase attacker;

    public Hurt(DamageSource source, float amount, EntityLivingBase attacker) {
        this.source = source;
        this.amount = amount;
        this.attacker = attacker;
    }
}
