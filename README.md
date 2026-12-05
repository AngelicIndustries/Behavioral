# Behavioral

An entity AI framework for Minecraft 1.7.10, built to make complex mob behaviour easy to define and modern
mob mods easy to backport. Mob Rewind, a backport of Alex's Mobs, runs on it.

Status: work in progress. The decision layer, navigation, AI replacement for any mob class and native ports of
vanilla's mobs exist; see [`docs/PORTING.md`](docs/PORTING.md).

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
* A goal selector with vanilla `EntityAITasks` semantics, whose mutex flags are channel claims, so vanilla and
  modded goal lists port one to one. The 1.7.10 goals are ported with vanilla's numbers.
* Navigation (`core.nav`): time-sliced A* over voxels with vanilla's reachability rules for walkers of any size,
  wall and ladder climbing, 3D flying and swimming, and amphibious bodies, plus a path follower, a search budget
  each world's mobs share, and a per-search cache.
* Motors for walkers (new-AI and old-AI physics) and for flyers and swimmers, and channels for mob-specific
  actuators.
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
* `/behavioral` (op) lists behaviour-driven entities, streams one entity's decisions to your HUD, dumps traces to
  `logs/behavioral/`, and switches replacements.

## Trying it

The dev environment registers a test cow. It flees from players and otherwise chooses between grazing, walking
and looking around. Hunger rises over time and makes grazing more attractive. Hit it in survival and it winds up,
charges and headbutts you, once per hit; it remembers a hit for 10 seconds. Push it into water and it swims to the
nearest shore by reflex.

1. `/behavioral spawn 3` spawns three around you.
2. `/behavioral traits` lists the nearest (or watched) cow's activities as clickable chips: green is on, red and
   struck through is off. Click one to toggle it for that cow; it stays toggled across restarts. Hover for its
   selector and rank. The `[banners]` chip at the end toggles banners.
3. `/behavioral banners` shows an inspection banner above every brain-driven mob within 24 blocks:
   * name, health and status: `ok`, `foreign <n>`, `FAILED` or `NoAI`;
   * a running reflex, in aqua;
   * each running selector's activity and how long it has run, then every option's score, the running one
     underlined. Colours follow rank: red for the highest, gold for the next, green below. Struck-through grey
     means off;
   * running state machines, in purple, with time in state;
   * memory, then the activities turned off.
4. `/behavioral watch` streams the full decision trace of one cow to the left of the HUD. `/behavioral unwatch`
   hides it.
5. `/behavioral set <key> <value>` changes the watched cow's memory, e.g. `/behavioral set hunger 1` to make it
   graze now.
6. `/behavioral report` lists every brain-driven mob; `/behavioral dump` writes the watched one's trace to
   `logs/behavioral/`; `/behavioral banners <id>` prints one banner as text, e.g. from the server console.

## Game tests

In-world tests in the spirit of Mojang's GameTest. A test is a `@GameTest` method that builds on an arena, spawns
mobs and scripted test players, and runs a sequence of steps: wait, act, wait until something holds. Test players
are real server players behind a connection that drops every packet, so mobs see, flee from and get hit by them
exactly as by a person. Parity tests run vanilla mobs and their ports side by side and compare them statistically.
See `testmob/TestCowGameTests` and `vanilla/ZombieGameTests` for examples.

* In game: `/behavioral test` lists the tests as clickable chips; `/behavioral test all`, a name or a group runs
  them in an arena 40 blocks east of spawn, so you can watch with banners on. A failed test writes its mobs'
  traces to `logs/behavioral/gametest/`.
* Headless: `./gradlew runServer -PgameTests` (or `-PgameTests=<names or groups, comma separated>`) runs them in a
  fresh flat world
  in `run/gametest` on port 25566, writes `run/gametest/gametest-results/TEST-behavioral-gametest.xml` and fails
  the build if a test fails.

## Building

`./gradlew build`. Gradle runs its daemon on Java 25 (`gradle/gradle-daemon-jvm.properties`) and finds or
downloads one by itself, whatever your default Java is. The mod compiles to Java 8 bytecode. Before the first git
tag, set the version explicitly: `VERSION=0.1.0 ./gradlew build`.

## Research

* [`research/FRAMEWORK_BRIEF.md`](research/FRAMEWORK_BRIEF.md): what went wrong in Mob Rewind's AI, the design
  rules that follow from it, an architecture sketch, backport adapters, the ECS track, the roadmap and the decisions
  taken so far.
* [`research/PORTING_SURVEY.md`](research/PORTING_SURVEY.md): what the mobs of the Adventura Arcana pack need,
  against what Behavioral has, with a ranked list of gaps.
* [`research/LITERATURE.md`](research/LITERATURE.md): an annotated bibliography (ethology, action selection,
  behaviour trees, command arbitration, steering, voxel pathfinding, animal movement models, ECS), each entry
  with what Behavioral takes from it.
