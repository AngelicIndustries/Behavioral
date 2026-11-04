# Behavioral

An entity AI framework for Minecraft 1.7.10, built to make complex mob behaviour easy to define and modern
mob mods easy to backport. Mob Rewind will be rebuilt on top of it.

Status: phase 1 has started. The Minecraft-free core (`industries.angelic.behavioral.core`) has typed memory,
channels with exactly one writer each, a behaviour tree runtime with guaranteed halts, and a decision trace.
Nothing drives entities yet.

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
