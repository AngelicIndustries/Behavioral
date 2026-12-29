# Bodies and blocks

Vanilla keeps a mob's own box out of blocks, but not the parts of a big body: a long neck held out ahead, a tail that
swings with the heading. Declare where those parts sit, and Behavioral keeps them out of blocks too.
`entity/body/BodyClearance.java` holds it.

```java
Behavior.builder(tree)
    .body((mob, pose, parts) -> parts.add(minX, minY, minZ, maxX, maxY, maxZ)) // one box per part, posed
    .build();
```

* **The shape** gives each part's box relative to a `BodyPose`: the body's position, heading, pitch, head turn and
  lift, a pose of the mob's own such as how high a neck holds its head (override `BodyShape.lift`). Give every part
  every time, in the same order; `Parts.none()` keeps a part's place when it has no box in a pose.
* **Several boxes a part:** `Parts.also(...)` adds another box to the part added last; the part is in blocks if any of
  them is. One box round a long part pitched up takes in all the space over and under it: the colossoteus' jaw, a
  block thick, is 7 tall pitched 30 degrees. `PartSlabs` cuts a model's faces into block-long slabs along the body, a
  box each, so the jaw is a staircase of boxes under 2 tall. Feed it four corners a face in the model's frame, as a
  model renderer gives them; the slabs are fixed along the body, so one pose's slabs can take their height from a
  sweep's.
* **The heading poses it:** place and draw the parts by `rotationYaw`, and keep the body's drawn yaw
  (`renderYawOffset`) with it, or Behavioral checks parts where they aren't.
* **Turns:** the motor never turns or pitches the body so a part goes into blocks, or further into them. It takes half
  the step, or none, and after half a second held up goes the long way round. Any motor, custom ones too.
* **Moves:** a move across that would put a part into blocks, or further in, slides along one axis, halves or stops.
  Falling and rising are left alone, so a part over an edge never holds the body up; a swimmer can ask
  `wayBlocked` itself for its vertical moves.
* **The head** turns only as far as keeps the parts clear and, with a block where it would look, looks the nearest
  clear way past it.
* **Lifts** stay the mob's: `clearLift` gives the nearest clear one, which the laviathan holds its head at.
* **Pivot:** override `BodyShape.pivot` to turn and pitch a long body about a point behind its head, as the
  colossoteus turns about its middle; its position swings round the pivot as it turns.
* **Planning:** `fitsAt`, `turnClear` and `straightClear` tell a goal whether the body fits at a spot, can line up
  there, and can turn and go straight to a point; the colossoteus picks only such spots to roam to.
* **Guards:** `.body(shape, Guard.TURNS)` keeps only some. Segmented bodies that trail their head's path, such as a
  `SegmentedBody`, aren't rigid and need no shape.
* Use `FoldingParts` for wings or fins that can fold against the body when blocked.
* **Tests:** `-PgameTests=bodyclearance`.

## Folding wings and fins

Give each mob its own `FoldingParts` instance. Describe the room needed for a full stroke in a
`BodyShape`. Call `add` once per wing and `also` for more boxes on that wing. Use the same order
every tick, even after the wings fold. Keep these boxes separate from the movement shape.

```java
// Construct once per mob. Keep each obstructed wing tucked for at least six ticks.
FoldingParts<MyMob> wings = new FoldingParts<>(openWings, 6);
// On the server, each set bit asks the corresponding wing to fold.
long folded = wings.applyAsLong(mob, pose);
```

Synchronize the mask and ease each wing toward its requested pose. Use that same pose for its hit
targets. For purely visual wings, the client can run the check once per tick without sending packets.
A blocked wing leaves the body free to move out of a tight spot.

## Room for flight

Register the minimum open stroke once during initialization, including both wings even on the ground.

```java
Predicate<MyBird> canFly = WingFlight.register(MyBird::openStroke, MyBird.class);
```

Use the same shape format as `FoldingParts`. Leave out the low part of the downstroke so a flat floor
allows takeoff. Either blocked wing prevents lift. Four clear ticks let the wings open again.
`FlightMotor` checks registered flyers automatically. For a mob that also walks, check
`canFly.test(mob)` when taking off and before flight travel, then use ground travel if blocked.
Use `FlightMotor.travel(mob, horizontalDrag, verticalDrag)` for powered flight with custom drag.
It checks the turn and sweeps each open wing through the proposed step. A wall stops the inward
component of motion while the mob can still move along the wall or back away. Place each wing by
`pose.yaw` so the check can try intermediate headings. A rejected turn does not start the fold timer.
If the mob moves itself, call `WingFlight.prepare(mob)` immediately before moving and use the
adjusted motion. A false result means the current stroke is blocked and lift must stop.

The server setting `general.requireWingSpace` defaults to true. Unregistered flyers are unaffected.

For autonomous trips to a fixed point, call
`WingFlight.route(mob, Move.toward(x, y, z, speed), maxFootY)` once when choosing a destination.
It checks the direct corridor, two side routes and a climb of up to 24 blocks above the higher
endpoint. It uses the open stroke to allow room for turns and checks the current heading for a
vertical launch. It rejects unloaded chunks and trips beyond 96 horizontal or 48 vertical blocks.
Follow the returned moves in order. An empty array means pick another destination or stay grounded.
Keep checking progress during flight since blocks can change. Rider input and attacks use separate controls.

## Tails

A long body's tail is best not rigid: `Tail` (in `entity/body`) trails a point behind the body, joint after joint, each
bending at most so far from the one ahead, and steers each segment round blocks with a few box checks a tick.

```java
Tail tail = new Tail(behind, height, new double[] { 5.6, 5.6, 6.6 }, new double[] { 2.4, 1.9, .8 }, 35);
tail.update(mob);            // every tick, both sides, after the mob moves; or update(mob, x, y, z) from its model's root
tail.parts(pose, null, out); // its boxes, for the body's shape: where its path put it, so it never holds the body back
```

* **Any size:** where it starts, each segment's length and thickness, how far each hangs below its joints (`drop`)
  and the bend limit.
* **Straightening:** a still body's tail eases straight behind it, 5% of the way a tick by default, where the whole tail
  is then clear; `straightens(perTick)` changes that. `update(mob, joints)`, with the joints the mob's model has its tail
  at now, root first, eases it toward that shape instead, so it lies as the model does at rest and beats as its
  animation does.
* **Drawing:** `bends(partial)` gives each segment's yaw and pitch in the frame of the one ahead, for a simple model;
  `x/y/z(joint, partial)` give the joints, to fit a model's bones to exactly, as the colossoteus does.
* **The rigid front** still declares a shape, and with a pivot near its middle needs little room to turn.

## Long bodies on paths

A path of cells suits a body that turns on the spot. A long body that turns wide gets sent round bends it has no room
for, and sticks there. Give its profile the way it turns, and its paths are planned over poses with Hybrid A* (Dolgov
et al. 2010) in `core/nav/TurningSearch.java`:

```java
NavProfile.of(Level.of(Free.swimmer()).under(4))            // holds its depth, 4 cells under the surface
    .turning(8, true)                                       // turning radius in blocks; backs up where it has to
    .spinning()                                             // turns on the spot about its middle where it has room
    .rigid(Footprint.of(3.4, 11.9, 3.2).and(-3.4, 11, 8.7)) // head and body, then fins: ahead, behind, half width
    .roomy(6, 0, 1);                                        // keeps 6 blocks off banks where it can
```

* **Turning:** arcs no tighter than the radius, ahead and, with `reverses`, astern. A goal past a bend too tight is out
  of reach rather than a corner it sticks at. Take the radius the motor turns at a cruise: speed over turn rate. With
  `spinning()` it turns on the spot, about its middle, where an arc doesn't fit, and backs up only where it can't
  turn even so, as with its nose in a dead end.
* **Guide:** the cell path the body's box would take is found first and steers the pose search round obstacles. A goal
  the box can't reach at all, the body heads for where the box gets nearest instead of searching every pose.
* **Layers:** `Level.of(Free.swimmer())` plans a swimmer or flyer that holds its depth: across at its height, a block
  up or down where the way is blocked. A big body then searches the layer it swims in, not all the water around it.
  `.under(cells)` keeps that many cells of water over its box, or rests it on the bottom where it is shallower, for a
  body whose motor holds it out of sight: it is planned only where it swims, not wherever it fits. Count cells as the
  box does: a body 9 tall spans 10, so a root held 14 under the surface leaves 4. A goal above that depth is aimed at
  it, and a body above it starts its path where it sinks to. Nearing a step up in the bed, as from a lake into a
  river, its path rises above its depth onto the higher bed, from up to twice its headroom and two blocks off. Every
  point of a path reaches the motor as a move that `isPlanned()`: a motor that keeps its own depth takes such a
  point's height, as the planner found the body fits there, and keeps to its depth for any other move.
* **Box:** make the mob's own box cover its body, the lowest thing that hangs from it at the bottom: the box is what
  paths, collisions and beds all go by. A model drawn hanging below its box lies sunk into every bed, and each fix
  for that (resting it higher, a pose for planning) moves the mismatch somewhere else. Raise the model onto the box
  instead, and leave only what adapts, as a tail or spread fins, to the parts' clearance.
* **Searching:** a pose search runs in slices on the world's budget, even when asked for at once: modern navigation's
  `moveTo` is true while it lasts, and `failed()` tells its goal, a tick or more later, that it found no way. The body
  goes on along its old path meanwhile.
* **Following:** the path is followed pose by pose, never cut across. Astern legs come as moves that face the path's
  way (`Move.facing`), so a motor backs up rather than turning round. A body that gets no nearer the pose it heads for
  in 3 seconds is stuck, however far it moves, as one backing off a bank and swimming at it again; after its second
  search for a path it sticks on, the goal is given up, so its goal picks another.
* **Rigid part:** rectangles along the heading, their outlines checked at each pose. A body that starts with them in
  blocks may move no further in for its own reach to get out. Parts that trail the path, such as a `Tail`, are left
  out.
* **Arriving facing a way:** `Navigator.goTo(x, y, z, within, yaw)`, `PathMover.tryMoveTo(..., yaw)` or modern
  navigation's `moveTo(x, y, z, speed, yaw)`. Arrival counts once the body faces within 35 degrees; a path that ends at
  the goal before it does, its turns lagging the path's, leaves it turning there, for as long as the turn gets nearer
  the way asked: held up 2 seconds, it gives the heading up and the goal is unreachable.
* **Room:** `roomy(wanted, minimum, weight)` works for any profile. Steps cost more the less room they leave, nodes
  under the minimum are out, and the follower's shortcuts stay near the last node reached, so a body keeps to the
  middle instead of sliding along a wall.
* **Cost:** a node of a pose search costs more than one of a cell search; give the profile a budget to suit. The
  colossoteus, 6 wide and 28 long, plans a river bend in 2 to 5 ms and a way across open water in 1 to 4; a search that
  spends its whole budget of 600 poses costs about 10 ms, in slices of 300 nodes a tick.
* **Tests:** `-PgameTests=longbody`, `TurningSearchTest`, `LevelTest` and `RoomyTest`.

## Turns and moves on clients

1.7.10's tracker sends a move only once a mob has gone an eighth of a block and a turn only past 5.6 degrees, and the
client snaps a head to each turn. A slow mob then reaches clients in bursts and a long neck jerks round in steps. For
the mobs Behavioral drives that are no vanilla mob, moves and turns go out in fine steps, as modern versions send them,
and with Salamander installed their heads ease over three ticks. Vanilla mobs keep 1.7.10's steps. See
`host/FineSync.java`.

## Playing server-timed animations

When a watched action counter stays at 24 for two client ticks, adding the render partial directly can play
24.9 and then 24.1. Use `industries.angelic.behavioral.client.AnimationClock` in the renderer for that counter.

```java
float time = AnimationClock.sample(mob, action.name(), mob.frame(), partial);
```

* Use one increasing frame counter per entity. Convert countdowns to elapsed ticks first. Apply loop lengths,
  clip offsets and visual effects to the returned time. Body and attachment passes can share the same sample.
* Use a different action name on transitions. A lower counter restarts the same action. Call
  `AnimationClock.reset(mob)` on idle, or pass a negative frame to clear the clock and get zero.
* The clock follows the client between server updates and varies playback speed to correct drift. Prediction
  stops 2.5 ticks ahead of the last server frame. Keep attacks, drops and despawning on the server counter.
* Local loops can keep using entity age. Existing interpolation between previous and current poses also works
  independently of this clock.
