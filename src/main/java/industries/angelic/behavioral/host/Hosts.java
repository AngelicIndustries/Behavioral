package industries.angelic.behavioral.host;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;

import industries.angelic.behavioral.Behavioral;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.BehavioralCreature;
import industries.angelic.behavioral.entity.BehavioralHost;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.inspect.PoseService;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLiving;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityLivingBase;

/**
 * Brains for any mob: our own {@link BehavioralHost}s and mobs of other classes whose AI is replaced (see
 * {@link Replacements}). For a replaced mob the brain runs instead of the whole vanilla AI tick, on either AI path,
 * after the vanilla bookkeeping that isn't AI: the entity age, despawning, the sensing cache and, unless the
 * behaviour opts out, the mob's own {@code updateAITick} (village checks, trading, love timers).
 */
public final class Hosts {

    private static final String NO_AI = "NoAI";

    private Hosts() {}

    /** The entity's brain on the server, or null if it has none. */
    public static Brain<?> brainOf(Entity entity) {
        if (entity instanceof BehavioralHost) {
            return ((BehavioralHost) entity).behavioralBrain();
        }
        if (!(entity instanceof EntityLiving) || entity.worldObj == null || entity.worldObj.isRemote) {
            return null;
        }
        return resolve((EntityLiving) entity);
    }

    /** The current server brain, without resolving a replacement or creating a brain. */
    public static Brain<?> attachedBrain(Entity entity) {
        if (entity.worldObj == null || entity.worldObj.isRemote) return null;
        if (entity instanceof BehavioralHost) return ((BehavioralHost) entity).behavioralBrain();
        return entity instanceof BrainSlot ? ((BrainSlot) entity).behavioral$brain() : null;
    }

    /** Halt the existing brain when its entity dies or unloads with its chunk. */
    public static void removed(Entity entity) {
        Brain<?> brain = attachedBrain(entity);
        if (brain != null) {
            brain.halt(entity.isDead ? "removed from the world" : "unloaded");
        }
    }

    /**
     * Whether a native port drives the mob, rather than its own AI in a bridge: what mixins that stop a mob's own code
     * from steering it should check.
     */
    public static boolean isPorted(EntityLivingBase entity) {
        if (!isReplaced(entity)) {
            return false;
        }
        Brain<?> brain = brainOf(entity);
        return brain != null && !brain.behavior()
            .isBridge();
    }

    /** Whether a brain replaces this mob's vanilla AI. */
    public static boolean isReplaced(EntityLivingBase entity) {
        return entity instanceof EntityLiving && !(entity instanceof BehavioralHost)
            && !entity.worldObj.isRemote
            && resolve((EntityLiving) entity) != null;
    }

    /**
     * Makes every loaded mob of exactly this class look up its replacement again on its next tick, after a
     * replacement was turned on or off. A running brain is halted and dropped.
     */
    public static int reresolve(Class<?> type) {
        int count = 0;
        for (WorldServer world : MinecraftServer.getServer().worldServers) {
            for (Object o : world.loadedEntityList) {
                if (o == null || Replacements.replacementType(o.getClass()) != type || o instanceof BehavioralHost) {
                    continue;
                }
                BrainSlot slot = (BrainSlot) o;
                Brain<?> brain = slot.behavioral$brain();
                if (brain != null) {
                    brain.halt("replacement changed");
                    brain.rest();
                }
                slot.behavioral$setBrain(null);
                slot.behavioral$setResolved(false);
                count++;
            }
        }
        return count;
    }

    /**
     * Drives one mob with a behaviour of its own, whatever its class: for testing primitives on vanilla mobs, or for
     * a mod that wants a single mob to behave differently. Call before its first tick or any time after; a brain it
     * had is halted.
     */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static <E extends EntityLiving> Brain<E> drive(E entity, Behavior<? super E> behavior) {
        BrainSlot slot = (BrainSlot) entity;
        Brain<?> old = slot.behavioral$brain();
        if (old != null) {
            old.halt("driven by another behaviour");
        }
        Brain<E> brain = new Brain(entity, behavior);
        slot.behavioral$setBrain(brain);
        slot.behavioral$setResolved(true);
        slot.behavioral$setKeepVanilla(false);
        return brain;
    }

    /** Keeps one mob on vanilla AI even though its class is replaced. Call before its first tick. */
    public static void keepVanilla(EntityLiving entity) {
        BrainSlot slot = (BrainSlot) entity;
        slot.behavioral$setKeepVanilla(true);
        slot.behavioral$setBrain(null);
        slot.behavioral$setResolved(true);
    }

    public static boolean isNoAI(EntityLiving entity) {
        if (entity instanceof BehavioralCreature) {
            return ((BehavioralCreature) entity).isNoAI();
        }
        return ((BrainSlot) entity).behavioral$noAI();
    }

    public static void setNoAI(EntityLiving entity, boolean noAI) {
        if (entity instanceof BehavioralCreature) {
            ((BehavioralCreature) entity).setNoAI(noAI);
            return;
        }
        BrainSlot slot = (BrainSlot) entity;
        if (slot.behavioral$noAI() == noAI) {
            return;
        }
        slot.behavioral$setNoAI(noAI);
        Brain<?> brain = slot.behavioral$brain();
        if (noAI && brain != null) {
            brain.halt("NoAI");
            brain.rest();
        }
    }

    /**
     * Called instead of the vanilla AI tick.
     *
     * @return false to run the vanilla AI
     */
    public static boolean replaceAiTick(EntityLivingBase entity) {
        if (!(entity instanceof EntityLiving) || entity instanceof BehavioralHost) {
            return false;
        }
        EntityLiving living = (EntityLiving) entity;
        Brain<?> brain = resolve(living);
        if (brain == null) {
            return false;
        }
        if (!brain.behavior()
            .ownBookkeeping()) {
            AccessorEntityLivingBase base = (AccessorEntityLivingBase) living;
            base.behavioral$setEntityAge(base.behavioral$getEntityAge() + 1);
            ((AccessorEntityLiving) living).behavioral$despawnEntity();
            living.getEntitySenses()
                .clearSensingCache();
            if (brain.behavior()
                .keepsMobTick()) {
                base.behavioral$updateAITick();
            }
        }
        if (living.isDead) {
            return true;
        }
        if (isNoAI(living)) {
            brain.rest();
        } else {
            brain.tick();
        }
        return true;
    }

    public static void write(EntityLiving entity, NBTTagCompound tag) {
        if (entity instanceof BehavioralHost || entity.worldObj == null || entity.worldObj.isRemote) {
            return;
        }
        Brain<?> brain = resolve(entity);
        if (brain != null) {
            tag.setBoolean(NO_AI, PoseService.savedNoAI(entity, isNoAI(entity)));
            brain.writeToNBT(tag);
        }
    }

    public static void read(EntityLiving entity, NBTTagCompound tag) {
        if (entity instanceof BehavioralHost || entity.worldObj == null || entity.worldObj.isRemote) {
            return;
        }
        Brain<?> brain = resolve(entity);
        if (brain != null) {
            ((BrainSlot) entity).behavioral$setNoAI(tag.getBoolean(NO_AI));
            brain.readFromNBT(tag);
        }
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static Brain<?> resolve(EntityLiving entity) {
        BrainSlot slot = (BrainSlot) entity;
        if (!slot.behavioral$resolved()) {
            slot.behavioral$setResolved(true);
            Behavior<?> behavior = Replacements.forClass(entity.getClass());
            if (behavior != null && !slot.behavioral$keepVanilla()) {
                try {
                    slot.behavioral$setBrain(new Brain(entity, behavior));
                } catch (RuntimeException e) {
                    Behavioral.LOG.error("Couldn't create the brain of {}; it keeps vanilla AI", entity, e);
                }
            }
        }
        return slot.behavioral$brain();
    }
}
