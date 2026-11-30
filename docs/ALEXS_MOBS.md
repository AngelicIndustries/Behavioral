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
  | `AquaticMoveController`, water navigation | `SteerMotor.Profile.SWIMMER`, `NavProfile.of(Free.swimmer())` |
  | `FlightMoveController`, flying navigation | `SteerMotor.Profile.FLYER`, `NavProfile.of(Free.flyer())` |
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
* **Holding still:** where the original stops its navigation and zeroes its input in `travel` while it sits, basks or
  dances, end the brain with `ModernGoals.controls(mob -> mob.isSitting())` instead of `controls()`: its path is
  dropped while that holds, so the goals walking it end, and it neither walks nor jumps.
* **Strafing:** `moveControl().strafe(forward, right)` walks at the speed last wanted with the inputs as modern
  takes them: a negative forward backs away and a positive right goes to the left, as modern's does.
  `strafe(forward, right, target)` also turns the body to face the target, for goals that call `mob.lookAt` while
  they strafe.
* **Items:** a mob whose taking of an item can be refused, by its own event say, answers
  `TargetsDroppedItems.mayTakeItem`; `CreatureAITargetItems` then leaves the item where it lies.
* **Glue:** spawn eggs, spawning, sounds, loot and registration, as for any mod mob.

## Goals

Modern vanilla goals are in `compat.modern.goal`, Alex's Mobs' own shared goals in `compat.alexsmobs.goal`, under
the original names and arguments, with a path name and navigation profile first.

| original | Behavioral | where it does better |
|---|---|---|
| `FloatGoal` | `FloatGoal` | |
| `PanicGoal` | `PanicGoal` | dashes away from the attacker, or onward, so it doesn't run back and forth |
| `RandomStrollGoal` | `RandomStrollGoal` | same |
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
| `FollowBoatGoal` | `FollowBoatGoal` | |
| `SitWhenOrderedToGoal` | `SitWhenOrderedToGoal` (the order is vanilla's `aiSit`) | |
| `FollowOwnerGoal` | `FollowOwnerGoal` | teleport spots by the body's mobility |
| `HurtByTargetGoal` | `TargetGoals.HurtBy` | |
| `NearestAttackableTargetGoal` | `TargetGoals.NearestAttackable` | |
| `OwnerHurtByTargetGoal`, `OwnerHurtTargetGoal` | `TargetGoals.OwnerHurtBy`, `TargetGoals.OwnerHurt` | |
| `ResetUniversalAngerTargetGoal` | `TargetGoals.ResetUniversalAnger` | |
| `EntityAINearestTarget3D` | `EntityAINearestTarget3D` | |
| `AnimalAIWanderRanged` | `AnimalAIWanderRanged` | |
| `AnimalAIHerdPanic` | `AnimalAIHerdPanic` | |
| `AnimalAIPanicBaby` | `AnimalAIPanicBaby` | |
| `AnimalAIHurtByTargetNotBaby` | `AnimalAIHurtByTargetNotBaby` | |
| `AnimalAIRideParent` | `AnimalAIRideParent` | |
| `CreatureAITargetItems` | `CreatureAITargetItems` | follows a rolling item; doesn't clear the attack target |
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
water. `Controls.MoveControl.launch` takes the impulses modern goals write with `setDeltaMovement`.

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

`compat.alexsmobs.AlexsMobsGameTests` and `AlexsMobsWaterGameTests` check the shared goals on vanilla bodies and
on probes in `testmob`: a fish and a bird that don't steer themselves, a biter with timed attack animations, an egg
laying turtle and the sample gazelle. Not checked yet:
`FollowBoatGoal`, `ResetUniversalAngerTargetGoal`, `TameableAIFollowOwnerWater`, `FlyingAIFollowOwner`,
`AnimalAIFleeLight`, `AnimalAILeapRandomly` and `TargetGoals.NonTameRandom`.

```
VERSION=0.1.0 ./gradlew runServer -PgameTests=alexsmobs
```

## Still to do

* Each mob's own goals: about 290 TODO lines over 90 mobs, many of them small anonymous subclasses of shared goals.
* Flyers following paths with `FlightMoveController`'s feel.
