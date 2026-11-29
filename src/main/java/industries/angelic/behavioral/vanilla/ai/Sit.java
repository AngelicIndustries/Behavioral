package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityAISit;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityTameable;

/**
 * {@code EntityAISit}: a tamed pet sits when its owner told it to, on dry ground, unless its owner nearby is being
 * attacked. The owner's order still goes to the pet's vanilla sit goal, which is where this reads it. Flags: move
 * and jump.
 */
public class Sit<E extends EntityTameable> extends Goal<E> {

    public Sit(String path) {
        super(path);
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E pet = agent.host();
        if (!pet.isTamed() || pet.isInWater() || !pet.onGround) {
            return false;
        }
        EntityLivingBase owner = pet.getOwner();
        if (owner != null && pet.getDistanceSqToEntity(owner) < 144.0D && owner.getAITarget() != null) {
            return false;
        }
        return ((AccessorEntityAISit) ((AccessorEntityTameable) pet).behavioral$getSitGoal())
            .behavioral$isOrderedToSit();
    }

    @Override
    public boolean canContinue(Agent<E> agent) {
        return canStart(agent);
    }

    @Override
    protected void onStart(Agent<E> agent) {
        agent.host()
            .setSitting(true);
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        agent.host()
            .setSitting(false);
    }
}
