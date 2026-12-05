# Building

`./gradlew build`. Gradle runs its daemon on Java 25 (`gradle/gradle-daemon-jvm.properties`) and finds or
downloads one by itself, whatever your default Java is. The mod compiles to Java 8 bytecode.

The version comes from the latest git tag. A build that another mod's dev setup should pick up under a fixed name,
as Mob Rewind's can, sets it explicitly: `VERSION=0.1.0 ./gradlew build` gives `build/libs/behavioral-0.1.0-dev.jar`.

Releases are git tags, published to GitHub, the Angelic Maven and 67minecraft. Other mods depend on
`industries.angelic.behavioral:Behavioral:<version>:dev`.
