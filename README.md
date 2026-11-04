# Behavioral

An entity AI framework for Minecraft 1.7.10, built to make complex mob behaviour easy to define and modern
mob mods easy to backport. Mob Rewind will be rebuilt on top of it.

Status: phase 1 in progress.

* The Minecraft-free core (`industries.angelic.behavioral.core`) has typed memory, sensors, channels with exactly
  one writer each, a behaviour tree runtime with guaranteed halts, walking and looking motion math, and a decision
  trace.
* The entity binding (`industries.angelic.behavioral.entity`) runs a behaviour on a server-side entity. A walk
  motor is the only writer of body yaw and movement input, and a look controller is the only writer of head yaw
  and pitch. The binding also reports any change to those fields made outside their channel, saves persisted
  memory, and supports `NoAI`.
* `/behavioral` (op) lists behaviour-driven entities, streams one entity's decisions to your HUD, and dumps
  traces to `logs/behavioral/`.

## Trying it

The dev environment registers a test cow that flees from players and otherwise walks, grazes and looks around.

1. `/behavioral spawn 3` spawns three around you.
2. `/behavioral watch` shows the nearest cow's decisions on the left of the HUD. Walk up to it to see `flee`
   pre-empt `roam`. `/behavioral unwatch` hides it.
3. `/behavioral report` lists every behaviour-driven entity. `foreign writes` should stay 0.
4. `/behavioral dump` writes the watched cow's recent trace to `logs/behavioral/`.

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
