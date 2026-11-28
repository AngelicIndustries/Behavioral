package industries.angelic.behavioral.mixins.early.minecraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.host.BrainSlot;
import industries.angelic.behavioral.host.Hosts;

/** Gives every mob a slot for a replacing brain, saved with the mob. */
@Mixin(EntityLiving.class)
public abstract class MixinEntityLiving implements BrainSlot {

    @Unique
    private Brain<?> behavioral$brain;
    @Unique
    private boolean behavioral$resolved;
    @Unique
    private boolean behavioral$keepVanilla;
    @Unique
    private boolean behavioral$noAI;

    @Override
    public Brain<?> behavioral$brain() {
        return behavioral$brain;
    }

    @Override
    public void behavioral$setBrain(Brain<?> brain) {
        behavioral$brain = brain;
    }

    @Override
    public boolean behavioral$resolved() {
        return behavioral$resolved;
    }

    @Override
    public void behavioral$setResolved(boolean resolved) {
        behavioral$resolved = resolved;
    }

    @Override
    public boolean behavioral$keepVanilla() {
        return behavioral$keepVanilla;
    }

    @Override
    public void behavioral$setKeepVanilla(boolean keep) {
        behavioral$keepVanilla = keep;
    }

    @Override
    public boolean behavioral$noAI() {
        return behavioral$noAI;
    }

    @Override
    public void behavioral$setNoAI(boolean noAI) {
        behavioral$noAI = noAI;
    }

    @Inject(method = "writeEntityToNBT", at = @At("TAIL"))
    private void behavioral$write(NBTTagCompound tag, CallbackInfo ci) {
        Hosts.write((EntityLiving) (Object) this, tag);
    }

    @Inject(method = "readEntityFromNBT", at = @At("TAIL"))
    private void behavioral$read(NBTTagCompound tag, CallbackInfo ci) {
        Hosts.read((EntityLiving) (Object) this, tag);
    }
}
