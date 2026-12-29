package industries.angelic.behavioral.client;

import net.minecraft.client.settings.KeyBinding;

import org.lwjgl.input.Keyboard;

import cpw.mods.fml.client.registry.ClientRegistry;

/** Common client controls for mount mods. Each mod handles input only for its own mounts. */
public final class MountKeys {

    private static KeyBinding descend;

    private MountKeys() {}

    /** Call during client setup. The first mount mod registers the key, later ones share it. */
    public static KeyBinding descend() {
        if (descend == null) {
            descend = new KeyBinding("key.behavioral.descend", Keyboard.KEY_X, "key.categories.movement");
            ClientRegistry.registerKeyBinding(descend);
        }
        return descend;
    }
}
