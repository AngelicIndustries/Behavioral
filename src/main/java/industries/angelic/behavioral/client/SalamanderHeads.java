package industries.angelic.behavioral.client;

import java.util.function.Predicate;

import net.minecraft.entity.Entity;

import cpw.mods.fml.common.Loader;
import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.host.FineSync;

/**
 * With Salamander, the heads of {@link FineSync}'s mobs ease between the turns the server sends, through its
 * {@code HeadTurns} API, rather than snap to each. Reached by name, so Behavioral needs no Salamander to build or run.
 */
public final class SalamanderHeads {

    private SalamanderHeads() {}

    public static void register() {
        if (!Loader.isModLoaded("salamander")) {
            return;
        }
        try {
            Predicate<Entity> eased = FineSync::onClient;
            Class.forName("industries.angelic.salamander.api.entity.HeadTurns")
                .getMethod("ease", Predicate.class)
                .invoke(null, eased);
        } catch (ReflectiveOperationException e) {
            Behavioral.LOG.info("Salamander has no head easing yet; mob heads keep vanilla's steps");
        }
    }
}
