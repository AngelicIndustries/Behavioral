package industries.angelic.behavioral.mixins.early.minecraft;

import java.util.List;

import net.minecraft.entity.ai.EntityAITasks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityAITasks.class)
public interface AccessorEntityAITasks {

    @Accessor("executingTaskEntries")
    List<EntityAITasks.EntityAITaskEntry> behavioral$getExecuting();
}
