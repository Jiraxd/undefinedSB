# undefinedSB

A client-side Hypixel SkyBlock Fabric mod for **Minecraft 26.2** and **Minecraft 26.3**, built as a foundation for SkyBlock QoL features.

## What's included

- **SkyBlock tracker** (`SkyBlockTracker`) — checks that you are on Hypixel, then reads the scoreboard sidebar to detect SkyBlock and your current location.
- **HUD** (`HudRenderer`) — shows the undefinedSB title and your current SkyBlock location while you are in SkyBlock.
- **Rare drop animations** — code-drawn pixel-art scenes (fishing, mining, farming, foraging, combat, dungeon chest) that play for up to 3 seconds and show the drop name and value.
  - Value tiers: **250K+** corner card, **1M+** enlarged corner card with extra pull animation, **5M+** center-screen card.
  - Drop values are bundled in `assets/undefinedsb/drops.json` and refreshed on every startup from Hypixel Bazaar and Coflnet, with an offline cache.
- **Drop detection** — Hypixel rare-drop chat messages (`RARE DROP!`, `CRAZY RARE DROP!`, `PET DROP!`, `GOOD/GREAT CATCH!`, `RARE CROP!`, etc.), loot chest screens (dungeon/Kuudra/Croesus rewards), and `[Sacks]` notifications.
- **Unified config menu** — `/undefinedsb` opens the in-game settings menu with all mod options, status, price refresh, and a searchable, category-filterable drop toggle list. Drops worth showing are enabled by default; right-click a drop row to preview its animation.
- **Optional OneConfig integration** — if OneConfig is installed, all options and every drop toggle are also available in OneConfig and stay in sync with the built-in config. The mod works without OneConfig.
- **Config storage** — standalone JSON at `config/undefinedsb.json`; price cache at `config/undefinedsb-prices.json`.
- **Multi-version Gradle build** — one shared codebase compiled into a separate jar for each Minecraft version.

## Requirements

To run a built jar:

- Minecraft **26.2** or **26.3** with **Fabric Loader 0.20.1+** and **Java 25**
- **Fabric API**
- Optional: **OneConfig 1.11.3+** for Fabric (install the build for your Minecraft version). When present, its own requirements (Fabric Language Kotlin and PolyCompose) apply.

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
  config/                          unified config framework and mod options
  drops/                           drop definitions, registry, tiers and settings
  notes/                           inventory notes persistence
src/client/java/dev/undefinedsb/
  client/UndefinedSBClient.java    client entrypoint and tick handling
  client/command/                  client-side /undefinedsb command
  client/compat/                   optional OneConfig bridge
  client/config/                   built-in config and drop toggle screen
  client/drops/                    chat/sack/loot-screen detection and value refresh
  client/animation/                pixel-art scene renderer and animation manager
  client/notes/                    inventory notes overlay and input handling
  client/ping/                     ping lookup and party !ping reply
  client/hud/HudRenderer.java      HUD element rendering
src/main/java/dev/undefinedsb/skyblock/
  SkyBlockTracker.java             Hypixel and SkyBlock sidebar detection
src/main/resources/assets/undefinedsb/
  drops.json                       bundled rare drop table
  lang/en_us.json                  translations
src/client/resources/              client mixin config
versions/26.2/gradle.properties    Minecraft 26.2 + Fabric API versions
versions/26.3/gradle.properties    Minecraft 26.3 + Fabric API versions
build.gradle                       shared multi-version build configuration
settings.gradle                    version subprojects
```

## Commands

| Command | Description |
| --- | --- |
| `/undefinedsb` | Open the unified config menu |
| `/undefinedsb ping` | Print `Current ping: xxxms` in your local chat |

Inside the menu:

- **HUD** — toggle the HUD and adjust its offsets.
- **Rare Drop Animations** — animation master switch, sound, tier thresholds and startup price refresh.
- **Rare Drops** — search/filter drops, left-click to toggle, right-click to preview, plus **Refresh** and **Defaults** actions.
- **Chat** - toggle automatic party-chat replies to another player's `!ping` message with your current ping (3-second reply cooldown; own messages are ignored).
- **Notes** - toggle the inventory notes panel.
- **Viewmodel** - first-person hand size, held item size, and swing animation speed. Lowering swing speed stretches the swing animation; a new swing restarts it, and holding attack keeps the slowed animation cycling.

Status information (Hypixel/SkyBlock/location and price refresh state) is shown in the menu footer.

## Inventory notes

Open your inventory to see the **Notes** panel in the top-left corner:

- Click the **+** button to add a note and start typing.
- Click a note to edit it; **Enter** saves, **Esc** cancels, arrow keys/Home/End/Backspace/Delete work while editing.
- Click **x** on a note to delete it.
- Click the header to expand/collapse the panel.
- Scroll with the mouse wheel through the note list.
- Drag the bottom-right grip to resize the panel.

Notes, panel size and expanded state are saved in `config/undefinedsb-notes.json`.

## Notes

- This is a client-side mod (`"environment": "client"`).
- OneConfig is optional and is not bundled into the jar.
- Drop animations and drop toggles only depend on the bundled table and built-in config; OneConfig is an optional sync layer.
- Not affiliated with Hypixel, Polyfrost or Mojang.
