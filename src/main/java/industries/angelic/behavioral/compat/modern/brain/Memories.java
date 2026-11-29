package industries.angelic.behavioral.compat.modern.brain;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;

/** The modern brain's common memory modules, named after vanilla's {@code MemoryModuleType}s. */
public final class Memories {

    private Memories() {}

    public static final Key<Targets.Walk> WALK_TARGET = Key
        .of("walk_target", Targets.Walk.class, Persistence.TRANSIENT);
    public static final Key<Targets.Position> LOOK_TARGET = Key
        .of("look_target", Targets.Position.class, Persistence.TRANSIENT);
    public static final Key<EntityLivingBase> ATTACK_TARGET = Key
        .of("attack_target", EntityLivingBase.class, Persistence.TRANSIENT);
    public static final Key<Boolean> ATTACK_COOLING_DOWN = Key
        .of("attack_cooling_down", Boolean.class, Persistence.TRANSIENT);
    /** Set by the hurt-by sensor while the mob remembers who hurt it. */
    public static final Key<EntityLivingBase> HURT_BY_ENTITY = Key
        .of("hurt_by_entity", EntityLivingBase.class, Persistence.TRANSIENT);
    public static final Key<Entity> AVOID_TARGET = Key.of("avoid_target", Entity.class, Persistence.TRANSIENT);
    public static final Key<EntityPlayer> NEAREST_VISIBLE_PLAYER = Key
        .of("nearest_visible_player", EntityPlayer.class, Persistence.TRANSIENT);
    /** Living entities within 16 blocks, nearest first. */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static final Key<List<EntityLivingBase>> NEAREST_LIVING_ENTITIES = (Key) Key
        .of("nearest_living_entities", List.class, Persistence.TRANSIENT);
    /** The tick the walk target became unreachable, for giving up on it. */
    public static final Key<Long> CANT_REACH_WALK_TARGET_SINCE = Key
        .of("cant_reach_walk_target_since", Long.class, Persistence.TRANSIENT);
    public static final Key<Boolean> IS_PANICKING = Key.of("is_panicking", Boolean.class, Persistence.TRANSIENT);
}
