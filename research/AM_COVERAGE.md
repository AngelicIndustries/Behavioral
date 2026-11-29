# Alex's Mobs goal coverage

Made by the trace recorder's `tools/coverage.py` from its catalogue of Alex's Mobs 1.22.9 on 1.20.1.


93 mobs, 937 goal entries from 300 goal classes. 37 classes are shared
(used by more than one mob): 673 entries (72%). The rest are each mob's
own goals, ported per mob.

Already ported: AnimalAIFindWater, AnimalAIHerdPanic, AnimalAIHurtByTargetNotBaby, AnimalAILeaveWater, AnimalAIPanicBaby, AnimalAIRandomSwimming, AnimalAIRideParent, AnimalAISwimBottom, AnimalAIWanderRanged, AvoidEntityGoal, BottomFeederAIWander, BreathAirGoal, BreedGoal, CreatureAITargetItems, EntityAINearestTarget3D, FloatGoal, FlyingAIFollowOwner, FollowBoatGoal, FollowParentGoal, HurtByTargetGoal, LookAtPlayerGoal, MeleeAttackGoal, NearestAttackableTargetGoal, OwnerHurtByTargetGoal, OwnerHurtTargetGoal, PanicGoal, RandomLookAroundGoal, RandomStrollGoal, RandomSwimmingGoal, ResetUniversalAngerTargetGoal, SemiAquaticAIRandomSwimming, SitWhenOrderedToGoal, TameableAIFollowOwner, TameableAIFollowOwnerWater, TameableAITempt, TemptGoal, TryFindWaterGoal. With those, 93 mobs have every shared goal covered.

## Shared goals to port next

In order; each line adds one goal class and says how many mobs use it and how many then have all their shared
goals covered.

| goal | mobs using it | mobs complete after |
|---|---|---|

## Each mob's own goals

| mob | goals | own |
|---|---|---|
| alexsmobs:alligator_snapping_turtle | 9 | 1, 2 |
| alexsmobs:anaconda | 14 | 1, AIMelee |
| alexsmobs:anteater | 12 | AIMelee, AITargetAnts, AnteaterAIRaidNest |
| alexsmobs:bald_eagle | 14 | 1, 2, 3, 4, AILandOnGlove, AITackle, AIWanderIdle |
| alexsmobs:banana_slug | 6 | - |
| alexsmobs:bison | 12 | AIAttackNearPlayers, AIChargeFurthest |
| alexsmobs:blobfish | 3 | - |
| alexsmobs:blue_jay | 13 | AIFlyIdle, AIFollowFeederOrRaccoon, AIScatter, AITargetItems, BlueJayAIMelee, FlyingAITempt |
| alexsmobs:bone_serpent | 12 | BoneSerpentAIFindLava, BoneSerpentAIJump, BoneSerpentAIMeleeJump, LavaAndWaterAIRandomSwimming |
| alexsmobs:bunfungus | 9 | 1, 2, 3, 4, BunfungusAIBeg, BunfungusAIMelee |
| alexsmobs:cachalot_whale | 10 | 1, 2, AIBreathe, AnimalAIFollowParentRanged |
| alexsmobs:caiman | 19 | 1, 2, 3, CaimanAIBellow, CaimanAIMelee, LayEggGoal, MateGoal |
| alexsmobs:capuchin_monkey | 15 | 1, CapuchinAIMelee, CapuchinAIRangedAttack, CapuchinAITargetBalloons |
| alexsmobs:catfish | 6 | FascinateLanternGoal, TargetFoodGoal |
| alexsmobs:centipede_body | 0 | - |
| alexsmobs:centipede_head | 10 | AnimalAIFleeLight |
| alexsmobs:centipede_tail | 0 | - |
| alexsmobs:cockroach | 11 | 1, 2 |
| alexsmobs:comb_jelly | 0 | - |
| alexsmobs:cosmaw | 13 | 1, 2, AIAttack, AIPickupOwner, RandomFlyGoal |
| alexsmobs:cosmic_cod | 2 | AISwimIdle, CosmicCodAIFollowLeader |
| alexsmobs:crimson_mosquito | 9 | FlyAwayFromTarget, FlyTowardsTarget, RandomFlyGoal |
| alexsmobs:crocodile | 16 | 1, 2, 3, CrocodileAIMelee, CrocodileAIRandomSwimming, LayEggGoal, MateGoal |
| alexsmobs:crow | 17 | AIAvoidPumpkins, AIDepositChests, AIScatter, AITargetItems, AIWalkIdle, CrowAICircleCrops, CrowAIFollowOwner, CrowAIMelee |
| alexsmobs:devils_hole_pupfish | 5 | ChaseGoal, EatMossGoal |
| alexsmobs:dropbear | 8 | 1, 2, AIDropMelee, AIUpsideDownWander |
| alexsmobs:elephant | 16 | AIWalkIdle, ElephantAIFollowCaravan, ElephantAIForageLeaves, ElephantAIVillagerRide, HurtByTargetGoal, PanicGoal |
| alexsmobs:emu | 12 | 1, HurtByTargetGoal |
| alexsmobs:endergrade | 7 | 1, 2, EndergradeAIBreakFlowers, EndergradeAITargetItems, RandomFlyGoal |
| alexsmobs:enderiophage | 6 | 1, 2, AIWalkIdle, FlyTowardsTarget |
| alexsmobs:farseer | 7 | AttackGoal, RandomFlyGoal |
| alexsmobs:flutter | 10 | 1, AIWalkIdle, FlyAwayFromTarget |
| alexsmobs:fly | 7 | AnnoyZombieGoal, WanderGoal |
| alexsmobs:flying_fish | 4 | GlideGoal |
| alexsmobs:frilled_shark | 12 | AIMelee |
| alexsmobs:froststalker | 14 | 1, AIAvoidFire, FroststalkerAIFollowLeader, FroststalkerAIMelee |
| alexsmobs:gazelle | 8 | - |
| alexsmobs:gelada_monkey | 13 | 1, AIClearGrass, GeladaAIGroom |
| alexsmobs:giant_squid | 8 | 1, 2, AIAvoidWhales, AIDeepwaterSwimming, AIMelee |
| alexsmobs:gorilla | 16 | AIWalkIdle, GorillaAIChargeLooker, GorillaAIFollowCaravan, GorillaAIForageLeaves |
| alexsmobs:grizzly_bear | 23 | AttackPlayerGoal, GrizzlyBearAIAprilFools, GrizzlyBearAIBeehive, GrizzlyBearAIFleeBees, HurtByTargetGoal, MeleeAttackGoal, NonTameRandomTargetGoal, PanicGoal |
| alexsmobs:guster | 7 | MeleeGoal |
| alexsmobs:hammerhead_shark | 11 | CirclePreyGoal |
| alexsmobs:hummingbird | 7 | AIUseFeeder, HummingbirdAIPollinate, HummingbirdAIWander |
| alexsmobs:jerboa | 11 | 1, JerboaAIBeg |
| alexsmobs:kangaroo | 13 | KangarooAIMelee |
| alexsmobs:komodo_dragon | 18 | AnimalAIFleeAdult, KomodoDragonAIBreed, KomodoDragonAIJostle |
| alexsmobs:laviathan | 7 | 1, 2, AnimalAIFindWaterLava |
| alexsmobs:leafcutter_ant | 11 | AngerGoal, LeafcutterAntAIFollowCaravan, LeafcutterAntAIForageLeaves, ReturnToHiveGoal |
| alexsmobs:lobster | 6 | - |
| alexsmobs:maned_wolf | 9 | - |
| alexsmobs:mantis_shrimp | 16 | 1, FollowOwner, MantisShrimpAIBreakBlocks, MantisShrimpAIFryRice |
| alexsmobs:mimic_octopus | 16 | 1, 2, AIAttack, AIFlee, AIMimicNearbyMobs, AISwim |
| alexsmobs:mimicube | 7 | - |
| alexsmobs:moose | 11 | MooseAIJostle |
| alexsmobs:mudskipper | 16 | 1, MudskipperAIAttack, MudskipperAIDisplay |
| alexsmobs:mungus | 11 | AITargetMushrooms, MungusAIAlertBunfungus, MungusAITemptMushroom |
| alexsmobs:murmur | 4 | - |
| alexsmobs:murmur_head | 6 | AttackGoal |
| alexsmobs:orca | 13 | OrcaAIJump, OrcaAIMelee, OrcaAIMeleeJump, SwimWithPlayerGoal |
| alexsmobs:platypus | 15 | 1, 2, 3, LayEggGoal, MateGoal, PlatypusAIDigForItems |
| alexsmobs:potoo | 8 | AIFlyIdle, AIMelee, AIPerch |
| alexsmobs:raccoon | 21 | AIStealFromVillagers, AnimalAILootChests, LeapAtTargetGoal, RaccoonAIBeg, RaccoonAIWash, StrollGoal, TameableAIDestroyTurtleEggs |
| alexsmobs:rain_frog | 9 | AIBurrow |
| alexsmobs:rattlesnake | 12 | ShortDistanceTarget, WarnPredatorsGoal |
| alexsmobs:rhinoceros | 14 | 1, AIAttackNearPlayers, DefendTrustedTargetGoal, StrollGoal |
| alexsmobs:roadrunner | 11 | - |
| alexsmobs:rocky_roller | 9 | AIMelee, AIRollIdle, WaterAvoidingRandomStrollGoal |
| alexsmobs:sea_bear | 5 | 1, AttackAI, AvoidCircleAI |
| alexsmobs:seagull | 11 | 1, AIScatter, AITargetItems, AIWanderIdle, SeagullAIRevealTreasure, SeagullAIStealFromPlayers |
| alexsmobs:seal | 15 | SealAIBask, SealAIDiveForItems |
| alexsmobs:shoebill | 16 | AnimalAIWadeSwimming, ShoebillAIFish, ShoebillAIFlightFlee |
| alexsmobs:skelewag | 6 | AttackGoal |
| alexsmobs:skreecher | 8 | 1, FollowTargetGoal, WanderUpsideDownGoal |
| alexsmobs:skunk | 10 | 1, 2, SprayGoal |
| alexsmobs:snow_leopard | 11 | SnowLeopardAIMelee |
| alexsmobs:soul_vulture | 9 | AICirclePerch, AIFlyRandom, AITackleMelee |
| alexsmobs:spectre | 2 | FlyGoal, TemptHeartGoal |
| alexsmobs:straddler | 8 | StraddlerAIShoot |
| alexsmobs:stradpole | 3 | StradpoleAISwim |
| alexsmobs:sugar_glider | 10 | 1, 2, GlideGoal |
| alexsmobs:sunbird | 3 | RandomFlyGoal |
| alexsmobs:tarantula_hawk | 15 | 1, AIBury, AIFleeRoadrunners, AIMelee, AIWalkIdle |
| alexsmobs:tasmanian_devil | 10 | 1 |
| alexsmobs:terrapin | 11 | LayEggGoal, MateGoal |
| alexsmobs:tiger | 13 | 1, AIMelee, AngerGoal, AttackPlayerGoal |
| alexsmobs:toucan | 10 | 1, AIPlantTrees, AIWanderIdle, FlyingAITargetDroppedItems |
| alexsmobs:triops | 6 | BreedGoal, LayEggGoal |
| alexsmobs:tusklin | 11 | 1, AnimalAIMeleeNearby |
| alexsmobs:underminer | 7 | MineGoal, MonsterAIWalkThroughHallsOfStructure |
| alexsmobs:void_worm | 5 | AIAttack, AIEnterPortal, AIFlyIdle |
| alexsmobs:warped_mosco | 8 | AIWalkIdle, AttackGoal |
| alexsmobs:warped_toad | 17 | 1, FollowOwner, TongueAttack, WarpedToadAIRandomSwimming |
