package industries.angelic.behavioral.entity.nav;

import java.util.function.Predicate;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.util.MathHelper;

import industries.angelic.behavioral.core.nav.Footprint;
import industries.angelic.behavioral.core.nav.Ground;
import industries.angelic.behavioral.core.nav.Mobility;
import industries.angelic.behavioral.core.nav.Roomy;

/**
 * How a kind of body finds paths: its mobility, sized to the body when a search starts, and the search limits.
 * A {@link #direct()} profile doesn't search: its navigation sends the body straight there, as Alex's Mobs' flyers'
 * {@code DirectPathNavigator} does. {@link #whenever} switches to another profile while the body is in some state,
 * as Alex's Mobs' flyers swap navigators when they take off and land. Immutable; the {@code with} methods return
 * copies.
 */
public final class NavProfile {

    /** Vanilla's walker: drops 3, swims, walks through open doors, searches as far as the follow range. */
    public static final NavProfile WALKER = new NavProfile(Ground.walker(), false, 0, 2000, 500, 1.2);

    /**
     * Modern versions' walker: a step in water costs 8 times a step on land, as modern mobs' water penalty makes it, so
     * paths keep to land unless there is no way round. For mobs ported from modern versions.
     */
    public static final NavProfile MODERN_WALKER = new NavProfile(
        Ground.walker()
            .withCosts(8.0, -1.0),
        false,
        0,
        2000,
        500,
        1.2);

    private final Mobility mobility;
    private final boolean avoidSun;
    private final double range;
    private final int maxNodes;
    private final int nodesPerTick;
    private final double weight;
    private final boolean direct;
    private final Predicate<? super EntityLiving> when;
    private final NavProfile other;
    private final Body body;

    private NavProfile(Mobility mobility, boolean avoidSun, double range, int maxNodes, int nodesPerTick,
        double weight) {
        this(mobility, avoidSun, range, maxNodes, nodesPerTick, weight, false, null, null, Body.NONE);
    }

    private NavProfile(Mobility mobility, boolean avoidSun, double range, int maxNodes, int nodesPerTick, double weight,
        boolean direct, Predicate<? super EntityLiving> when, NavProfile other, Body body) {
        this.mobility = mobility;
        this.avoidSun = avoidSun;
        this.range = range;
        this.maxNodes = maxNodes;
        this.nodesPerTick = nodesPerTick;
        this.weight = weight;
        this.direct = direct;
        this.when = when;
        this.other = other;
        this.body = body;
    }

    public static NavProfile of(Mobility mobility) {
        return WALKER.with(mobility);
    }

    public NavProfile with(Mobility mobility) {
        return new NavProfile(mobility, avoidSun, range, maxNodes, nodesPerTick, weight, direct, when, other, body);
    }

    /** Like vanilla's {@code setAvoidSun}: a walker that starts in shade only paths through shade. */
    public NavProfile avoidingSun(boolean avoid) {
        return new NavProfile(mobility, avoid, range, maxNodes, nodesPerTick, weight, direct, when, other, body);
    }

    /** A fixed search range in blocks; 0 uses the body's follow range attribute, like vanilla. */
    public NavProfile withRange(double blocks) {
        return new NavProfile(mobility, avoidSun, blocks, maxNodes, nodesPerTick, weight, direct, when, other, body);
    }

    /** The same profile with a walker's water avoidance changed, e.g. while following an owner. */
    public NavProfile avoidingWater(boolean avoid) {
        return mobility instanceof Ground ? with(((Ground) mobility).avoidingWater(avoid)) : this;
    }

    /** The same profile, with every path kept inside a region, e.g. a boss's arena. */
    public NavProfile within(industries.angelic.behavioral.core.nav.Region region) {
        return with(industries.angelic.behavioral.core.nav.Restricted.to(mobility, region));
    }

    public NavProfile withBudget(int maxNodes, int nodesPerTick) {
        return new NavProfile(mobility, avoidSun, range, maxNodes, nodesPerTick, weight, direct, when, other, body);
    }

    /**
     * The same profile, going straight where it is sent instead of searching, as {@code DirectPathNavigator}: its
     * navigation sets the wanted position and is always done. Its mobility still says where the body fits, e.g. for
     * random positions.
     */
    public NavProfile direct() {
        return new NavProfile(mobility, avoidSun, range, maxNodes, nodesPerTick, weight, true, when, other, body);
    }

    /**
     * The same profile, for a long body that can't turn on the spot: its paths are planned over poses with turns no
     * tighter than {@code radius} blocks, backing up where it has to if {@code reverses}, so it isn't sent round bends
     * it has no room for (Hybrid A*, Dolgov et al. 2010). Fish and whales turn within about a fifth of their length.
     */
    public NavProfile turning(double radius, boolean reverses) {
        return withBody(new Body(radius, reverses, body.spins, body.footprint, body.wanted, body.minimum, body.weight));
    }

    /**
     * The same turning profile, for a body that can also turn on the spot about its middle, slowly, as a fish can:
     * where it has no room for an arc it turns where it is rather than backing and filling, and if it {@code reverses}
     * it backs up only where it has no room even for that, as with its nose in a corner. Only with {@link #turning}.
     */
    public NavProfile spinning() {
        return withBody(
            new Body(body.radius, body.reverses, true, body.footprint, body.wanted, body.minimum, body.weight));
    }

    /**
     * The same profile, checking the rigid part of a long body near walls as it plans: blocks ahead of the body's
     * position, behind it and to either side. Parts that trail its path, such as a tail, are left out. Only with
     * {@link #turning}.
     */
    public NavProfile rigid(double ahead, double behind, double halfWidth) {
        return rigid(Footprint.of(ahead, behind, halfWidth));
    }

    /** As {@link #rigid(double, double, double)}, with a footprint of several rectangles, e.g. a body and its fins. */
    public NavProfile rigid(Footprint footprint) {
        return withBody(
            new Body(body.radius, body.reverses, body.spins, footprint, body.wanted, body.minimum, body.weight));
    }

    /**
     * The same profile, keeping paths off walls where it can: a step costs up to {@code weight} times more the less
     * room it leaves under {@code wanted} cells, so paths keep to the middle of rivers and corridors, and nodes with
     * less than {@code minimum} cells of room are out. See {@link Roomy}.
     */
    public NavProfile roomy(int wanted, int minimum, double weight) {
        return withBody(new Body(body.radius, body.reverses, body.spins, body.footprint, wanted, minimum, weight));
    }

    private NavProfile withBody(Body body) {
        return new NavProfile(mobility, avoidSun, range, maxNodes, nodesPerTick, weight, direct, when, other, body);
    }

    /** Its turning radius in blocks, or 0 for a body that turns on the spot. */
    public double turningRadius() {
        return body.radius;
    }

    /** Whether, turning, it backs up where it has to. */
    public boolean reverses() {
        return body.reverses;
    }

    /** Whether, turning, it turns on the spot where it has no room for an arc; see {@link #spinning()}. */
    public boolean spins() {
        return body.spins;
    }

    /** Its rigid part, checked near walls while it plans, or null. */
    public Footprint footprint() {
        return body.footprint;
    }

    /** Whether the navigation goes straight rather than by path; see {@link #direct()}. */
    public boolean isDirect() {
        return direct;
    }

    /**
     * This profile, switching to {@code other} while {@code condition} holds for the body, e.g. a flyer's direct
     * profile while it flies: {@code NavProfile.MODERN_WALKER.whenever(Flier::isFlying, flight)}.
     */
    @SuppressWarnings("unchecked")
    public <E extends EntityLiving> NavProfile whenever(Predicate<E> condition, NavProfile other) {
        return new NavProfile(
            mobility,
            avoidSun,
            range,
            maxNodes,
            nodesPerTick,
            weight,
            direct,
            body -> ((Predicate<EntityLiving>) (Predicate<?>) condition).test(body),
            other,
            this.body);
    }

    /** The profile that applies to the body as it is now: this one, or the one it switches to. */
    public NavProfile active(EntityLiving body) {
        return when != null && when.test(body) ? other.active(body) : this;
    }

    public Mobility mobility() {
        return mobility;
    }

    public int maxNodes() {
        return maxNodes;
    }

    public int nodesPerTick() {
        return nodesPerTick;
    }

    public double weight() {
        return weight;
    }

    public double range(EntityLiving body) {
        if (range > 0) {
            return range;
        }
        IAttributeInstance follow = body.getEntityAttribute(SharedMonsterAttributes.followRange);
        return follow == null ? 16 : follow.getAttributeValue();
    }

    /** The profile has no position, weather or state-dependent overrides to a plain walker. */
    boolean plainGround() {
        return mobility instanceof Ground && body == Body.NONE && !avoidSun && !direct && when == null;
    }

    /** The mobility for this body as it is now. */
    public Mobility forBody(EntityLiving body) {
        return forBody(body, avoidSun);
    }

    /** Like {@link #forBody(EntityLiving)}, with sun avoidance decided by the caller, e.g. by a goal. */
    public Mobility forBody(EntityLiving body, boolean avoidSun) {
        NavProfile active = active(body);
        if (active != this) {
            return active.forBody(body, avoidSun);
        }
        Mobility sized = mobility.resized(body.width, body.height);
        if (avoidSun && sized instanceof Ground
            && !body.worldObj.canBlockSeeTheSky(
                MathHelper.floor_double(body.posX),
                (int) (body.boundingBox.minY + 0.5),
                MathHelper.floor_double(body.posZ))) {
            sized = ((Ground) sized).avoidingSky(true);
        }
        return roomy(sized);
    }

    /** A mobility kept off walls as this profile asks, or as it is. */
    public Mobility roomy(Mobility sized) {
        return body.wanted > 0 ? Roomy.of(sized, body.wanted, body.minimum, body.weight) : sized;
    }

    /** How a long or big body plans: its turning, its rigid part and the room it keeps. Immutable. */
    private static final class Body {

        static final Body NONE = new Body(0, false, false, null, 0, 0, 0);

        final double radius;
        final boolean reverses;
        final boolean spins;
        final Footprint footprint;
        final int wanted;
        final int minimum;
        final double weight;

        Body(double radius, boolean reverses, boolean spins, Footprint footprint, int wanted, int minimum,
            double weight) {
            this.radius = radius;
            this.reverses = reverses;
            this.spins = spins;
            this.footprint = footprint;
            this.wanted = wanted;
            this.minimum = minimum;
            this.weight = weight;
        }
    }
}
