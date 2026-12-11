package industries.angelic.behavioral.entity;

import net.minecraft.entity.EntityCreature;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import industries.angelic.behavioral.inspect.PoseService;

/**
 * A creature whose AI is a {@link Brain} instead of vanilla's goal selector, navigator and move, look, jump and
 * body helpers. None of those run, so the brain's channels are the only writers of the body.
 */
public abstract class BehavioralCreature extends EntityCreature implements BehavioralHost {

    private Brain<?> brain;
    private boolean noAI;

    protected BehavioralCreature(World world) {
        super(world);
    }

    /** Called once, lazily, on the server. Subclass fields are initialised by then. */
    protected abstract Brain<?> createBrain();

    @Override
    public final Brain<?> behavioralBrain() {
        if (brain == null && worldObj != null && !worldObj.isRemote) {
            brain = createBrain();
        }
        return brain;
    }

    public boolean isNoAI() {
        return noAI;
    }

    public void setNoAI(boolean noAI) {
        if (this.noAI == noAI) {
            return;
        }
        this.noAI = noAI;
        Brain<?> b = behavioralBrain();
        if (noAI && b != null) {
            b.halt("NoAI");
            b.rest();
        }
    }

    @Override
    public boolean isAIEnabled() {
        return true;
    }

    @Override
    protected void updateAITasks() {
        ++entityAge;
        despawnEntity();
        getEntitySenses().clearSensingCache();
        Brain<?> b = behavioralBrain();
        if (noAI) {
            b.rest();
        } else {
            b.tick();
        }
    }

    /**
     * Replaces vanilla's body helper, which also clamps the head yaw. The body faces the motor's yaw; the look
     * controller keeps the head within range.
     */
    @Override
    protected float func_110146_f(float movementYaw, float distance) {
        renderYawOffset = rotationYaw;
        return distance;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        // Same tag name as modern Minecraft, so NoAI entities keep it if a world is ever converted.
        tag.setBoolean("NoAI", PoseService.savedNoAI(this, noAI));
        Brain<?> b = behavioralBrain();
        if (b != null) {
            b.writeToNBT(tag);
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        noAI = tag.getBoolean("NoAI");
        Brain<?> b = behavioralBrain();
        if (b != null) {
            b.readFromNBT(tag);
        }
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        // The event router already ran the death hooks; halting twice does nothing.
        Brain<?> b = behavioralBrain();
        if (b != null) {
            b.halt("death");
        }
    }

    @Override
    public void setDead() {
        super.setDead();
        if (brain != null) {
            brain.halt("removed");
        }
    }
}
