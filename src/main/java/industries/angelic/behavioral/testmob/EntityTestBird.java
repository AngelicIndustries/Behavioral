package industries.angelic.behavioral.testmob;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.world.World;

import industries.angelic.behavioral.compat.alexsmobs.Flier;

/**
 * A probe for Alex's Mobs' birds: it walks, and while flying it has no gravity and the air's drag, like vanilla's
 * flyers, so the brain's flying motor is the only thing holding it up. It can be tamed, for the flying pets. Tests
 * drive it.
 */
public class EntityTestBird extends EntityTameable implements Flier {

    private boolean flying;
    private int timeFlying;
    public int takeOffs;
    public int landings;

    public EntityTestBird(World world) {
        super(world);
        setSize(0.5F, 0.6F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(6.0D);
        getEntityAttribute(SharedMonsterAttributes.movementSpeed).setBaseValue(0.25D);
    }

    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        return null;
    }

    @Override
    public boolean isFlying() {
        return flying;
    }

    @Override
    public void setFlying(boolean flying) {
        if (flying != this.flying) {
            if (flying) {
                takeOffs++;
            } else {
                landings++;
            }
        }
        this.flying = flying;
    }

    @Override
    public int getTimeFlying() {
        return timeFlying;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        timeFlying = flying ? timeFlying + 1 : 0;
    }

    @Override
    public void moveEntityWithHeading(float strafe, float forward) {
        if (!flying) {
            super.moveEntityWithHeading(strafe, forward);
            return;
        }
        moveEntity(motionX, motionY, motionZ);
        motionX *= 0.91D;
        motionY *= 0.91D;
        motionZ *= 0.91D;
        prevLimbSwingAmount = limbSwingAmount;
        limbSwingAmount *= 0.6F;
    }

    @Override
    protected void fall(float distance) {}

    @Override
    protected boolean canDespawn() {
        return false;
    }
}
