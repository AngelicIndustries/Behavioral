package industries.angelic.behavioral.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Forwards Forge events about brain-driven entities to their brains. */
public final class EventRouter {

    /** Lowest priority, so damage that another mod cancels or reduces to nothing never reaches a brain. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHurt(LivingHurtEvent event) {
        if (event.ammount <= 0f || event.entityLiving.worldObj.isRemote
            || !(event.entityLiving instanceof BehavioralHost)) {
            return;
        }
        Brain<?> brain = ((BehavioralHost) event.entityLiving).behavioralBrain();
        if (brain == null) {
            return;
        }
        Entity cause = event.source.getEntity();
        brain.post(
            new Hurt(event.source, event.ammount, cause instanceof EntityLivingBase ? (EntityLivingBase) cause : null));
    }
}
