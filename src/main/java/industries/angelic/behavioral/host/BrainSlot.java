package industries.angelic.behavioral.host;

import industries.angelic.behavioral.entity.Brain;

/** What the mixin adds to every {@code EntityLiving}. Use {@link Hosts}, not this. */
public interface BrainSlot {

    Brain<?> behavioral$brain();

    void behavioral$setBrain(Brain<?> brain);

    /** Whether the mob's class was looked up in the replacements yet. */
    boolean behavioral$resolved();

    void behavioral$setResolved(boolean resolved);

    /** Keeps this one mob on vanilla AI, e.g. to compare it with a replaced one. */
    boolean behavioral$keepVanilla();

    void behavioral$setKeepVanilla(boolean keep);

    boolean behavioral$noAI();

    void behavioral$setNoAI(boolean noAI);
}
