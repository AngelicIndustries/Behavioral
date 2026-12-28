package industries.angelic.behavioral.coremod;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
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
        List<String> mixins = new ArrayList<>(
            Arrays.asList(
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
                "minecraft.MixinPotentialSpawns",
                "minecraft.MixinPassiveSpawns",
                "minecraft.MixinBlockSpawner",
                "minecraft.MixinEntity",
                "minecraft.MixinEntityAIAvoidEntity",
                "minecraft.MixinEntityEnderman",
                "minecraft.MixinEntityLiving",
                "minecraft.MixinEntityLivingBase",
                "minecraft.MixinEntityPartClearance",
                "minecraft.MixinEntityTrackerEntry",
                "minecraft.MixinEntityWither",
                "minecraft.MixinNetHandlerPlayServer",
                "minecraft.AccessorPotion",
                "minecraft.MixinLivingDamageGait",
                "minecraft.MixinWorldMultipartProjectiles",
                "minecraft.MixinWorld"));
        if (FMLLaunchHandler.side()
            .isClient()) {
            mixins.add("minecraft.client.MixinEntityRenderer");
            mixins.add("minecraft.client.MixinLivingDamageGait");
        }
        // Only in a game test run: its clock redirect would clash with other mods' on the same server loop, as
        // ServerUtilities' tick time, and a dedicated server with both wouldn't start.
        if (System.getProperty("behavioral.gametest") != null) {
            mixins.add("minecraft.MixinMinecraftServer");
        }
        return mixins;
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
