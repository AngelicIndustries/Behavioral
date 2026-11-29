package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityWolf;

import industries.angelic.behavioral.host.LegacyAi;
import industries.angelic.behavioral.host.Replacements;

/** Behavioral ports of vanilla mobs. Off unless turned on in the config, or by a game test. */
public final class VanillaReplacements {

    public static final String ZOMBIE = "minecraft.zombie";
    public static final String SPIDER = "minecraft.spider";
    public static final String SQUID = "minecraft.squid";
    public static final String GHAST = "minecraft.ghast";
    public static final String SKELETON = "minecraft.skeleton";
    public static final String COW = "minecraft.cow";
    public static final String WOLF = "minecraft.wolf";
    /** Vanilla's own AI run inside a brain, for mobs without a native port yet. */
    public static final String SLIME_LEGACY = "minecraft.slime.legacy";
    public static final String WITCH_LEGACY = "minecraft.witch.legacy";
    public static final String CHICKEN_LEGACY = "minecraft.chicken.legacy";

    private VanillaReplacements() {}

    public static void register() {
        Replacements.register(ZOMBIE, EntityZombie.class, ZombieBehavior.BEHAVIOR, false);
        Replacements.register(SPIDER, EntitySpider.class, SpiderBehavior.BEHAVIOR, false);
        Replacements.register(SQUID, EntitySquid.class, SquidBehavior.BEHAVIOR, false);
        Replacements.register(GHAST, EntityGhast.class, GhastBehavior.BEHAVIOR, false);
        Replacements.register(SKELETON, EntitySkeleton.class, SkeletonBehavior.BEHAVIOR, false);
        Replacements.register(COW, EntityCow.class, CowBehavior.BEHAVIOR, false);
        Replacements.register(WOLF, EntityWolf.class, WolfBehavior.BEHAVIOR, false);
        Replacements.register(SLIME_LEGACY, EntitySlime.class, LegacyAi.<EntitySlime>behavior(), false);
        Replacements.register(WITCH_LEGACY, EntityWitch.class, LegacyAi.<EntityWitch>behavior(), false);
        Replacements.register(CHICKEN_LEGACY, EntityChicken.class, LegacyAi.<EntityChicken>behavior(), false);
    }
}
