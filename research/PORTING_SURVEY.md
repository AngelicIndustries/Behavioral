# Behavioral: porting survey consolidation

Source: per-mod survey notes taken from the pack's mod sources and decompiled jars (not kept in the
repo). This document merges them into one requirements and gap list for Behavioral. Section 3 of
`FRAMEWORK_BRIEF.md` describes the framework the gaps refer to.

## 1. Sources and coverage

- Mo' Creatures notes (parts 0, A-G): Mo' Creatures Legacy (0 = shared bases; A horses; B aquatic;
  C elephant/mammoth/ostrich/egg; D big cats/bears/wyverns/goats; E reptiles/pet scorpion/bunny;
  F aquatics/fishbowl/duck; G golems/ogres/scorpions). Deep, code-cited, full coverage of the mod.
- **Label mismatch**: `parts/B.md` is titled as a Mo' Creatures part but its content ("Orig = AM
  1.22.9") is actually an Alex's Mobs orig-vs-port comparison for Cachalot Whale, Orca, Hammerhead
  Shark, Seal, Blobfish, Mantis Shrimp, Lobster. Treated below under "MobRewind backports", not
  under Mo' Creatures; Mo' Creatures itself has no aquatic "group B" family distinct from part F.
- `parts/1-tf-bosses.md`, `2-tf-mobs.md`: Twilight Forest 2.7.45 (GTNH), all 8 bosses and ~45
  non-boss mobs, code-cited. Full coverage of the jar's entities.
- `parts/3-mowzie.md`: Mowzie's Mobs 1.2.99. Covers everything present in that jar version
  (Foliaath x2, Barakoa x4, Ferrous Wroughtnaut). Frostmaw, Grottol, Lantern, Naga are **not in
  this jar version** and are absent from the survey, not merely skipped.
- `parts/4-mutant.md`: Mutant Creatures (Angelic fork). Covers all mutants, zombie variants,
  minions, and cross-mod mixin hooks present in that source tree.
- `orig/*.txt` + `port/*.txt`: 47 per-mob pairs, MobRewind's own backports of modern (1.20.1-style)
  mobs (mostly Alex's Mobs, by file/class naming and `am_ai_flags.txt`) onto 1.7.10. Only a sample
  of 11 `orig/*.txt` files was read directly for this document (BaldEagle, Elephant, Gorilla,
  Crocodile, KomodoDragon, Mimicube, Straddler, TarantulaHawk, Platypus, SoulVulture, Capuchin
  Monkey, Raccoon, Crow, Kangaroo); the other ~33 pairs were not opened individually, but
  `am_ai_flags.txt` lists every custom goal/controller/navigator class used across the full set
  (name, base class, mutex flags, line count), which is enough to confirm the capability list
  below is not missing a major primitive. `port/*.txt` (the 1.7.10 side) was not read in this
  pass; `parts/B.md` already gives orig-vs-port deltas in depth for 7 of the 47.
- **Explicitly out of scope, not researched**: vanilla mobs as a group, Aether, Project Zulu,
  Special Mobs, Wild Mobs, Et Futurum, Spiders 2.0, Eyes in the Shadows, Hohenangst, Natura,
  Netherlicious, Battle Towers, OpenBlocks. Any requirement that only those mods would add is not
  reflected here.

## 2. Per-mod summaries

### Mo' Creatures Legacy
Pure 1.7.10 old-AI (`EntityCreature.updateEntityActionState`); zero `EntityAITasks` goals anywhere
except one vanilla `EntityAIAvoidEntity` injected onto creepers. Behaviour lives in four places per
mob (old AI, `onLivingUpdate`, `moveEntityWithHeading`, attack callbacks), often unguarded so the
client re-runs server logic with its own RNG. No custom pathfinder; flyers/swimmers bang-bang
`motionX/Y/Z` outside paths. Movement media: walk, surface-"swim" (water physics disabled, air
physics used instead), true 3D swim for aquatics, impulse-driven ridden/unridden flight (horse,
wyvern, ostrich types), climb (ladder hack), hop (bunny), teleport (leash/amulet). Hard parts:
ridden flight is lift-per-key-repeat-event not per-tick; vanilla `moveEntityWithHeading` often runs
twice per tick plus a custom pass (double physics, double limb-swing); taming/breeding/transform
share unsynced fields that drift between client and server; egg entities encode the hatchling
species in an unsynced int and tame it to whichever player happens to be nearest at hatch.

### Twilight Forest (2.7.45)
Split roughly 50/50 between vanilla `EntityAITasks` (most regular mobs) and hand-rolled
`updateEntityActionState`/`updateAITasks` overrides (all 8 bosses plus ghasts, wraith, tiny birds).
Movement media: walk, climb (spiders), fly with gravity (birds, fireflies - raw velocity-to-target
steering bypassing the move helper), fly without gravity/noClip (knight phantoms, ghasts), hover by
fighting gravity with impulses (Snow Queen), teleport (Lich). Hard parts: bosses are built from
primitives the framework does not yet name - multipart rigid chains with independent client/server
simulation (Naga), per-part sub-actor state machines with a shared attack-concurrency budget
(Hydra heads), squad formations with leader election (Knight Phantoms), an external tile entity
that overrides a boss's motion and suspends its AI (Ur-Ghast traps), and phase scripts keyed to
damage-accumulation counters rather than health thresholds. Regular mobs add rider/mount AI fusion
(Goblin Knights, King Spider + Druid), kidnap/throw-rider grabs (Pinch Beetle, Yeti), and squad
flocking (Kobold). Many "attacks" are dead code (Winter Wolf breath, Ice Core snowball, Troll rock
flag) - a parity port must decide whether to keep the bug or the apparent intent.

### Mowzie's Mobs (1.2.99)
New-AI goal lists plus an "animation-as-goal" pattern: every attack is an external Animation with a
goal that polls a synced animation id and fires hit checks on exact tick numbers, with 0-2 ticks of
client/server skew. Movement media: walk only; several mobs are sessile/turret bodies (Foliaath,
Barako) that pin their own position every tick to defeat knockback. Hard parts: Barakoa Elite's
pack is leader-driven (the leader writes followers' navigator targets and teleports stragglers back
into formation slots, bound by UUID), Wroughtnaut's damage rule depends on attack phase and
attacker bearing (front-arc immune except during a "vulnerable" stuck-axe window, and any hit
cancels the running choreography), and vanilla-mob goal injection (zombie, ocelot, farm animals get
extra goals on join) must coexist with Behavioral's per-class host replacement.

### Mutant Creatures (Angelic fork)
New-AI goal lists with the same animation-as-goal pattern as Mowzie but homegrown: a public
`currentAttackID`/`animTick` pair, broadcast to all players (not just trackers), polled by tasks
whose `shouldExecute` matches a specific id. Attack choice happens inside `attackEntityAsMob`
(rolls an id, no damage yet); damage comes later from the polling task's hit-frame check. Movement
media: walk, super-jump/leap, wall climb (SpiderPig), teleport (Enderman), hover-ish fly (Snow
Golem is a walker that self-damages to escape water). Hard parts: grab-and-carry by velocity-servo
along a baked keyframe track while also sending client-authoritative player-motion packets (Hungry
Zombie devour, Enderman tele-smash moves a player via a client handler that moves its own player);
a three-lives revive-corpse state with AI suspended but task state preserved; 4-hand block
inventory with pickup/throw/place; and several boss-scale AoE/pull death sequences that run after
`isDead` would normally apply. Owners are stored as player name strings or transient references,
never UUIDs.

### MobRewind backports (Alex's-Mobs-style ports, `orig/` + `port/`)
The modern-AI side (`orig/`) is uniform: vanilla `GoalSelector`/`targetSelector` with modern goal
classes (`SitWhenOrderedToGoal`, `TemptGoal`, `BreedGoal`, `MeleeAttackGoal`, `TamableAnimal`) plus
a large shared custom-AI library visible in `am_ai_flags.txt` (`AnimalAI*`, `*AIFollowCaravan`,
`*AIForageLeaves`, `CreatureAITargetItems`, `TameableAI*`, custom `MoveControl`/`PathNavigation`
subclasses per locomotion family: `GroundPathNavigatorWide`, `SemiAquaticPathNavigator`,
`WaterBoundPathNavigation`, `DirectPathNavigator`, `AdvancedPathNavigateNoTeleport`,
`BoneSerpentPathNavigator`, `SwimmerJumpPathNavigator`). Citadel/Salamander `IAnimatedEntity`
animations are triggered from AI and read by the model, which is close to Behavioral's "derived
presentation" already. Movement media across the sampled mobs: ground walk, amphibious
walk<->swim-3D with a navigator swap (Crocodile, Platypus, Seal, Mantis Shrimp), gravity-on flight
with a land/air navigator swap (Bald Eagle, Crow, Tarantula Hawk, Soul Vulture), hop/charge
(Kangaroo). Hard parts found in the sample: leader-follows-caravan herding (Elephant, Gorilla,
Leafcutter Ant per `am_ai_flags.txt`), owner-command integer channels (`COMMAND` DW on Capuchin,
Kangaroo, Crow, Raccoon = sit/follow/wander modes), chest looting/depositing (Raccoon, Crow),
perch-and-resume-flight (Soul Vulture `AICirclePerch`, Crow `PERCH_POS`), jostle/territorial shove
between same-species adults with a synced jostler UUID and angle (Komodo Dragon, Moose per flags),
grab-and-drag prey (Tarantula Hawk `DRAGGING`+`AIBury`), egg lay+guard (Crocodile, Platypus via
`MoveToBlockGoal` subclasses), and ranged attacks with its own windup (Capuchin dart, Mimicube,
Straddler). `am_ai_flags.txt` also confirms multipart (`BoneSerpentNodeProcessor`/`PathNavigator`
for an unsurveyed serpent mob) and rider/steer helpers (`AquaticMoveController`,
`EtherealMoveController`, `FlightMoveController`, `MovementControllerCustomCollisions`) exist
elsewhere in the set beyond the 11 sampled files.

## 3. Requirements matrix

Behavioral components referenced: Decision (utility selector, GoalSelector, state machines,
behaviour trees, teleo-reactive lists, reflexes), Memory (typed keys, event senses), Body (MOVE/LOOK
channels, WalkMotor, SteerMotor, custom channels), Nav (A* Ground/Free/Either mobilities, path
goals), Hosts (mixin replace, legacy bridge), Library (vanilla goal ports).

| Capability | Mobs needing it (examples/counts) | Behavioral support | What is missing |
|---|---|---|---|
| Multipart rigid-chain body | Naga, Cachalot Whale, serpent (`BoneSerpent*`) | no | chain-follow solver, part sync/damage-forward |
| Multipart independent sub-actor body | Hydra (7 heads), Snow Queen (7 shields), Block&Chain Goblin | no | per-part behaviour instance + parent concurrency arbiter |
| Modular/composable body (slot inventory) | MoC BigGolem (23 cube slots) | no | body-composition model read by motor and attack selection |
| Kinematic 2nd-seat / attachment prop | MoC Elephant platform, Goblin Knight rider-mount pair | no | attach-to-entity primitive with persistence (R not a fake mount) |
| Grab-and-carry victim (not rider) | Crocodile x2, Pinch Beetle, Yeti, Alpha Yeti, Hungry MZ, ME tele-smash, Tarantula Hawk | no | carry-entity capability, guaranteed release on halt |
| Rider-hijack of another mob's AI | MoC HorseMob mounted by skeleton/zombie, TF King Spider+Druid | no | cross-entity mount/steer composition |
| Player-ridden ground (steer/jump/speed curve) | MoC Horse/Elephant/Komodo/PetScorpion, Mutant SpiderPig | no (listed missing) | ride motor: throttle/strafe/jump from rider input per tick |
| Player-ridden flight | MoC Horse(flyer types)/Wyvern/Ostrich(5,6) | no | ride-fly motor, thrust/dive channel, not key-repeat impulses |
| Player-ridden swim | MoC Dolphin/Ray/Horse(water) | no | ride-swim motor + breach statechart |
| Ranged projectile (arc/lead) | TF Druid/DeathTome/SlimeBeetle/IceCore/Troll, MoC BigGolem, Mimicube, Straddler, Capuchin, Barakoa blowgun | no (listed missing) | projectile+arc-aim library, cooldown, reflect option |
| Hitscan / instant beam | Mutant Skeleton (SkeletonShot), Hydra flame, Barako solar beam | no | ray-pick along look/aim with drift and anti-sniping range |
| Charge: windup, overshoot dash, hit, recover | Minotaur/Pinch Beetle, Alpha Yeti rampage, Wroughtnaut, Minoshroom | yes (partial) | state machines cover it; overshoot-point nav goal helps (Nav "near a point") |
| AoE/shockwave with block uplift | Barako radius attack, Wroughtnaut stomp, Alpha Yeti falling ice | no | effect-transaction AoE + block-write-with-veto helper |
| Directional damage gating / parry | TF Goblin Knights (front shield/rear armor), Wroughtnaut (vulnerable window), Mowzie Elite block, MoC BigGolem | no | damage veto by bearing/phase, "hit registered" vs HP split |
| Boss arena/leash + peaceful re-arm | all 8 TF bosses, Barako | partial | state machines give phases; no leash-box/home-radius/re-arm primitive |
| Summon minions (master link, cap, despawn) | Lich clones/minions, Snow Queen crystals, Ur-Ghast mini-ghasts, Mutant Creeper/Enderman, MZ roar graves | partial | Memory can persist master link; no summon-population helper |
| Teleport (validated landing, LOS sample, dodge) | TF Lich, Mutant Enderman, MoC Horse leash/amulet | no | teleport primitive: ground-snap, LOS sample, cooldown |
| Day/night or light-level schedule | MoC Scorpion(AI-path flip)/HorseMob burn/Ostrich hide, TF Druid/Troll/Adherent FleeSun, MZ night regen | partial | reflex system exists; no light/time sense primitive yet |
| Taming + follow-owner + defend | ~12 MoC families, ~10 sampled AM ports, CreeperMinion, SpiderPig | no (listed missing) | owner-by-UUID memory, sit/follow/defend goal set, tame state machine |
| Breeding + growth/age-up | MoC Horse/Dolphin/Bunny/Ostrich/Goat/Komodo/Elephant, AM Crocodile/Platypus/KomodoDragon | no (listed missing) | pair-search, gestation timer, age field, genetics hook |
| Lay egg / nest and guard | MoC Ostrich/Snake/Komodo/PetScorpion, AM Crocodile/Platypus | no | nest-block goal, guard-shared-object (egg as target, not mob) |
| Herd/pack alert + group defense | MoC big cat/bear/elephant kin-recruit, Seal herd panic, TF Kobold/Hostile Wolf pack call | no (listed missing) | kin-radius sense + shared alarm broadcast |
| Leader/formation squad | TF Knight Phantoms, Mowzie Barakoa Hunter+Elite | no | squad blackboard: stable membership, leader election, shared clock |
| Climb walls | MoC Snake/PetScorpion/Insect, TF spiders, SpiderPig | partial | Nav Ground already lists wall/ladder climbing |
| Climb ceilings / inverted surfaces | none surveyed explicitly (TF spiders are wall-only) | n/a | not evidenced as a gap by this survey |
| Hop/bounce locomotion | MoC Bunny, AM Jerboa (`JerboaAIBeg` implies hop), Kangaroo | partial | WalkMotor has explicit jumps; no continuous hop-gait state |
| Swim 3D | MoC aquatics (Dolphin, Shark, Ray, Jellyfish...), AM Cachalot/Orca/Hammerhead/Seal/Blobfish/MantisShrimp/Lobster/Crocodile/Platypus | partial | SteerMotor+Nav Either cover it; missing breach/buoyancy curves |
| Surface float / skim (not true 3D) | MoC land "swimmers" (water physics disabled, air physics used) | partial | SteerMotor water-only option is close; needs the "fake swim" mode |
| Fly with gravity (flap/thrust, stall) | MoC Horse/Wyvern/Ostrich flyers, AM BaldEagle/Crow/TarantulaHawk/SoulVulture | partial | SteerMotor covers hover/drift; no flap-lift/stall curve helper |
| Fly without gravity / noClip | TF Knight Phantom, Ghast family, MoC Wraith | partial | Nav Free covers 3D flight; no noClip-through-blocks mode |
| Hover against gravity (ground mob that flies) | TF Snow Queen | no | explicit anti-gravity hover mode distinct from flyer body |
| Perch / land-and-resume-flight | AM Soul Vulture, Crow, Bald Eagle (land-on-glove) | no | perch-spot select + landed/flying state toggle |
| Schooling / flocking | TF Kobold flock-to-kind, Mosquito/Swarm Spider group | no (listed missing, herding) | centroid-seek goal |
| Burrow / entity<->block conversion | TF Termite (burrow into block), Foliaath emerge/invulnerable-while-dormant | no | block-entity swap primitive + invulnerability-while-dormant reflex |
| Item pickup/eat/chest loot-deposit | MoC forage/predator-eat, AM Raccoon/Crow chest, Quest Ram wool | no (listed missing) | item/block interaction helpers |
| Block break/place as attack or forage | TF Redcap(TNT)/Hydra/Alpha Yeti/Naga, MoC golems/ogre, Troll ripening | no (listed missing) | effect-transaction block edits with BreakEvent veto |
| Runtime transform (variant/body swap) | MoC Horse/Ostrich/Wyvern/Goat essences, Mutant SpiderPig contagion/Chemical X | no | swappable body/goal profile re-evaluated on state change |
| Equipment-gated behavior / disguise | Mowzie Barakoa mask disguise, TF Druid hoe-vs-melee mode, Redcap item swap | partial | GoalSelector can gate on held item; no disguise-sense convention |
| Client-authoritative player-motion servo | Mutant Creatures (most), TF Pinch Beetle/Yeti throw | no | effect API that owns another entity's (incl. player) motion, bounded, with halt |
| Invulnerability window tied to animation phase | Foliaath (dormant), Wroughtnaut (front arc), Mowzie Elite (block) | partial | reflex pre-emption exists; needs damage-veto hook keyed to state machine phase |

## 4. Ranked gap list

1. **Taming/ownership + follow-owner primitives.** Unlocks the largest single bloc: ~12 Mo'
   Creatures tameable families, ~10 of the sampled MobRewind/AM ports, plus CreeperMinion and
   SpiderPig. Design hint: owner-by-UUID memory key, a small sit/follow/defend goal set over the
   existing GoalSelector, and a tame-state machine (untamed -> taming-by-feed-or-ride -> tamed)
   that a mob definition opts into.
2. **Breeding and growth.** Unlocks Horse, Dolphin, Bunny, Ostrich, Goat, Komodo, Elephant (MoC)
   and Crocodile, Platypus, Komodo Dragon, Capuchin (AM ports). Design hint: a generic
   pair-search-in-box + gestation-timer behaviour plus an age memory key with a growth curve
   callback; let mob definitions supply the genetics/variant hook.
3. **Ranged projectile and hitscan library.** Unlocks most TF casters, MoC BigGolem, and several
   AM ports (Mimicube, Straddler, Capuchin, Barakoa). Design hint: a projectile spec (speed,
   gravity, inaccuracy, arc-lead) plus a hitscan ray-pick helper, both usable from a state-machine
   attack phase; make reflection an optional projectile flag.
4. **Multipart body framework.** Unlocks Naga, Hydra, Cachalot Whale, Block&Chain Goblin, Snow
   Queen, BigGolem. Design hint: two shapes suffice for the survey - a rigid follow-the-leader
   chain (serpents) and independently-behaving named sub-actors with a parent concurrency budget
   (Hydra heads); both need synced parts, not client-local re-simulation.
5. **Grab-and-carry (victim as cargo).** Unlocks Crocodile (both mods), Pinch Beetle, Yeti, Alpha
   Yeti, Hungry Mutant Zombie, Mutant Enderman, Tarantula Hawk. Design hint: a carry-entity
   capability outside the vanilla rider slot, with a guaranteed release on statechart halt/death.
6. **Riding and player-control motor (ground/fly/swim).** Unlocks MoC Horse/Wyvern/Ostrich/Dolphin/
   Ray/Komodo/PetScorpion and SpiderPig. Design hint: per-tick rider-intent sampling (not key-repeat
   events) feeding WalkMotor/SteerMotor; a separate charge-jump and buck/tame-by-riding state
   machine layered on top.
7. **Herding/flocking + pack call-for-help + squad formation.** Unlocks MoC kin-defense (big cat,
   bear, elephant), Seal herd, TF Kobold/Hostile Wolf/Knight Phantoms, Mowzie Barakoa pack. Design
   hint: a kin-radius sense plus a shared-alarm broadcast; squads additionally need a stable
   membership blackboard and leader election, reusable for both.
8. **Boss arena/leash + phase-script primitive.** Unlocks all 8 TF bosses and Barako. Design hint:
   a home-area component supporting box or sphere leash and an optional y-band, with damage-gated
   or counter-gated phase transitions layered on the existing state machines; include peaceful
   re-arm (restore a spawner block) as a declared on-despawn effect.
9. **Summon-minion primitive.** Unlocks Lich, Snow Queen, Ur-Ghast, Mutant Creeper/Enderman, MZ
   roar, BigGolem child blocks. Design hint: a population cap + master-link memory key +
   despawn-on-master-death watcher, with optional target inheritance from the summoner.
10. **Item/block interaction helpers.** Unlocks MoC forage/predator-eat, AM Raccoon/Crow chest
    loot, Quest Ram, Redcap TNT, Termite burrow, golem/ogre/Wroughtnaut terrain damage. Design
    hint: effect-transaction block edits (with BreakEvent veto baked in) plus an item-scan-and-
    consume goal shape shared by eating, foraging, and chest raiding.
11. **Runtime transform (variant/body swap mid-life).** Unlocks MoC Horse/Ostrich/Wyvern/Goat
    essence transforms and Mutant SpiderPig/Chemical X. Design hint: let a mob definition declare
    multiple body/goal profiles keyed by a variant memory value, and re-evaluate the active profile
    on a declared transform event instead of requiring a respawn.
12. **Teleport primitive.** Unlocks TF Lich, Mutant Enderman, MoC Horse leash/amulet teleports.
    Design hint: ground-snap + LOS-sample destination search, a cooldown, and an optional
    dodge-on-hit hook into the damage pipeline.
13. **Directional damage gating / parry / effect-veto-by-phase.** Unlocks TF Goblin Knights,
    Wroughtnaut, Mowzie Elite, MoC BigGolem armor. Design hint: let a state-machine phase register
    a damage filter (bearing test, or flat veto) that still raises a "was hit" event for feedback,
    separating HP loss from hurt animation/knockback/sound (this is the AGENTS.md hurt-is-not-
    locomotion lesson generalized to "damage accepted is not damage applied").
14. **Client-authoritative player-motion servo.** Unlocks most Mutant Creatures grab/fling/pull/
    stare effects and TF Pinch Beetle/Yeti throws. Design hint: an effect API that can own another
    entity's motion (including a remote player's, via a validated packet) for a bounded duration
    and always releases it on interrupt or death.
15. **Day/night + light-level sense and sun-avoidance reflex.** Unlocks MoC Scorpion/HorseMob/
    Ostrich hiding behaviour and TF Druid/Troll/Adherent FleeSun. Design hint: a light-level and
    time-of-day sense feeding the existing reflex system, matching vanilla `EntityAIFleeSun`
    semantics (needs-shelter sample, speed override) so it slots into the vanilla GoalSelector port.

## 5. Where each gap stands

What Behavioral has for each item of the ranked list, as of 2026-11-29 on `porting-framework`. Each has game tests.

| # | Gap | Primitive |
|---|---|---|
| 1 | Taming and ownership | vanilla `FollowOwner`, `Sit`, `OwnerTargets`, `Beg` goals; the wolf and ocelot ports |
| 2 | Breeding and growth | vanilla `Mate`, `FollowParent`, `Tempt`; villager mating with its village rules |
| 3 | Projectiles | `Projectiles` and `Ballistics` (lead, gravity, drag), vanilla `ArrowAttack` |
| 4 | Multipart bodies | `SegmentedBody` with `Chain`, and the chunk mixin that finds far parts |
| 5 | Grab and carry | `Carry`, released whenever the task stops |
| 6 | Riding and player control | `RiderControl`; the pig's carrot-on-a-stick steering and the horse's bucking |
| 7 | Herding and calls for help | `Herd` (Couzin zones), `Flee` (economic escape); squads not done |
| 8 | Arenas and phases | `Region` with `NavProfile.within`, `Phases` |
| 9 | Summons | `Minions` |
| 10 | Item and block interaction | `Forage`, `BlockEdits`, door goals (`Doors.Open`, `Doors.Break`) |
| 11 | Runtime transforms | `Nodes.variant` |
| 12 | Teleports | `Teleport` |
| 13 | Damage gating | `DamageFilter` and `DamageFilters` |
| 14 | Player-motion servo | `Fling` (`launch`, `push`, `awayFrom`, `Pull`), sent to the client as knockback is |
| 15 | Day, night and light | `WorldSenses`, vanilla `Sun.Restrict` and `Sun.Flee` |

Mods written against modern versions port through `compat.modern` (goals) and `compat.modern.brain` (brains).
Squad formation with leader election (item 7) is the one design hint not built.
