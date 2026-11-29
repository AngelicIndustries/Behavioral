package industries.angelic.behavioral.compat.alexsmobs;

/**
 * A mob that plays one animation at a time and counts its ticks, like Citadel's {@code IAnimatedEntity}, which has
 * the same methods: a port that implements {@code IAnimatedEntity} implements {@code Animated<Animation>} as it is.
 * The mob advances the tick and syncs the animation to clients itself.
 */
public interface Animated<A> {

    A getAnimation();

    void setAnimation(A animation);

    int getAnimationTick();
}
