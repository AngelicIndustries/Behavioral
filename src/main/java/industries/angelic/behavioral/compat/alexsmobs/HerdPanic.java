package industries.angelic.behavioral.compat.alexsmobs;

/** Alex's Mobs' {@code IHerdPanic}: a herd animal whose fright spreads to the herd. */
public interface HerdPanic {

    void onPanic();

    boolean canPanic();
}
