# Behavioral

An entity AI framework for Minecraft 1.7.10, built to make complex mob behaviour easy to define and modern
mob mods easy to backport. Mob Rewind will be rebuilt on top of it.

Status: phase 2 (decision layer) in progress; activity selection, choreography and reflexes are done.

* The Minecraft-free core (`industries.angelic.behavioral.core`) has typed memory, sensors, channels with exactly
  one writer each, a behaviour tree runtime with guaranteed halts and decorators, walking and looking motion math,
  and a decision trace.
* Activity selection (`core.decide`) chooses what an agent does from scored options. It has hard ranks, a bonus for
  the running activity, minimum run times, interrupts, interest that fades, retry waits, and resuming whatever a
  higher rank interrupted. Scores come from response curves over memory and the world.
* Choreography: state machines for multi-step moves, whose exit actions also run when interrupted, and
  teleo-reactive rule lists for simple routines.
* Reflexes: activities a body brings along that pre-empt the whole behaviour while the body's state calls for
  them, such as `LeaveLiquid` for walkers. The behaviour resumes afterwards.
* The entity binding (`industries.angelic.behavioral.entity`) runs a behaviour on a server-side entity. A walk
  motor is the only writer of body yaw and movement input, and a look controller is the only writer of head yaw
  and pitch. The binding also reports any change to those fields made outside their channel, saves persisted
  memory, and supports `NoAI`.
* `/behavioral` (op) lists behaviour-driven entities, streams one entity's decisions to your HUD, and dumps
  traces to `logs/behavioral/`.

## Trying it

The dev environment registers a test cow. It flees from players and otherwise chooses between grazing, walking
and looking around. Hunger rises over time and makes grazing more attractive. Hit it in survival and it winds up,
charges and headbutts you once. Push it into water and it swims to the nearest shore by reflex.

1. `/behavioral spawn 3` spawns three around you.
2. `/behavioral watch` shows the nearest cow's decisions on the left of the HUD: every activity's score, the
   running one marked `*`, and why the cow kept or switched what it does. Walk up to it to see `flee` pre-empt
   grazing, then back off past 12 blocks to see it resume. `/behavioral unwatch` hides it.
3. `/behavioral set <key> <value>` changes the watched cow's memory, e.g. `/behavioral set hunger 1` to make it
   graze now.
4. `/behavioral report` lists every behaviour-driven entity. `foreign writes` should stay 0.
5. `/behavioral dump` writes the watched cow's recent trace to `logs/behavioral/`.

## Building

`./gradlew build`. Gradle needs Java 25 to run, for example `JAVA_HOME=/usr/lib/jvm/java-25-openjdk`. The mod
itself compiles to Java 8 bytecode. Before the first git tag, set the version explicitly:
`VERSION=0.1.0 ./gradlew build`.

## Research

* [`research/FRAMEWORK_BRIEF.md`](research/FRAMEWORK_BRIEF.md): what went wrong in Mob Rewind's AI, the design
  rules that follow from it, an architecture sketch, backport adapters, the ECS track, the roadmap and the decisions
  taken so far.
* [`research/LITERATURE.md`](research/LITERATURE.md): an annotated bibliography (ethology, action selection,
  behaviour trees, command arbitration, steering, voxel pathfinding, animal movement models, ECS), each entry
  with what Behavioral takes from it.
