package industries.angelic.behavioral.entity;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.entity.EntityLivingBase;

/** Opt-in damage guards for mobs whose gait is driven by their own movement. */
public final class MobLocomotion {

    private static final Set<String> PACKAGES = new HashSet<>();
    private static volatile ClassValue<Boolean> guarded = guards();

    private MobLocomotion() {}

    /** Include subclasses outside this package. Registration never loads a concrete mob from an early mixin. */
    public static synchronized void protectPackage(String name) {
        if (name == null || name.isEmpty() || name.endsWith("."))
            throw new IllegalArgumentException("Expected a package name");
        if (PACKAGES.add(name + ".")) guarded = guards();
    }

    private static ClassValue<Boolean> guards() {
        String[] prefixes = PACKAGES.toArray(new String[0]);
        return new ClassValue<Boolean>() {

            @Override
            protected Boolean computeValue(Class<?> type) {
                for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                    for (String prefix : prefixes) if (c.getName()
                        .startsWith(prefix)) return true;
                }
                return false;
            }
        };
    }

    /** Applied at both vanilla hurt writes, without canceling damage, recoil, sounds, timers or status events. */
    public static float damageLimbAmount(Class<?> type, float current, float incoming) {
        return guarded.get(type) ? current : incoming;
    }

    /** Same horizontal gait envelope as vanilla, but usable by tracker-only client travel and custom physics. */
    public static void updateHorizontalGait(EntityLivingBase mob) {
        updateHorizontalGait(mob, 4);
    }

    /** The gait with its own gain on the distance moved, as a modern {@code calculateEntityAnimation} override. */
    public static void updateHorizontalGait(EntityLivingBase mob, float gain) {
        mob.prevLimbSwingAmount = mob.limbSwingAmount;
        mob.limbSwingAmount = nextLimbAmount(
            mob.limbSwingAmount,
            mob.posX - mob.prevPosX,
            mob.posZ - mob.prevPosZ,
            gain);
        mob.limbSwing += mob.limbSwingAmount;
    }

    public static float nextLimbAmount(float current, double dx, double dz) {
        return nextLimbAmount(current, dx, dz, 4);
    }

    public static float nextLimbAmount(float current, double dx, double dz, float gain) {
        float target = (float) Math.min(1, Math.sqrt(dx * dx + dz * dz) * gain);
        return current + (target - current) * .4F;
    }
}
