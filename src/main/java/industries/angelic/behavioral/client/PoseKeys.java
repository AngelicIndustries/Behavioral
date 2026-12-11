package industries.angelic.behavioral.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

import org.lwjgl.input.Keyboard;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import industries.angelic.behavioral.network.Network;
import industries.angelic.behavioral.network.PoseMessage;

/**
 * Opens the {@link PoseEditor} on the mob under the crosshair, freezing it, or on the mob already frozen. Numpad
 * Enter, which a big pack leaves free; rebindable.
 */
public final class PoseKeys {

    public static final KeyBinding TOGGLE = new KeyBinding(
        "key.behavioral.pose",
        Keyboard.KEY_NUMPADENTER,
        "key.categories.behavioral");

    /** The mob frozen to pose, or -1. */
    static int posed = -1;

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (!TOGGLE.isPressed()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || mc.theWorld == null || mc.thePlayer == null) {
            return;
        }
        if (posed >= 0 && mc.theWorld.getEntityByID(posed) != null) {
            mc.displayGuiScreen(new PoseEditor(posed));
            return;
        }
        Entity target = InspectKey.lookedAt(mc);
        if (target == null) {
            mc.thePlayer.addChatMessage(new ChatComponentText(EnumChatFormatting.GRAY + "Look at a mob to pose it."));
            return;
        }
        posed = target.getEntityId();
        Network.CHANNEL.sendToServer(new PoseMessage(PoseMessage.Kind.TOGGLE, posed));
        mc.displayGuiScreen(new PoseEditor(posed));
    }
}
