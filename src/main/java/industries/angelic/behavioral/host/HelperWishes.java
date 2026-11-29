package industries.angelic.behavioral.host;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityJumpHelper;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.entity.ai.EntityMoveHelper;

import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityJumpHelper;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLookHelper;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityMoveHelper;

/**
 * What vanilla goals told a mob's move, jump and look helpers this tick, taken as requests instead of left for the
 * helpers to write the body. Each call consumes the wish. Helper classes a mod replaced run themselves, since they
 * may move the body their own way.
 */
public final class HelperWishes {

    private HelperWishes() {}

    /** The move and jump wishes as one move, or null if there were none. */
    public static Move move(EntityLiving entity) {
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
        return move;
    }

    /** The look wish, or null if there was none. */
    public static Look look(EntityLiving entity) {
        EntityLookHelper lookHelper = entity.getLookHelper();
        if (lookHelper.getClass() != EntityLookHelper.class) {
            lookHelper.onUpdateLook();
            return null;
        }
        AccessorEntityLookHelper look = (AccessorEntityLookHelper) lookHelper;
        if (!look.behavioral$isLooking()) {
            return null;
        }
        look.behavioral$setLooking(false);
        return Look.at(look.behavioral$getX(), look.behavioral$getY(), look.behavioral$getZ())
            .withRates(look.behavioral$getYawRate(), look.behavioral$getPitchRate());
    }
}
