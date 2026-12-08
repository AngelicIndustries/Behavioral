package industries.angelic.behavioral.core.steer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ToolkitTest {

    @Test
    public void aHeadingKeepsTheFirstSegmentFromFolding() {
        Chain chain = new Chain(3, 1.0, 30);
        chain.reset(0, 64, 0, 0f);
        // The head turns on the spot; given its heading, the first segment stays within the limit of straight behind.
        for (int tick = 1; tick <= 120; tick++) {
            float yaw = tick * 3f;
            chain.follow(0, 64, 0, yaw, 0f);
            double bx = Math.sin(Math.toRadians(yaw)), bz = -Math.cos(Math.toRadians(yaw));
            double sx = chain.x(1) - chain.x(0), sz = chain.z(1) - chain.z(0);
            double cos = (bx * sx + bz * sz) / Math.sqrt(sx * sx + sz * sz);
            assertTrue("the first segment folded at tick " + tick, cos >= Math.cos(Math.toRadians(30)) - 1e-6);
        }
    }

    @Test
    public void aStraighteningChainLiesStraightBehindAStillHead() {
        Chain chain = new Chain(3, 1.0, 35).straightening(.05);
        Chain held = new Chain(3, 1.0, 35);
        chain.reset(0, 64, 0, 0f);
        held.reset(0, 64, 0, 0f);
        // The head dives down a block a tick for ten ticks, leaving the chain trailing up behind it, then holds still,
        // level.
        for (int tick = 1; tick <= 10; tick++) {
            chain.follow(0, 64 - tick, 0, 0f, 0f);
            held.follow(0, 64 - tick, 0, 0f, 0f);
        }
        double rise = chain.y(3) - chain.y(0);
        assertTrue("the dive left the chain lying flat, so it tests nothing", rise > 1);
        for (int tick = 0; tick < 200; tick++) {
            chain.follow(0, 54, 0, 0f, 0f);
            held.follow(0, 54, 0, 0f, 0f);
        }
        assertTrue("a chain that doesn't straighten stays bent", held.y(3) - held.y(0) > rise * .9);
        assertEquals("its tip rises " + (chain.y(3) - chain.y(0)), 0, chain.y(3) - chain.y(0), .1);
        assertEquals("its tip is out of line", 0, chain.x(3), .1);
        assertEquals(3.0, chain.z(0) - chain.z(3), .05);
    }

    @Test
    public void aRestingChainLiesAlongTheWaysItIsGiven() {
        Chain chain = new Chain(2, 1.0, 60).straightening(.1);
        chain.reset(0, 64, 0, 0f);
        // At rest its first segment slopes down behind the head, its second lies level: as a model's tail might.
        double s = Math.sqrt(.5);
        chain.restingAlong(new double[] { 0, 0 }, new double[] { -s, 0 }, new double[] { -s, -1 });
        for (int tick = 0; tick < 200; tick++) chain.follow(0, 64, 0, 0f, 0f);
        assertEquals(64 - s, chain.y(1), .02);
        assertEquals(-s, chain.z(1), .02);
        assertEquals(64 - s, chain.y(2), .02);
        assertEquals(-s - 1, chain.z(2), .02);
    }

    @Test
    public void chainsKeepTheirSpacingAndDontFold() {
        Chain chain = new Chain(10, 1.0, 30);
        chain.reset(0, 64, 0, 0f);
        // The head swims in a tight circle; the body follows without folding back on itself.
        for (int tick = 0; tick < 400; tick++) {
            double angle = tick * 0.08;
            chain.follow(Math.cos(angle) * 4, 64, Math.sin(angle) * 4);
            for (int i = 1; i <= chain.segments(); i++) {
                double dx = chain.x(i) - chain.x(i - 1);
                double dy = chain.y(i) - chain.y(i - 1);
                double dz = chain.z(i) - chain.z(i - 1);
                assertEquals(1.0, Math.sqrt(dx * dx + dy * dy + dz * dz), 1e-6);
            }
            for (int i = 2; i <= chain.segments(); i++) {
                double ax = chain.x(i - 1) - chain.x(i - 2);
                double az = chain.z(i - 1) - chain.z(i - 2);
                double bx = chain.x(i) - chain.x(i - 1);
                double bz = chain.z(i) - chain.z(i - 1);
                double cos = (ax * bx + az * bz) / Math.sqrt((ax * ax + az * az) * (bx * bx + bz * bz));
                assertTrue("joint " + i + " bent past the limit", cos >= Math.cos(Math.toRadians(30)) - 1e-6);
            }
        }
    }

    @Test
    public void segmentsFaceTheSegmentAhead() {
        Chain chain = new Chain(3, 1.0, 180);
        chain.reset(0, 0, 0, 0f);
        // Laid out behind a head facing +z, so every segment faces +z (yaw 0).
        for (int i = 1; i <= 3; i++) {
            assertEquals(0f, chain.yaw(i), 1e-3f);
            assertTrue(chain.z(i) < chain.z(i - 1));
        }
    }

    @Test
    public void ballisticShotsMeetAMovingTarget() {
        double sx = 0;
        double sy = 65;
        double sz = 0;
        double tx = 20;
        double ty = 64;
        double tz = 6;
        double tvx = -0.1;
        double tvz = 0.15;
        Ballistics.Solution aim = Ballistics.aim(sx, sy, sz, tx, ty, tz, tvx, 0, tvz, 1.6, 0.05, 0.99);
        assertNotNull(aim);
        // Fly the shot the way an arrow moves: position by velocity, then drag, then gravity.
        double x = sx;
        double y = sy;
        double z = sz;
        double vx = aim.vx;
        double vy = aim.vy;
        double vz = aim.vz;
        double closest = Double.MAX_VALUE;
        for (int tick = 1; tick <= 60; tick++) {
            vx *= 0.99;
            vy = vy * 0.99 - 0.05;
            vz *= 0.99;
            x += vx;
            y += vy;
            z += vz;
            double px = tx + tvx * tick;
            double pz = tz + tvz * tick;
            double d = Math.sqrt((x - px) * (x - px) + (y - ty) * (y - ty) + (z - pz) * (z - pz));
            closest = Math.min(closest, d);
        }
        assertTrue("missed by " + closest, closest < 1.0);
    }

    @Test
    public void speedOfTheSolutionIsTheLaunchSpeed() {
        Ballistics.Solution aim = Ballistics.aim(0, 0, 0, 10, 0, 0, 0, 0, 0, 2.0, 0, 1);
        assertEquals(2.0, Math.sqrt(aim.vx * aim.vx + aim.vy * aim.vy + aim.vz * aim.vz), 1e-9);
        assertEquals(5, aim.ticks);
    }
}
