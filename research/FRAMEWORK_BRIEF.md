# Behavioral framework brief

Status: research phase, 2026-11-04. Nothing here is implemented yet.

This brief turns MobRewind's experience and [`LITERATURE.md`](LITERATURE.md) into design rules for a Minecraft
1.7.10 entity AI framework. The goal: complex mob behaviour that is easy to define and to backport, without the
per-mob patches that accumulated in MobRewind. Decisions taken so far are listed at the end (§8).

## 1. What went wrong in MobRewind

MobRewind kept relearning the same lessons one mob at a time:

- 19 of its 67 implementation docs restate a "single yaw/heading owner" rule in their own words.
- It has 27 bespoke `*MoveHelper` classes and 7 navigators.
- It has 52 per-mob QA commands, about 32,500 lines in total.

Its AI code works, but nothing in it encodes these lessons for the next mob. Each class below cites
MobRewind evidence, the root cause in vanilla 1.7.10, and the literature that addresses it. Paths are relative
to `../MobRewind/src/main/java/org/fentanylsolutions/mobrewind/common/entity/`.

| # | Failure class | MobRewind evidence | Root cause in 1.7.10 | Literature |
|---|---|---|---|---|
| 1 | **Several writers fight over the body** | `EntityBoneSerpent.java:778`: mixing `EntityMoveHelper` input "creates a second controller and produces the characteristic start-stop/rubber-band motion". `ai/ColossoteusBrain.java:432`: "Navigation runs after the brain and would overwrite the strike/withdrawal destinations". `ai/ColossoteusBrain.java:352`: the sonar must drop its A* path or "a live path would keep overriding that heading". The source Platypus dig goal sets yaw directly, giving 74–159° snaps (`docs/BEHAVIOR_DEVIATIONS.md`). | `EntityLiving.updateAITasks` runs target goals, then goals, then `navigator.onUpdateNavigation()` (which calls `moveHelper.setMoveTo`), then the move, look and jump helpers. Mutex bits only gate which goals *run*. Any goal or helper can write `rotationYaw`/`motionX` directly, and the last writer wins. | McFarland & Sibly 1975; Pirjanian 1999; Rosenblatt 1997; Redmond et al. 2025 |
| 2 | **Hidden coupling between constraints** | `ai/ColossoteusBrain.java:437`: the lunge must switch the depth ceiling *first*, or the cruise ceiling "zeroed it and killed every leap". | Constraints are mutable fields shared across phases, applied in an order nobody declares. | Pentheny 2017 (restrictors vs directors) |
| 3 | **Dithering and phase chatter** | Bone Serpent dive completion needs "additional clearance hysteresis to prevent phase chatter at the boundary" (`docs/BEHAVIOR_DEVIATIONS.md`). Leafcutter render yaw "flips 180 when motionY <= -.001" (`docs/LEAFCUTTER_ANT_IMPLEMENTATION.md`). A historical Sunbird bug derived yaw from knocked-back velocity (`docs/ENTITY_ANIMATION_CONTRACT.md`). | Goal selection has no inertia. Physical conditions are raw boolean thresholds on noisy values. | Ludlow 1976; Houston & Sumida 1985; Tu & Terzopoulos 1994; Lloyd & Dayan 2018; Redgrave et al. 1999 |
| 4 | **Perseveration and dead ends** | `ai/ColossoteusBrain.java:328`: for an unreachable target, "Don't freeze in place forever; drop it after a couple of seconds". | Selection ignores feasibility. Reachability isn't an input. | Blumberg 1994 (level of interest); Fray 2015; Harabor & Botea 2008 |
| 5 | **Interruptions leave the body mid-action** | Beached after a lunge, handled as a highest-priority special case (`ai/ColossoteusBrain.java:93`). The lunge "owns steering until it returns to its anchor". | `resetTask()` exists, but nothing guarantees a stable body state after it. Locomotion state lives outside the goals. | Colledanchise & Natale 2021 (halt); Harel 1987 (exit actions); Brooks 1986 |
| 6 | **Reload ambiguity** | `ai/BoneSerpentLocomotion.java:115`: a reload into IDLE must not "legitimize a serpent whose head or trail is still at the surface". `EntityBoneSerpent.java:1055`: restored pitch makes the head "resume a long-finished jump". 42 of 67 docs discuss reload edge cases. | No declared persistence contract. Vanilla NBT restores some transforms and none of the AI state. | Isla & Blumberg 2002 |
| 7 | **Intent confused with outcome** | `ai/ColossoteusMover.java:165`: "A slow turn deliberately commands zero thrust. It is not a terrain stall." | Stall detection looks only at position, not at what was commanded. | Fox et al. 1997 (reachable velocities) |
| 8 | **Damage and physics corrupt animation** | `docs/ENTITY_ANIMATION_CONTRACT.md`: vanilla writes `limbSwingAmount = 1.5F` on server damage and on client status 2. | Animation inputs are ordinary entity fields that anyone can write. | Bernier 2001; one-way data flow |
| 9 | **Cadence translation** | `docs/MODERN_AI_TIMING.md`: 1.7 evaluates goals every 3 ticks; modern versions every 2, with `reducedTickDelay`. | `EntityAITasks.tickRate = 3`. Pre-emption can lag up to 3 ticks. | (engineering) |
| 10 | **Effects that aren't transactions** | `docs/BEHAVIOR_DEVIATIONS.md` repeatedly: "Gate damage/impulse on accepted health loss", hook-vetoed payouts, rejected hits restoring clocks. | Effects are applied inline, wherever the AI happens to be. | (engineering) |

The vanilla 1.7.10 order (checked against Forge 10.13.4.1614 sources):

```
EntityLiving.updateAITasks():
  despawnEntity → senses.clearSensingCache → targetTasks.onUpdateTasks → tasks.onUpdateTasks
  → navigator.onUpdateNavigation → updateAITick → moveHelper → lookHelper → jumpHelper
EntityAITasks.onUpdateTasks(): full re-evaluation only when tickCount % 3 == 0;
  otherwise only continueExecuting() of the running tasks is checked; updateTask() runs every tick.
```

## 2. Design rules

Each rule removes one or more of the failure classes above.

**R1. Layered, one-way pipeline.** Sense → remember → select → behave → arbitrate → move → present. Data only
flows forward within a tick; a lower layer never calls back up. The layer split follows Nathan et al.'s movement
ecology (internal state, navigation, motion, environment), Reynolds's selection/steering/locomotion layers and
the C4 blackboard architecture. *Fixes 1, 7, 8.*

**R2. Behaviours never write the entity.** They submit requests to channels: `BODY_YAW`, `HEAD_LOOK`, `PITCH`,
`LOCOMOTION`, `JUMP`, `NAV_GOAL`. Each channel has exactly one arbiter, the only code that writes the matching
entity fields, once per tick. Arbitration is either winner-take-all by priority or DAMN-style voting over
candidates. It never averages vectors. A dev-only check compares `rotationYaw` and friends with the arbiter's
last commit and reports foreign writes with a stack trace. External impulses such as knockback are logged as
impulses, never adopted as intent. *Fixes 1.* (McFarland & Sibly; Pirjanian; Rosenblatt; Redmond et al.)

**R3. Restrictors and directors are separate types.** Depth ceilings, "stay submerged", leash radius, medium
masks and "no surface" are *restrictors*. Each is attached by the behaviour that needs it and combined by
union. Seek, pursue and wander are *directors*, combined by arbitration. A lunge declares its own restrictor
set instead of mutating a shared field. The trace shows which restrictor removed which candidates.
*Fixes 2.* (Pentheny)

**R4. Commitment is built in.** The activity selector has:
- an incumbent bonus scaled by the switching cost (Ludlow; Houston & Sumida);
- a minimum dwell time and declared *interrupt conditions*, re-scoring fully only on an interrupt, on
  completion or on a slow timer (Lloyd & Dayan);
- target-switch margins, so the challenger must be better by Δ (Tu & Terzopoulos);
- a stack of interrupted intentions, so after a reflex the mob resumes what it was doing (Tu & Terzopoulos);
- conditions on physical quantities (submerged, grounded, airborne) that use Schmitt-trigger hysteresis by
  default.

*Fixes 3.*

**R5. Commitment also decays.** A running activity loses interest over time and when it makes no progress
(Blumberg's level of interest). Infeasibility from the navigation layer is a scoring input, not a timeout
patch. *Fixes 4.*

**R6. Every running behaviour has a guaranteed `halt()`.** It's called exactly once on pre-emption, NoAI,
death, unload and dimension change, and never on a behaviour that finished by itself. Statechart exit actions
follow the same rule.
- A halt is instant cleanup: release claims, clear transient memory, drop paths. It can't submit channel
  requests. A channel nobody requests brings that part of the body to rest.
- Recovery that takes several ticks belongs to the reflex layer (R7). Examples are diving back down after an
  interrupted breach, or gliding to a landing after interrupted flight. A reflex is triggered by the body's
  state, so recovery happens no matter which behaviour was interrupted.

*Fixes 5.* (Colledanchise & Natale; Harel)

**R7. Reflexes form a safety layer above everything.** They're declared per capability: an aquatic body
brings "return to water when beached", a flyer brings "don't fly into lava", and every mob gets "unstuck".
They always run first and can pre-empt any activity. That pre-emption triggers R6. *Fixes 5.* (Brooks;
Colledanchise & Ögren)

**R8. Each part of the decision uses the formalism that fits it.**
- Utility-scored activities at the top decide *what* to do. Use dual utility: rank for hard priority, weight
  for variety (Dill).
- Reactive behaviour trees or teleo-reactive lists inside an activity decide *how* (Colledanchise & Ögren;
  Nilsson).
- Small statecharts handle choreographed moves such as rise → breach → bite → withdraw (Harel).
- Planning (HTN/GOAP) is an optional node type for multi-step chores.

One runtime runs all of these (Biggar et al.). Tree definitions are immutable and shared; per-entity state
lives in a separate instance (Champandard & Dunstan).

**R9. Intent and outcome are both recorded.** Motion models pick among velocities reachable under the body's
turn and acceleration limits (DWA). A progress monitor flags a stall only when the commanded motion is non-zero
and the achieved motion stays far below it. A deliberate zero-thrust turn can never look like a stall.
*Fixes 7.*

**R10. Persistence is declared.** Every memory key states `persist`, `rederive` or `transient`.
Choreography state is always transient. On load, all channels start from the sensed physical state: pitch
from current motion, never from stale NBT. Memories carry a timestamp and confidence (Isla & Blumberg).
*Fixes 6.*

**R11. Presentation is derived and read-only.** Animation state is a pure function of synced intent and the
interpolated transform. No AI, damage or physics path writes animation inputs. The shared `MobLocomotion`
hurt-write guard from MobRewind becomes a framework feature. *Fixes 8.*

**R12. Time is explicit.** The pipeline runs every tick. Each sensor and selector declares its rate, with
event-driven wake-ups for interrupts. There is no hidden every-3-ticks gate. Modern cadence conversions
(`MODERN_AI_TIMING.md`) happen once, in the backport adapters. *Fixes 9.*

**R13. Effects are transactions.** Bite, steal, eat, place, pickup and payout go through an effect API that
commits follow-up state (cooldowns, impulses, loot) only after the world accepts the effect, and that
respects Forge event vetoes. *Fixes 10.*

**R14. Everything is observable and reproducible.**
- Each entity has a seeded RNG.
- A per-tick trace records the selected activity, all scores, the active tree path, channel votes and
  restrictors, commits and external impulses.
- An in-game overlay shows the trace, and it can be dumped to a file.
- A headless scenario harness runs the pure logic in tests.

This replaces the per-mob QA commands with one generic tool.

**R15. Mobs are built from tested primitives.** Ports should compose these, not hand-roll movement:
- pursuit by guidance law (proportional navigation or the mixed hawk law; Brighton et al.);
- escape with economic flight initiation distance and sector-sampled headings (Ydenberg & Dill; Domenici et
  al.);
- correlated-random-walk and state-switching wander (Kareiva & Shigesada; Langrock et al.);
- herding and schooling by zones (Couzin et al.);
- ORCA separation;
- ambush;
- perching;
- colony tasks by response threshold (Bonabeau et al.).

## 3. Architecture sketch

```
 server, once per entity per tick (fixed order)
 ┌──────────┐  ┌───────────┐  ┌────────────┐  ┌────────────┐  ┌───────────┐  ┌────────────┐
 │  sense   │─▶│  memory   │─▶│   select   │─▶│   behave   │─▶│ arbitrate │─▶│   motor    │─▶ entity fields
 │ focus,   │  │ blackboard│  │ reflexes + │  │ BT / TR /  │  │ one writer│  │ motion     │   (written once)
 │ rates,LOD│  │ + drives  │  │ activities │  │ statechart │  │ per chan. │  │ models     │
 └──────────┘  └───────────┘  └────────────┘  └─────┬──────┘  └───────────┘  └────────────┘
                                                    │ requests
                                     ┌──────────────┼───────────────┐
                                     ▼              ▼               ▼
                                ┌─────────┐   ┌──────────┐    ┌──────────┐
                                │   nav   │   │  effect  │    │  trace   │
                                │clearance│   │ (commit  │    │ (every   │
                                │ per cap.│   │ on accept│    │  layer)  │
                                └─────────┘   └──────────┘    └──────────┘
 client: present — animation state from synced intent + interpolated transform (read-only)
```

| Module | Responsibility |
|---|---|
| `body` | Data profile: hitbox, media (ground, water, lava, air, wall), step height, turn and acceleration limits, gait parameters. Capabilities compose. |
| `sense` | Sensors with declared rates; a focusser that picks the relevant percept; level of detail by player distance and visibility (Sunshine-Hill). |
| `memory` | Typed `Key<T>` with scope (subtree or global), timestamp, confidence and persistence policy. Optional drives. |
| `select` | Reflex layer plus activity selector (dual utility, inertia, dwell, interrupts, intention stack, decay). |
| `act` | Node runtime: condition, action (`tick`/`halt`), reactive and memory sequence/fallback, parallel, decorators (cooldown, timeout, retry), TR lists, statecharts. |
| `steer` | Context maps (interest and danger per yaw slot, plus pitch slots for 3D bodies) and the primitive library from R15. |
| `nav` | Voxel graph per capability with clearance annotation; A*, Lazy Theta* and JPS; time-sliced search; pure-pursuit path following; progress monitor. |
| `motor` | Channel arbiters and motion models (walk, swim, fly, hop, climb, ballistic) that choose reachable velocities and commit once per tick. |
| `effect` | Transactional world interactions with Forge event integration. |
| `present` | Client animation state machines and critically damped smoothing (Lowe); a multipart follow-the-leader solver (FABRIK). |
| `trace` | Per-tick records, overlay, file dump and scenario harness. |
| `compat` | Backport adapters (§4) and shims that turn vanilla helper calls into channel requests, so legacy goals can coexist during a migration. |

**Hooking into 1.7.10.** The long-term goal is to replace the AI of vanilla and other mods' mobs as well as
our own (§8). The runtime therefore talks to an entity only through a small host interface: read the sensed
state, commit the channels, store memory, persist. It never assumes our base class.

- **Our entities, first:** a base class keeps `isAIEnabled()` true and overrides `updateAITasks()` with the
  pipeline. Motion models plug into `moveEntityWithHeading`.
- **Foreign entities, later (phase 9):** a host backed by `IExtendedEntityProperties`, plus a mixin that
  replaces the AI paths of any entity class that has a registered Behavioral definition. It must cover both
  1.7.10 paths: `EntityLiving.updateAITasks` for new-AI mobs (zombie, skeleton, villager, animals) and
  `updateEntityActionState` for old-AI mobs (spider, enderman, slime, ghast, blaze, squid, bat). Many mods'
  mobs also steer from their own `onLivingUpdate`; the foreign-write check (R2) finds those writes so they
  can be suppressed per class.
- **Goals added by other mods:** some mods add goals to vanilla mobs (for example on `EntityJoinWorldEvent`).
  A replaced mob must not silently drop them. The `compat` layer runs leftover `EntityAITasks` entries as
  Behavioral nodes through the helper shims.
- **Rendering foreign mobs:** their models read vanilla animation fields (`limbSwing`, `rotationYawHead`,
  `renderYawOffset`), so for them `present` keeps those fields maintained (gait upkeep once per tick) and
  doesn't replace them.

**Definition style.** Illustrative only; every name is a placeholder:

```java
public final class ColossoteusBehavior implements BehaviorDefinition<EntityColossoteus> {

    @Override
    public void define(Builder<EntityColossoteus> b) {
        b.body(Bodies.swimmer().turnRate(3.5F).acceleration(0.02D).submergeMargin(1.5D));
        b.senses(Senses.sight(48).hearing(32));

        b.reflex(Reflexes.returnToDeepWater()); // ships with the swimmer capability

        b.activity("hunt")
            .rank(2).score(Considerations.hasTarget().times(Considerations.reachable(Keys.ATTACK_TARGET)))
            .inertia(0.2F).minTicks(40).interruptWhen(Interrupts.tookRangedDamage(3, 160))
            .run(Trees.fallback(
                Lunge.STATECHART.when(Conditions.targetOnShore().and(Conditions.inRange(Keys.ATTACK_TARGET, 9))),
                Sonar.ACTION.when(Conditions.cooldownReady("sonar").and(Conditions.facing(Keys.ATTACK_TARGET, 20))),
                Pursue.guided(Keys.ATTACK_TARGET, Guidance.proportionalNavigation(3.0F))));

        b.activity("retreat").rank(3).score(Considerations.recentRangedPressure()).minTicks(160)
            .run(Escape.sector(Keys.THREAT, 120F).restrict(Restrictors.minDepth(6)));

        b.activity("wander").rank(1).score(Considerations.constant(0.1F))
            .run(Wander.correlated(0.35F).restrict(Restrictors.minDepth(4)));
    }
}
```

The lunge statechart declares its own restrictors (surface ceiling for the breach only) and its effect (the
bite commits on accepted damage). Its `halt()` just clears the lunge state. If an interruption leaves the
body above the surface, the swimmer's return-to-depth reflex takes it back down. Nothing else needs to know
the lunge exists.

**Tuning in data.** Structure (which activities, trees and statecharts exist) stays in Java. Every number in a
definition is a named parameter with a default, a unit and a valid range, and it can be overridden from a data
file without recompiling:

```json
// config/behavioral/mobrewind/colossoteus.json
{
  "hunt.inertia": 0.25,
  "hunt.minTicks": 60,
  "pursue.navigationGain": 3.5,
  "retreat.minDepth": 8
}
```

Unknown keys and out-of-range values are reported at load and fall back to the default, never silently
ignored. A `/behavioral reload` command reapplies tuning on a running server, and the trace records which
values were in effect. AI parameters are server-side; the few that affect presentation are synced to clients.

## 4. Backport adapters

Easy backporting means modern AI vocabulary maps onto Behavioral concepts mechanically. Modern AI can be
ported faithfully first and upgraded to native activities later.

| Modern (1.14+ Mojang names) | Behavioral |
|---|---|
| `Goal` + `Flag` (`MOVE`, `LOOK`, `JUMP`, `TARGET`) | Action node that claims those channels |
| `canUse` / `canContinueToUse` / `start` / `stop` / `tick` | `canStart` / `shouldTerminate` / `onStart` / `halt` / `tick` (the options formalism; Sutton et al.) |
| `isInterruptable`, `requiresUpdateEveryTick`, `reducedTickDelay` | Interruptible flag; explicit rate; cadence conversion applied once |
| `GoalSelector` priorities | Dual-utility rank |
| `TargetGoal` and subclasses | Target selector writing `ATTACK_TARGET` with a switch margin |
| `MoveControl` / `LookControl` / `JumpControl` / `BodyRotationControl` | Channel adapters feeding the arbiters |
| `GroundPathNavigation`, `WaterBoundPathNavigation`, `FlyingPathNavigation`, `WallClimberNavigation`, `AmphibiousPathNavigation` | Navigation capability profiles |
| `Brain`: `MemoryModuleType`, `SensorType`, `Activity`, `Behavior` with memory entry conditions, `Schedule` | Memory keys, sensors, activities, nodes guarded by memory conditions, time-of-day drive |
| `SynchedEntityData` | Presentation fields on `DataWatcher`, within 1.7.10's limit of 32 ids and its small set of types |
| Citadel and GeckoLib animation controllers | `present` state machines (MobRewind already renders Citadel models through Salamander) |

## 5. ECS track (later in the roadmap)

The literature (§9 of `LITERATURE.md`) favours ECS here for **architecture**, not raw speed. It gives
composition instead of inheritance, explicit write sets, and determinism when systems write disjoint data
(Redmond et al.). The performance papers measure tens of thousands of entities and up; a Minecraft server ticks
hundreds of AI mobs.

**Why not start with ECS.** In 1.7.10, entities are a fixed class hierarchy, ticked one at a time from the
world's entity list. A big-bang ECS would fight the engine before there's a working framework to measure.

**Why it matters more now.** Replacing vanilla and other mods' AI (§8) means attaching behaviour to classes we
don't own. Components attached to any entity are the natural model for that, so the ECS study is designed with
foreign entities as its main use case, and it comes right before phase 9.

**What phase 1 does now so ECS stays cheap later:**
- Profiles, memory, channel requests and traces are plain data classes. Sensors, selectors, arbiters and
  motion models are stateless processors that declare what they read and write.
- No behaviour keeps references to entity fields it writes. Writes go through arbiters only.
- Pure logic (scoring, context maps, guidance laws, path search over an abstract voxel interface) has no
  Minecraft dependency and its own unit tests.

**Questions the ECS study must answer:**
1. Storage: a per-entity component map, or world-level sparse sets keyed by entity id (Cox et al.)? Mobs
   change capabilities (tamed, ridden, grown up) often, which favours cheap add and remove.
2. Scheduling: keep the per-entity pipeline, or move to world-level passes (all sensors, then all selectors,
   and so on)? World-level passes allow batched path searches, shared spatial queries and a global
   level-of-detail budget (Sunshine-Hill).
3. Foreign entities: how to attach traits to vanilla and other mods' mobs through `IExtendedEntityProperties`
   (Wiebusch & Latoschik), and how a per-class replacement registry declares which AI paths to suppress.
4. Saving: component versioning in NBT, and the persistence contract from R10.
5. Client mirror: which presentation components sync, and how.
6. Prior art: HECATE (agents as ECS) and Polyphony (behaviour by component presence, explicit system order).

**Exit criterion:** an ECS prototype runs the reference mobs with traces that match the per-entity version
(differential test, McKeeman) and no measurable tick-time regression.

## 6. Repository conventions

Taken from `../ModConventions/MOD_CONVENTIONS.md`:

- Package `industries.angelic.behavioral` and mod id `behavioral`. GTNH buildscript (`gtnhconvention`) with
  `enableModernJavaSyntax = jabel`, Forge 10.13.4.1614, LGPLv3.
- Mixins only where needed (the `EntityLiving` hook and the dev-time foreign-write check), with
  `@Accessor`/`@Invoker` and no access transformers. UniMixins is required once mixins exist.
- A separate library mod, like AngelLib. Mob mods hard-depend on it and publish `required-project:behavioral`
  in their platform relations.
- Published to the Angelic Maven. MobRewind builds against an unpublished Behavioral through a `-P` property
  or a gitignored `local.properties` dev jar (the MB1 `salamanderJar` pattern). Release a snapshot before
  pushing a MobRewind change that needs new API.
- Commits: short imperative subject, no `Co-Authored-By`. Keep comments short.
- MobRewind still uses the old `org.fentanylsolutions` package. The restart on Behavioral is a natural time to
  migrate it.

## 7. Roadmap

| Phase | Content | Done when |
|---|---|---|
| 0 | Research (this brief and `LITERATURE.md`) | Brief agreed |
| 1 | Core runtime: host interface, pipeline, memory, channels and arbiters, walk/swim/fly motion models, halt semantics, trace and overlay, headless harness | A test mob walks, swims and flies with zero foreign writes; halt is verified for pre-emption, NoAI, death and unload; the runtime has no dependency on our base class |
| 2 | Decision layer: dual-utility activities with inertia, dwell, interrupts, decay and intention stack; BT/TR nodes; statecharts; named parameters with JSON tuning and `/behavioral reload` | Chatter tests: scores oscillating near a tie cause no switching faster than the dwell time; bad tuning files are reported, not ignored |
| 3 | Navigation: voxel graph with clearance per capability; A*, Lazy Theta* and JPS; time slicing; pure pursuit; progress monitor | Large-body swimmers route through tight water without hand-written margin checks |
| 4 | Primitive library (R15) and the affordance registry (smart objects) | Each primitive has statistical tests (turn-angle and step-length distributions, pursuit intercept rate) |
| 5 | Backport adapters (§4) | A modern Alex's Mobs goal set ports through the adapters with no hand edits |
| P | Parity tooling (independent of phases 1–5; can start any time): the 1.20.1 recorder, a matching Behavioral recorder, and the comparison tool (see below) | Two recordings of the same original mob in the same scenario agree with each other within tolerance, so the noise floor is known |
| 6 | Reference mobs measured with the parity tooling: Colossoteus (giant turn-limited swimmer, choreography), Bone Serpent (multipart lava swimmer), Gazelle (herd prey, flight distance), Bald Eagle or Crow (flyer, perching) | Parity statistics against the original mods are within agreed tolerances, and the mob code is mostly declarative |
| 7 | Restart MobRewind on Behavioral | — |
| 8 | ECS study and prototype (§5), designed around foreign entities | The exit criterion in §5 |
| 9 | Replace vanilla and other mods' AI: foreign host, AI-path suppression for both 1.7.10 AI paths, a per-class replacement registry, a legacy goal bridge for goals other mods inject | A replaced vanilla mob (start with the wolf or zombie) keeps vanilla mechanics and goals added by other mods, with zero foreign writes; replacements can be turned off per class in config |

**Parity tooling.** Backport fidelity is checked by measurement:

- **Recorder for the original:** a small Forge 1.20.1 companion mod, its own subproject outside the 1.7.10
  buildscript. It spawns a mob into a fixed test arena with a seed and scripted stimuli: player approach
  speeds, a target in water or on the shore, ranged hits. Every tick it logs position, velocity, yaw and
  pitch, running goals and brain activities, target, and animation state.
- **Recorder for the port:** Behavioral's `trace` module writes the same schema (JSONL) for the 1.7.10 port in
  the same scenario.
- **Comparison tool:** compares the two traces by distribution, not tick by tick: step length, turning angle,
  time per activity, attack intervals, pursuit intercept rate (Langrock et al.; McKeeman). It reports where
  the port leaves the original's range.

## 8. Decisions

Taken on 2026-11-04:

1. **Packaging:** a separate library mod (`behavioral`, `required-project:behavioral`), like AngelLib.
2. **Scope:** our own entities first, but the goal is to replace the AI of vanilla and other mods' mobs too.
   The runtime is host-agnostic from phase 1 (§3), the ECS study is aimed at foreign entities (§5), and
   foreign entities are phase 9.
3. **Authoring:** structure in a Java builder, numbers as named parameters that JSON can override (§3).
4. **Parity data:** build the 1.20.1 recorder and comparison tooling (roadmap phase P).

## 9. Status

As of 2026-11-29, on the `porting-framework` branch:

| Phase | State |
|---|---|
| 1 Core runtime | Done for walkers, flyers and swimmers (`WalkMotor`, `SteerMotor`); hosts for our entities and for any `EntityLiving` class by mixin. A brain halts when its mob leaves the world, unloaded with its chunk or dead, so every task's stop hook runs. |
| 2 Decision layer | Activities, state machines, teleo-reactive lists, reflexes, a `GoalSelector` with vanilla semantics, boss phases, and JSON tuning with `/behavioral reload`. |
| 3 Navigation | Time-sliced A* with clearance per body size, vanilla reachability, climbing, 3D and amphibious mobilities, a follower with shortcuts and stuck detection, a per-world search budget, and a per-search cache that reads each cell once and remembers fit and support per position (a 2000-node search in a real world: 2.7 to 1.9 ms for a walker, 7.2 to 2.8 ms for a golem-sized body). JPS, HPA* and Lazy Theta* not done. |
| 4 Primitives | Vanilla goal library; Couzin flocking, economic escape, proportional navigation, context steering, correlated random walk; arenas, minions, teleports, carrying, throwing and pulling, doors, riding, leading shots, multipart bodies. Statistical tests at the 0.001 level: correlated walks spread as Kareiva and Shigesada predict, turns are normal (Kolmogorov-Smirnov), escape headings uniform over their sector (chi-squared). |
| 5 Backport adapters | The legacy bridge runs 1.7.10 goals as they are; `compat.modern` runs modern-style goals with the modern goals Alex's Mobs uses. `compat.modern.brain` runs modern Brain mobs: memory modules with expiry, sensors, tasks with entry conditions, activities and schedules. `compat.alexsmobs` has every goal Alex's Mobs shares between mobs (72% of its 937 goal entries) and its mob interfaces; `testmob.EntityTestGazelle` is a sample port (`docs/ALEXS_MOBS.md`). |
| P Parity | Within 1.7.10: vanilla versus port in the same scenario, compared by mean and standard error. The 1.20.1 recorder (`../TraceRecorder`) catalogues Alex's Mobs' 93 mobs and records them in four scenarios; its numbers are references, reported and never asserted (`research/AM_TRACES.md`). |
| 8 ECS | Studied in `research/ECS_STUDY.md`: no ECS storage. World path search budget done; level-of-detail scheduling measured as not needed (ports cost no more than vanilla AI); memory keys versioned, with upgrades and safe drops. |
| 9 Foreign mobs | Replacement registry with config switches, both AI paths, the bridge, native ports of 27 vanilla mobs; the ender dragon stays vanilla, its own update having no AI tick to replace. Checked in the full pack with mobs from six mods bridged. Goals other mods inject into vanilla mobs run in the native ports too, told apart from vanilla's by counting a spare mob's goals. |

`research/PORTING_SURVEY.md` lists what the pack's mobs still need.
