package industries.angelic.behavioral.entity.act;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.Sensor;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.EventSense;
import industries.angelic.behavioral.entity.Hurt;
import industries.angelic.behavioral.entity.Senses;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.entity.nav.Navigator;

/**
 * A band that hunts or travels together: a kobold pack, knight phantoms, a barakoa tribe. A squad is a blackboard
 * its members share in their world: who is in it, who leads and what it is after. The leader is the living member
 * that joined first, so when a leader dies the next in line leads at once and the rest close ranks behind it. A
 * member that is hurt raises the alarm, and every member takes the attacker as its target.
 */
public final class Squad {

    private static final Map<World, Map<String, Squad>> SQUADS = new WeakHashMap<>();

    private final String id;
    private final List<EntityLiving> members = new ArrayList<>();
    private EntityLivingBase target;

    private Squad(String id) {
        this.id = id;
    }

    /** The squad of that name in the world, made on first use. */
    public static Squad of(World world, String id) {
        return SQUADS.computeIfAbsent(world, w -> new HashMap<>())
            .computeIfAbsent(id, Squad::new);
    }

    /** Disbands every squad as the server stops: their members would keep its worlds loaded. */
    public static void disbandAll() {
        SQUADS.clear();
    }

    public String id() {
        return id;
    }

    public void join(EntityLiving mob) {
        if (!members.contains(mob)) {
            members.add(mob);
        }
    }

    public void leave(EntityLiving mob) {
        members.remove(mob);
    }

    /** The living members, in the order they joined; the dead and the departed are dropped. */
    public List<EntityLiving> members() {
        members.removeIf(m -> !m.isEntityAlive() || !Senses.present(m));
        return Collections.unmodifiableList(members);
    }

    /** The member that leads, or null if none is left. */
    public EntityLiving leader() {
        List<EntityLiving> living = members();
        return living.isEmpty() ? null : living.get(0);
    }

    /** The member's place behind the leader, 0 for the first, or -1 for the leader or a stranger. */
    public int slot(EntityLiving mob) {
        int index = members().indexOf(mob);
        return index <= 0 ? -1 : index - 1;
    }

    /** Sets what the squad is after, e.g. whoever hurt a member. */
    public void alarm(EntityLivingBase attacker) {
        if (attacker != null && !members.contains(attacker)) {
            target = attacker;
        }
    }

    /** What the squad is after, or null once it is dead or gone. */
    public EntityLivingBase target() {
        if (target != null && (!target.isEntityAlive() || !Senses.present(target)
            || members().isEmpty()
            || target.worldObj != members.get(0).worldObj)) {
            target = null;
        }
        return target;
    }

    public void standDown() {
        target = null;
    }

    /**
     * Keeps the mob in the squad named by {@code name}, a persisted key, so membership survives saving: after a
     * reload the mob joins again, behind those already back, and {@code squad} holds the squad for the other parts.
     */
    public static <E extends EntityLiving> Sensor<E> membership(Key<String> name, Key<Squad> squad) {
        return agent -> {
            String id = agent.memory()
                .get(name);
            Squad joined = agent.memory()
                .get(squad);
            if (id == null) {
                if (joined != null) {
                    joined.leave(agent.host());
                    agent.memory()
                        .remove(squad);
                }
                return;
            }
            if (joined == null || !joined.id()
                .equals(id)) {
                if (joined != null) {
                    joined.leave(agent.host());
                }
                joined = of(agent.host().worldObj, id);
                agent.memory()
                    .set(squad, joined);
            }
            joined.join(agent.host());
        };
    }

    /** Raises the squad's alarm when the mob is hurt by someone outside the squad. */
    public static <E extends EntityLiving> EventSense<E> alarmWhenHurt(Key<Squad> squad) {
        return (agent, event) -> {
            Squad joined = agent.memory()
                .get(squad);
            if (joined != null && event instanceof Hurt) {
                joined.alarm(((Hurt) event).attacker);
            }
        };
    }

    /** Keeps the squad's target in the mob's memory under {@code target}, for its own attack goals. */
    public static <E extends EntityLiving> Sensor<E> sharedTarget(Key<Squad> squad, Key<EntityLivingBase> target) {
        return agent -> {
            Squad joined = agent.memory()
                .get(squad);
            EntityLivingBase wanted = joined == null ? null : joined.target();
            if (wanted != agent.memory()
                .get(target)) {
                agent.memory()
                    .set(target, wanted);
            }
        };
    }

    /**
     * Keeps a follower at its place in a wedge behind the leader, {@code spacing} blocks apart, facing where the
     * leader faces once there. Succeeds when the mob leads, so a new leader's own behaviour takes over; fails
     * without a squad.
     */
    public static class Formation<E extends EntityLiving> extends Task<E> {

        private static final double REPATH_DISTANCE = 1.5;

        private final Key<Squad> squad;
        private final Navigator navigator;
        private final double spacing;
        private final float speed;
        private double goalX;
        private double goalZ;
        private boolean going;

        public Formation(String path, Key<Squad> squad, NavProfile nav, double spacing, float speed) {
            super(path);
            this.squad = squad;
            this.navigator = new Navigator(nav);
            this.spacing = spacing;
            this.speed = speed;
        }

        /** Where a slot stands relative to a leader at the origin facing south (+z): x to the side, z ahead. */
        static double[] place(int slot, double spacing) {
            int row = slot / 2 + 1;
            double side = (slot % 2 == 0 ? 1 : -1) * row * spacing * 0.75;
            return new double[] { side, -row * spacing };
        }

        @Override
        protected Status onTick(Agent<E> agent) {
            E mob = agent.host();
            Squad joined = agent.memory()
                .get(squad);
            if (joined == null) {
                return Status.FAILURE;
            }
            EntityLiving leader = joined.leader();
            if (leader == null || leader == mob) {
                return Status.SUCCESS;
            }
            double[] local = place(joined.slot(mob), spacing);
            double yaw = Math.toRadians(leader.renderYawOffset);
            double sin = Math.sin(yaw);
            double cos = Math.cos(yaw);
            // Minecraft's yaw 0 faces +z; a point ahead lies at (-sin, cos).
            double x = leader.posX + local[0] * cos - local[1] * sin;
            double z = leader.posZ + local[0] * sin + local[1] * cos;
            double dx = x - mob.posX;
            double dz = z - mob.posZ;
            if (dx * dx + dz * dz < 1.0) {
                navigator.stop();
                going = false;
                request(agent, Walker.MOVE, Move.face(leader.renderYawOffset));
                return Status.RUNNING;
            }
            double moved = (x - goalX) * (x - goalX) + (z - goalZ) * (z - goalZ);
            if (!going || moved > REPATH_DISTANCE * REPATH_DISTANCE || !navigator.isActive()) {
                navigator.goTo(x, leader.boundingBox.minY, z, 0.8);
                goalX = x;
                goalZ = z;
                going = true;
            }
            navigator.update(agent, path());
            Move move = navigator.move(speed);
            request(agent, Walker.MOVE, move != null ? move : Move.toward(x, leader.boundingBox.minY, z, speed));
            return Status.RUNNING;
        }

        @Override
        protected void onHalt(Agent<E> agent) {
            navigator.stop();
            going = false;
        }
    }
}
