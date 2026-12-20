# undefinedSB

A client-side Hypixel SkyBlock Fabric mod for **Minecraft 26.2** and **Minecraft 26.3**, built as a foundation for SkyBlock QoL features.

> **About this project:** Pull requests are open, and you can also report issues on GitHub. undefinedSB is not on Modrinth and won't be listed there until it has enough features. Contributions usually focus on features that are **not already present in the most popular SkyBlock mods**, unless the feature is clearly **better** than the existing implementation in those mods.

## What's included

- **SkyBlock tracker** (`SkyBlockTracker`) — checks that you are on Hypixel, then reads the scoreboard sidebar to detect SkyBlock and your current location.
- **Rare drop animations** — no-background scenes using your Minecraft skin to mine/farm/fish/etc. the target block, then reveal the dropped item icon and text underneath. The action animation lasts 1.5 seconds, followed by a longer item/text hold (up to 4 seconds total depending on tier).
  - Value tiers: **250K+** corner animation, **1M+** enlarged corner animation, **5M+** center-screen animation.
  - Drop values are bundled in `assets/undefinedsb/drops.json` and refreshed on every startup from Hypixel Bazaar and Coflnet, with an offline cache.
- **Drop detection** — Hypixel rare-drop chat messages (`RARE DROP!`, `CRAZY RARE DROP!`, `PET DROP!`, `GOOD/GREAT CATCH!`, `RARE CROP!`, etc.), loot chest screens (dungeon/Kuudra/Croesus rewards), and `[Sacks]` notifications.
- **Unified config menu** — `/undefinedsb` opens the in-game settings menu with a global search across settings and rare drops, status-free footer, customizable blue accent color with a custom color picker, and a searchable, category-filterable drop toggle list with actual SkyBlock item icons. Drops worth showing are enabled by default; left-click a drop row to toggle it, right-click to preview its animation.
- **Sack tools** — tracks sack contents from opened sack screens and `[Sacks]` messages, shows how many of an item remain in your sacks after `/gfs`, and posts a chat value summary when items are added to sacks. Includes a global **Use NPC Sell Prices** option to switch all displayed prices between Bazaar/market and NPC sell values.
- **More drop sources** — detects Experiment Table rewards (including rare VII books and experience bottles), Rift Bloodfiend drops, and Kuudra chest/open-reward items in addition to chat, sack and loot-screen drops.
- **Event drops** — event-exclusive drops (Mining Fiesta, Harvest Feast, Mythological Ritual, Fishing Festival, Spooky Festival and Jerry's Workshop) are grouped under the **Event** category and detected from sack messages too.
- **UI position editor** — `/undefinedsb gui` or the **Edit UI** button in the config menu lets you drag and scroll-scale the notes panel and rare-drop animation positions, with global and per-item scale controls.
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
  client/config/                   built-in config, UI position editor and drop toggle screen
  client/drops/                    chat/sack/loot-screen detection and value refresh
  client/animation/                pixel-art scene renderer and animation manager
  client/notes/                    inventory notes overlay and input handling
  client/ping/                     ping lookup and party !ping reply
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
| `/undefinedsb gui` | Open the UI position editor |
| `/undefinedsb ping` | Print `Current ping: xxxms` in your local chat |

Inside the menu:

- **Interface** — customize the mod UI accent color with the custom color picker (blue by default), global UI scale, and whether all prices use NPC sell or Bazaar/market values.
- **Rare Drop Animations** — animation master switch, sound, tier thresholds, prices refresh and corner/center animation offsets.
- **Rare Drops** — search/filter drops with item icons, left-click to toggle, right-click to preview, plus **Refresh** and **Defaults** actions.
- **Chat** - toggle automatic party-chat replies to another player's `!ping` message with your current ping (3-second reply cooldown; own messages are ignored), and toggle sack value summary messages.
- **Notes** - toggle the inventory notes panel and set its position.
- **Viewmodel** - first-person hand size, held item size, held item X/Y offset, and swing animation speed. Lowering swing speed stretches the swing animation; a new swing restarts it, and holding attack keeps the slowed animation cycling.
- **Edit UI** — opens the draggable UI position editor.

## Inventory notes

Open your inventory to see the **Notes** panel in the top-left corner:

- Click the **+** button to add a note and start typing.
- Click a note to edit it; **Enter** saves, **Esc** cancels, arrow keys/Home/End/Backspace/Delete work while editing.
- Click **x** on a note to delete it.
- Drag the header to move the panel; click the header to expand/collapse the panel.
- Scroll with the mouse wheel through the note list.
- Drag the bottom-right grip to resize the panel.

Notes, panel size and expanded state are saved in `config/undefinedsb-notes.json`.

## Notes

- This is a client-side mod (`"environment": "client"`).
- OneConfig is optional and is not bundled into the jar.
- Drop animations and drop toggles only depend on the bundled table and built-in config; OneConfig is an optional sync layer.
- Pull requests are open, and issues can be reported on GitHub.
- undefinedSB is not on Modrinth and won't be listed there until it has enough features.
- New features usually target things not already covered by the most popular SkyBlock mods, unless this implementation is better.
- Not affiliated with Hypixel, Polyfrost or Mojang.
