package industries.angelic.behavioral.host;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.ai.EntityJumpHelper;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.ai.attributes.IAttributeInstance;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.node.Node;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityAITasks;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityJumpHelper;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLiving;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLivingBase;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLookHelper;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityMoveHelper;

/**
 * A mob's own AI, run unchanged inside a brain: the first step of porting any mob, vanilla or modded. On a new-AI
 * mob its own {@code targetTasks} and {@code tasks} choose goals exactly as in vanilla, including goals other mods
 * added, and its navigator follows paths; the move, look and jump helpers' wishes then become channel requests, so
 * the brain's motor is still the only writer. Helpers a mod replaced with its own classes run as they are, since
 * they may move the body in their own way. A mob that overrides {@code updateAITasks} with code of its own runs
 * that whole override instead, and on an old-AI mob its own {@code updateEntityActionState} runs; either way the
 * inputs they leave are requested again. Either way reflexes and native activities can pre-empt it, and the trace, the
 * inspector and game tests work
 * for the mob. Goals can be left out by class, to replace them with native ones.
 */
public final class LegacyAi<E extends EntityLiving> extends Task<E> {

    private final List<Class<? extends EntityAIBase>> removed;
    private boolean prepared;
    private boolean oldAi;
    private boolean ownAiTick;

    private LegacyAi(String path, List<Class<? extends EntityAIBase>> removed) {
        super(path);
        this.removed = removed;
    }

    /** The mob's own AI as a node, minus goals of the given classes. */
    @SafeVarargs
    public static <E extends EntityLiving> Node<E> node(Class<? extends EntityAIBase>... removed) {
        List<Class<? extends EntityAIBase>> without = Collections.unmodifiableList(Arrays.asList(removed));
        return Nodes.action("legacy", path -> new LegacyAi<>(path, without));
    }

    /** A behaviour that is just the mob's own AI, with vanilla's movement and look rates. */
    @SafeVarargs
    public static <E extends EntityLiving> Behavior<E> behavior(Class<? extends EntityAIBase>... removed) {
        return Behavior.builder(LegacyAi.<E>node(removed))
            // Swimming is the mob's own goal, if it has one.
            .walk(WalkProfile.VANILLA.sinking())
            .ownBookkeeping()
            .build();
    }

    @Override
    protected Status onTick(Agent<E> agent) {
        E entity = agent.host();
        if (!prepared) {
            prepared = true;
            oldAi = !((AccessorEntityLivingBase) entity).behavioral$isAIEnabled();
            ownAiTick = !oldAi && overridesAiTick(entity.getClass());
            strip(entity.tasks);
            strip(entity.targetTasks);
        }
        if (oldAi) {
            runOldAi(agent, entity);
            return Status.RUNNING;
        }
        if (ownAiTick) {
            runOwnAiTick(agent, entity);
            return Status.RUNNING;
        }
        AccessorEntityLivingBase base = (AccessorEntityLivingBase) entity;
        base.behavioral$setEntityAge(base.behavioral$getEntityAge() + 1);
        ((AccessorEntityLiving) entity).behavioral$despawnEntity();
        entity.getEntitySenses()
            .clearSensingCache();
        entity.targetTasks.onUpdateTasks();
        entity.tasks.onUpdateTasks();
        entity.getNavigator()
            .onUpdateNavigation();
        base.behavioral$updateAITick();
        requestHelpers(agent, entity);
        return Status.RUNNING;
    }

    /**
     * Runs the mob's old AI, which sets the body's inputs itself, and requests those inputs again so the motor, which
     * writes the body last, keeps them.
     */
    private void runOldAi(Agent<E> agent, E entity) {
        AccessorEntityLivingBase base = (AccessorEntityLivingBase) entity;
        base.behavioral$updateEntityActionState();
        entity.rotationYawHead = entity.rotationYaw;
        IAttributeInstance attribute = entity.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        double speed = attribute == null || attribute.getAttributeValue() <= 0 ? 1 : attribute.getAttributeValue();
        Move move = Move.heading(entity.rotationYaw, (float) Math.max(0, entity.moveForward / speed))
            .strafing((float) (entity.moveStrafing / speed));
        request(agent, Walker.MOVE, base.behavioral$isJumping() ? move.jumping() : move);
        request(
            agent,
            Walker.LOOK,
            Look.direction(entity.rotationYawHead, entity.rotationPitch)
                .withRates(180f, 180f));
    }

    /**
     * Runs a new-AI mob's own {@code updateAITasks}, for mobs that put code of their own there (the wither's heads,
     * the bat's flight), helpers and all, then requests the inputs they left so the motor keeps them.
     */
    private void runOwnAiTick(Agent<E> agent, E entity) {
        AccessorEntityLivingBase base = (AccessorEntityLivingBase) entity;
        base.behavioral$updateAITasks();
        IAttributeInstance attribute = entity.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        double speed = attribute == null || attribute.getAttributeValue() <= 0 ? 1 : attribute.getAttributeValue();
        Move move = Move.heading(entity.rotationYaw, (float) Math.max(0, entity.moveForward / speed))
            .strafing((float) (entity.moveStrafing / speed));
        request(agent, Walker.MOVE, base.behavioral$isJumping() ? move.jumping() : move);
        request(
            agent,
            Walker.LOOK,
            Look.direction(entity.rotationYawHead, entity.rotationPitch)
                .withRates(180f, 180f));
    }

    /** Whether a class below {@code EntityLiving} overrides {@code updateAITasks}, by its dev or obfuscated name. */
    static boolean overridesAiTick(Class<?> type) {
        for (Class<?> c = type; c != null && c != EntityLiving.class; c = c.getSuperclass()) {
            for (java.lang.reflect.Method method : c.getDeclaredMethods()) {
                if (method.getParameterTypes().length == 0 && (method.getName()
                    .equals("updateAITasks")
                    || method.getName()
                        .equals("func_70619_bc"))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Turns what the goals told the helpers into requests; foreign helper classes run themselves. */
    private void requestHelpers(Agent<E> agent, E entity) {
        Move move = null;
        EntityMoveHelper moveHelper = entity.getMoveHelper();
        if (moveHelper.getClass() != EntityMoveHelper.class) {
            moveHelper.onUpdateMoveHelper();
        } else {
            AccessorEntityMoveHelper wish = (AccessorEntityMoveHelper) moveHelper;
            if (wish.behavioral$isUpdate()) {
                wish.behavioral$setUpdate(false);
                move = Move.toward(
                    wish.behavioral$getX(),
                    wish.behavioral$getY(),
                    wish.behavioral$getZ(),
                    (float) moveHelper.getSpeed());
            }
        }
        EntityJumpHelper jumpHelper = entity.getJumpHelper();
        if (jumpHelper.getClass() != EntityJumpHelper.class) {
            jumpHelper.doJump();
        } else {
            AccessorEntityJumpHelper jump = (AccessorEntityJumpHelper) jumpHelper;
            if (jump.behavioral$isJumping()) {
                jump.behavioral$setJumping(false);
                move = (move != null ? move : Move.face(entity.rotationYaw)).jumping();
            }
        }
        if (move != null) {
            request(agent, Walker.MOVE, move);
        }
        EntityLookHelper lookHelper = entity.getLookHelper();
        if (lookHelper.getClass() != EntityLookHelper.class) {
            lookHelper.onUpdateLook();
        } else {
            AccessorEntityLookHelper look = (AccessorEntityLookHelper) lookHelper;
            if (look.behavioral$isLooking()) {
                look.behavioral$setLooking(false);
                request(
                    agent,
                    Walker.LOOK,
                    Look.at(look.behavioral$getX(), look.behavioral$getY(), look.behavioral$getZ())
                        .withRates(look.behavioral$getYawRate(), look.behavioral$getPitchRate()));
            }
        }
    }

    private void strip(EntityAITasks tasks) {
        if (removed.isEmpty()) {
            return;
        }
        for (Object o : new ArrayList<>(tasks.taskEntries)) {
            EntityAIBase action = ((EntityAITasks.EntityAITaskEntry) o).action;
            for (Class<? extends EntityAIBase> type : removed) {
                if (type.isInstance(action)) {
                    tasks.removeTask(action);
                }
            }
        }
    }

    /** Stops every running goal the way vanilla does when a goal ends, and drops the path. */
    @Override
    protected void onHalt(Agent<E> agent) {
        E entity = agent.host();
        if (oldAi) {
            return;
        }
        stopAll(entity.targetTasks);
        stopAll(entity.tasks);
        entity.getNavigator()
            .clearPathEntity();
        ((AccessorEntityMoveHelper) entity.getMoveHelper()).behavioral$setUpdate(false);
        ((AccessorEntityLookHelper) entity.getLookHelper()).behavioral$setLooking(false);
    }

    private static void stopAll(EntityAITasks tasks) {
        Iterator<EntityAITasks.EntityAITaskEntry> running = ((AccessorEntityAITasks) tasks).behavioral$getExecuting()
            .iterator();
        while (running.hasNext()) {
            EntityAITasks.EntityAITaskEntry entry = running.next();
            entry.action.resetTask();
            running.remove();
        }
    }

    /** The names of the running goals, e.g. for traces. */
    public static String running(EntityLiving entity) {
        List<String> names = new ArrayList<>();
        for (EntityAITasks tasks : new EntityAITasks[] { entity.targetTasks, entity.tasks }) {
            for (EntityAITasks.EntityAITaskEntry entry : ((AccessorEntityAITasks) tasks).behavioral$getExecuting()) {
                names.add(
                    entry.action.getClass()
                        .getSimpleName()
                        .replace("EntityAI", "")
                        .toLowerCase(Locale.ROOT));
            }
        }
        return String.join(", ", names);
    }
}
