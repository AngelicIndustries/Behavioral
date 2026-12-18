# Porting Alex's Mobs

Alex's Mobs 1.22.9 (1.20.1) has 93 mobs with 937 goal entries. 37 goal classes are shared between mobs and make
up 72% of the entries; Behavioral has all of them, so every mob's shared goals map line by line. The other 28% are
each mob's own goals, ported per mob with `ModernGoal`. The original code says what a mob should roughly do; the
port does it on Behavioral's navigation and may do it better.

## What a port is made of

* **Body:** a 1.7.10 entity class (`EntityAnimal`, `EntityTameable`, `EntityCreature`) with the size and attributes
  from the catalogue (below). Models and animation are Salamander's side.
* **Brain:** the mob's `registerGoals`, written as modern selectors:

  ```java
  Behavior.builder(
      Nodes.parallel(
          "ai",
          ModernGoals.<EntityGazelle>targetSelector()
              .build(),
          ModernGoals.<EntityGazelle>goalSelector()
              .add(0, "float", p -> new FloatGoal<>(p, NAV))
              .add(1, "herdPanic", p -> new AnimalAIHerdPanic<>(p, NAV, 1.1D))
              .add(2, "breed", p -> new BreedGoal<>(p, NAV, 1.0D))
              .build(),
          ModernGoals.controls()))
      .walk(WalkProfile.VANILLA)
      .build();
  ```

  and hooked up with `Replacements.own("mymod.gazelle", EntityGazelle.class, BEHAVIOR)`: always on, with no config
  switch, since the mob has no other AI.
  `testmob.EntityTestGazelle` is a whole sample port of the gazelle.
* **Interfaces:** the mob implements the Behavioral versions of Alex's Mobs' interfaces, with the same methods:
  `ISemiAquatic` -> `SemiAquatic`, `IHerdPanic` -> `HerdPanic`, `ITargetsDroppedItems` -> `TargetsDroppedItems`,
  `IFollower` -> `Follower`, modern `NeutralMob` -> `compat.modern.NeutralMob`. Hosts that can't implement them,
  such as vanilla mobs in tests, pass a view (`mob -> wishes`) to the goal instead.
* **Movement:** the move control and navigation in the catalogue pick the motor and navigation profile:

  | original | Behavioral |
  |---|---|
  | `MoveControl`, `GroundPathNavigation` | walk motor with `.walk(WalkProfile.NATURAL)`, `NavProfile.MODERN_WALKER` |
  | `AquaticMoveController(mob, speed[, yawLimit])`, water navigation | `AquaticMotor.of(speed[, yawLimit])`, `NavProfile.of(Free.swimmer())` |
  | `FlightMoveController(mob, speed)`, `FlyingPathNavigation` | `FlightMotor.of(FlightMotor.Profile.thrust(speed))`, `NavProfile.of(Free.flyer())` |
  | `FlightMoveController`, `DirectPathNavigator` | `FlightMotor.of(FlightMotor.Profile.thrust(speed))`, `NavProfile.of(Free.flyer()).direct()` |
  | vanilla's `FlyingMoveControl(mob, turn, hovers)` (the fly's) | `FlightMotor.of(FlightMotor.Profile.hovering(flyingSpeed, turn))`, `NavProfile.of(Free.flyer())` |
  | vanilla's `DolphinMoveControl` and copies (the orca's, the bone serpent's) | `DolphinMotor.of(DolphinMotor.Profile.dolphin())`, `NavProfile.of(Free.swimmer())`; `.throughLava()` and `Free.swimmer().alsoThrough(Cell.LAVA)` for lava |
  | `AnimalSwimMoveControllerSink(mob, speed, ySpeed[, yawLimit])` (the platypus's, terrapin's) | `DolphinMotor.of(DolphinMotor.Profile.sinking(speed, ySpeed[, yawLimit]))` |
  | a swim controller swapped for walking on land | `SwitchMotor.steering(mob -> !onLand, swim)`, `NAV.whenever(onLand, walker)` |
  | navigators swapped on take-off and landing | `NAV.whenever(Flier::isFlying, flight)`: the path is dropped when it switches |
  | semi-aquatic navigators | `SwitchMotor.amphibious(SteerMotor.Profile.SWIMMER)`, `NavProfile.of(Either.of(Ground.walker(), Free.swimmer()))` |
  | semi-aquatic navigators on bodies that sink (lobsters, snapping turtles) | `.walk(WalkProfile.NATURAL.sinking())`, `NavProfile.of(Ground.walker().sinking(true))` |
  | slime-like move controls that hop while moving (the mimicube's) | `.motor(HopMotor.of(delay, onHop))` |
  | rabbit-like move controls that bound, aiming on the ground (the kangaroo's) | `.motor(HopMotor.bounding(mayHop, alignWithin, onHop))` |

  `WalkProfile.NATURAL` turns a walker as fast as its size allows, a roadrunner about 37 degrees a tick and an
  elephant about 14, and slows it into turns too tight for its speed, so a fast mob doesn't run circles around a
  spot; `withTurnRate` gives a mob nimbler or clumsier than its size a rate of its own. Modern versions turn every
  walker up to 90 degrees a tick, which a port needn't copy. `NavProfile.MODERN_WALKER` gives water modern's cost, so
  walkers keep to land unless there's no way round.
  A sinking walker's paths keep to the floor under water, and a point it is sent to in midwater is taken down to the
  floor below it.
  `FlightMotor` flies as the originals do, pushing the body each tick and leaving its drag to slow it, so flyers swing
  wide and drift; the body calls `FlightMotor.travel(this)` from `moveEntityWithHeading` while it flies, for flight
  without gravity and modern's air drag. Its turns are limited by size, as walkers' are; Alex's Mobs' controller
  faces where the bird flies at once. A wanted position holds in the air until the bird gets there, as the
  controller holds it, and the bird brakes there; a path's end brakes it too. A move control that arrives at a
  distance of its own (the spectre's 0.3 blocks) goes in `ModernGoals.controls(still, arrival)`;
  `Profile.facingCourse()` faces where the flyer is sent rather than where it drifts, and `brakingVertically()` slows
  it before a height, for flyers that tow others.
  `DolphinMotor` swims along a pitch it keeps itself, so a look up at a player doesn't lift the swimmer, and floats
  up a little each tick; the body calls `DolphinMotor.travel(this, sinks)` from `moveEntityWithHeading` in its
  liquid, for these mobs' drag of 0.9 without gravity. The float and the sink don't cancel, since motion under a
  threshold is zeroed each tick, so these mobs rise to the surface while idle; `Profile.holdingDepth()` and no sink
  keep a swimmer where it stops.
* **Holding still:** where the original stops its navigation and zeroes its input in `travel` while it sits, basks or
  dances, end the brain with `ModernGoals.controls(mob -> mob.isSitting())` instead of `controls()`: its path is
  dropped while that holds, so the goals walking it end, and it neither walks nor jumps.
* **Strafing:** `moveControl().strafe(forward, right)` walks at the speed last wanted with the inputs as modern
  takes them: a negative forward backs away and a positive right goes to the left, as modern's does.
  `strafe(forward, right, target)` also turns the body to face the target, for goals that call `mob.lookAt` while
  they strafe.
* **Lining up:** `moveControl().face(yaw, pitch)` turns the body this tick toward a heading and pitch without moving
  it, at the motor's own rate, for big bodies that line up before they bite or fire, where modern goals set the
  rotation themselves.
* **All head:** a body whose head is its whole length, such as a great fish that tilts as it swims, builds with
  `.headAlongBody()`: the head stays on the body's heading, the motor owns the pitch and look requests do nothing.
* **Held in place:** a mob that its own code turns at times, such as a bird on a player's glove facing where the
  player faces, builds with `.rotationOwnedByMobWhile(EntityBird::isPerched)`. The brain doesn't count those turns
  as foreign writes, and checks again from the tick after.
* **Items:** a mob whose taking of an item can be refused, by its own event say, answers
  `TargetsDroppedItems.mayTakeItem`; `CreatureAITargetItems` then leaves the item where it lies.
* **Glue:** spawn eggs, spawning, sounds, loot and registration, as for any mod mob.

## Goals

Modern vanilla goals are in `compat.modern.goal`, Alex's Mobs' own shared goals in `compat.alexsmobs.goal`, under
the original names and arguments, with a path name and navigation profile first. The last column says how the
adapter differs from the original: what it does better, and anything to know when picking it.

| original | Behavioral | differences |
|---|---|---|
| `FloatGoal` | `FloatGoal` | |
| `PanicGoal` | `PanicGoal` | dashes away from the attacker, or onward, so it doesn't run back and forth |
| `RandomStrollGoal` | `RandomStrollGoal` | `trigger()` is modern's `forceTrigger` |
| `RandomSwimmingGoal` | `RandomSwimmingGoal` | |
| `LookAtPlayerGoal`, `RandomLookAroundGoal` | `LookGoals.LookAtPlayer`, `LookGoals.RandomLookAround` | |
| `MeleeAttackGoal` | `MeleeAttackGoal` | |
| `MoveToBlockGoal` | `MoveToBlockGoal` | |
| `BreedGoal` | `BreedGoal` | |
| `TemptGoal` | `TemptGoal` (a predicate on the held stack for `Ingredient`) | |
| `FollowParentGoal` | `FollowParentGoal` | |
| `AvoidEntityGoal` | `AvoidEntityGoal` | refuges on standable ground |
| `TryFindWaterGoal` | `TryFindWaterGoal` | a stranded fish hops back in; Alex's Mobs' fish stay stuck |
| `BreathAirGoal` | `BreathAirGoal` | swims straight up where no path reaches the air |
| `FollowBoatGoal` | `FollowBoatGoal` | other mods' boats through `rowerNearby` and `boatOf` |
| `LeapAtTargetGoal` | `LeapAtTargetGoal` | |
| `MoveThroughVillageGoal` | `MoveThroughVillageGoal` | 1.7.10's villages, whose points are their doors |
| `SitWhenOrderedToGoal` | `SitWhenOrderedToGoal` (the order is vanilla's `aiSit`) | |
| `FollowOwnerGoal` | `FollowOwnerGoal` | teleport spots by the body's mobility |
| `HurtByTargetGoal` | `TargetGoals.HurtBy` | `setAlertOthers` is the constructor's flag |
| `NearestAttackableTargetGoal` | `TargetGoals.NearestAttackable` | searches modern's box, the follow range across and 4 blocks up and down, and keeps to the follow range itself; use `EntityAINearestTarget3D` where the original does, or prey on ledges goes unseen |
| `OwnerHurtByTargetGoal`, `OwnerHurtTargetGoal` | `TargetGoals.OwnerHurtBy`, `TargetGoals.OwnerHurt` | |
| `ResetUniversalAngerTargetGoal` | `TargetGoals.ResetUniversalAnger` | |
| `EntityAINearestTarget3D` | `EntityAINearestTarget3D` | searches the follow range in every direction |
| `AnimalAIWanderRanged` | `AnimalAIWanderRanged` | |
| `AnimalAIHerdPanic` | `AnimalAIHerdPanic` | |
| `AnimalAIPanicBaby` | `AnimalAIPanicBaby` | |
| `AnimalAIHurtByTargetNotBaby` | `AnimalAIHurtByTargetNotBaby` | |
| `AnimalAIRideParent` | `AnimalAIRideParent` | |
| `CreatureAITargetItems` | `CreatureAITargetItems` | follows a rolling item; doesn't clear the attack target. It walks from the target selector, so its flags never meet the movement goals': gate it with `onlyWhile`, not `onlyWhen`, on whatever should stop it |
| `AnimalAIFindWater` | `AnimalAIFindWater` | the nearest water it finds, not the last |
| `AnimalAILeaveWater` | `AnimalAILeaveWater` | |
| `AnimalAISwimBottom` | `AnimalAISwimBottom` | keeps low: the original's fish averaged 4.6 of 6 blocks up |
| `AnimalAIRandomSwimming` | `AnimalAIRandomSwimming` | |
| `SemiAquaticAIRandomSwimming` | `SemiAquaticAIRandomSwimming` | |
| `BottomFeederAIWander` | `BottomFeederAIWander` | aims at the water over the floor, not into it |
| `TameableAITempt` | `TameableAITempt` | |
| `TameableAIFollowOwner` | `TameableAIFollowOwner` | |
| `TameableAIFollowOwnerWater` | `TameableAIFollowOwnerWater` | |
| `FlyingAIFollowOwner` | `FlyingAIFollowOwner` | |
| `AnimalAIFleeLight` | `AnimalAIFleeLight` | the shelter is on ground it can stand on |
| `AnimalAILeapRandomly` | `AnimalAILeapRandomly` | |
| `NonTameRandomTargetGoal` | `TargetGoals.NonTameRandom` | |

Several goals the mobs write for themselves follow one pattern, and `compat.alexsmobs` has it to start from:

| the mobs' own goals | Behavioral | |
|---|---|---|
| `AIMelee`, `AttackGoal`, `AIAttack` | `AnimatedMeleeGoal` | chase, play an attack animation in reach, land the blow on its strike tick; the mob implements `Animated`, which a Citadel `IAnimatedEntity` already does |
| `AIFlyIdle`, `AIWanderIdle` | `AIFlyIdle` | walk or take off, fly from spot to spot in view, land on ground ahead after a while; the mob implements `Flier` and moves with `SwitchMotor.flying` |
| `MateGoal`, `LayEggGoal` | `MateGoal`, `LayEggGoal` | mating leaves an egg, laid on fitting ground; the mob implements `EggLayer` |

`RandomPos` is modern's `DefaultRandomPos`, `LandRandomPos` and swimmable random positions: each spot is moved to
the nearest height the body's navigation profile allows, so walkers' spots are on the ground and swimmers' in the
water. Alex's Mobs' `LandRandomPos` is `RandomPos.find(mob, walker, h, v, RandomPos.Where.LAND)`; never 1.7.10's
`RandomPositionGenerator`, which picks spots in the air. `RandomPos.hover` and `airAndWater` are modern's
`HoverRandomPos` and `AirAndWaterRandomPos`, for bees and flies. `Controls.MoveControl.launch` takes the impulses
modern goals write with `setDeltaMovement`.

## Pitfalls

What the ports of all 40 of Alex's Mobs' mobs that Mob Rewind lacked turned up:

* **Goal cadence.** Modern selectors tick a goal every other tick unless it asks for every tick
  (`requiresUpdateEveryTick`), so a timer counted in a goal's ticks lasts twice as many game ticks, as in the
  original. Copy the counters as they are; don't halve or double them.
* **`onlyWhen` and `onlyWhile`.** `onlyWhen` gates the start only, as an anonymous subclass overriding `canUse`
  does; a condition the original also checks in `canContinueToUse` needs `onlyWhile`, or the goal runs on after it
  turns false.
* **Arrival.** A wanted position with no arrival given ends within the body's box size for flyers and swimmers, as
  Alex's Mobs' flight controller ends it; a walker on the ground goes on to within a tenth of a block, as modern's
  ground move control does. A path ends at its last node, or once the body has run past it going forwards (shoved back past it, it hasn't
  arrived).
* **`moveTo` every tick.** Goals that ask for the same block every tick keep their path, as modern's do. A search that
  found no way there isn't repeated for half a second; at the end of the path to that block, within four blocks of
  the point, the mob goes straight on to it, as modern's does by a path of a node or two, where ours ends half a block
  short. A flyer's or swimmer's goal in a cell it can't be in, as a flying fish's in the air over the water, is
  searched for with 128 nodes at most: no search reaches it, and the nearest cell lies by it. On a pack save with 760
  flying fish this took path searches from 15% of the server's tick to 1%.
* **Leads.** Every brain follows whoever holds its lead as modern's `tickLeash` does: within six blocks it walks to
  two blocks off and stands, overruling its goals' moves; from six to ten it is yanked; past ten the lead breaks.
* **Rotation.** Only the motor and the look controller turn a body; anything else counts as a foreign write. Entity
  code that turns the mob itself moves into the goal as `moveControl().face(...)`, or the body declares it with
  `rotationOwnedByMobWhile`. A motor's pitch shows only with `headAlongBody`; otherwise the look controller has the
  last word on pitch.
* **1.7.10's block traces move their start.** `World.func_147447_a` and `rayTraceBlocks` step the start vector
  they are given along the ray; pass a copy when the start is used afterwards, as for entity hits.
* **Save state.** Mob Rewind's `MobRewindReloadGameTests` checks that each mob's own flags and counts load back as
  saved; a key that deliberately doesn't goes on its list with the reason.

## Drafting a port

`tools/port_goals.py` reads decompiled 1.20.1 entity sources and writes each mob's brain as a first draft: shared
goals with their arguments, vanilla classes as their 1.7.10 counterparts, and a TODO line for each of the mob's own
goals (with the shared goal to start from where there is one), anonymous subclasses (with the methods they
override), item tags and modern-only mobs. An anonymous subclass that only adds a condition to `canUse` becomes
`ModernGoals.onlyWhen(mob -> condition, goal)` (`onlyWhile` when `canContinueToUse` has it too), with the common
modern calls renamed; check those conditions. On Alex's Mobs it drafts 90 mobs, most of them 1 to 4 TODO lines
short:

```
python3 tools/port_goals.py <decompiled entity dir> <out dir>
```

## Bodies

Two 1.7.10 quirks matter for Alex's Mobs' small mobs, and Behavioral handles both for ported bodies:

* `handleWaterMovement` shrinks the body's box by 0.4 at the top and bottom before looking for water, which turns
  a body shorter than 0.8 inside out: a 0.5-tall fish counts as out of the water at a third of all heights, and
  1.7.10 then gives it air physics. `MixinEntity` checks the middle of such bodies instead.
* A swimmer's motor holds the body's depth when nothing is requested, as modern fish do, instead of letting it sink.

## Reference data

The 1.20.1 trace recorder (`../TraceRecorder`) catalogues every mob (size, attributes, goals with priorities, flags
and settings, controls, navigation) and records each one in four scenarios: wander, panic, chase and swim.
`research/AM_COVERAGE.md` has the goal coverage and each mob's own goals, `research/AM_TRACES.md` the reference
numbers. They are a reference, not a target: `gazellesRoam` compares the sample gazelle with the trace and only
reports it.

## Checking

`compat.alexsmobs.AlexsMobsGameTests`, `AlexsMobsWaterGameTests` and `AlexsMobsFlightGameTests` check the shared
goals and flight on vanilla bodies and on probes in `testmob`: a fish and a bird that don't steer themselves, a biter
with timed attack animations, an egg laying turtle and the sample gazelle. Not checked yet:
`FollowBoatGoal`, `MoveThroughVillageGoal`, `ResetUniversalAngerTargetGoal`, `TameableAIFollowOwnerWater`,
`AnimalAIFleeLight`, `AnimalAILeapRandomly` and `TargetGoals.NonTameRandom`.

```
VERSION=0.1.0 ./gradlew runServer -PgameTests=alexsmobs
```

## Still to do

* Nothing for the mobs: Mob Rewind runs every one of Alex's Mobs' mobs on Behavioral, their own goals included.
* The goals listed under Checking as not checked yet.
