package industries.angelic.behavioral.entity.nav;

import java.util.Locale;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.Agent;
import industries.angelic.behavioral.core.memory.Key;
import industries.angelic.behavioral.core.memory.Persistence;
import industries.angelic.behavioral.core.motion.Angles;
import industries.angelic.behavioral.core.motion.Move;
import industries.angelic.behavioral.core.nav.Goal;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.nav.Mobility;
import industries.angelic.behavioral.core.nav.Path;
import industries.angelic.behavioral.core.nav.PathFollower;
import industries.angelic.behavioral.core.nav.PathSearch;
import industries.angelic.behavioral.core.nav.Roomy;
import industries.angelic.behavioral.core.nav.Search;
import industries.angelic.behavioral.core.nav.SearchBudget;
import industries.angelic.behavioral.core.nav.SearchCache;
import industries.angelic.behavioral.core.nav.Terrain;
import industries.angelic.behavioral.core.nav.TurningSearch;
import industries.angelic.behavioral.core.nav.Voxel;
import industries.angelic.behavioral.entity.body.BodyClearance;

/**
 * Gets a body to a goal: searches for a path in slices, follows it, and searches again when the body gets stuck or a
 * followed entity moves away from where the path leads. A task owns one and calls {@link #update} once per tick,
 * then requests {@link #move}. It never writes the body itself. Sliced searches share the world's
 * {@link SearchBudgets search budget}; searches finished at once are charged to it.
 */
public final class Navigator {

    /** Resolve the classes used by the first request without creating a world, actor or path. */
    public static void prepare() {
        for (Class<?> type : new Class<?>[] { GroundPlan.class, Mobility.class, Roomy.class, PathSearch.class,
            SearchCache.class, Path.class, PathFollower.class, BodyClearance.class, Angles.class, Voxel.class,
            Goal.class, TurningSearch.class }) {
            type.getDeclaredClasses();
        }
    }

    public enum State {
        IDLE,
        SEARCHING,
        MOVING,
        /** The body is at the goal. */
        ARRIVED,
        /** The best path found ended short of the goal; following an entity, it searches again. */
        UNREACHABLE,
        FAILED
    }

    /**
     * Set while the mob should keep to the shade, like vanilla's {@code setAvoidSun}; every navigator of the mob
     * honours it.
     */
    public static final Key<Boolean> AVOID_SUN = Key.of("avoidSun", Boolean.class, Persistence.TRANSIENT);

    /**
     * Set while the mob should keep to its side of every door, like vanilla's {@code setEnterDoors(false)} with
     * {@code setBreakDoors(false)}; every navigator of the mob honours it.
     */
    public static final Key<Boolean> DOORS_SHUT = Key.of("doorsShut", Boolean.class, Persistence.TRANSIENT);

    /**
     * The navigator whose path the mob is following, refreshed every tick it follows one, for goals that act on the
     * path ahead, such as opening or breaking doors on it.
     */
    public static final Key<Navigator> FOLLOWING = Key.of("following", Navigator.class, Persistence.TRANSIENT)
        .forgetAfter(2);

    private static final int MAX_ATTEMPTS = 3;
    /**
     * Searches a long body gets for a path it sticks on: its search finds near enough the same path again, so after
     * the second it gives the goal up and its goal picks another.
     */
    private static final int MAX_POSE_ATTEMPTS = 2;
    private static final int REPATH_INTERVAL = 10;
    private static final double REPATH_DISTANCE = 1.5;
    /** Degrees off the heading asked that still count as facing it at the goal. */
    private static final float FACING_SLACK = 35;
    /**
     * Ticks a turn at the goal may go on without coming two degrees nearer the way asked before it is given up, as
     * where a bank holds its body from swinging round.
     */
    private static final int TURN_STALL = 40;

    private final NavProfile profile;
    private State state = State.IDLE;
    private Goal goal;
    private Entity followed;
    private double within;
    private double goalX;
    private double goalY;
    private double goalZ;
    /** The slack a body with an even footprint gets, centred as it is on block corners. */
    private static final double EVEN_SLACK = 0.75;
    /**
     * The slack a swimmer or flyer gets: its point can lie anywhere in a node's block, up to half a block off the
     * node's centre on each axis, so with less a search for a point between nodes never ends but spends its budget.
     */
    private static final double CELL_SLACK = 0.87;
    /** The height the search aims for, which a sinking body takes down to the floor. */
    private double searchY;
    private Search search;
    private long searchRevision;
    private boolean retriedPartial;
    private GroundPlan plan;
    /** Which way the body should face at the goal, Minecraft yaw, or NaN for any way; for turning profiles. */
    private float goalYaw = Float.NaN;
    /** At the goal at the end of its path but not yet facing the way asked: it turns there. */
    private boolean turningToFace;
    /** The nearest it has turned to the way asked at the goal, degrees off, and the ticks since it came nearer. */
    private float turnOff;
    private int turnStalled;
    /** A new search is to start while the old path is still followed. */
    private boolean searchPending;
    private Mobility searchMobility;
    private PathFollower follower;
    private int attempts;
    private int ticks;
    private int searchedAt;
    private int waited;
    private long steppedAt = Long.MIN_VALUE;

    public Navigator(NavProfile profile) {
        this.profile = profile;
    }

    public State state() {
        return state;
    }

    /** The path being followed, or null. */
    public Path path() {
        return follower == null ? null : follower.path();
    }

    /** The index of the node being walked to on {@link #path}. */
    public int pathIndex() {
        return follower == null ? 0 : follower.index();
    }

    /** Whether the path being followed may go through closed wooden doors. */
    public boolean passesClosedDoors() {
        Mobility mobility = searchMobility instanceof Roomy ? ((Roomy) searchMobility).inner() : searchMobility;
        return mobility instanceof Ground && ((Ground) mobility).passesClosedDoors();
    }

    /** The navigator the mob is following a path with now, or null. */
    public static Navigator following(Agent<?> agent) {
        return agent.memory()
            .get(FOLLOWING);
    }

    /** Heads for within {@code within} blocks of a point. */
    public void goTo(double x, double y, double z, double within) {
        this.followed = null;
        this.goalYaw = Float.NaN;
        start(x, y, z, within);
    }

    /**
     * Heads for within {@code within} blocks of a point, arriving facing a way (Minecraft yaw), as a long body lines up
     * on something; the heading counts for profiles that {@link NavProfile#turning turn}, and is ignored otherwise.
     */
    public void goTo(double x, double y, double z, double within, float yaw) {
        this.followed = null;
        this.goalYaw = yaw;
        start(x, y, z, within);
    }

    /** Heads for an entity and keeps up with it as it moves. */
    public void follow(Entity target, double within) {
        this.followed = target;
        this.goalYaw = Float.NaN;
        start(target.posX, target.boundingBox.minY, target.posZ, within);
    }

    /** Heads for wherever the goal is reached, e.g. {@link Goal#awayFrom}. */
    public void go(Goal goal) {
        this.followed = null;
        this.goalYaw = Float.NaN;
        this.goal = goal;
        this.within = 0;
        begin();
    }

    public void stop() {
        state = State.IDLE;
        waited = 0;
        search = null;
        plan = null;
        follower = null;
        searchPending = false;
        turningToFace = false;
        goal = null;
        followed = null;
    }

    /**
     * Accept a movement request. Short routes can answer immediately. Longer ones keep the
     * same search and terrain cache until update finishes them, even if a goal asks every tick.
     */
    public boolean request(Agent<? extends EntityLiving> agent, String source, double x, double y, double z,
        double radius, float yaw) {
        if (isActive() && followed == null && within == radius && Float.compare(goalYaw, yaw) == 0) {
            if (goalX == x && goalY == y && goalZ == z) return true;
            // Small corrections from a moving target should not discard a partly explored detour.
            if (state == State.SEARCHING && Voxel.block(goalX) == Voxel.block(x)
                && Voxel.block(goalY) == Voxel.block(y)
                && Voxel.block(goalZ) == Voxel.block(z)) return true;
        }
        goTo(x, y, z, radius, yaw);
        EntityLiving body = agent.host();
        if (!slices(body) && step(agent) != PathSearch.State.SEARCHING) finishSearch(agent, source, body);
        return isActive();
    }

    /**
     * Finishes the search now instead of over several ticks, for callers that need the answer at once, the way
     * vanilla's navigator searches.
     *
     * @return whether there is a path to follow, or the body is already there
     */
    public boolean searchNow(Agent<? extends EntityLiving> agent, String source) {
        EntityLiving body = agent.host();
        if (search != null && searchRevision != WorldTerrain.revision()) {
            // A synchronous caller needs the current answer in this call, even after a sliced request.
            plan = null;
            startSearch(agent);
        } else if (state == State.SEARCHING && search == null && (follower == null || searchPending)) {
            searchPending = false;
            startSearch(agent);
        }
        if (search != null) {
            int before = search.expanded();
            search.run();
            SearchBudgets.of(body.worldObj)
                .charge(body.worldObj.getTotalWorldTime(), search.expanded() - before);
            finishSearch(agent, source, body);
        }
        return follower != null || state == State.ARRIVED;
    }

    /** Whether a path is being followed or searched for. */
    public boolean isActive() {
        return state == State.SEARCHING || state == State.MOVING;
    }

    /**
     * Whether to wait for update before the first slice. Long bodies check their whole outline at each pose.
     */
    public boolean slices(EntityLiving body) {
        return profile.active(body)
            .turningRadius() > 0;
    }

    private void start(double x, double y, double z, double within) {
        this.goalX = x;
        this.goalY = y;
        this.searchY = y;
        this.goalZ = z;
        this.within = within;
        this.goal = Goal.near(x, y, z, within);
        begin();
    }

    private void begin() {
        retriedPartial = false;
        attempts = 0;
        search = null;
        plan = null;
        // It goes on along the path it has until the new one is found, over the ticks its search takes or waits for its
        // turn in a crowd, rather than stopping at every new goal.
        searchPending = follower != null;
        turningToFace = false;
        state = State.SEARCHING;
    }

    /** Advances the search or the path following. Call once per tick from the owning task. */
    public State update(Agent<? extends EntityLiving> agent, String source) {
        EntityLiving body = agent.host();
        ticks++;
        if (state == State.IDLE || state == State.FAILED) {
            return state;
        }
        if (followed != null && !retarget(agent)) {
            return state;
        }
        boolean there = goal.reached(body.posX, body.boundingBox.minY, body.posZ);
        if ((there || passedGoal(body)) && facesGoal(body)) {
            follower = null;
            search = null;
            plan = null;
            turningToFace = false;
            state = State.ARRIVED;
            return state;
        }
        if (turningToFace) {
            if (!there) {
                // Drifted off the goal as it turned: it goes back by a path.
                turningToFace = false;
            } else if (turnHeldUp(body)) {
                // Held from turning there, as by a bank its body can't swing past: it gives the heading up.
                turningToFace = false;
                agent.trace()
                    .decision(source, "can't turn to face the way asked");
                state = State.UNREACHABLE;
                return state;
            } else {
                return state;
            }
        }
        if (state == State.ARRIVED || state == State.UNREACHABLE) {
            // Only an entity moving away makes these search again, through retarget.
            return state;
        }
        if ((search != null || follower == null || searchPending) && step(agent) != PathSearch.State.SEARCHING) {
            finishSearch(agent, source, body);
        }
        if (follower != null && !follower.update(
            WorldTerrain.cached(body.worldObj),
            body.posX,
            body.boundingBox.minY,
            body.posZ,
            body.rotationYaw)) {
            boolean stuck = follower.isStuck();
            boolean complete = follower.path()
                .isComplete();
            int most = follower.path()
                .hasPoses() ? MAX_POSE_ATTEMPTS : MAX_ATTEMPTS;
            follower = null;
            if (search != null || searchPending) {
                // The old path, followed while the new one is searched for, ran out: the new search decides.
                return state;
            }
            if (!stuck && complete && there) {
                // At the goal at the end of its path, its turns lagging the path's: it turns there to face the way
                // asked, rather than searching again for a path it is already at the end of.
                turningToFace = true;
                turnOff = 180;
                turnStalled = 0;
                return state;
            }
            if (stuck || complete) {
                // Stuck, or at the end of a full path without being at the goal: search again, a few times.
                agent.trace()
                    .decision(source, stuck ? "stuck, searching again" : "path ended short, searching again");
                state = ++attempts >= most ? stuck ? State.FAILED : State.UNREACHABLE : State.SEARCHING;
            } else {
                state = State.UNREACHABLE;
            }
        }
        if (follower != null) {
            agent.memory()
                .set(FOLLOWING, this);
        }
        return state;
    }

    /** Whether its turn at the goal has gone {@link #TURN_STALL} ticks without coming nearer the way asked. */
    private boolean turnHeldUp(EntityLiving body) {
        float off = Math.abs(MathHelper.wrapAngleTo180_float(body.rotationYaw - goalYaw));
        if (off < turnOff - 2) {
            turnOff = off;
            turnStalled = 0;
            return false;
        }
        return ++turnStalled >= TURN_STALL;
    }

    /**
     * Whether the body faces the way asked at the goal, within a little more than the search allows, as its turns lag
     * the path's; any way does when none was asked or the profile doesn't plan turns.
     */
    private boolean facesGoal(EntityLiving body) {
        return Float.isNaN(goalYaw) || profile.active(body)
            .turningRadius() <= 0
            || Math.abs(MathHelper.wrapAngleTo180_float(body.rotationYaw - goalYaw)) <= FACING_SLACK;
    }

    /**
     * Whether the body, on the last node of its path to a point, has run past the point within 1.5 blocks and is moving
     * away from it forwards. A fast body that can't turn on the spot then counts as there, as modern versions count a
     * waypoint passed, instead of circling back to stand on it and searching again each time it misses.
     */
    private boolean passedGoal(EntityLiving body) {
        if (followed != null || within <= 0
            || follower == null
            || follower.index() < follower.path()
                .length() - 1) {
            return false;
        }
        double dx = goalX - body.posX;
        double dz = goalZ - body.posZ;
        if (dx * dx + dz * dz > 2.25 || Math.abs(searchY - body.boundingBox.minY) > 1.0) {
            return false;
        }
        double speed = Math.sqrt(body.motionX * body.motionX + body.motionZ * body.motionZ);
        // Running past, it moves the way it faces, even while turning back; shoved back by a crowd or a current, it
        // moves backwards.
        double yaw = Math.toRadians(body.rotationYaw);
        return speed > 0.05 && body.motionX * dx + body.motionZ * dz < 0
            && -Math.sin(yaw) * body.motionX + Math.cos(yaw) * body.motionZ > 0;
    }

    /**
     * Moves the goal to where the followed entity is now, once it has moved away from the old goal, and starts a new
     * search while the old path is still followed.
     *
     * @return false if the entity is gone
     */
    private boolean retarget(Agent<? extends EntityLiving> agent) {
        EntityLiving body = agent.host();
        if (followed.isDead || followed.worldObj != body.worldObj) {
            state = State.FAILED;
            follower = null;
            search = null;
            plan = null;
            return false;
        }
        double dx = followed.posX - goalX;
        double dy = followed.boundingBox.minY - goalY;
        double dz = followed.posZ - goalZ;
        boolean moved = dx * dx + dy * dy + dz * dz > REPATH_DISTANCE * REPATH_DISTANCE;
        if (moved && search == null && ticks - searchedAt >= REPATH_INTERVAL) {
            plan = null;
            goalX = followed.posX;
            goalY = followed.boundingBox.minY;
            searchY = goalY;
            goalZ = followed.posZ;
            goal = Goal.near(goalX, goalY, goalZ, within);
            attempts = 0;
            retriedPartial = false;
            state = follower != null ? State.MOVING : State.SEARCHING;
            searchPending = true;
        }
        return true;
    }

    private void joinPlan(Agent<? extends EntityLiving> agent, EntityLiving body, SearchBudget budget) {
        if (agent.memory()
            .get(AVOID_SUN, false)
            || agent.memory()
                .get(DOORS_SHUT, false)) {
            plan = null;
            return;
        }
        Ground ground = (Ground) profile.mobility()
            .resized(body.width, body.height);
        if (plan == null || !plan.matches(body, profile, ground, budget)) {
            plan = GroundPlan.join(body, profile, ground, budget, goalX, goalY, goalZ, within);
            // Crossing a cell boundary while queued changes the start but must not send the walker to the back
            // of the queue. With a constant push it might otherwise never get its first expansion.
            if (plan.search == null) plan.waited = Math.max(waited, plan.waited);
        }
        if (plan.search == null) return;
        search = plan.search;
        searchRevision = plan.revision;
        searchMobility = ground;
        searchY = plan.settled;
        goal = Goal.near(goalX, searchY, goalZ, arrival(ground));
        searchedAt = ticks;
        searchPending = false;
    }

    /** Advances the search by what the world's budget grants it this tick. */
    private PathSearch.State step(Agent<? extends EntityLiving> agent) {
        EntityLiving body = agent.host();
        SearchBudget budget = SearchBudgets.of(body.worldObj);
        long now = body.worldObj.getTotalWorldTime();
        // A move request and its first update normally happen in the same tick.
        if (steppedAt == now) return PathSearch.State.SEARCHING;
        steppedAt = now;
        if (search == null && follower == null && followed == null && within > 0 && profile.plainGround()) {
            joinPlan(agent, body, budget);
        }
        if (plan != null) {
            if (search != null && search.isDone()) {
                waited = 0;
                return search.state();
            }
            if (plan.asked == now) {
                waited = plan.waited;
                return PathSearch.State.SEARCHING;
            }
            plan.asked = now;
            waited = plan.waited;
        }
        int granted = budget.grant(
            now,
            profile.active(body)
                .nodesPerTick(),
            waited);
        if (granted == 0) {
            waited++;
            if (plan != null) plan.waited = waited;
            return PathSearch.State.SEARCHING;
        }
        // A queued request needs only its goal. Allocate the frontier and inspect the
        // starting cell once we can actually expand it, from the body's current position.
        if (search == null) {
            searchPending = false;
            startSearch(agent);
            if (plan != null) {
                plan.search = search;
                plan.revision = searchRevision;
                plan.settled = searchY;
            }
        }
        if (plan != null) plan.waited = 0;
        waited = 0;
        int before = search.expanded();
        PathSearch.State result = search.step(granted);
        int used = search.expanded() - before;
        // A step may run a little over what it was granted, as a turning search's last pose does: that is charged.
        if (used > granted) {
            budget.charge(now, used - granted);
        } else {
            budget.giveBack(now, granted - used);
        }
        return result;
    }

    private void startSearch(Agent<? extends EntityLiving> agent) {
        EntityLiving body = agent.host();
        searchRevision = WorldTerrain.revision();
        Terrain terrain = WorldTerrain.cached(body.worldObj);
        NavProfile active = profile.active(body);
        boolean avoidSun = agent.memory()
            .get(AVOID_SUN, false);
        searchMobility = avoidSun ? profile.forBody(body, true) : profile.forBody(body);
        Mobility inner = searchMobility instanceof Roomy ? ((Roomy) searchMobility).inner() : searchMobility;
        if (inner instanceof Ground && agent.memory()
            .get(DOORS_SHUT, false)) {
            Mobility shut = ((Ground) inner).withDoors(false, false);
            searchMobility = searchMobility instanceof Roomy ? ((Roomy) searchMobility).around(shut) : shut;
        }
        if (followed != null || within > 0) {
            searchY = searchMobility.settle(terrain, goalX, goalY, goalZ);
            // A path of poses ends within half a step of the goal, and the body within half a step of its end.
            goal = Goal.near(goalX, searchY, goalZ, Math.max(arrival(searchMobility), 2 * turningSlack(active)));
        }
        if (active.turningRadius() > 0) {
            // A long body plans over poses, with turns it has room for.
            search = new TurningSearch(
                terrain,
                searchMobility,
                body.posX,
                body.boundingBox.minY,
                body.posZ,
                body.rotationYaw,
                evenFootprintGoal(searchMobility, turningSlack(active)),
                goalYaw,
                active.turningRadius(),
                active.reverses(),
                active.spins(),
                active.footprint(),
                active.maxNodes(),
                active.range(body),
                active.weight());
        } else {
            long start = searchMobility.snap(terrain, body.posX, body.boundingBox.minY, body.posZ);
            search = new PathSearch(
                terrain,
                searchMobility,
                start,
                evenFootprintGoal(searchMobility, 0),
                budget(active, terrain),
                active.range(body),
                active.weight());
        }
        searchedAt = ticks;
        waited = 0;
    }

    /**
     * What the search aims for: the node nearest the point rather than anything within the arrival radius, so the
     * body, which stops within its reach of the last node, still ends up within that radius. Bodies with even
     * footprints stand centred on block corners and need some slack. Goals that aren't points, such as fleeing, are
     * searched as they are.
     */
    private Goal evenFootprintGoal(Mobility mobility, double slack) {
        if (followed == null && within == 0) {
            return goal;
        }
        double radius = Math.max(Math.min(within, 0.5), slack);
        if (mobility.footprint() % 2 == 0) {
            radius = Math.max(radius, EVEN_SLACK);
        }
        if (mobility.threeDimensional()) {
            radius = Math.max(radius, CELL_SLACK);
            // A node is its cell's floor, so a point anywhere in the cell can be a block above it; measured as a
            // sphere from the floor, a point just under the surface is never reached and the search spends its
            // whole budget.
            return Goal.inCell(goalX, searchY, goalZ, radius);
        }
        if (mobility.footprint() % 2 == 0 || slack > 0) {
            return Goal.near(goalX, searchY, goalZ, radius);
        }
        // Nodes stand at the middles of blocks, up to 0.71 off a point by a block's corner: a search for the point
        // itself would never end but spend its budget, so it aims for the node that holds the point.
        return Goal.near(Voxel.block(goalX) + 0.5, searchY, Voxel.block(goalZ) + 0.5, radius);
    }

    /** The slack a turning profile's poses need to land on a point: half a step, as they land anywhere. */
    private static double turningSlack(NavProfile active) {
        return active.turningRadius() > 0 ? TurningSearch.step(active.turningRadius()) / 2 : 0;
    }

    /**
     * How close counts as there. A body with an even footprint stands centred on block corners, at least 0.71 from
     * any block's centre, so a point there is never within half a block of it.
     */
    private double arrival(Mobility mobility) {
        return mobility.footprint() % 2 == 0 ? Math.max(within, EVEN_SLACK) : within;
    }

    /** Poses or cells a search for a goal the body can't be in looks through at most. */
    private static final int OUT_OF_REACH_NODES = 128;

    /**
     * How many cells a search may look through: its profile's budget, or for a body moving freely in three dimensions
     * whose goal is a cell it can't be in, as the air over the water for a swimmer making for the surface, a small
     * one. No search reaches such a goal: a full budget looks through all it may before taking the nearest cell it
     * found, which lies by the goal, where a short one finds it too.
     */
    private int budget(NavProfile active, Terrain terrain) {
        int most = active.maxNodes();
        if (!searchMobility.threeDimensional()) {
            return most;
        }
        int w = searchMobility.footprint();
        int x = Voxel.block(goalX - w / 2.0 + 0.5), y = Voxel.block(searchY), z = Voxel.block(goalZ - w / 2.0 + 0.5);
        return searchMobility.valid(terrain, x, y, z) ? most : Math.min(most, OUT_OF_REACH_NODES);
    }

    private boolean needsFreshPath(Search done, Path found, EntityLiving body) {
        Terrain now = WorldTerrain.cached(body.worldObj);
        if (found != null && !found.stillOpen(
            now,
            searchMobility,
            profile.active(body)
                .footprint()))
            return true;
        // A new opening leaves the partial path traversable. Give it a fresh search, but never hold a usable
        // partial path indefinitely when some other part of the shared terrain changes continuously.
        if (!retriedPartial && (found == null || !found.isComplete()) && done.terrainChanged(now)) {
            retriedPartial = true;
            return true;
        }
        return false;
    }

    private void finishSearch(Agent<? extends EntityLiving> agent, String source, EntityLiving body) {
        Search done = search;
        search = null;
        plan = null;
        Path found = done.path();
        // A sliced search keeps its original terrain cache. Discard an obstructed result before the first move,
        // but let a search survive edits elsewhere, even when the world changes on every tick.
        if (searchRevision != WorldTerrain.revision() && needsFreshPath(done, found, body)) {
            agent.trace()
                .decision(source, "terrain changed across path, searching again");
            follower = null;
            state = State.SEARCHING;
            return;
        }
        if (agent.trace()
            .enabled())
            agent.trace()
                .decision(
                    source,
                    String.format(
                        Locale.ROOT,
                        "path %s after %d nodes",
                        found == null ? "not found" : found.toString(),
                        done.expanded()));
        if (found == null || found.length() < 2) {
            follower = null;
            state = found != null && found.isComplete() ? State.ARRIVED
                : followed != null ? State.UNREACHABLE : State.FAILED;
            return;
        }
        follower = new PathFollower(found, searchMobility, body.width);
        if (found.hasPoses()) {
            follower.withFinalReach(turningSlack(profile.active(body)));
        }
        state = State.MOVING;
    }

    /** The movement request for this tick, or null when the body should stand. */
    public Move move(float speed) {
        if (turningToFace) {
            return Move.face(goalYaw);
        }
        if (follower == null) {
            return null;
        }
        Path path = follower.path();
        int i = Math.min(follower.index(), path.length() - 1);
        if (path.spin(i)) {
            // Turning on the spot, about its middle, to the way the path goes on.
            return Move.face(path.yaw(i));
        }
        Move move = Move.toward(follower.targetX(), follower.targetY(), follower.targetZ(), speed);
        // Backing up a path of poses, the body keeps facing the way the path does.
        return path.astern(i) ? move.facing(path.yaw(i)) : move;
    }

    @Override
    public String toString() {
        Path path = path();
        return state.name()
            .toLowerCase(Locale.ROOT)
            + (path == null ? ""
                : String.format(
                    Locale.ROOT,
                    " node %d/%d to (%d, %d, %d)",
                    follower.index(),
                    path.length(),
                    path.endX(),
                    path.endY(),
                    path.endZ()));
    }
}
