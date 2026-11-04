package industries.angelic.behavioral.gui;

import java.util.Arrays;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.ConfigElement;

import cpw.mods.fml.client.IModGuiFactory;
import cpw.mods.fml.client.config.GuiConfig;
import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.Config;

@SuppressWarnings("unused")
public class GuiFactory implements IModGuiFactory {

    @Override
    public void initialize(Minecraft minecraftInstance) {}

    @Override
    public Class<? extends GuiScreen> mainConfigGuiClass() {
        return ConfigGui.class;
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }

    @Override
    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element) {
        return null;
    }

    public static class ConfigGui extends GuiConfig {

        public ConfigGui(GuiScreen parentScreen) {
            super(
                parentScreen,
                Arrays.asList(
                    new ConfigElement(
                        Config.getRawConfig()
                            .getCategory(Config.Categories.general)),
                    new ConfigElement(
                        Config.getRawConfig()
                            .getCategory(Config.Categories.debug))),
                Behavioral.MODID,
                Behavioral.MODID,
                false,
                false,
                I18n.format(Behavioral.MODID + ".configgui.title"));
        }

        @Override
        protected void actionPerformed(GuiButton b) {
            super.actionPerformed(b);
            // "Done" button
            if (b.id == 2000) {
                Config.getRawConfig()
                    .save();
                Config.loadConfig(Behavioral.confFile);
            }
        }
    }
}
