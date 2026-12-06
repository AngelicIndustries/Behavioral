package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import industries.angelic.behavioral.entity.body.BodyClearance;

/**
 * A rigid body's parts meet blocks as its own box does: a move across that would put a clear part in blocks slides
 * along the other axis or stops. See {@link BodyClearance.Guard#MOVES}.
 */
@Mixin(Entity.class)
public abstract class MixinEntityPartClearance {

    @WrapMethod(method = "moveEntity")
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private void behavioral$keepPartsClear(double dx, double dy, double dz, Operation<Void> original) {
        Entity self = (Entity) (Object) this;
        if ((dx != 0 || dz != 0) && self instanceof EntityLiving && !self.worldObj.isRemote) {
            BodyClearance clearance = BodyClearance.of(self);
            if (clearance != null && clearance.guards(BodyClearance.Guard.MOVES)) {
                double[] allowed = clearance.allowedMove((EntityLiving) self, dx, dz);
                dx = allowed[0];
                dz = allowed[1];
            }
        }
        original.call(dx, dy, dz);
    }
}
