package industries.angelic.behavioral.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import org.lwjgl.input.Keyboard;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;

/** Opens the inspector on the mob under the crosshair, up to 32 blocks away and through walls. */
public final class InspectKey {

    public static final KeyBinding KEY = new KeyBinding(
        "key.behavioral.inspect",
        Keyboard.KEY_I,
        "key.categories.behavioral");

    private static final double RANGE = 32;

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (!KEY.isPressed()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || mc.theWorld == null || mc.thePlayer == null) {
            return;
        }
        Entity target = lookedAt(mc);
        if (target == null) {
            mc.thePlayer
                .addChatMessage(new ChatComponentText(EnumChatFormatting.GRAY + "Look at a mob to inspect it."));
            return;
        }
        mc.displayGuiScreen(new InspectorScreen(target.getEntityId()));
    }

    /** The nearest living entity the view ray passes through. */
    private static Entity lookedAt(Minecraft mc) {
        EntityLivingBase viewer = mc.renderViewEntity;
        Vec3 eye = viewer.getPosition(1.0F);
        Vec3 look = viewer.getLook(1.0F);
        Vec3 end = eye.addVector(look.xCoord * RANGE, look.yCoord * RANGE, look.zCoord * RANGE);
        List<?> candidates = mc.theWorld.getEntitiesWithinAABBExcludingEntity(
            viewer,
            viewer.boundingBox.addCoord(look.xCoord * RANGE, look.yCoord * RANGE, look.zCoord * RANGE)
                .expand(1, 1, 1));
        Entity best = null;
        double bestDistance = RANGE;
        for (Object o : candidates) {
            if (!(o instanceof EntityLivingBase)) {
                continue;
            }
            Entity entity = (Entity) o;
            float border = entity.getCollisionBorderSize();
            AxisAlignedBB box = entity.boundingBox.expand(border, border, border);
            MovingObjectPosition hit = box.calculateIntercept(eye, end);
            double distance;
            if (box.isVecInside(eye)) {
                distance = 0;
            } else if (hit != null) {
                distance = eye.distanceTo(hit.hitVec);
            } else {
                continue;
            }
            if (distance < bestDistance) {
                best = entity;
                bestDistance = distance;
            }
        }
        return best;
    }
}
