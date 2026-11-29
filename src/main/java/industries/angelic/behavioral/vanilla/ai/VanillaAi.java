package industries.angelic.behavioral.vanilla.ai;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.channel.Channel;
import industries.angelic.behavioral.core.decide.GoalSelector;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.entity.Walker;

/** What vanilla goal lists share: the flag bits of the walker channels and the attack target in memory. */
public final class VanillaAi {

    /** The vanilla attack target, mirrored into memory so traces and the inspector show it. */
    public static final Key<EntityLivingBase> ATTACK_TARGET = Key
        .of("attackTarget", EntityLivingBase.class, Persistence.REDERIVE);

    private VanillaAi() {}

    /** Vanilla's mutex bits for the walker's channels: 1 for moving, 2 for looking. */
    public static int flagOf(Channel<?> channel) {
        if (channel == Walker.MOVE) {
            return GoalSelector.Flags.MOVE;
        }
        if (channel == Walker.LOOK) {
            return GoalSelector.Flags.LOOK;
        }
        return 0;
    }

    /**
     * A goal selector for {@code tasks}, flag-checked against the walker channels. Goals other mods put into the
     * mob's own {@code tasks} run in it too, after the port's ({@link Injected}).
     */
    public static <E extends EntityLiving> GoalSelector<E> tasks() {
        return GoalSelector.<E>of("tasks", VanillaAi::flagOf)
            .withExtras(Injected.tasks());
    }

    /** A goal selector for {@code targetTasks}; its goals request no channels. Injected target goals run in it too. */
    public static <E extends EntityLiving> GoalSelector<E> targetTasks() {
        return GoalSelector.<E>of("targetTasks", channel -> 0)
            .withExtras(Injected.targetTasks());
    }

    /** A sensor that keeps {@link #ATTACK_TARGET} in step with the mob's vanilla attack target. */
    public static <E extends EntityLiving> void mirrorTarget(Agent<E> agent) {
        EntityLivingBase target = agent.host()
            .getAttackTarget();
        if (target == null) {
            agent.memory()
                .remove(ATTACK_TARGET);
        } else if (target != agent.memory()
            .get(ATTACK_TARGET)) {
                agent.memory()
                    .set(ATTACK_TARGET, target);
            }
    }
}
