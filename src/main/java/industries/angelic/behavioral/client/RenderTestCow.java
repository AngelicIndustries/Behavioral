package industries.angelic.behavioral.client;

import net.minecraft.client.model.ModelCow;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

public final class RenderTestCow extends RenderLiving {

    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/cow/cow.png");

    public RenderTestCow() {
        super(new ModelCow(), 0.7F);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return TEXTURE;
    }
}
