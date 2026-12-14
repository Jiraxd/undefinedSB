# undefinedSB

A lightweight client-side Hypixel SkyBlock Fabric mod template for **Minecraft 26.2** and **Minecraft 26.3**.

## What's included

- **SkyBlock tracker** (`SkyBlockTracker`) — checks that you are on Hypixel, then reads the scoreboard sidebar to detect SkyBlock and your current location.
- **HUD** (`HudRenderer`) — shows the undefinedSB title and your current SkyBlock location while you are in SkyBlock.
- **OneConfig config** (`UndefinedSBConfig`) — `Enable HUD`, `HUD X Offset` and `HUD Y Offset` are managed and saved through [OneConfig](https://polyfrost.org/projects/oneconfig). The config appears under the **Hypixel** category in OneConfig's settings screen.
- **Keybind** — `K` toggles the HUD.
- **Client commands** — `/undefinedsb` (or `/undefinedsb status`) prints the current state, `/undefinedsb toggle` toggles the HUD.
- **Multi-version Gradle build** — one shared codebase compiled into a separate jar for each Minecraft version.

## Requirements

To run a built jar:

- Minecraft **26.2** or **26.3** with **Fabric Loader 0.20.1+** and **Java 25**
- **Fabric API**
- **OneConfig 1.11.3+** for Fabric (install the build for your Minecraft version)
- OneConfig's own requirements: **Fabric Language Kotlin** and **PolyCompose**

To build:

- Java 25 (the Gradle wrapper auto-provisions it via Foojay if it is missing)

## Building

```bash
./gradlew build
```

This builds both versions:

- `versions/26.2/build/libs/undefinedsb-1.0.0+26.2.jar`
- `versions/26.3/build/libs/undefinedsb-1.0.0+26.3.jar`

Build a single version with `./gradlew :mc26_2:build` or `./gradlew :mc26_3:build`.

> Agent note: do not launch or manually test the game. See [AGENTS.md](AGENTS.md) for the testing policy.

## Project layout

```
src/main/java/dev/undefinedsb/
  UndefinedSB.java                 common mod entrypoint, mod id and logger
  config/UndefinedSBConfig.java    OneConfig config definition
src/client/java/dev/undefinedsb/
  client/UndefinedSBClient.java    client entrypoint, keybind and tick handling
  client/command/                 client-side /undefinedsb command
  client/hud/HudRenderer.java     HUD element rendering
  skyblock/SkyBlockTracker.java   Hypixel and SkyBlock sidebar detection
src/main/resources/                fabric.mod.json, mixin configs, icon, translations
src/client/resources/              client mixin config
versions/26.2/gradle.properties    Minecraft 26.2 + Fabric API versions
versions/26.3/gradle.properties    Minecraft 26.3 + Fabric API versions
build.gradle                       shared multi-version build configuration
settings.gradle                    version subprojects
```

## Config and commands

`UndefinedSBConfig` is a OneConfig `Config` backed by `undefinedsb.json`. The `K` keybind and `/undefinedsb toggle` update `hudEnabled` and call `config.save()`, so toggles made outside OneConfig's UI are persisted too. Open OneConfig's settings screen (Right Shift by default) to edit all three options.

| Command | Description |
| --- | --- |
| `/undefinedsb` | Show HUD, Hypixel, SkyBlock and location status |
| `/undefinedsb status` | Same as above |
| `/undefinedsb toggle` | Toggle the HUD on or off |

## Adding another Minecraft version

1. Create `versions/<version>/gradle.properties`:

   ```properties
   minecraft_version=<version>
   fabric_api_version=<fabric-api-version>+<version>
   ```

2. Add the version to `settings.gradle`:

   ```groovy
   include 'mc26_4'
   project(':mc26_4').projectDir = file('versions/26.4')
   ```

3. Update `oneconfig_version` in `gradle.properties` if the new version needs a different OneConfig release, then run `./gradlew build`.

All versions share the sources under `src/`. If a future version needs different code, configure an extra source directory for that subproject in `build.gradle`.

## Notes

- This is a client-side mod (`"environment": "client"`).
- OneConfig is a required dependency; it is not bundled into the jar.
- Not affiliated with Hypixel, Polyfrost or Mojang.
