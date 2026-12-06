package industries.angelic.behavioral.coremod;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;

import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/** Loads the mixins that let a brain replace the AI of any mob. */
@SuppressWarnings("unused")
@IFMLLoadingPlugin.MCVersion("1.7.10")
public class EarlyMixinLoader implements IEarlyMixinLoader, IFMLLoadingPlugin {

    @Override
    public String getMixinConfig() {
        return "mixins.behavioral.early.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        return Arrays.asList(
            "minecraft.AccessorEntityAIControlledByPlayer",
            "minecraft.AccessorEntityAISit",
            "minecraft.AccessorEntityAITasks",
            "minecraft.AccessorEntityCreature",
            "minecraft.AccessorEntityGhast",
            "minecraft.AccessorEntityJumpHelper",
            "minecraft.AccessorEntityLiving",
            "minecraft.AccessorEntityLivingBase",
            "minecraft.AccessorEntityLookHelper",
            "minecraft.AccessorEntityMoveHelper",
            "minecraft.AccessorEntitySilverfish",
            "minecraft.AccessorEntitySlime",
            "minecraft.AccessorEntitySquid",
            "minecraft.AccessorEntityTameable",
            "minecraft.AccessorEntityWither",
            "minecraft.MixinChunk",
            "minecraft.MixinEntity",
            "minecraft.MixinEntityEnderman",
            "minecraft.MixinEntityLiving",
            "minecraft.MixinEntityLivingBase",
            "minecraft.MixinEntityPartClearance",
            "minecraft.MixinEntityTrackerEntry",
            "minecraft.MixinEntityWither",
            "minecraft.MixinWorld");
    }

    @Override
    public String[] getASMTransformerClass() {
        return null;
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
