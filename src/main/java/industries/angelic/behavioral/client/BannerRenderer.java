package industries.angelic.behavioral.client;

import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraftforge.client.event.RenderLivingEvent;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import industries.angelic.behavioral.network.BannerView;

/**
 * Draws the server's banner text above brain-driven entities, like a vanilla nametag but larger, multi-line and on a
 * darker panel. It stays readable through walls, faintly, the way a nametag does.
 */
public final class BannerRenderer {

    /** 1.25 times the size of a nametag. */
    private static final float SCALE = 0.016666668F * 2.0F;
    private static final int LINE_HEIGHT = 10;
    private static final int PADDING = 3;
    private static final double MAX_DISTANCE = 32;

    @SubscribeEvent
    public void onSpecials(RenderLivingEvent.Specials.Post event) {
        List<String> lines = BannerView.get(event.entity.getEntityId());
        if (lines == null || lines.isEmpty()) {
            return;
        }
        RenderManager renderManager = RenderManager.instance;
        FontRenderer font = renderManager.getFontRenderer();
        if (font == null || renderManager.livingPlayer == null
            || event.entity.getDistanceSqToEntity(renderManager.livingPlayer) > MAX_DISTANCE * MAX_DISTANCE) {
            return;
        }
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, font.getStringWidth(line));
        }
        int height = lines.size() * LINE_HEIGHT;
        int left = -width / 2;

        GL11.glPushMatrix();
        GL11.glTranslatef((float) event.x, (float) event.y + event.entity.height + 0.6F, (float) event.z);
        GL11.glNormal3f(0.0F, 1.0F, 0.0F);
        GL11.glRotatef(-renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
        GL11.glScalef(-SCALE, -SCALE, SCALE);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(770, 771, 1, 0);

        GL11.glDisable(GL11.GL_TEXTURE_2D);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setColorRGBA_F(0.0F, 0.0F, 0.0F, 0.45F);
        tessellator.addVertex(left - PADDING, -height - PADDING, 0.0D);
        tessellator.addVertex(left - PADDING, PADDING - 1, 0.0D);
        tessellator.addVertex(-left + PADDING, PADDING - 1, 0.0D);
        tessellator.addVertex(-left + PADDING, -height - PADDING, 0.0D);
        tessellator.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);

        // A faint pass that shows through blocks, then the full pass where the banner is in view.
        drawLines(font, lines, left, height, 0x20FFFFFF);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(true);
        drawLines(font, lines, left, height, 0xFFFFFFFF);

        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glPopMatrix();
    }

    private static void drawLines(FontRenderer font, List<String> lines, int left, int height, int colour) {
        for (int i = 0; i < lines.size(); i++) {
            font.drawString(lines.get(i), left, -height + i * LINE_HEIGHT, colour);
        }
    }
}
