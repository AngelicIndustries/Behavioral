package industries.angelic.behavioral.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.behavioral.host.Hosts;

/** Forwards Forge events about brain-driven entities to their brains. */
public final class EventRouter {

    /** Lowest priority, so damage that another mod cancels or reduces to nothing never reaches a brain. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHurt(LivingHurtEvent event) {
        if (event.ammount <= 0f || event.entityLiving.worldObj.isRemote) {
            return;
        }
        Brain<?> brain = Hosts.brainOf(event.entityLiving);
        if (brain == null) {
            return;
        }
        Entity cause = event.source.getEntity();
        brain.post(
            new Hurt(event.source, event.ammount, cause instanceof EntityLivingBase ? (EntityLivingBase) cause : null));
    }

    /** Early, so a blocked blow stops before other mods react to it. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onAttack(LivingAttackEvent event) {
        if (event.isCanceled() || event.entityLiving.worldObj.isRemote) {
            return;
        }
        Brain<?> brain = Hosts.brainOf(event.entityLiving);
        if (brain != null && brain.blocksDamage(event.source, event.ammount)) {
            event.setCanceled(true);
        }
    }

    /** Lowest priority, so only deaths no other mod cancelled. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || event.entityLiving.worldObj.isRemote) {
            return;
        }
        Brain<?> brain = Hosts.brainOf(event.entityLiving);
        if (brain != null) {
            brain.died();
        }
    }
}
