package industries.angelic.behavioral.entity.body;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import industries.angelic.behavioral.Config;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.entity.Brain;
import industries.angelic.behavioral.host.Hosts;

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

    // Large wings cover hundreds of columns even in empty sky. Skip whole sections
    // when no block can reach the sweep, including a fence from one block below.
    static boolean emptySky(World world, AxisAlignedBB box) {
        if (box.minY < 17 || box.maxY >= 256) return false;
        int y = (MathHelper.floor_double(box.minY) - 1) & ~15;
        int top = MathHelper.floor_double(box.maxY);
        int x1 = MathHelper.floor_double(box.maxX) >> 4, z1 = MathHelper.floor_double(box.maxZ) >> 4;
        for (int x = MathHelper.floor_double(box.minX) >> 4; x <= x1; x++) {
            for (int z = MathHelper.floor_double(box.minZ) >> 4; z <= z1; z++) {
                if (!world.blockExists(x << 4, 64, z << 4) || !world.getChunkFromChunkCoords(x, z)
                    .getAreLevelsEmpty(y, top)) return false;
            }
        }
        return true;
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
                float start = turnFrom(mob, moving);
                float delta = MathHelper.wrapAngleTo180_float(next.yaw - start);
                tick = mob.ticksExisted;
                pose = delta == 0 ? next : turn(mob, next, start, delta);
                // A complete turn already tested the final pose. Only reuse the probe
                // when no actual contact timer is running.
                boolean probed = clear && delta != 0 && pose == next;
                clear = probed || stroke.applyAsLong(mob, pose) == 0;
            }
            if (moving && clear) {
                // The spine can still reject a turn after the motor moves. Keep the
                // previous heading clear too, or the rollback puts a wing through the wall.
                float previous = tick - flightTick <= 1 && !mob.onGround ? mob.prevRenderYawOffset : pose.yaw;
                sweep.clip(mob, pose, open, previous);
                flightTick = tick;
                flightYaw = pose.yaw;
            }
            return clear;
        }

        private float turnFrom(E mob, boolean moving) {
            // Input may have turned the rider before the lift check.
            if (!mob.onGround && mob.ticksExisted - flightTick <= 1) return flightYaw;
            if (!clear) return mob.renderYawOffset;
            if (moving && tick == mob.ticksExisted) return pose.yaw;
            // A look goal can turn the body between an approved takeoff and the
            // first travel tick, before a vertical launch has cleared the wall.
            if (tick + 1 == mob.ticksExisted && !mob.onGround
                && pose.x == mob.posX
                && pose.y == mob.posY
                && pose.z == mob.posZ
                && pose.yaw == mob.prevRenderYawOffset) return pose.yaw;
            return mob.renderYawOffset;
        }

        private BodyPose turn(E mob, BodyPose target, float start, float delta) {
            int steps = (int) Math.ceil(Math.abs(delta) / 4);
            BodyPose safe = target.withYaw(start);
            for (int i = 1; i <= steps; i++) {
                BodyPose next = i == steps ? target : target.withYaw(start + delta * i / steps);
                // Hypothetical contact must never start the real wing's recovery timer.
                if (probe.applyAsLong(mob, next) != 0) {
                    float yaw = mob.rotationYaw, headYaw = mob.rotationYawHead;
                    if (headYaw == target.yaw) mob.rotationYawHead = safe.yaw;
                    mob.rotationYaw = mob.renderYawOffset = safe.yaw;
                    Brain<?> brain = Hosts.attachedBrain(mob);
                    if (brain != null) brain.noteClippedTurn(yaw, headYaw);
                    return safe;
                }
                safe = next;
            }
            return target;
        }
    }
}
