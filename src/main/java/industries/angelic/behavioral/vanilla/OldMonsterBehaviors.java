package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Look;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.core.node.Status;
import industries.angelic.behavioral.core.node.Task;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.Walker;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityCreature;
import industries.angelic.behavioral.vanilla.ai.CreatureOldAi;

/**
 * Vanilla's old-AI monsters whose differences live in their own targeting and attack methods: the blaze's fireball
 * volleys, the zombie pigman's anger and the enderman's stare. They run on {@link CreatureOldAi} with those methods
 * as its policies; their mechanics (the blaze hovering, pigmen rallying, endermen teleporting when hurt, wet or
 * stared at) stay the mob's own.
 */
public final class OldMonsterBehaviors {

    /** Old-AI paths: 16 blocks, through open doors, swimming. */
    static final NavProfile NAV = NavProfile.WALKER.withRange(16);

    public static final Behavior<EntityBlaze> BLAZE = Behavior
        .builder(
            Nodes.<EntityBlaze>action(
                "oldAi",
                p -> new CreatureOldAi<>(
                    p,
                    NavProfile.of(
                        Ground.walker()
                            .lavaSafe(true))
                        .withRange(16))))
        .walk(WalkProfile.VANILLA)
        .build();

    public static final Behavior<EntityPigZombie> PIG_ZOMBIE = Behavior
        .builder(Nodes.<EntityPigZombie>action("oldAi", p -> new CreatureOldAi<>(p, NAV)))
        .walk(WalkProfile.VANILLA)
        .build();

    /** The enderman stares its target down as it closes in; its look replaces vanilla's {@code faceEntity}. */
    public static final Behavior<EntityEnderman> ENDERMAN = Behavior
        .builder(
            Nodes.parallel(
                "ai",
                Nodes.<EntityEnderman>action("oldAi", p -> new CreatureOldAi<>(p, NAV)),
                Nodes.<EntityEnderman>action("stare", Stare::new)))
        .walk(WalkProfile.VANILLA)
        .build();

    private OldMonsterBehaviors() {}

    /** Turns head and body to the target fast, as vanilla's {@code faceEntity(target, 100, 100)} does. */
    private static final class Stare<E extends EntityCreature> extends Task<E> {

        Stare(String path) {
            super(path);
        }

        @Override
        protected Status onTick(Agent<E> agent) {
            net.minecraft.entity.Entity target = ((AccessorEntityCreature) agent.host()).behavioral$getEntityToAttack();
            if (target != null) {
                request(
                    agent,
                    Walker.LOOK,
                    5,
                    Look.at(target.posX, target.posY + target.getEyeHeight(), target.posZ)
                        .withRates(100F, 100F));
            }
            return Status.RUNNING;
        }
    }
}
