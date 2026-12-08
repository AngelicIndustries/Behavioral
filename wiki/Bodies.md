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
* **Animation** isn't guarded: parts an animation swings, such as a fin or a jaw, move without asking.
* **Tests:** `-PgameTests=bodyclearance`.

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
NavProfile.of(Level.of(Free.swimmer()))                     // holds its depth: planned in layers
    .turning(8, true)                                       // turning radius in blocks; backs up where it has to
    .rigid(Footprint.of(3.4, 11.9, 3.2).and(-3.4, 11, 8.7)) // head and body, then fins: ahead, behind, half width
    .roomy(6, 0, 1);                                        // keeps 6 blocks off banks where it can
```

* **Turning:** arcs no tighter than the radius, ahead and, with `reverses`, astern. A goal past a bend too tight is out
  of reach rather than a corner it sticks at. Take the radius the motor turns at a cruise: speed over turn rate.
* **Guide:** the cell path the body's box would take is found first and steers the pose search round obstacles. A goal
  the box can't reach at all, the body heads for where the box gets nearest instead of searching every pose.
* **Layers:** `Level.of(Free.swimmer())` plans a swimmer or flyer that holds its depth: across at its height, a block
  up or down where the way is blocked. A big body then searches the layer it swims in, not all the water around it.
* **Following:** the path is followed pose by pose, never cut across. Astern legs come as moves that face the path's
  way (`Move.facing`), so a motor backs up rather than turning round.
* **Rigid part:** rectangles along the heading, their outlines checked at each pose. A body that starts with them in
  blocks may move no further in for its own reach to get out. Parts that trail the path, such as a `Tail`, are left
  out.
* **Arriving facing a way:** `Navigator.goTo(x, y, z, within, yaw)`, `PathMover.tryMoveTo(..., yaw)` or modern
  navigation's `moveTo(x, y, z, speed, yaw)`. Arrival counts once the body faces within 35 degrees.
* **Room:** `roomy(wanted, minimum, weight)` works for any profile. Steps cost more the less room they leave, nodes
  under the minimum are out, and the follower's shortcuts stay near the last node reached, so a body keeps to the
  middle instead of sliding along a wall.
* **Cost:** a node of a pose search costs more than one of a cell search; give the profile a budget to suit. The
  colossoteus, 6 wide with fins 17 across, plans a river bend in 2 to 5 ms.
* **Tests:** `-PgameTests=longbody`, `TurningSearchTest` and `RoomyTest`.

## Turns and moves on clients

1.7.10's tracker sends a move only once a mob has gone an eighth of a block and a turn only past 5.6 degrees, and the
client snaps a head to each turn. A slow mob then reaches clients in bursts and a long neck jerks round in steps. For
the mobs Behavioral drives that are no vanilla mob, moves and turns go out in fine steps, as modern versions send them,
and with Salamander installed their heads ease over three ticks. Vanilla mobs keep 1.7.10's steps. See
`host/FineSync.java`.
