package industries.angelic.behavioral.entity.body;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.Config;
import industries.angelic.behavioral.core.motion.Move;

/** Server-side room for lift. A wing can fold to walk through a gap, but cannot produce lift there. */
public final class WingFlight {

    private static final Map<Class<?>, Wings> WINGS = new ConcurrentHashMap<>();

    private interface Rule<E extends EntityLiving> {

        boolean check(E mob, boolean moving);
    }

    private static final class Wings {

        final Rule<EntityLiving> rule;
        final BodyShape<EntityLiving> open;

        Wings(Rule<EntityLiving> rule, BodyShape<EntityLiving> open) {
            this.rule = rule;
            this.open = open;
        }
    }

    private WingFlight() {}

    /**
     * Register during initialization. Describe the minimum open stroke, above the feet, in both
     * directions even when landed. Exclude the downstroke into the floor and optional tip feathers.
     * FlightMotor uses this automatically. Use the predicate for takeoff and call prepare before custom flight travel.
     */
    @SafeVarargs
    public static <E extends EntityLiving> Predicate<E> register(BodyShape<E> open, Class<? extends E>... types) {
        Map<E, Check<E>> checks = new WeakHashMap<>();
        Rule<E> rule = (mob, moving) -> {
            if (!Config.requireWingSpace || mob.worldObj == null || mob.worldObj.isRemote || mob.noClip) return true;
            return checks.computeIfAbsent(mob, key -> new Check<>(open))
                .check(mob, moving);
        };
        for (Class<? extends E> type : types) {
            WINGS.put(
                type,
                new Wings(
                    (mob, moving) -> rule.check(type.cast(mob), moving),
                    (mob, pose, out) -> open.parts(type.cast(mob), pose, out)));
        }
        return mob -> rule.check(mob, false);
    }

    /** Unregistered flyers, such as floating spirits, do not need wings. */
    public static boolean canFly(EntityLiving mob) {
        return check(mob, false);
    }

    /** Call immediately before custom flight travel. FlightMotor.travel already does this. */
    public static boolean prepare(EntityLiving mob) {
        return check(mob, true);
    }

    private static Wings wings(EntityLiving mob) {
        for (Class<?> type = mob.getClass(); type != null; type = type.getSuperclass()) {
            Wings wings = WINGS.get(type);
            if (wings != null) return wings;
        }
        return null;
    }

    private static boolean check(EntityLiving mob, boolean moving) {
        Wings wings = wings(mob);
        return wings == null || wings.rule.check(mob, moving);
    }

    /**
     * Plan once per autonomous destination. Returns ordered waypoints including the destination,
     * or an empty array if no short route through loaded terrain fits. Ceiling limits foot height.
     */
    public static Move[] route(EntityLiving mob, Move destination, double ceiling) {
        if (!destination.isTowardPoint()) throw new IllegalArgumentException("Expected a flight destination");
        Wings wings = wings(mob);
        return new FlightRoute(mob, wings == null ? null : wings.open).plan(mob, destination, ceiling);
    }

    private static final class Check<E extends EntityLiving> {

        private final BodyShape<E> open;
        private final FoldingParts<E> stroke, probe;
        private final WingSweep sweep = new WingSweep();
        private int flightTick = -2;
        private float flightYaw;
        private int tick = -1;
        private BodyPose pose;
        private boolean clear;

        Check(BodyShape<E> open) {
            // Require a few clear ticks to spread again instead of hopping along the wall.
            this.open = open;
            stroke = new FoldingParts<>(open, 4);
            probe = new FoldingParts<>(open, 0);
        }

        boolean check(E mob, boolean moving) {
            if (pose == null || tick != mob.ticksExisted
                || pose.x != mob.posX
                || pose.y != mob.posY
                || pose.z != mob.posZ
                || pose.pitch != mob.rotationPitch
                || pose.yaw != mob.renderYawOffset) {
                BodyPose next = new BodyPose(
                    mob.posX,
                    mob.posY,
                    mob.posZ,
                    mob.renderYawOffset,
                    mob.rotationPitch,
                    0,
                    0);
                // Input can turn the rider before the lift check. Keep an established flight
                // on the clear side of the turn instead of treating a rejected input as a fold.
                if (mob.ticksExisted - flightTick <= 1 && !mob.onGround) next = turn(mob, next, flightYaw);
                else if (moving && clear && tick == mob.ticksExisted) next = turn(mob, next, pose.yaw);
                tick = mob.ticksExisted;
                pose = next;
                clear = stroke.applyAsLong(mob, pose) == 0;
            }
            if (moving && clear) {
                flightTick = tick;
                flightYaw = pose.yaw;
                sweep.clip(mob, pose, open);
            }
            return clear;
        }

        private BodyPose turn(E mob, BodyPose target, float start) {
            float delta = MathHelper.wrapAngleTo180_float(target.yaw - start);
            if (delta == 0) return target;
            int steps = (int) Math.ceil(Math.abs(delta) / 4);
            BodyPose safe = target.withYaw(start);
            for (int i = 1; i <= steps; i++) {
                BodyPose next = i == steps ? target : target.withYaw(start + delta * i / steps);
                // Hypothetical contact must never start the real wing's recovery timer.
                if (probe.applyAsLong(mob, next) != 0) {
                    if (mob.rotationYawHead == target.yaw) mob.rotationYawHead = safe.yaw;
                    mob.rotationYaw = mob.renderYawOffset = safe.yaw;
                    return safe;
                }
                safe = next;
            }
            return target;
        }
    }
}
