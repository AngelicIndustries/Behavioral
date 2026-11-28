package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;

import industries.angelic.behavioral.host.Replacements;

/** Behavioral ports of vanilla mobs. Off unless turned on in the config, or by a game test. */
public final class VanillaReplacements {

    public static final String ZOMBIE = "minecraft.zombie";
    public static final String SPIDER = "minecraft.spider";

    private VanillaReplacements() {}

    public static void register() {
        Replacements.register(ZOMBIE, EntityZombie.class, ZombieBehavior.BEHAVIOR, false);
        Replacements.register(SPIDER, EntitySpider.class, SpiderBehavior.BEHAVIOR, false);
    }
}
