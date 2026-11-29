# Alex's Mobs reference traces

Made by the trace recorder's `tools/summarize.py` from Alex's Mobs 1.22.9 on 1.20.1: four copies of each mob in each
scenario (wander and swim 60 s, panic and chase 20 s). What the originals did, not a target.

Speeds in blocks per tick; turns in degrees per tick; shares of ticks.

## wander

| mob | walked_per_minute | moving_share | speed_moving | turn_per_tick_moving | main goals |
|---|---|---|---|---|---|
| alexsmobs:alligator_snapping_turtle | 49.2 | 0.496 | 0.083 | 1.8 | BottomFeederAIWander 49%, RandomLookAroundGoal 12% |
| alexsmobs:anaconda | 32.5 | 0.566 | 0.048 | 0.8 | AnimalAIWanderRanged 57%, RandomLookAroundGoal 9% |
| alexsmobs:anteater | 27.5 | 0.184 | 0.125 | 3.6 | RandomLookAroundGoal 20%, AnimalAIWanderRanged 18% |
| alexsmobs:bald_eagle | 379.7 | 0.857 | 0.369 | 3.4 | AIWanderIdle 87%,  2% |
| alexsmobs:banana_slug | 20.8 | 0.809 | 0.021 | 0.7 | AnimalAIWanderRanged 77%, RandomLookAroundGoal 6% |
| alexsmobs:bison | 44.4 | 0.202 | 0.183 | 4.8 | RandomLookAroundGoal 18%, AnimalAIWanderRanged 18%, AIChargeFurthest 1% |
| alexsmobs:blobfish | 0.0 | 0.0 | 0 | 0 | TryFindWaterGoal 100%, AnimalAISwimBottom 25% |
| alexsmobs:blue_jay | 134.5 | 0.537 | 0.209 | 7.8 | AIFlyIdle 50%, RandomLookAroundGoal 14%, LookAtPlayerGoal 0% |
| alexsmobs:bone_serpent | 15.6 | 0.016 | 0.801 | 32.4 | RandomLookAroundGoal 33%, LavaAndWaterAIRandomSwimming 1% |
| alexsmobs:bunfungus | 61.6 | 0.448 | 0.114 | 1.9 |  52% |
| alexsmobs:cachalot_whale | 0.0 | 0.0 | 0 | 0 | TryFindWaterGoal 100%, RandomLookAroundGoal 28% |
| alexsmobs:caiman | 45.1 | 0.464 | 0.081 | 2.0 | RandomStrollGoal 45%, RandomLookAroundGoal 14% |
| alexsmobs:capuchin_monkey | 45.1 | 0.138 | 0.272 | 9.6 | RandomLookAroundGoal 21%, RandomStrollGoal 13% |
| alexsmobs:catfish | 0.0 | 0.0 | 0 | 0 | TryFindWaterGoal 100%, AnimalAISwimBottom 10% |
| alexsmobs:centipede_head | 76.0 | 0.617 | 0.103 | 5.8 | RandomStrollGoal 82%, RandomLookAroundGoal 2%, AnimalAIFleeLight 0% |
| alexsmobs:cockroach | 88.9 | 0.339 | 0.218 | 9.9 |  22%, RandomLookAroundGoal 13%, RandomStrollGoal 11% |
| alexsmobs:comb_jelly | 0.0 | 0.0 | 0 | 0 |  |
| alexsmobs:cosmaw | 294.8 | 0.95 | 0.259 | 2.4 | RandomFlyGoal 86%, RandomLookAroundGoal 2% |
| alexsmobs:cosmic_cod | 200.9 | 0.993 | 0.169 | 9.3 | AISwimIdle 100%, CosmicCodAIFollowLeader 0% |
| alexsmobs:crimson_mosquito | 192.8 | 0.987 | 0.163 | 7.8 | RandomFlyGoal 100% |
| alexsmobs:crocodile | 0.0 | 0.0 | 0 | 0 | RandomLookAroundGoal 21% |
| alexsmobs:crow | 154.6 | 0.67 | 0.192 | 2.0 | AIWalkIdle 66%, RandomLookAroundGoal 7%, LookAtPlayerGoal 0% |
| alexsmobs:devils_hole_pupfish | 36.1 | 0.497 | 0.06 | 5.8 | TryFindWaterGoal 8% |
| alexsmobs:dropbear | 57.5 | 0.385 | 0.124 | 2.7 | AIUpsideDownWander 37%, LookAtPlayerGoal 29%, RandomLookAroundGoal 12% |
| alexsmobs:elephant | 50.1 | 0.708 | 0.059 | 0.9 | ElephantAIFollowCaravan 50%, AIWalkIdle 41% |
| alexsmobs:emu | 46.7 | 0.197 | 0.198 | 5.3 | RandomLookAroundGoal 24%, AnimalAIWanderRanged 19% |
| alexsmobs:endergrade | 20.9 | 0.471 | 0.036 | 0.9 | RandomFlyGoal 100% |
| alexsmobs:enderiophage | 64.9 | 0.641 | 0.084 | 1.7 | AIWalkIdle 63% |
| alexsmobs:farseer | 0.0 | 0.0 | 0 | 0 |  |
| alexsmobs:flutter | 27.3 | 0.279 | 0.081 | 6.1 | AIWalkIdle 27%, RandomLookAroundGoal 19% |
| alexsmobs:fly | 143.9 | 0.997 | 0.12 | 2.7 | WanderGoal 94% |
| alexsmobs:flying_fish | 10.2 | 0.139 | 0.061 | 0.9 | TryFindWaterGoal 54% |
| alexsmobs:frilled_shark | 0.0 | 0.0 | 0 | 0 | TryFindWaterGoal 100%, RandomSwimmingGoal 58%, RandomLookAroundGoal 15% |
| alexsmobs:froststalker | 0.0 | 0.0 | 0 | 0 | AnimalAIWanderRanged 92%, FroststalkerAIFollowLeader 60%, LookAtPlayerGoal 45% |
| alexsmobs:gazelle | 57.3 | 0.389 | 0.123 | 3.1 | AnimalAIWanderRanged 38%, RandomLookAroundGoal 17% |
| alexsmobs:gelada_monkey | 18.3 | 0.129 | 0.118 | 7.9 | GeladaAIGroom 35%, RandomLookAroundGoal 12%, RandomStrollGoal 3% |
| alexsmobs:giant_squid | 0.0 | 0.0 | 0 | 0 | TryFindWaterGoal 100%, RandomLookAroundGoal 31% |
| alexsmobs:gorilla | 78.7 | 0.79 | 0.083 | 3.1 | AIWalkIdle 61%, GorillaAIFollowCaravan 25%, RandomLookAroundGoal 1% |
| alexsmobs:grizzly_bear | 22.1 | 0.253 | 0.073 | 2.1 | RandomStrollGoal 25%, RandomLookAroundGoal 20% |
| alexsmobs:guster | 37.5 | 0.377 | 0.083 | 1.8 | AnimalAIWanderRanged 38%, RandomLookAroundGoal 17% |
| alexsmobs:hammerhead_shark | 0.0 | 0.0 | 0 | 0 | TryFindWaterGoal 100%, CirclePreyGoal 59%, RandomLookAroundGoal 10% |
| alexsmobs:hummingbird | 0.0 | 0.0 | 0 | 0 | HummingbirdAIWander 6% |
| alexsmobs:jerboa | 100.5 | 0.534 | 0.157 | 3.7 | AnimalAIWanderRanged 49%, RandomLookAroundGoal 10% |
| alexsmobs:kangaroo | 19.3 | 0.099 | 0.163 | 5.6 | RandomLookAroundGoal 21%, AnimalAIWanderRanged 10% |
| alexsmobs:komodo_dragon | 72.5 | 0.712 | 0.085 | 4.9 | KomodoDragonAIJostle 56%, RandomStrollGoal 13%, RandomLookAroundGoal 7% |
| alexsmobs:laviathan | 0.0 | 0.0 | 0 | 0 | RandomLookAroundGoal 25% |
| alexsmobs:leafcutter_ant | 115.0 | 0.826 | 0.116 | 17.8 | AnimalAIWanderRanged 83%, RandomLookAroundGoal 1% |
| alexsmobs:lobster | 41.1 | 0.72 | 0.048 | 1.0 | BottomFeederAIWander 72%, RandomLookAroundGoal 4% |
| alexsmobs:maned_wolf | 36.9 | 0.181 | 0.169 | 8.5 | RandomStrollGoal 42%, RandomLookAroundGoal 10% |
| alexsmobs:mantis_shrimp | 0.0 | 0.0 | 0 | 0 | RandomLookAroundGoal 21% |
| alexsmobs:mimic_octopus | 0.0 | 0.0 | 0 | 0 | RandomLookAroundGoal 21% |
| alexsmobs:mimicube | 8.3 | 0.098 | 0.071 | 5.2 | RandomLookAroundGoal 20%, AnimalAIWanderRanged 2% |
| alexsmobs:moose | 47.9 | 0.736 | 0.054 | 2.2 | MooseAIJostle 72%, AnimalAIWanderRanged 6%, RandomLookAroundGoal 5% |
| alexsmobs:mudskipper | 23.9 | 0.242 | 0.082 | 2.0 | RandomStrollGoal 24%, RandomLookAroundGoal 20% |
| alexsmobs:mungus | 37.3 | 0.244 | 0.127 | 3.7 | AnimalAIWanderRanged 48%, LookAtPlayerGoal 20%, RandomLookAroundGoal 9% |
| alexsmobs:murmur | 66.1 | 0.656 | 0.084 | 1.6 | AnimalAIWanderRanged 65% |
| alexsmobs:murmur_head | 0.0 | 0.0 | 0 | 0 |  |
| alexsmobs:orca | 117.7 | 0.996 | 0.099 | 7.5 | RandomLookAroundGoal 25%, RandomSwimmingGoal 14% |
| alexsmobs:platypus | 31.6 | 0.318 | 0.083 | 2.0 | RandomStrollGoal 31%, RandomLookAroundGoal 18% |
| alexsmobs:potoo | 147.6 | 0.65 | 0.189 | 4.7 | AIFlyIdle 64% |
| alexsmobs:raccoon | 30.5 | 0.204 | 0.125 | 3.8 | AnimalAIWanderRanged 20%, RandomLookAroundGoal 20% |
| alexsmobs:rain_frog | 66.9 | 0.674 | 0.083 | 1.9 | AnimalAIWanderRanged 67%, RandomLookAroundGoal 7% |
| alexsmobs:rattlesnake | 0.0 | 0.0 | 0 | 0 | AnimalAIWanderRanged 55%, RandomLookAroundGoal 12% |
| alexsmobs:rhinoceros | 50.5 | 0.335 | 0.126 | 3.5 | AnimalAIWanderRanged 33%, RandomLookAroundGoal 18% |
| alexsmobs:roadrunner | 88.8 | 0.217 | 0.341 | 7.7 | AnimalAIWanderRanged 20%, RandomLookAroundGoal 19% |
| alexsmobs:rocky_roller | 31.9 | 0.322 | 0.083 | 3.3 | WaterAvoidingRandomStrollGoal 32%, RandomLookAroundGoal 15% |
| alexsmobs:sea_bear | 116.1 | 0.988 | 0.098 | 7.6 |  7% |
| alexsmobs:seagull | 119.5 | 0.769 | 0.13 | 2.6 | AIWanderIdle 75%, RandomLookAroundGoal 4% |
| alexsmobs:seal | 0.0 | 0.0 | 0 | 0 | SealAIBask 98% |
| alexsmobs:shoebill | 1.1 | 0.012 | 0.081 | 1.4 | RandomLookAroundGoal 25%, RandomStrollGoal 1% |
| alexsmobs:skelewag | 61.4 | 0.83 | 0.061 | 3.5 | TryFindWaterGoal 31% |
| alexsmobs:skreecher | 42.4 | 0.434 | 0.081 | 4.7 | WanderUpsideDownGoal 66%, LookAtPlayerGoal 32%, RandomLookAroundGoal 8% |
| alexsmobs:skunk | 31.0 | 0.21 | 0.123 | 4.8 | RandomStrollGoal 45%, RandomLookAroundGoal 10% |
| alexsmobs:snow_leopard | 11.3 | 0.044 | 0.215 | 12.5 | RandomLookAroundGoal 19%, RandomStrollGoal 6% |
| alexsmobs:soul_vulture | 357.4 | 0.993 | 0.3 | 1.8 | AIFlyRandom 100% |
| alexsmobs:spectre | 159.5 | 0.47 | 0.283 | 0.3 | FlyGoal 100% |
| alexsmobs:straddler | 46.1 | 0.223 | 0.172 | 4.2 | RandomStrollGoal 21%, RandomLookAroundGoal 18% |
| alexsmobs:stradpole | 122.4 | 0.992 | 0.103 | 7.4 | RandomLookAroundGoal 28% |
| alexsmobs:sugar_glider | 31.3 | 0.218 | 0.12 | 5.6 | RandomLookAroundGoal 20%, AnimalAIWanderRanged 19% |
| alexsmobs:sunbird | 191.7 | 0.926 | 0.173 | 0.3 | RandomFlyGoal 100% |
| alexsmobs:tarantula_hawk | 489.9 | 0.804 | 0.508 | 2.7 | AIWalkIdle 91%, RandomLookAroundGoal 2% |
| alexsmobs:tasmanian_devil | 11.5 | 0.057 | 0.167 | 7.7 | RandomLookAroundGoal 23%, RandomStrollGoal 6% |
| alexsmobs:terrapin | 10.8 | 0.419 | 0.021 | 0.1 | RandomStrollGoal 64%, RandomLookAroundGoal 11% |
| alexsmobs:tiger | 10.7 | 0.075 | 0.119 | 1.2 | RandomLookAroundGoal 18%, AnimalAIWanderRanged 8% |
| alexsmobs:toucan | 253.7 | 0.981 | 0.216 | 2.9 | AIWanderIdle 98%, LookAtPlayerGoal 2% |
| alexsmobs:triops | 0.0 | 0.0 | 0 | 0 | TryFindWaterGoal 100%, AnimalAISwimBottom 55% |
| alexsmobs:tusklin | 29.5 | 0.363 | 0.068 | 2.6 | AnimalAIWanderRanged 36%, RandomLookAroundGoal 15% |
| alexsmobs:underminer | 62.9 | 0.74 | 0.07 | 1.4 | MonsterAIWalkThroughHallsOfStructure 52%, RandomLookAroundGoal 7% |
| alexsmobs:void_worm | 342.3 | 0.708 | 0.403 | 1.0 | AIFlyIdle 99%, AIEnterPortal 1% |
| alexsmobs:warped_mosco | 272.8 | 0.634 | 0.358 | 4.1 | AttackGoal 42%, AIWalkIdle 29%, RandomLookAroundGoal 16% |
| alexsmobs:warped_toad | 49.7 | 0.343 | 0.12 | 5.3 | AnimalAIWanderRanged 26%, RandomLookAroundGoal 16%,  1% |

## panic

| mob | walked_per_minute | moving_share | speed_moving | turn_per_tick_moving | speed_before_hit | speed_after_hit | main goals |
|---|---|---|---|---|---|---|---|
| alexsmobs:alligator_snapping_turtle | 38.3 | 0.392 | 0.081 | 2.1 | 0.026 | 0.061 | BottomFeederAIWander 38%, RandomLookAroundGoal 14% |
| alexsmobs:anaconda | 38.7 | 0.609 | 0.053 | 1.2 | 0.0 | 0.042 | AnimalAIWanderRanged 58%, RandomLookAroundGoal 10% |
| alexsmobs:anteater | 31.1 | 0.204 | 0.127 | 2.7 | 0.0 | 0.02 | RandomLookAroundGoal 20%, AnimalAIWanderRanged 17% |
| alexsmobs:bald_eagle | 398.4 | 0.887 | 0.375 | 3.1 | 0.103 | 0.365 | AIWanderIdle 86%,  1% |
| alexsmobs:banana_slug | 24.1 | 0.742 | 0.027 | 0.7 | 0.0 | 0.031 | AnimalAIWanderRanged 67%, RandomLookAroundGoal 6% |
| alexsmobs:bison | 86.4 | 0.556 | 0.13 | 3.1 | 0.0 | 0.079 | AnimalAIWanderRanged 52%, RandomLookAroundGoal 8% |
| alexsmobs:blobfish | 6.0 | 0.035 | 0.141 | 0.0 | 0.0 | 0.02 | TryFindWaterGoal 97%, PanicGoal 25%, AnimalAISwimBottom 17% |
| alexsmobs:blue_jay | 134.0 | 0.563 | 0.199 | 5.4 | 0.0 | 0.081 | AIFlyIdle 51%, RandomLookAroundGoal 7%, LookAtPlayerGoal 1% |
| alexsmobs:bone_serpent | 10.7 | 0.06 | 0.147 | 0.0 | 0.078 | 0.021 | RandomLookAroundGoal 19%, LavaAndWaterAIRandomSwimming 0% |
| alexsmobs:bunfungus | 58.8 | 0.44 | 0.112 | 2.2 | 0.047 | 0.059 |  56% |
| alexsmobs:cachalot_whale | 7.0 | 0.08 | 0.073 | 0.0 | 0.016 | 0.019 | TryFindWaterGoal 99%, RandomLookAroundGoal 30% |
| alexsmobs:caiman | 31.1 | 0.284 | 0.091 | 1.4 | 0.0 | 0.02 | RandomStrollGoal 25%, RandomLookAroundGoal 21% |
| alexsmobs:capuchin_monkey | 45.3 | 0.154 | 0.246 | 7.2 | 0.0 | 0.054 | RandomLookAroundGoal 26%, RandomStrollGoal 11% |
| alexsmobs:catfish | 6.0 | 0.035 | 0.141 | 0.0 | 0.0 | 0.02 | TryFindWaterGoal 96%, PanicGoal 25%, AnimalAISwimBottom 21% |
| alexsmobs:centipede_head | 87.6 | 0.721 | 0.101 | 5.2 | 0.032 | 0.078 | RandomStrollGoal 66%, RandomLookAroundGoal 7%, AnimalAIFleeLight 2% |
| alexsmobs:cockroach | 161.2 | 0.598 | 0.225 | 10.9 | 0.0 | 0.225 | PanicGoal 23%,  22%, RandomLookAroundGoal 12% |
| alexsmobs:comb_jelly | 6.0 | 0.035 | 0.141 | 0.0 | 0.0 | 0.02 |  |
| alexsmobs:cosmaw | 184.3 | 0.873 | 0.176 | 2.1 | 0.018 | 0.144 | RandomFlyGoal 92% |
| alexsmobs:cosmic_cod | 379.5 | 0.998 | 0.318 | 9.8 | 0.111 | 0.709 | AISwimIdle 100%, CosmicCodAIFollowLeader 0% |
| alexsmobs:crimson_mosquito | 150.1 | 0.967 | 0.13 | 6.5 | 0.073 | 0.129 | RandomFlyGoal 98% |
| alexsmobs:crocodile | 3.1 | 0.028 | 0.093 | 0.0 | 0.0 | 0.01 | RandomLookAroundGoal 29% |
| alexsmobs:crow | 103.7 | 0.594 | 0.146 | 1.8 | 0.0 | 0.119 | AIWalkIdle 56%, RandomLookAroundGoal 7%, LookAtPlayerGoal 1% |
| alexsmobs:devils_hole_pupfish | 81.5 | 0.972 | 0.07 | 5.9 | 0.068 | 0.081 | PanicGoal 25%, TryFindWaterGoal 17% |
| alexsmobs:dropbear | 48.6 | 0.341 | 0.119 | 2.1 | 0.021 | 0.041 | AIUpsideDownWander 31%, LookAtPlayerGoal 25%, RandomLookAroundGoal 12% |
| alexsmobs:elephant | 71.8 | 0.598 | 0.1 | 2.6 | 0.0 | 0.105 | ElephantAIFollowCaravan 37%, AIWalkIdle 37%, PanicGoal 13% |
| alexsmobs:emu | 404.3 | 0.975 | 0.346 | 7.9 | 0.112 | 0.332 | AnimalAIHerdPanic 94%, AnimalAIWanderRanged 3% |
| alexsmobs:endergrade | 13.3 | 0.094 | 0.114 | 2.8 | 0.0 | 0.043 | RandomFlyGoal 100% |
| alexsmobs:enderiophage | 69.8 | 0.556 | 0.105 | 2.2 | 0.016 | 0.081 | AIWalkIdle 51% |
| alexsmobs:farseer | 0.0 | 0.0 | 0 | 0 | 0.0 | 0.0 |  |
| alexsmobs:flutter | 46.9 | 0.518 | 0.075 | 9.5 | 0.036 | 0.046 | AIWalkIdle 49%, RandomLookAroundGoal 17% |
| alexsmobs:fly | 146.9 | 0.992 | 0.124 | 2.5 | 0.076 | 0.132 | WanderGoal 92% |
| alexsmobs:flying_fish | 35.1 | 0.457 | 0.064 | 3.6 | 0.018 | 0.054 | TryFindWaterGoal 67%, PanicGoal 26% |
| alexsmobs:frilled_shark | 6.0 | 0.035 | 0.141 | 0.0 | 0.0 | 0.02 | TryFindWaterGoal 97%, RandomSwimmingGoal 37%, AnimalAISwimBottom 26% |
| alexsmobs:froststalker | 48.3 | 0.365 | 0.11 | 5.2 | 0.0 | 0.023 | FroststalkerAIFollowLeader 32%, LookAtPlayerGoal 30%, AnimalAIWanderRanged 15% |
| alexsmobs:gazelle | 485.4 | 0.766 | 0.53 | 27.6 | 0.024 | 0.614 | AnimalAIHerdPanic 67%, AnimalAIWanderRanged 8%, RandomLookAroundGoal 7% |
| alexsmobs:gelada_monkey | 65.7 | 0.288 | 0.191 | 8.9 | 0.036 | 0.175 | AnimalAIHerdPanic 24%, RandomLookAroundGoal 22%, RandomStrollGoal 8% |
| alexsmobs:giant_squid | 3.6 | 0.019 | 0.155 | 0.0 | 0.0 | 0.012 | TryFindWaterGoal 98%, RandomLookAroundGoal 19% |
| alexsmobs:gorilla | 57.8 | 0.625 | 0.077 | 4.0 | 0.061 | 0.078 | GorillaAIFollowCaravan 50%, AIWalkIdle 40%, RandomLookAroundGoal 0% |
| alexsmobs:grizzly_bear | 18.5 | 0.211 | 0.073 | 1.9 | 0.0 | 0.008 | RandomStrollGoal 19%, RandomLookAroundGoal 18% |
| alexsmobs:guster | 63.5 | 0.611 | 0.087 | 1.4 | 0.001 | 0.065 | AnimalAIWanderRanged 57%, RandomLookAroundGoal 8% |
| alexsmobs:hammerhead_shark | 6.0 | 0.035 | 0.141 | 0.0 | 0.0 | 0.02 | TryFindWaterGoal 97%, RandomLookAroundGoal 23% |
| alexsmobs:hummingbird | 13.2 | 0.1 | 0.109 | 0.0 | 0.0 | 0.044 | HummingbirdAIWander 7% |
| alexsmobs:jerboa | 123.7 | 0.672 | 0.154 | 5.6 | 0.026 | 0.162 | AnimalAIWanderRanged 36%, PanicGoal 26%, RandomLookAroundGoal 8% |
| alexsmobs:kangaroo | 30.0 | 0.155 | 0.162 | 6.5 | 0.007 | 0.058 | RandomLookAroundGoal 22%, AnimalAIWanderRanged 13% |
| alexsmobs:komodo_dragon | 86.6 | 0.711 | 0.102 | 4.2 | 0.012 | 0.066 | RandomStrollGoal 39%, KomodoDragonAIJostle 31%, RandomLookAroundGoal 8% |
| alexsmobs:laviathan | 112.0 | 0.514 | 0.182 | 3.2 | 0.0 | 0.159 |  50%, RandomLookAroundGoal 14% |
| alexsmobs:leafcutter_ant | 116.1 | 0.767 | 0.126 | 7.0 | 0.016 | 0.077 | AnimalAIWanderRanged 76%, RandomLookAroundGoal 4% |
| alexsmobs:lobster | 47.0 | 0.751 | 0.052 | 1.2 | 0.008 | 0.053 | BottomFeederAIWander 72%, RandomLookAroundGoal 3% |
| alexsmobs:maned_wolf | 138.3 | 0.508 | 0.227 | 14.7 | 0.0 | 0.27 | PanicGoal 25%, RandomStrollGoal 23%, RandomLookAroundGoal 13% |
| alexsmobs:mantis_shrimp | 5.1 | 0.033 | 0.131 | 0.0 | 0.0 | 0.017 | RandomLookAroundGoal 12% |
| alexsmobs:mimic_octopus | 6.0 | 0.035 | 0.141 | 0.0 | 0.0 | 0.02 | RandomLookAroundGoal 27% |
| alexsmobs:mimicube | 14.1 | 0.125 | 0.093 | 4.1 | 0.009 | 0.023 | RandomLookAroundGoal 19%, AnimalAIWanderRanged 1% |
| alexsmobs:moose | 36.9 | 0.428 | 0.072 | 2.7 | 0.0 | 0.027 | MooseAIJostle 32%, RandomLookAroundGoal 13%, AnimalAIWanderRanged 10% |
| alexsmobs:mudskipper | 52.4 | 0.505 | 0.086 | 2.4 | 0.0 | 0.089 | PanicGoal 31%, RandomStrollGoal 17%, RandomLookAroundGoal 11% |
| alexsmobs:mungus | 92.0 | 0.491 | 0.156 | 10.6 | 0.028 | 0.17 | LookAtPlayerGoal 30%, PanicGoal 30%, AnimalAIWanderRanged 18% |
| alexsmobs:murmur | 52.8 | 0.513 | 0.086 | 2.0 | 0.017 | 0.057 | AnimalAIWanderRanged 49% |
| alexsmobs:murmur_head | 1.2 | 0.003 | 0.4 | 0.0 | 0.0 | 0.004 | RandomLookAroundGoal 25% |
| alexsmobs:orca | 129.6 | 0.997 | 0.109 | 7.7 | 0.143 | 0.119 | RandomSwimmingGoal 17%, RandomLookAroundGoal 16% |
| alexsmobs:platypus | 58.8 | 0.517 | 0.095 | 2.3 | 0.0 | 0.102 | PanicGoal 30%, RandomStrollGoal 21%, RandomLookAroundGoal 8% |
| alexsmobs:potoo | 141.9 | 0.82 | 0.144 | 8.4 | 0.018 | 0.103 | AIFlyIdle 41%, PanicGoal 39% |
| alexsmobs:raccoon | 45.3 | 0.29 | 0.13 | 3.7 | 0.0 | 0.059 | AnimalAIWanderRanged 25%, RandomLookAroundGoal 15% |
| alexsmobs:rain_frog | 63.4 | 0.608 | 0.087 | 1.8 | 0.0 | 0.039 | AnimalAIWanderRanged 58%, RandomLookAroundGoal 1% |
| alexsmobs:rattlesnake | 21.3 | 0.127 | 0.14 | 6.9 | 0.0 | 0.043 | RandomLookAroundGoal 23%, AnimalAIWanderRanged 10% |
| alexsmobs:rhinoceros | 34.4 | 0.24 | 0.12 | 2.8 | 0.0 | 0.02 | AnimalAIWanderRanged 22%, RandomLookAroundGoal 16% |
| alexsmobs:roadrunner | 171.0 | 0.432 | 0.331 | 10.5 | 0.022 | 0.336 | PanicGoal 24%, AnimalAIWanderRanged 15%, RandomLookAroundGoal 15% |
| alexsmobs:rocky_roller | 35.6 | 0.363 | 0.082 | 3.8 | 0.0 | 0.019 | WaterAvoidingRandomStrollGoal 35%, RandomLookAroundGoal 25% |
| alexsmobs:sea_bear | 127.3 | 0.994 | 0.107 | 7.8 | 0.084 | 0.133 |  |
| alexsmobs:seagull | 139.5 | 0.774 | 0.15 | 3.4 | 0.017 | 0.094 | AIWanderIdle 74%, LookAtPlayerGoal 8%, RandomLookAroundGoal 3% |
| alexsmobs:seal | 109.9 | 0.544 | 0.169 | 2.7 | 0.0 | 0.169 | AnimalAIHerdPanic 53%, SealAIBask 44% |
| alexsmobs:shoebill | 280.7 | 0.828 | 0.283 | 0.8 | 0.0 | 0.33 | ShoebillAIFlightFlee 81%, RandomLookAroundGoal 6% |
| alexsmobs:skelewag | 64.6 | 0.805 | 0.067 | 3.2 | 0.066 | 0.066 | TryFindWaterGoal 33% |
| alexsmobs:skreecher | 61.5 | 0.609 | 0.084 | 5.6 | 0.0 | 0.078 | WanderUpsideDownGoal 59%, LookAtPlayerGoal 28%, RandomLookAroundGoal 8% |
| alexsmobs:skunk | 78.1 | 0.41 | 0.159 | 10.3 | 0.01 | 0.141 | RandomStrollGoal 23%, SprayGoal 21%,  16% |
| alexsmobs:snow_leopard | 72.1 | 0.289 | 0.208 | 12.9 | 0.0 | 0.138 | RandomStrollGoal 26%, RandomLookAroundGoal 11% |
| alexsmobs:soul_vulture | 341.6 | 0.992 | 0.288 | 2.7 | 0.27 | 0.321 | AIFlyRandom 100% |
| alexsmobs:spectre | 278.3 | 0.955 | 0.243 | 0.5 | 0.038 | 0.135 | FlyGoal 100% |
| alexsmobs:straddler | 61.6 | 0.306 | 0.168 | 5.5 | 0.027 | 0.044 | RandomStrollGoal 29%, RandomLookAroundGoal 18% |
| alexsmobs:stradpole | 134.9 | 0.991 | 0.114 | 7.5 | 0.115 | 0.124 | RandomLookAroundGoal 20% |
| alexsmobs:sugar_glider | 63.4 | 0.422 | 0.125 | 7.9 | 0.0 | 0.129 | PanicGoal 28%, AnimalAIWanderRanged 11%, RandomLookAroundGoal 8% |
| alexsmobs:sunbird | 215.7 | 1.0 | 0.18 | 0.5 | 0.304 | 0.429 | RandomFlyGoal 100% |
| alexsmobs:tarantula_hawk | 578.7 | 0.949 | 0.51 | 2.5 | 0.092 | 0.549 | AIWalkIdle 93%, RandomLookAroundGoal 0% |
| alexsmobs:tasmanian_devil | 6.0 | 0.035 | 0.141 | 0.0 | 0.0 | 0.02 | RandomLookAroundGoal 20%, RandomStrollGoal 2% |
| alexsmobs:terrapin | 25.0 | 0.702 | 0.03 | 1.3 | 0.0 | 0.042 | PanicGoal 42%, RandomStrollGoal 29%, RandomLookAroundGoal 6% |
| alexsmobs:tiger | 25.3 | 0.16 | 0.132 | 1.7 | 0.024 | 0.049 | RandomLookAroundGoal 20%, AnimalAIWanderRanged 14% |
| alexsmobs:toucan | 157.3 | 0.788 | 0.167 | 3.6 | 0.013 | 0.145 | AIWanderIdle 57%, PanicGoal 22%, LookAtPlayerGoal 21% |
| alexsmobs:triops | 6.0 | 0.035 | 0.141 | 0.0 | 0.0 | 0.02 | TryFindWaterGoal 97%, PanicGoal 25%, AnimalAISwimBottom 21% |
| alexsmobs:tusklin | 33.5 | 0.415 | 0.067 | 1.7 | 0.0 | 0.011 | AnimalAIWanderRanged 41%, RandomLookAroundGoal 16% |
| alexsmobs:underminer | 58.3 | 0.55 | 0.088 | 1.6 | 0.017 | 0.055 | MonsterAIWalkThroughHallsOfStructure 34%, RandomLookAroundGoal 11% |
| alexsmobs:void_worm | 465.0 | 0.999 | 0.389 | 1.0 | 0.233 | 0.345 | AIFlyIdle 100% |
| alexsmobs:warped_mosco | 124.7 | 0.63 | 0.165 | 2.4 | 0.059 | 0.087 | AIWalkIdle 55%, RandomLookAroundGoal 9% |
| alexsmobs:warped_toad | 42.1 | 0.348 | 0.101 | 5.4 | 0.0 | 0.042 | AnimalAIWanderRanged 27%, RandomLookAroundGoal 14%,  0% |

## chase

| mob | walked_per_minute | moving_share | speed_moving | turn_per_tick_moving | ticks_to_reach_target | main goals |
|---|---|---|---|---|---|---|
| alexsmobs:alligator_snapping_turtle | 80.7 | 0.737 | 0.091 | 0.7 | [None] | BottomFeederAIWander 62%, RandomLookAroundGoal 16%, MeleeAttackGoal 10% |
| alexsmobs:anaconda | 59.5 | 0.576 | 0.086 | 0.4 | [217] | AIMelee 100%, RandomLookAroundGoal 23%, AnimalAIWanderRanged 20% |
| alexsmobs:anteater | 0.0 | 0.0 | 0 | 0 | [None] | AIMelee 100% |
| alexsmobs:bald_eagle | 534.0 | 1.0 | 0.446 | 5.4 | [43] | AITackle 100%,  36% |
| alexsmobs:banana_slug | 23.0 | 0.89 | 0.022 | 0.0 | [None] | AnimalAIWanderRanged 89% |
| alexsmobs:bison | 56.9 | 0.075 | 0.631 | 26.9 | [None] | RandomLookAroundGoal 19%, AnimalAIWanderRanged 8% |
| alexsmobs:blobfish | 0.0 | 0.0 | 0 | 0 | [None] | TryFindWaterGoal 99%, AnimalAISwimBottom 34% |
| alexsmobs:blue_jay | 309.3 | 0.995 | 0.26 | 10.9 | [30] | BlueJayAIMelee 100%, LookAtPlayerGoal 33%, RandomLookAroundGoal 5% |
| alexsmobs:bone_serpent | 7.4 | 0.023 | 0.272 | 0.0 | [None] | RandomLookAroundGoal 24% |
| alexsmobs:bunfungus | 53.5 | 0.208 | 0.215 | 0.6 | [84] | BunfungusAIMelee 100% |
| alexsmobs:cachalot_whale | 0.0 | 0.0 | 0 | 0 | [None] | TryFindWaterGoal 100%, RandomLookAroundGoal 12% |
| alexsmobs:caiman | 64.3 | 0.464 | 0.116 | 1.0 | [148] | CaimanAIMelee 100% |
| alexsmobs:capuchin_monkey | 157.4 | 0.845 | 0.155 | 2.2 | [78] | CapuchinAIRangedAttack 72%, CapuchinAIMelee 20% |
| alexsmobs:catfish | 0.0 | 0.0 | 0 | 0 | [None] | TryFindWaterGoal 98%, AnimalAISwimBottom 28% |
| alexsmobs:centipede_head | 108.3 | 0.712 | 0.127 | 11.4 | [106] | MeleeAttackGoal 42%, RandomStrollGoal 15%, RandomLookAroundGoal 3% |
| alexsmobs:cockroach | 11.5 | 0.05 | 0.192 | 11.7 | [None] | RandomLookAroundGoal 22%, RandomStrollGoal 4% |
| alexsmobs:comb_jelly | 0.0 | 0.0 | 0 | 0 | [None] |  |
| alexsmobs:cosmaw | 72.1 | 0.273 | 0.22 | 0.0 | [41] | AIAttack 100% |
| alexsmobs:cosmic_cod | 210.1 | 1.0 | 0.176 | 13.1 | [None] | AISwimIdle 100% |
| alexsmobs:crimson_mosquito | 70.3 | 0.16 | 0.366 | 2.0 | [48] | RandomLookAroundGoal 19%, FlyTowardsTarget 16% |
| alexsmobs:crocodile | 171.5 | 0.892 | 0.161 | 2.2 | [166] | AnimalAIFindWater 62%, CrocodileAIMelee 38% |
| alexsmobs:crow | 211.0 | 0.995 | 0.177 | 5.4 | [56] | CrowAIMelee 100%, LookAtPlayerGoal 29%, RandomLookAroundGoal 18% |
| alexsmobs:devils_hole_pupfish | 74.1 | 0.977 | 0.063 | 6.6 | [None] | TryFindWaterGoal 14% |
| alexsmobs:dropbear | 55.1 | 0.258 | 0.178 | 1.9 | [99] | AIDropMelee 100% |
| alexsmobs:elephant | 68.9 | 0.885 | 0.065 | 3.1 | [None] | AIWalkIdle 89% |
| alexsmobs:emu | 73.4 | 0.381 | 0.16 | 2.5 | [142] |  95% |
| alexsmobs:endergrade | 0.4 | 0.0 | 0 | 0 | [None] | RandomFlyGoal 100% |
| alexsmobs:enderiophage | 60.3 | 0.699 | 0.072 | 0.3 | [254] | FlyTowardsTarget 70% |
| alexsmobs:farseer | 0.0 | 0.0 | 0 | 0 | [None] |  |
| alexsmobs:flutter | 120.3 | 0.975 | 0.103 | 28.9 | [185] | FlyAwayFromTarget 100% |
| alexsmobs:fly | 147.1 | 0.995 | 0.124 | 2.0 | [None] | WanderGoal 94% |
| alexsmobs:flying_fish | 21.4 | 0.323 | 0.055 | 0.0 | [None] | TryFindWaterGoal 74% |
| alexsmobs:frilled_shark | 0.0 | 0.0 | 0 | 0 | [None] | AIMelee 100%, TryFindWaterGoal 99% |
| alexsmobs:froststalker | 317.1 | 1.0 | 0.265 | 24.8 | [172] | FroststalkerAIMelee 100% |
| alexsmobs:gazelle | 48.3 | 0.313 | 0.129 | 3.2 | [None] | AnimalAIWanderRanged 31%, RandomLookAroundGoal 7% |
| alexsmobs:gelada_monkey | 63.9 | 0.105 | 0.507 | 6.6 | [43] |  94%, RandomStrollGoal 2% |
| alexsmobs:giant_squid | 0.0 | 0.0 | 0 | 0 | [None] | TryFindWaterGoal 99%, RandomLookAroundGoal 14% |
| alexsmobs:gorilla | 0.0 | 0.0 | 0 | 0 | [None] | RandomLookAroundGoal 13% |
| alexsmobs:grizzly_bear | 66.1 | 0.193 | 0.286 | 3.5 | [72] | MeleeAttackGoal 95% |
| alexsmobs:guster | 55.7 | 0.378 | 0.122 | 1.1 | [133] | MeleeGoal 100%, AnimalAIWanderRanged 34%, RandomLookAroundGoal 14% |
| alexsmobs:hammerhead_shark | 0.0 | 0.0 | 0 | 0 | [None] | CirclePreyGoal 100%, TryFindWaterGoal 99% |
| alexsmobs:hummingbird | 0.0 | 0.0 | 0 | 0 | [None] | HummingbirdAIWander 7% |
| alexsmobs:jerboa | 94.9 | 0.519 | 0.153 | 4.7 | [None] | AnimalAIWanderRanged 48%, RandomLookAroundGoal 7% |
| alexsmobs:kangaroo | 147.5 | 0.835 | 0.147 | 0.2 | [216] | KangarooAIMelee 30%, AnimalAIWanderRanged 16%, RandomLookAroundGoal 2% |
| alexsmobs:komodo_dragon | 116.8 | 0.504 | 0.193 | 12.0 | [60] | MeleeAttackGoal 41%, RandomStrollGoal 1% |
| alexsmobs:laviathan | 0.0 | 0.0 | 0 | 0 | [None] | RandomLookAroundGoal 39% |
| alexsmobs:leafcutter_ant | 107.6 | 0.707 | 0.127 | 7.0 | [None] | AnimalAIWanderRanged 70% |
| alexsmobs:lobster | 33.2 | 0.579 | 0.048 | 0.6 | [None] | BottomFeederAIWander 58%, RandomLookAroundGoal 28% |
| alexsmobs:maned_wolf | 0.0 | 0.0 | 0 | 0 | [None] | RandomLookAroundGoal 44% |
| alexsmobs:mantis_shrimp | 94.0 | 0.484 | 0.161 | 1.2 | [86] | MeleeAttackGoal 35%, RandomLookAroundGoal 5% |
| alexsmobs:mimic_octopus | 0.0 | 0.0 | 0 | 0 | [None] | RandomLookAroundGoal 6% |
| alexsmobs:mimicube | 117.3 | 0.524 | 0.187 | 6.6 | [325] | MeleeAttackGoal 57%, RandomLookAroundGoal 12%, AnimalAIWanderRanged 2% |
| alexsmobs:moose | 65.0 | 0.363 | 0.149 | 1.5 | [178] | MeleeAttackGoal 94% |
| alexsmobs:mudskipper | 101.8 | 0.81 | 0.104 | 0.4 | [None] | MudskipperAIAttack 100% |
| alexsmobs:mungus | 50.4 | 0.343 | 0.123 | 5.3 | [None] | AnimalAIWanderRanged 33%, RandomLookAroundGoal 10% |
| alexsmobs:murmur | 50.2 | 0.516 | 0.081 | 2.7 | [None] | AnimalAIWanderRanged 51% |
| alexsmobs:murmur_head | 6.6 | 0.05 | 0.11 | 0.2 | [None] | AttackGoal 100% |
| alexsmobs:orca | 124.0 | 0.985 | 0.105 | 7.7 | [None] | RandomLookAroundGoal 49%, RandomSwimmingGoal 10% |
| alexsmobs:platypus | 27.7 | 0.278 | 0.083 | 2.9 | [None] | RandomStrollGoal 29%, RandomLookAroundGoal 15% |
| alexsmobs:potoo | 127.5 | 0.955 | 0.111 | 30.3 | [42] | AIMelee 100% |
| alexsmobs:raccoon | 70.4 | 0.594 | 0.097 | 0.1 | [126] | MeleeAttackGoal 91%, LeapAtTargetGoal 4% |
| alexsmobs:rain_frog | 52.1 | 0.529 | 0.082 | 2.2 | [None] | AnimalAIWanderRanged 52% |
| alexsmobs:rattlesnake | 0.0 | 0.0 | 0 | 0 | [None] | MeleeAttackGoal 95% |
| alexsmobs:rhinoceros | 104.9 | 0.674 | 0.13 | 5.7 | [None] | AnimalAIWanderRanged 67%, RandomLookAroundGoal 7% |
| alexsmobs:roadrunner | 141.4 | 0.549 | 0.215 | 8.4 | [69] | MeleeAttackGoal 44%, AnimalAIWanderRanged 6% |
| alexsmobs:rocky_roller | 282.6 | 0.689 | 0.343 | 1.4 | [70] | AIMelee 32%, RandomLookAroundGoal 15%, WaterAvoidingRandomStrollGoal 8% |
| alexsmobs:sea_bear | 113.0 | 0.997 | 0.095 | 6.4 | [None] |  |
| alexsmobs:seagull | 0.0 | 0.0 | 0 | 0 | [None] | RandomLookAroundGoal 13% |
| alexsmobs:seal | 54.3 | 0.667 | 0.068 | 0.3 | [291] | MeleeAttackGoal 100% |
| alexsmobs:shoebill | 55.9 | 0.396 | 0.118 | 0.9 | [183] | MeleeAttackGoal 95% |
| alexsmobs:skelewag | 97.9 | 0.995 | 0.082 | 12.3 | [390] | AttackGoal 100%, TryFindWaterGoal 51% |
| alexsmobs:skreecher | 57.5 | 0.564 | 0.085 | 0.4 | [205] | FollowTargetGoal 100% |
| alexsmobs:skunk | 24.7 | 0.163 | 0.127 | 4.1 | [None] | RandomStrollGoal 16% |
| alexsmobs:snow_leopard | 146.2 | 0.935 | 0.131 | 2.2 | [133] | SnowLeopardAIMelee 100% |
| alexsmobs:soul_vulture | 369.5 | 0.995 | 0.31 | 12.6 | [24] | AICirclePerch 84%, AITackleMelee 16% |
| alexsmobs:spectre | 298.8 | 0.955 | 0.261 | 0.5 | [None] | FlyGoal 100% |
| alexsmobs:straddler | 183.4 | 0.992 | 0.154 | 1.0 | [None] | StraddlerAIShoot 100% |
| alexsmobs:stradpole | 117.2 | 0.997 | 0.098 | 8.6 | [None] | RandomLookAroundGoal 20% |
| alexsmobs:sugar_glider | 67.8 | 0.456 | 0.124 | 5.6 | [None] | AnimalAIWanderRanged 42%, RandomLookAroundGoal 5% |
| alexsmobs:sunbird | 157.7 | 1.0 | 0.132 | 0.6 | [None] | RandomFlyGoal 100% |
| alexsmobs:tarantula_hawk | 396.0 | 0.965 | 0.343 | 4.0 | [50] | AIMelee 100%, RandomLookAroundGoal 25% |
| alexsmobs:tasmanian_devil | 74.6 | 0.293 | 0.211 | 4.7 | [61] | MeleeAttackGoal 95% |
| alexsmobs:terrapin | 16.7 | 0.649 | 0.022 | 0.3 | [None] | RandomStrollGoal 65% |
| alexsmobs:tiger | 71.7 | 0.208 | 0.287 | 2.2 | [38] | AIMelee 100% |
| alexsmobs:toucan | 0.0 | 0.0 | 0 | 0 | [None] | RandomLookAroundGoal 22% |
| alexsmobs:triops | 0.0 | 0.0 | 0 | 0 | [None] | TryFindWaterGoal 99%, AnimalAISwimBottom 29% |
| alexsmobs:tusklin | 56.6 | 0.168 | 0.281 | 0.0 | [60] | AnimalAIMeleeNearby 100% |
| alexsmobs:underminer | 82.7 | 0.762 | 0.089 | 0.6 | [67] | MeleeAttackGoal 100% |
| alexsmobs:void_worm | 371.1 | 0.99 | 0.313 | 1.7 | [315] | AIAttack 100% |
| alexsmobs:warped_mosco | 70.6 | 0.133 | 0.443 | 4.0 | [57] | AttackGoal 100%, RandomLookAroundGoal 23% |
| alexsmobs:warped_toad | 58.2 | 0.303 | 0.16 | 0.3 | [106] | TongueAttack 100% |

## swim

| mob | walked_per_minute | moving_share | speed_moving | turn_per_tick_moving | in_water_share | grounded_share | mean_height | main goals |
|---|---|---|---|---|---|---|---|---|
| alexsmobs:alligator_snapping_turtle | 0.0 | 0.0 | 0 | 0 | 1.0 | 0.98 | 0.03 | RandomLookAroundGoal 28% |
| alexsmobs:anaconda | 83.9 | 0.971 | 0.072 | 2.7 | 0.998 | 0.056 | 1.37 | AnimalAIWanderRanged 44%, AnimalAILeaveWater 30%, SemiAquaticAIRandomSwimming 20% |
| alexsmobs:anteater | 8.8 | 0.3 | 0.024 | 0.3 | 0.963 | 0.0 | 5.5 | FloatGoal 31%, AnimalAIWanderRanged 31%, RandomLookAroundGoal 20% |
| alexsmobs:bald_eagle | 399.8 | 0.869 | 0.384 | 3.0 | 0.021 | 0.15 | 8.68 | AIWanderIdle 86%,  6% |
| alexsmobs:banana_slug | 1.6 | 0.0 | 0 | 0 | 0.783 | 0.0 | 5.51 | FloatGoal 77%, AnimalAIWanderRanged 23%, RandomLookAroundGoal 19% |
| alexsmobs:bison | 18.0 | 0.613 | 0.024 | 0.4 | 0.968 | 0.0 | 5.5 | AnimalAIWanderRanged 63%, FloatGoal 27%, RandomLookAroundGoal 10% |
| alexsmobs:blobfish | 103.4 | 0.991 | 0.087 | 1.8 | 1.0 | 0.0 | 4.69 | AnimalAISwimBottom 95% |
| alexsmobs:blue_jay | 218.0 | 0.758 | 0.24 | 5.5 | 0.076 | 0.187 | 9.49 | AIFlyIdle 74%, RandomLookAroundGoal 5%, LookAtPlayerGoal 4% |
| alexsmobs:bone_serpent | 178.8 | 0.907 | 0.164 | 2.6 | 0.994 | 0.001 | 2.58 | LavaAndWaterAIRandomSwimming 60%, RandomLookAroundGoal 5%, BoneSerpentAIJump 1% |
| alexsmobs:bunfungus | 49.6 | 0.579 | 0.071 | 0.7 | 0.927 | 0.0 | 5.5 |  54%, FloatGoal 33% |
| alexsmobs:cachalot_whale | 72.6 | 0.372 | 0.162 | 2.3 | 1.0 | 0.002 | 1.12 |  26%, RandomLookAroundGoal 14% |
| alexsmobs:caiman | 59.1 | 0.778 | 0.063 | 1.8 | 1.0 | 0.0 | 3.08 | SemiAquaticAIRandomSwimming 49%, RandomStrollGoal 20%, CaimanAIBellow 17% |
| alexsmobs:capuchin_monkey | 3.2 | 0.068 | 0.038 | 0.4 | 0.937 | 0.0 | 5.49 | FloatGoal 32%, RandomLookAroundGoal 20%, RandomStrollGoal 9% |
| alexsmobs:catfish | 97.3 | 0.987 | 0.082 | 2.5 | 1.0 | 0.001 | 4.45 | AnimalAISwimBottom 94% |
| alexsmobs:centipede_head | 16.6 | 0.265 | 0.05 | 3.2 | 0.897 | 0.0 | 5.48 | RandomStrollGoal 45%, FloatGoal 34%, RandomLookAroundGoal 12% |
| alexsmobs:cockroach | 6.8 | 0.151 | 0.037 | 0.7 | 0.833 | 0.0 | 5.5 | FloatGoal 78%, RandomLookAroundGoal 18%, RandomStrollGoal 15% |
| alexsmobs:comb_jelly | 30.1 | 0.808 | 0.031 | 0.8 | 1.0 | 0.0 | 2.84 |  |
| alexsmobs:cosmaw | 274.4 | 0.954 | 0.24 | 2.6 | 0.01 | 0.0 | 123.05 | RandomFlyGoal 85%, FloatGoal 1%, RandomLookAroundGoal 1% |
| alexsmobs:cosmic_cod | 247.0 | 0.997 | 0.206 | 10.7 | 0.004 | 0.0 | 11.29 | AISwimIdle 100%, CosmicCodAIFollowLeader 0% |
| alexsmobs:crimson_mosquito | 170.7 | 0.884 | 0.161 | 7.6 | 0.128 | 0.002 | 51.03 | RandomFlyGoal 89%, RandomLookAroundGoal 2% |
| alexsmobs:crocodile | 91.1 | 0.944 | 0.08 | 2.1 | 0.997 | 0.006 | 2.41 | CrocodileAIRandomSwimming 86%, RandomLookAroundGoal 2% |
| alexsmobs:crow | 138.0 | 0.533 | 0.216 | 2.1 | 0.082 | 0.524 | 2.41 | AIWalkIdle 52%, RandomLookAroundGoal 10%, FloatGoal 9% |
| alexsmobs:devils_hole_pupfish | 225.4 | 0.941 | 0.2 | 5.7 | 1.0 | 0.003 | 0.87 | ChaseGoal 84%, AnimalAIRandomSwimming 8% |
| alexsmobs:dropbear | 5.2 | 0.137 | 0.031 | 6.8 | 0.428 | 0.0 | 6.5 | FloatGoal 31%, LookAtPlayerGoal 26%, RandomLookAroundGoal 18% |
| alexsmobs:elephant | 11.3 | 0.426 | 0.017 | 0.1 | 0.968 | 0.0 | 5.51 | ElephantAIFollowCaravan 50%, AIWalkIdle 48%, FloatGoal 28% |
| alexsmobs:emu | 5.6 | 0.14 | 0.033 | 0.9 | 0.961 | 0.0 | 5.5 | FloatGoal 31%, RandomLookAroundGoal 19%, AnimalAIWanderRanged 14% |
| alexsmobs:endergrade | 16.8 | 0.387 | 0.035 | 0.8 | 0.1 | 0.0 | 85.85 | RandomFlyGoal 100% |
| alexsmobs:enderiophage | 77.8 | 0.534 | 0.121 | 1.6 | 0.031 | 0.817 | 1.41 | AIWalkIdle 54%, FloatGoal 1% |
| alexsmobs:farseer | 0.0 | 0.0 | 0 | 0 | 1.0 | 0.0 | 3.0 |  |
| alexsmobs:flutter | 3.2 | 0.075 | 0.032 | 0.1 | 0.887 | 0.0 | 5.57 | AIWalkIdle 98%, FloatGoal 25% |
| alexsmobs:fly | 141.1 | 0.984 | 0.12 | 3.0 | 0.027 | 0.029 | 2.81 | WanderGoal 92%, FloatGoal 3% |
| alexsmobs:flying_fish | 155.6 | 0.888 | 0.146 | 2.7 | 0.803 | 0.045 | 4.47 | AnimalAIRandomSwimming 38%, GlideGoal 34%, TryFindWaterGoal 4% |
| alexsmobs:frilled_shark | 43.3 | 0.996 | 0.036 | 1.0 | 1.0 | 0.0 | 4.52 | AnimalAISwimBottom 98%, RandomSwimmingGoal 1%, RandomLookAroundGoal 0% |
| alexsmobs:froststalker | 30.9 | 0.344 | 0.074 | 9.6 | 0.035 | 0.892 | 6.12 | FroststalkerAIFollowLeader 62%, LookAtPlayerGoal 32%, RandomLookAroundGoal 20% |
| alexsmobs:gazelle | 8.0 | 0.251 | 0.025 | 0.7 | 0.968 | 0.0 | 5.51 | AnimalAIWanderRanged 34%, FloatGoal 28%, RandomLookAroundGoal 12% |
| alexsmobs:gelada_monkey | 7.5 | 0.269 | 0.023 | 2.6 | 0.966 | 0.0 | 5.5 | GeladaAIGroom 44%, FloatGoal 29%, RandomLookAroundGoal 14% |
| alexsmobs:giant_squid | 115.1 | 0.991 | 0.097 | 3.3 | 1.0 | 0.004 | 3.05 | RandomLookAroundGoal 15%, AIDeepwaterSwimming 4% |
| alexsmobs:gorilla | 11.5 | 0.392 | 0.024 | 0.0 | 0.879 | 0.0 | 5.38 | AIWalkIdle 42%, GorillaAIFollowCaravan 42%, FloatGoal 40% |
| alexsmobs:grizzly_bear | 3.1 | 0.043 | 0.056 | 1.2 | 0.956 | 0.0 | 5.5 | FloatGoal 33%, RandomLookAroundGoal 21%, RandomStrollGoal 7% |
| alexsmobs:guster | 0.1 | 0.0 | 0 | 0 | 1.0 | 0.0 | 2.1 | AnimalAIWanderRanged 25%, RandomLookAroundGoal 2% |
| alexsmobs:hammerhead_shark | 141.0 | 0.986 | 0.119 | 2.4 | 0.999 | 0.0 | 2.49 | RandomSwimmingGoal 93%, RandomLookAroundGoal 1% |
| alexsmobs:hummingbird | 0.0 | 0.0 | 0 | 0 | 0.018 | 0.0 | 12.2 | HummingbirdAIWander 5%, FloatGoal 2% |
| alexsmobs:jerboa | 60.9 | 0.307 | 0.165 | 0.0 | 0.804 | 0.0 | 5.38 | FloatGoal 52%, AnimalAIWanderRanged 22%, RandomLookAroundGoal 15% |
| alexsmobs:kangaroo | 3.8 | 0.044 | 0.071 | 1.6 | 0.732 | 0.0 | 5.6 | FloatGoal 39%, RandomLookAroundGoal 23%, AnimalAIWanderRanged 4% |
| alexsmobs:komodo_dragon | 50.6 | 0.824 | 0.05 | 2.3 | 0.948 | 0.0 | 5.48 | KomodoDragonAIJostle 88%, FloatGoal 34%, RandomStrollGoal 4% |
| alexsmobs:laviathan | 166.8 | 0.884 | 0.157 | 1.8 | 1.0 | 0.754 | 0.57 |  62%, RandomLookAroundGoal 5% |
| alexsmobs:leafcutter_ant | 19.0 | 0.513 | 0.027 | 0.4 | 0.575 | 0.007 | 5.75 | AnimalAIWanderRanged 90%, FloatGoal 14%, RandomLookAroundGoal 1% |
| alexsmobs:lobster | 0.0 | 0.0 | 0 | 0 | 1.0 | 0.98 | 0.03 | RandomLookAroundGoal 24% |
| alexsmobs:maned_wolf | 10.1 | 0.289 | 0.029 | 1.3 | 0.957 | 0.0 | 5.49 | FloatGoal 32%, RandomStrollGoal 30%, RandomLookAroundGoal 16% |
| alexsmobs:mantis_shrimp | 76.2 | 0.655 | 0.096 | 3.4 | 1.0 | 0.0 | 2.72 | SemiAquaticAIRandomSwimming 49%, RandomLookAroundGoal 10% |
| alexsmobs:mimic_octopus | 46.7 | 0.471 | 0.082 | 3.0 | 1.0 | 0.278 | 0.48 | AISwim 39%, RandomLookAroundGoal 12% |
| alexsmobs:mimicube | 0.2 | 0.0 | 0.013 | 9.8 | 0.693 | 0.0 | 5.64 | RandomLookAroundGoal 24%, AnimalAIWanderRanged 1% |
| alexsmobs:moose | 54.4 | 0.796 | 0.056 | 1.0 | 0.961 | 0.0 | 5.49 | MooseAIJostle 89%, FloatGoal 30%, RandomLookAroundGoal 2% |
| alexsmobs:mudskipper | 56.5 | 0.554 | 0.085 | 2.4 | 1.0 | 0.0 | 2.25 | RandomStrollGoal 26%, SemiAquaticAIRandomSwimming 20%, RandomLookAroundGoal 12% |
| alexsmobs:mungus | 15.8 | 0.521 | 0.024 | 0.6 | 0.921 | 0.0 | 5.46 | AnimalAIWanderRanged 58%, FloatGoal 35%, LookAtPlayerGoal 29% |
| alexsmobs:murmur | 10.0 | 0.229 | 0.03 | 1.6 | 0.963 | 0.0 | 5.51 | AnimalAILeaveWater 43%, FloatGoal 30%, AnimalAIWanderRanged 11% |
| alexsmobs:murmur_head | 0.0 | 0.0 | 0 | 0 | 1.0 | 0.0 | 3.0 | RandomLookAroundGoal 25% |
| alexsmobs:orca | 179.5 | 0.96 | 0.156 | 2.6 | 1.0 | 0.003 | 0.69 | RandomSwimmingGoal 79%, RandomLookAroundGoal 5% |
| alexsmobs:platypus | 80.2 | 0.869 | 0.077 | 3.3 | 1.0 | 0.0 | 2.06 | SemiAquaticAIRandomSwimming 60%, RandomStrollGoal 19%, RandomLookAroundGoal 3% |
| alexsmobs:potoo | 162.6 | 0.699 | 0.194 | 4.5 | 0.043 | 0.167 | 8.82 | AIFlyIdle 80%, FloatGoal 3% |
| alexsmobs:raccoon | 13.3 | 0.155 | 0.071 | 2.2 | 0.968 | 0.0 | 5.5 | FloatGoal 28%, RandomLookAroundGoal 25%, AnimalAIWanderRanged 10% |
| alexsmobs:rain_frog | 84.4 | 0.484 | 0.145 | 4.7 | 0.844 | 0.0 | 5.12 | FloatGoal 64%, AnimalAIWanderRanged 45%, RandomLookAroundGoal 10% |
| alexsmobs:rattlesnake | 11.1 | 0.311 | 0.029 | 0.7 | 0.834 | 0.0 | 5.5 | FloatGoal 78%, AnimalAIWanderRanged 31%, RandomLookAroundGoal 18% |
| alexsmobs:rhinoceros | 13.3 | 0.454 | 0.024 | 0.3 | 0.967 | 0.0 | 5.5 | AnimalAIWanderRanged 46%, FloatGoal 28%, RandomLookAroundGoal 14% |
| alexsmobs:roadrunner | 19.6 | 0.374 | 0.043 | 0.5 | 0.824 | 0.0 | 5.67 | AnimalAIWanderRanged 36%, FloatGoal 17%, RandomLookAroundGoal 12% |
| alexsmobs:rocky_roller | 12.3 | 0.495 | 0.021 | 0.1 | 0.847 | 0.005 | 5.45 | WaterAvoidingRandomStrollGoal 82%, FloatGoal 36%, RandomLookAroundGoal 4% |
| alexsmobs:sea_bear | 125.1 | 0.862 | 0.121 | 3.1 | 0.997 | 0.003 | 4.52 |  90% |
| alexsmobs:seagull | 234.6 | 0.978 | 0.2 | 5.5 | 0.008 | 0.0 | 15.38 | AIWanderIdle 98%, LookAtPlayerGoal 7%, FloatGoal 1% |
| alexsmobs:seal | 119.0 | 0.99 | 0.1 | 2.5 | 1.0 | 0.001 | 1.87 | RandomSwimmingGoal 98% |
| alexsmobs:shoebill | 0.0 | 0.0 | 0 | 0 | 0.958 | 0.0 | 5.41 | RandomLookAroundGoal 22%, AnimalAIWadeSwimming 5% |
| alexsmobs:skelewag | 103.6 | 0.657 | 0.131 | 4.8 | 0.988 | 0.001 | 3.66 | AnimalAIRandomSwimming 37% |
| alexsmobs:skreecher | 2.1 | 0.064 | 0.028 | 0.6 | 0.35 | 0.0 | 6.69 | FloatGoal 33%, RandomLookAroundGoal 28%, LookAtPlayerGoal 22% |
| alexsmobs:skunk | 2.1 | 0.059 | 0.023 | 0.9 | 0.969 | 0.0 | 5.5 | FloatGoal 28%, RandomLookAroundGoal 23%, RandomStrollGoal 14% |
| alexsmobs:snow_leopard | 11.8 | 0.256 | 0.038 | 1.0 | 0.883 | 0.0 | 5.44 | FloatGoal 37%, RandomStrollGoal 30%, RandomLookAroundGoal 13% |
| alexsmobs:soul_vulture | 357.9 | 0.994 | 0.3 | 2.0 | 0.029 | 0.0 | 57.58 | AIFlyRandom 100% |
| alexsmobs:spectre | 157.8 | 0.461 | 0.285 | 0.3 | 0.013 | 0.0 | 124.96 | FlyGoal 100% |
| alexsmobs:straddler | 1.7 | 0.008 | 0.186 | 4.2 | 1.0 | 0.943 | 0.1 | RandomLookAroundGoal 11%, RandomStrollGoal 0% |
| alexsmobs:stradpole | 3.9 | 0.134 | 0.019 | 0.2 | 1.0 | 0.95 | 0.02 | RandomLookAroundGoal 18%, StradpoleAISwim 5% |
| alexsmobs:sugar_glider | 0.1 | 0.001 | 0.013 | 19.8 | 0.49 | 0.0 | 5.8 | FloatGoal 59%, RandomLookAroundGoal 23%, AnimalAIWanderRanged 1% |
| alexsmobs:sunbird | 200.4 | 0.925 | 0.181 | 0.3 | 0.02 | 0.0 | 250.86 | RandomFlyGoal 100% |
| alexsmobs:tarantula_hawk | 446.6 | 0.766 | 0.486 | 2.7 | 0.021 | 0.172 | 4.55 | AIWalkIdle 79%, RandomLookAroundGoal 3%, FloatGoal 2% |
| alexsmobs:tasmanian_devil | 0.0 | 0.001 | 0.014 | 0.0 | 0.968 | 0.0 | 5.5 | FloatGoal 29%, RandomLookAroundGoal 22%, RandomStrollGoal 0% |
| alexsmobs:terrapin | 101.6 | 0.898 | 0.094 | 2.8 | 1.0 | 0.107 | 1.47 | SemiAquaticAIRandomSwimming 33%, AnimalAILeaveWater 31%, RandomStrollGoal 17% |
| alexsmobs:tiger | 42.8 | 0.428 | 0.082 | 0.8 | 0.924 | 0.0 | 5.46 | FloatGoal 34%, AnimalAIWanderRanged 20%, RandomLookAroundGoal 18% |
| alexsmobs:toucan | 234.8 | 0.931 | 0.21 | 2.8 | 0.025 | 0.0 | 14.44 | AIWanderIdle 93%, FloatGoal 3%, RandomLookAroundGoal 1% |
| alexsmobs:triops | 99.1 | 0.989 | 0.083 | 2.0 | 1.0 | 0.0 | 4.51 | AnimalAISwimBottom 94% |
| alexsmobs:tusklin | 9.3 | 0.401 | 0.017 | 3.4 | 0.957 | 0.0 | 5.49 | AnimalAIWanderRanged 58%, FloatGoal 34%, RandomLookAroundGoal 11% |
| alexsmobs:underminer | 0.0 | 0.0 | 0 | 0 | 1.0 | 0.0 | 0.17 | FloatGoal 100%, MonsterAIWalkThroughHallsOfStructure 60%, RandomLookAroundGoal 20% |
| alexsmobs:void_worm | 318.9 | 0.654 | 0.407 | 1.0 | 0.017 | 0.0 | 21.53 | AIFlyIdle 99%, AIEnterPortal 1% |
| alexsmobs:warped_mosco | 126.8 | 0.089 | 1.19 | 0.8 | 0.025 | 0.0 | 9.08 | AttackGoal 93%, AIWalkIdle 3%, RandomLookAroundGoal 3% |
| alexsmobs:warped_toad | 80.1 | 0.907 | 0.073 | 1.6 | 0.995 | 0.004 | 0.98 | WarpedToadAIRandomSwimming 67%, AnimalAILeaveWater 13%, AnimalAIWanderRanged 2% |
