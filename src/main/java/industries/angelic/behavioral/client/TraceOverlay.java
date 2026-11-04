package industries.angelic.behavioral.client;

import java.util.List;

import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.behavioral.network.TraceView;

/** Shows the watched entity's trace on the left of the HUD. */
public final class TraceOverlay {

    @SubscribeEvent
    public void onText(RenderGameOverlayEvent.Text event) {
        List<String> lines = TraceView.current();
        if (lines.isEmpty()) {
            return;
        }
        if (!event.left.isEmpty()) {
            event.left.add("");
        }
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i == 0) {
                event.left.add(EnumChatFormatting.YELLOW + line);
            } else if (line.startsWith("FOREIGN")) {
                event.left.add(EnumChatFormatting.RED + line);
            } else {
                event.left.add(line);
            }
        }
    }
}
