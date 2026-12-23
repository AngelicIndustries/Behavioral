package industries.angelic.behavioral.entity.act;

import net.minecraft.entity.EntityLiving;

import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.nav.Terrain;
import industries.angelic.behavioral.core.nav.Voxel;
import industries.angelic.behavioral.core.steer.ContextMap;
import industries.angelic.behavioral.entity.nav.WorldTerrain;

/** Marks the headings a walker can't take a step along as dangerous in a context map. */
public final class Obstacles {

    private Obstacles() {}

    /**
     * @param lookahead how far ahead to test, blocks
     * @param ground    the body's walking rules, sized to it
     */
    public static void mark(ContextMap map, EntityLiving body, Ground ground, double lookahead) {
        Terrain terrain = WorldTerrain.cached(body.worldObj);
        int w = ground.footprint();
        int y = Voxel.block(body.boundingBox.minY + 0.5);
        for (int i = 0; i < map.slots(); i++) {
            double yaw = Math.toRadians(map.yawOf(i));
            double x = body.posX - Math.sin(yaw) * lookahead;
            double z = body.posZ + Math.cos(yaw) * lookahead;
            int cx = Voxel.block(x - w / 2.0 + 0.5);
            int cz = Voxel.block(z - w / 2.0 + 0.5);
            boolean open = ground.valid(terrain, cx, y, cz) || ground.valid(terrain, cx, y + 1, cz)
                || ground.valid(terrain, cx, y - 1, cz);
            if (!open) {
                map.markDanger(i, 1f);
            }
        }
    }
}
