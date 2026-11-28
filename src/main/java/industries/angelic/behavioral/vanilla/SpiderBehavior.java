package industries.angelic.behavioral.vanilla;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.motion.WalkProfile;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.node.Nodes;
import industries.angelic.behavioral.entity.Behavior;
import industries.angelic.behavioral.entity.nav.NavProfile;
import industries.angelic.behavioral.mixins.early.minecraft.AccessorEntityCreature;
import industries.angelic.behavioral.vanilla.ai.CreatureOldAi;

/**
 * The vanilla spider's old AI on Behavioral: it hunts players within 16 blocks only in the dark, leaps at them from
 * 2 to 6 blocks and bites within 2. Unlike vanilla, it plans paths up walls, which it climbs anyway.
 */
public final class SpiderBehavior {

    /** Vanilla old-AI paths: through open doors, swimming, 16 blocks; plus climbing walls. */
    static final NavProfile NAV = NavProfile.of(
        Ground.walker()
            .climbing(false, true))
        .withRange(16);

    public static final Behavior<EntitySpider> BEHAVIOR = Behavior
        .builder(
            Nodes.<EntitySpider>action(
                "oldAi",
                p -> new CreatureOldAi<>(p, NAV, SpiderBehavior::findTarget, SpiderBehavior::attack)))
        .walk(WalkProfile.VANILLA)
        .build();

    private SpiderBehavior() {}

    private static Entity findTarget(Agent<EntitySpider> agent) {
        EntitySpider spider = agent.host();
        if (spider.getBrightness(1.0F) >= 0.5F) {
            return null;
        }
        return spider.worldObj.getClosestVulnerablePlayerToEntity(spider, 16.0D);
    }

    private static Move attack(Agent<EntitySpider> agent, Entity target, float distance) {
        EntitySpider spider = agent.host();
        if (spider.getBrightness(1.0F) > 0.5F && spider.getRNG()
            .nextInt(100) == 0) {
            ((AccessorEntityCreature) spider).behavioral$setEntityToAttack(null);
            return null;
        }
        if (distance > 2.0F && distance < 6.0F
            && spider.getRNG()
                .nextInt(10) == 0) {
            if (!spider.onGround) {
                return null;
            }
            double dx = target.posX - spider.posX;
            double dz = target.posZ - spider.posZ;
            float length = MathHelper.sqrt_double(dx * dx + dz * dz);
            return Move.launch(
                dx / length * 0.5D * 0.8D + spider.motionX * 0.2D,
                0.4D,
                dz / length * 0.5D * 0.8D + spider.motionZ * 0.2D);
        }
        // EntityMob's bite.
        if (spider.attackTime <= 0 && distance < 2.0F
            && target.boundingBox.maxY > spider.boundingBox.minY
            && target.boundingBox.minY < spider.boundingBox.maxY) {
            spider.attackTime = 20;
            spider.attackEntityAsMob(target);
        }
        return null;
    }
}
