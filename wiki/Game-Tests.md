# Game tests

In-world tests in the spirit of Mojang's GameTest. A test is a `@GameTest` method that builds on an arena, spawns
mobs and scripted test players, and runs a sequence of steps: wait, act, wait until something holds. Test players
are real server players behind a connection that drops every packet, so mobs see, flee from and get hit by them
exactly as by a person. Parity tests run vanilla mobs and their ports side by side and compare them statistically.
See `testmob/TestCowGameTests` and `vanilla/ZombieGameTests` for examples.

* In game: `/behavioral test` lists the tests as clickable chips; `/behavioral test all`, a name or a group runs
  them in an arena 40 blocks east of spawn, so you can watch with banners on. A failed test writes its mobs'
  traces to `logs/behavioral/gametest/`.
* Headless: `./gradlew runServer -PgameTests` (or `-PgameTests=<names or groups, comma separated>`) runs them in a
  fresh flat world in `run/gametest` on port 25566, writes
  `run/gametest/gametest-results/TEST-behavioral-gametest.xml` and fails the build if a test fails. A group is the
  test class's name without `GameTests`, in lower case: `-PgameTests=zombie,village`.
* A test that fails is run again once; one that then passes is reported as flaky.
* Another mod's game tests run the same way and can use Behavioral's toolkit. Mob Rewind's run with
  `-PgameTests=mobrewind`; an empty filter there would also run Behavioral's own tests, which need its test
  entities.
