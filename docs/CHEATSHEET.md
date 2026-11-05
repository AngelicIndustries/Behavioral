Behavioral inspection cheat sheet

Spawning

Spawn test cows around you (at most 32):
/behavioral spawn 3

Traits (per cow, saved with it)

Show the nearest or watched cow's activities as clickable chips:
/behavioral traits
Toggle an activity on the nearest or watched cow:
/behavioral toggle flee
Toggle it on a specific cow by id:
/behavioral toggle flee 14
The test cow's activities are leaveLiquid (reflex), behave (the whole behaviour), headbutt, flee, graze, walk and gaze.

Banners

Turn banners above nearby mobs on or off:
/behavioral banners
Print one mob's banner as text, which also works from the server console:
/behavioral banners 14
Banner colours:
- Header status: green ok, red foreign <n>, dark red FAILED, dark grey NoAI.
- Reflexes: aqua.
- Activities: red for the highest rank, gold for the next, green below.
- State-machine states: purple.
- Turned-off activities: struck through in grey.

Live trace

Stream the nearest cow's full decision trace to the left of your HUD:
/behavioral watch
Stop:
/behavioral unwatch

Memory (applies to the watched cow)

Make it graze now:
/behavioral set hunger 1
Remove an entry. For hunger, the cow then starts again at 0.5:
/behavioral set hunger clear
The test cow's memory keys are hunger, grazes, threat, attacker, charging, wetTicks and disabledActivities.

Reports

List every brain-driven mob:
/behavioral report
Write the watched cow's last 200 ticks of trace to logs/behavioral/:
/behavioral dump
Same, for a specific cow by id:
/behavioral dump 14
