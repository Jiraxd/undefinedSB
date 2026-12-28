<img height="150" src="src/main/resources/assets/undefinedsb/icon.png" alt="undefinedSB"/>

## undefinedSB

Hypixel SkyBlock Fabric mod for Minecraft 26.2 and 26.3

Requirements and building instructions are [below](#requirements). This repository is open to issues and pull requests — report issues [here](https://github.com/Jiraxd/undefinedSB/issues) and open pull requests [here](https://github.com/Jiraxd/undefinedSB/pulls).

## Features

<details open>
<summary>Features</summary>

### Dungeon Features:
- **F7/M7 Terminal Tracker**
    - Tracks levers, terminals and devices completed by each player during the F7/M7 terminal phase
    - Prints a client-side summary in chat when the Core entrance opens: `Name | xx levers | xx terminals | xx devices`
    - Only visible to you; nothing is sent to the server

### Party Checker Features:
- **Live Party Finder "Red Flag" & Gear Synergy Checker**
    - Tracks your party from Party Finder, invites and `/p list`
    - Sends a clickable chat prompt with an **Open Party Check** button when your party fills up before a run
    - `/undefinedsb party` opens a full-screen interactive party overlay (Esc or Close to exit)
    - **Party roster** (scrollable): player skins/faces, party leader, selected class, scan status and red-flag indicators
    - **Player profile view**: 3D skin (drag to rotate), Magical Power, class, active pet, armor, equipment and missing essentials
    - **Inventory viewer**: Gear, Inventory + hotbar, Wardrobe and Ender Chest tabs with item tooltips
    - **Team synergy checks**: duplicate classes, missing Terminator/Juju clear bow, low Magical Power, missing class gear, Tank without healing wand or armor swap, no active pet, hidden inventory API
    - **Custom required items** with team, class or all-member scopes (`Terminator`, `Tank: Wand of Atonement`, `All: Dungeon Potion`)
    - **Refresh** button re-syncs `/p list` and rescans profiles
    - Uses the official Hypixel API; set your API key in **Party Checker** config settings or directly from the overlay's **API Key** button
    - Skin/UUID lookup still works without an API key, and the overlay shows a prompt to add one

### Ironman Helper Features:
- **Ironman Museum Helper**
    - Ranks **museum donation items only** (weapons, armor, tools, etc.) by approximate time to obtain on Ironman; accessories are handled by the separate Accessory Helper
    - Syncs your Hypixel Museum donations (including items taken back out and lower tiers covered by donated upgrades), so donated items are marked obtained
    - Opens as a movable window to the left of the Museum window when you open your Museum (toggle in **Ironman Helpers** config); drag its header to reposition it
    - `/undefinedsb imuseum` opens the fullscreen overlay version
- **Accessory Helper** (separate feature)
    - Ranks accessories by approximate time to obtain on Ironman; owning a higher tier marks its lower upgrade tiers as already obtained
    - Opens as a movable window to the left of the Accessory Bag window when you open it (toggle in **Ironman Helpers** config); drag its header to reposition it
    - `/undefinedsb iaccessories` opens a centered window covering 70% of the screen with the game still visible behind it

Both helpers share the same UI and estimator behavior:
    - Lists everything you can craft or buy right now first (`Ready now`), using your inventory, accessory bag, ender chest and sack contents
    - Owned items are shown at the end in grey; owned bases count as supplied ingredients in upgrade recipes while the remaining upgrade time is still calculated
    - Filters: **Easiest**, **Craftable**, **Upgradable**, **Owned**, **All**
    - Recursively resolves self-gathered crafting/forge paths and direct coin-only NPC shop recipes — never Auction House or Bazaar purchases, and Rusty's re-obtain shop is not treated as first-time acquisition
    - Reports missing ingredients, collection tiers, slayer levels, HotM requirements and event/limited items (sorted before owned)
    - Estimates hours for missing materials, requirements, forge times and coin deficits; slayer drops are counted as covered while leveling the required slayer so they are not double-counted
    - **Click any item** (or the **Open /recipe** button) to close the overlay and run `/recipe <item name>`
    - Scrollable fullscreen grid/list overlay with recipe grid, owned/needed status and an expandable time breakdown
    - Uses the shared Hypixel API key from **Party Checker** settings, and both overlays have their own **API Key** button; local inventory + cached sacks work without a key

### Rare Drop Features:
- **Rare Drop Animations**
    - Pixel-art, no-background scenes using your Minecraft skin
        - Mine, farm, fish, forage, fight, or open a chest depending on the drop
    - Action animation lasts 1.5 seconds, followed by an item/text hold of up to 4 seconds total depending on tier
    - Value tiers (thresholds customizable):
        * *Corner* (250K+ by default): `RARE DROP!`
        * *Large* (1M+ by default): `VERY RARE DROP!`
        * *Center* (5M+ by default): `INSANE DROP!`
    - Animation sounds
    - Per-item scale for corner/large and center animations
    - Toggle animations globally or per individual drop
    - Right-click a drop in the config menu to preview its animation
- **Drop Detection**
    - Hypixel chat messages:
        * `RARE DROP!`, `VERY RARE DROP!`, `CRAZY RARE DROP!`, `INSANE DROP!`
        * `PET DROP!`
        * `GOOD CATCH!`, `GREAT CATCH!`, `OUTSTANDING CATCH!`
        * `RARE CROP!`, `VERY RARE CROP!`
        * `Wow! You dug out ...`
    - Loot chest screens (dungeon, Kuudra and Croesus rewards)
    - Experiment Table rewards
        * Includes rare VII books and experience bottles
    - Rift Bloodfiend drops
    - `[Sacks]` notifications
- **Drop Categories:**
    - Fishing
    - Mining
    - Farming
    - Slayer
    - Dungeon
    - Kuudra
    - Rift
    - Experiment Table
    - Foraging
    - Event
    - Other
- **Event Drops:**
    - Mining Fiesta
    - Harvest Feast
    - Mythological Ritual
    - Fishing Festival
    - Spooky Festival
    - Jerry's Workshop
    - Grouped under the **Event** category and detected from sack messages too
- **Drop Values**
    - Bundled drop table at `assets/undefinedsb/drops.json`
    - Refreshed on every startup from Hypixel Bazaar and Coflnet
    - Offline price cache at `config/undefinedsb-prices.json`

### Sack Features:
- **Sack Tracker**
    - Tracks sack contents from opened sack screens and `[Sacks]` messages
    - Shows how many of an item remain in your sacks after `/gfs`
    - Chat value summary when items are added to sacks
    - Sack cache at `config/undefinedsb-sacks.json`
- **NPC Sell Prices**
    - Global option to switch all displayed prices between Bazaar/market and NPC sell values

### Chat Features:
- **Automatic Ping Reply**
    - Replies in party chat with your current ping when another player writes `!ping`
    - 3-second reply cooldown; own messages are ignored
- **Sack Value Summary**
    - Toggle the chat value summary posted when items are added to sacks
- **Ping Command**
    - `/undefinedsb ping` prints `Current ping: xxxms` in your local chat

### Inventory Features:
- **Inventory Notes**
    - Notes panel in the top-left corner of the inventory
    - Add, edit and delete notes
        * **Enter** saves, **Esc** cancels
        * Arrow keys, Home, End, Backspace and Delete work while editing
    - Drag the header to move the panel; click the header to expand/collapse it
    - Scroll through the note list with the mouse wheel
    - Drag the bottom-right grip to resize the panel
    - Notes, panel size and expanded state saved in `config/undefinedsb-notes.json`

### Viewmodel Features:
- **First-person Viewmodel Customization**
    - Hand size
    - Held item size
    - Held item X/Y offset
    - Swing animation speed
        * Lowering swing speed stretches the swing animation
        * A new swing restarts it, and holding attack keeps the slowed animation cycling

### User Interface Enhancements:
- **Unified Config Menu** (`/undefinedsb`)
    - Global search across settings and rare drops
    - Status-free footer
    - Customizable accent color with a custom color picker (blue by default)
    - Global UI scale
    - Searchable, category-filterable drop toggle list with actual SkyBlock item icons
    - Drops worth showing are enabled by default
    - Left-click a drop row to toggle it, right-click to preview its animation
    - **Refresh** and **Defaults** actions
- **UI Position Editor** (`/undefinedsb gui` or **Edit UI** in the config menu)
    - Drag and scroll-scale the notes panel and rare-drop animation positions
    - Global and per-item scale controls
- **Optional OneConfig Integration**
    - All options and every drop toggle are also available in OneConfig when installed
    - Stays in sync with the built-in config; the mod works without OneConfig

### SkyBlock Features:
- **SkyBlock Tracker**
    - Checks that you are on Hypixel
    - Reads the scoreboard sidebar to detect SkyBlock and your current location

### Miscellaneous Features:
- **Standalone Config**
    - JSON at `config/undefinedsb.json`
- **Multi-version Build**
    - One shared codebase compiled into a separate jar for each Minecraft version
- **Client-side Only**
    - `"environment": "client"`

</details>

___

## Commands

|       command      | option | comment                                                       |
|:------------------:|:------:|:--------------------------------------------------------------|
|    /undefinedsb    |        | open config menu                                              |
|  /undefinedsb gui  |        | open the UI position editor                                   |
| /undefinedsb party |       | open the interactive Party Checker overlay                    |
| /undefinedsb imuseum |     | open the fullscreen Ironman Museum Helper (museum items)      |
| /undefinedsb iaccessories | | open the fullscreen Accessory Helper (accessories)         |
| /undefinedsb ping  |        | print `Current ping: xxxms` in your local chat                |

---

## Requirements

- Minecraft **26.2** or **26.3** with **Fabric Loader 0.20.1+** and **Java 25**
- **Fabric API**
- Optional: **OneConfig 1.11.3+** for Fabric (install the build for your Minecraft version). When present, its own requirements (Fabric Language Kotlin and PolyCompose) apply.

## Building

```bash
./gradlew build
```

This builds both versions:

- `versions/26.2/build/libs/undefinedsb-0.1.0+26.2.jar`
- `versions/26.3/build/libs/undefinedsb-0.1.0+26.3.jar`

Build a single version with `./gradlew :mc26_2:build` or `./gradlew :mc26_3:build`.

## Contribute

Pull requests are open and issues can be reported [here](https://github.com/Jiraxd/undefinedSB/issues). Contributions usually focus on features that are **not already present in the most popular SkyBlock mods**, unless the feature is clearly **better** than the existing implementation in those mods.

undefinedSB is not on Modrinth and won't be listed there until it has enough features.

Not affiliated with Hypixel, Polyfrost or Mojang.
