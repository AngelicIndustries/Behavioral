package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityCow;

import industries.angelic.behavioral.host.LegacyAi;
import industries.angelic.behavioral.host.Replacements;

/** Behavioral ports of vanilla mobs. Off unless turned on in the config, or by a game test. */
public final class VanillaReplacements {

    public static final String ZOMBIE = "minecraft.zombie";
    public static final String SPIDER = "minecraft.spider";
    /** Vanilla's own AI run inside a brain, for mobs without a native port yet. */
    public static final String SKELETON_LEGACY = "minecraft.skeleton.legacy";
    public static final String COW_LEGACY = "minecraft.cow.legacy";
    public static final String SLIME_LEGACY = "minecraft.slime.legacy";

    private VanillaReplacements() {}

    public static void register() {
        Replacements.register(ZOMBIE, EntityZombie.class, ZombieBehavior.BEHAVIOR, false);
        Replacements.register(SPIDER, EntitySpider.class, SpiderBehavior.BEHAVIOR, false);
        Replacements.register(SKELETON_LEGACY, EntitySkeleton.class, LegacyAi.<EntitySkeleton>behavior(), false);
        Replacements.register(COW_LEGACY, EntityCow.class, LegacyAi.<EntityCow>behavior(), false);
        Replacements.register(SLIME_LEGACY, EntitySlime.class, LegacyAi.<EntitySlime>behavior(), false);
    }
}
