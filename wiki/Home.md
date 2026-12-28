# Behavioral wiki

Behavioral is an entity AI framework for Minecraft 1.7.10, built to make complex mob behaviour easy to define and
modern mob mods easy to backport. [Mob Rewind](https://github.com/AngelicIndustries/MobRewind), a backport of Alex's
Mobs, runs on it.

## Pages

* [Natural spawning](Natural-Spawning.md) covers height limits and external spawners.

* [Commands](Commands.md): the test cow, inspection banners, traces and `/behavioral`.
* [Cheat sheet](Cheatsheet.md): every command and the inspector screen at a glance.
* [Porting](Porting.md): putting a mob on Behavioral, from bridging its own AI to a native port, and checking it.
* [Porting Alex's Mobs](Alexs-Mobs.md): the modern and Alex's Mobs goal adapters, what they do differently, and
  pitfalls.
* [Levels of detail](Levels-Of-Detail.md): far mobs thinking less often, and what it saves.
* [Bodies and blocks](Bodies.md): keeping big bodies' parts out of blocks, and smooth turns on clients.
* [Game tests](Game-Tests.md): writing and running in-world tests and parity tests.
* [Building](Building.md): the build, and the version other mods build against.
* [Research](Research.md): the design brief, the literature and the surveys behind the framework.

## What is in it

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
* The entity binding (`industries.angelic.behavioral.entity`) runs a behaviour on a server-side entity. A motor is
  the only writer of body yaw and movement input, and a look controller the only writer of head yaw and pitch. The
  binding reports any change to those fields made outside their channel, saves persisted memory, supports `NoAI`,
  and makes every brain follow whoever holds its lead.
* A goal selector with vanilla `EntityAITasks` semantics, whose mutex flags are channel claims, so vanilla and
  modded goal lists port one to one. The 1.7.10 goals are ported with vanilla's numbers.
* Navigation (`core.nav`): time-sliced A* over voxels with vanilla's reachability rules for walkers of any size,
  wall and ladder climbing, 3D flying and swimming, and amphibious bodies, plus a path follower, a search budget
  each world's mobs share, and a per-search cache.
* Motors for walkers (new-AI and old-AI physics), flyers, hoppers and swimmers, a switch between two motors for
  amphibious bodies, and channels for mob-specific actuators.
* Replacing the AI of any mob class by mixin, on both of 1.7.10's AI paths, with config switches; and a bridge
  that runs any mob's own AI inside a brain. Goals other mods add to vanilla mobs keep running under their ports.
* Native ports of 27 vanilla mobs, all but the ender dragon, with game tests, many against vanilla.
* Adapters for goals and brains written the modern way, for backports, with every goal Alex's Mobs shares
  between its mobs.
* `/behavioral survey` writes a porting inventory of every registered mob: AI path, goals, helpers, overrides,
  self-turning read from bytecode, parts and a suggested route.
* Herding, economic fleeing, pursuit guidance and context steering taken from the literature, and a toolkit for
  bosses and mod mobs: arenas, phases, minions, teleports, carrying, throwing and pulling, riding, leading shots,
  multipart bodies, foraging, block breaking, doors, damage filters, variants and squads.
* Behaviour numbers tunable from JSON files, reloadable on a running server.
