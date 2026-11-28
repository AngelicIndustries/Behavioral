package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAITasks;

/** Looks into a vanilla mob's goal lists, for comparing it with a port in game tests. */
final class VanillaProbe {

    private VanillaProbe() {}

    /** Whether a goal whose class has this simple name is running in the mob's {@code tasks}. */
    static boolean isRunning(EntityLiving entity, String goalClass) {
        for (Object o : entity.tasks.taskEntries) {
            EntityAITasks.EntityAITaskEntry entry = (EntityAITasks.EntityAITaskEntry) o;
            if (entry.action.getClass()
                .getSimpleName()
                .equals(goalClass) && isExecuting(entity.tasks, entry)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isExecuting(EntityAITasks tasks, EntityAITasks.EntityAITaskEntry entry) {
        return ((java.util.List<?>) cpw.mods.fml.relauncher.ReflectionHelper
            .getPrivateValue(EntityAITasks.class, tasks, "executingTaskEntries", "field_75780_b")).contains(entry);
    }
}
