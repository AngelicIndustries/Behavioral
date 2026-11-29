package industries.angelic.behavioral.testmob;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.alexsmobs.Animated;

/**
 * A probe for animation-timed attacks, the way Alex's Mobs' mobs bite and swipe: it plays named animations of a
 * fixed length, counting their ticks as Citadel does, and records the tick each blow lands on. Tests drive it.
 */
public class EntityTestBiter extends EntityCreature implements Animated<String> {

    public static final String NONE = "none";
    public static final int LENGTH = 15;

    private String animation = NONE;
    private int animationTick;
    public int lastBlowTick = -1;
    public int blows;

    public EntityTestBiter(World world) {
        super(world);
        setSize(0.8F, 0.9F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(20.0D);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.3D);
        getAttributeMap().registerAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(3.0D);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (animation != NONE && ++animationTick >= LENGTH) {
            animation = NONE;
            animationTick = 0;
        }
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        lastBlowTick = animationTick;
        blows++;
        return target.attackEntityFrom(
            DamageSource.causeMobDamage(this),
            (float) getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue());
    }

    @Override
    public String getAnimation() {
        return animation;
    }

    @Override
    public void setAnimation(String animation) {
        this.animation = animation;
        this.animationTick = 0;
    }

    @Override
    public int getAnimationTick() {
        return animationTick;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }
}
