package industries.angelic.behavioral.vanilla.ai;

import java.util.function.Function;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIControlledByPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.decide.Goal;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityAIControlledByPlayer;

/**
 * {@code EntityAIControlledByPlayer}, the pig's carrot-on-a-stick steering: while a player holding one rides, the
 * mob turns toward where the rider looks by up to 5 degrees a tick, speeds up toward its top speed, hops up single
 * blocks and slabs, now and then wears the rod down, and surges for a few seconds when the rider boosts it. Speed
 * and boost live in the mob's vanilla goal object, where the carrot on a stick reads and sets them. Flags: move,
 * look and jump.
 *
 * <p>
 * Vanilla moves the body from inside the goal with an extra physics step at the aiMoveSpeed the mob last walked
 * at, so its ridden speed depends on what it did before. Here the motor walks it at the speed that step reaches
 * from the movement attribute: the same steady speed vanilla has after an ordinary wander.
 */
public class ControlledByPlayer<E extends EntityCreature> extends Goal<E> {

    private final float maxSpeed;
    private final Function<E, EntityAIControlledByPlayer> state;
    private float currentSpeed;

    /** @param state the mob's vanilla goal, which holds the boost, e.g. {@code EntityPig::getAIControlledByPlayer} */
    public ControlledByPlayer(String path, float maxSpeed, Function<E, EntityAIControlledByPlayer> state) {
        super(path);
        this.maxSpeed = maxSpeed;
        this.state = state;
    }

    private AccessorEntityAIControlledByPlayer boost(E entity) {
        return (AccessorEntityAIControlledByPlayer) state.apply(entity);
    }

    @Override
    public boolean canStart(Agent<E> agent) {
        E entity = agent.host();
        return entity.isEntityAlive() && entity.riddenByEntity instanceof EntityPlayer
            && (boost(entity).behavioral$isSpeedBoosted() || entity.canBeSteered());
    }

    @Override
    protected void onStart(Agent<E> agent) {
        currentSpeed = 0.0F;
        boost(agent.host()).behavioral$setCurrentSpeed(0.0F);
    }

    @Override
    protected void onHalt(Agent<E> agent) {
        boost(agent.host()).behavioral$setSpeedBoosted(false);
        currentSpeed = 0.0F;
        boost(agent.host()).behavioral$setCurrentSpeed(0.0F);
    }

    @Override
    protected void update(Agent<E> agent) {
        E entity = agent.host();
        EntityPlayer rider = (EntityPlayer) entity.riddenByEntity;
        float turn = MathHelper.wrapAngleTo180_float(rider.rotationYaw - entity.rotationYaw) * 0.5F;
        turn = Math.max(-5.0F, Math.min(5.0F, turn));
        float yaw = MathHelper.wrapAngleTo180_float(entity.rotationYaw + turn);
        if (currentSpeed < maxSpeed) {
            currentSpeed += (maxSpeed - currentSpeed) * 0.01F;
        }
        if (currentSpeed > maxSpeed) {
            currentSpeed = maxSpeed;
        }
        float speed = currentSpeed;
        AccessorEntityAIControlledByPlayer boost = boost(entity);
        boost.behavioral$setCurrentSpeed(currentSpeed);
        if (boost.behavioral$isSpeedBoosted()) {
            int time = boost.behavioral$getSpeedBoostTime();
            boost.behavioral$setSpeedBoostTime(time + 1);
            if (time > boost.behavioral$getMaxSpeedBoostTime()) {
                boost.behavioral$setSpeedBoosted(false);
            }
            speed += speed * 1.15F
                * MathHelper
                    .sin((float) (time + 1) / (float) boost.behavioral$getMaxSpeedBoostTime() * (float) Math.PI);
        }
        boolean jump = shouldHopUp(entity, rider, yaw, speed);
        wearRod(entity, rider);
        double attribute = entity.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.movementSpeed)
            .getAttributeValue();
        // Vanilla's step accelerates by speed * aiMoveSpeed; the motor's by (attribute * walk speed) squared.
        float walk = (float) Math.sqrt(speed / attribute);
        Move move = Move.heading(yaw, walk);
        request(agent, Walker.MOVE, jump ? move.jumping() : move);
    }

    /** Vanilla's check for a single block or slab in the way, with headroom for mob and rider above it. */
    private static boolean shouldHopUp(EntityCreature entity, EntityPlayer rider, float yaw, float speed) {
        int i = MathHelper.floor_double(entity.posX);
        int j = MathHelper.floor_double(entity.posY);
        int k = MathHelper.floor_double(entity.posZ);
        float slipperiness = 0.91F;
        if (entity.onGround) {
            slipperiness = entity.worldObj.getBlock(i, j - 1, k).slipperiness * 0.91F;
        }
        float friction = 0.16277136F / (slipperiness * slipperiness * slipperiness);
        float sin = MathHelper.sin(yaw * (float) Math.PI / 180.0F);
        float cos = MathHelper.cos(yaw * (float) Math.PI / 180.0F);
        float reach = entity.getAIMoveSpeed() * friction / Math.max(speed, 1.0F) * speed;
        float dx = -(reach * sin);
        float dz = reach * cos;
        if (MathHelper.abs(dx) > MathHelper.abs(dz)) {
            dx += Math.signum(dx) * entity.width / 2.0F;
            dz = 0.0F;
        } else {
            dx = 0.0F;
            dz += Math.signum(dz) * entity.width / 2.0F;
        }
        int l = MathHelper.floor_double(entity.posX + dx);
        int i1 = MathHelper.floor_double(entity.posZ + dz);
        if (i == l && k == i1) {
            return false;
        }
        PathPoint size = new PathPoint(
            MathHelper.floor_float(entity.width + 1.0F),
            MathHelper.floor_float(entity.height + rider.height + 1.0F),
            MathHelper.floor_float(entity.width + 1.0F));
        Block block = entity.worldObj.getBlock(i, j, k);
        boolean blocked = !isStepOrSlab(block)
            && (block.getMaterial() != Material.air || !isStepOrSlab(entity.worldObj.getBlock(i, j - 1, k)));
        return blocked && PathFinder.func_82565_a(entity, l, j, i1, size, false, false, true) == 0
            && PathFinder.func_82565_a(entity, i, j + 1, k, size, false, false, true) == 1
            && PathFinder.func_82565_a(entity, l, j + 1, i1, size, false, false, true) == 1;
    }

    private static boolean isStepOrSlab(Block block) {
        return block.getRenderType() == 10 || block instanceof BlockSlab;
    }

    /** Now and then at speed, the ride wears the rod down, leaving a fishing rod when it breaks. */
    private void wearRod(E entity, EntityPlayer rider) {
        if (rider.capabilities.isCreativeMode || currentSpeed < maxSpeed * 0.5F
            || entity.getRNG()
                .nextFloat() >= 0.006F
            || boost(entity).behavioral$isSpeedBoosted()) {
            return;
        }
        ItemStack held = rider.getHeldItem();
        if (held != null && held.getItem() == Items.carrot_on_a_stick) {
            held.damageItem(1, rider);
            if (held.stackSize == 0) {
                ItemStack rod = new ItemStack(Items.fishing_rod);
                rod.setTagCompound(held.stackTagCompound);
                rider.inventory.mainInventory[rider.inventory.currentItem] = rod;
            }
        }
    }
}
