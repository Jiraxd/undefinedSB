package dev.undefinedsb.config;

public final class UndefinedSBConfig {
	public static final String CATEGORY_INTERFACE = "Interface";
	public static final String CATEGORY_RARE_DROP_ANIMATIONS = "Rare Drop Animations";
	public static final String CATEGORY_CHAT = "Chat";
	public static final String CATEGORY_NOTES = "Notes";
	public static final String CATEGORY_VIEWMODEL = "Viewmodel";
	public static final String CATEGORY_DUNGEONS = "Dungeons";
	public static final String CATEGORY_PARTY = "Party Checker";
	public static final String CATEGORY_IRONMAN_HELPERS = "Ironman Helpers";

	public static final ColorOption UI_ACCENT_COLOR = new ColorOption(
			"ui.accentColor",
			"Accent Color",
			"Accent color used across the mod UI (blue by default). Click the swatch to open the custom color picker, or edit the hex value in config/undefinedsb.json.",
			CATEGORY_INTERFACE,
			0xFF38BDF8
	);

	public static final IntOption UI_GLOBAL_SCALE = new IntOption(
			"ui.globalScale",
			"Global UI Scale",
			"Global scale applied to all mod UI items (100% = default). Per-item scales multiply with this in the UI editor.",
			CATEGORY_INTERFACE,
			100,
			25,
			200,
			5,
			"%"
	);

	public static final BooleanOption RARE_DROPS_ENABLED = new BooleanOption(
			"rareDrops.enabled",
			"Enable Rare Drop Animations",
			"Show animations when valuable SkyBlock drops are detected.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			true
	);

	public static final BooleanOption RARE_DROP_SOUND = new BooleanOption(
			"rareDrops.sound",
			"Animation Sounds",
			"Play a sound effect when a rare drop animation starts.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			true
	);

	public static final IntOption RARE_DROP_TIER_CORNER = new IntOption(
			"rareDrops.tier.corner",
			"Corner Animation Threshold",
			"Minimum coin value for the corner (semi-rare) animation.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			250_000,
			0,
			2_000_000_000,
			50_000,
			"coins"
	);

	public static final IntOption RARE_DROP_TIER_LARGE = new IntOption(
			"rareDrops.tier.large",
			"Large Animation Threshold",
			"Minimum coin value for the larger upper animation.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			1_000_000,
			0,
			2_000_000_000,
			100_000,
			"coins"
	);

	public static final IntOption RARE_DROP_TIER_CENTER = new IntOption(
			"rareDrops.tier.center",
			"Center Animation Threshold",
			"Minimum coin value for the center-screen animation.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			5_000_000,
			0,
			2_000_000_000,
			250_000,
			"coins"
	);

	public static final BooleanOption RARE_DROP_REFRESH_ON_STARTUP = new BooleanOption(
			"rareDrops.refreshPrices",
			"Refresh Values On Startup",
			"Refresh bundled drop values from Hypixel Bazaar and Coflnet on every game startup.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			true
	);

	public static final IntOption RARE_DROP_CORNER_X = new IntOption(
			"rareDrops.cornerX",
			"Corner Animation X Offset",
			"Distance from the right edge of the screen for corner and large animations.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			8,
			0,
			3840,
			1,
			"px"
	);

	public static final IntOption RARE_DROP_CORNER_Y = new IntOption(
			"rareDrops.cornerY",
			"Corner Animation Y Offset",
			"Distance from the top edge of the screen for corner and large animations.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			8,
			0,
			3840,
			1,
			"px"
	);

	public static final IntOption RARE_DROP_CENTER_X = new IntOption(
			"rareDrops.centerX",
			"Center Animation X Offset",
			"Horizontal offset from the center of the screen for center animations.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			0,
			-2000,
			2000,
			1,
			"px"
	);

	public static final IntOption RARE_DROP_CENTER_Y = new IntOption(
			"rareDrops.centerY",
			"Center Animation Y Offset",
			"Vertical offset from the center of the screen for center animations.",
			CATEGORY_RARE_DROP_ANIMATIONS,
			0,
			-2000,
			2000,
			1,
			"px"
	);

	public static final IntOption RARE_DROP_CORNER_SCALE = new IntOption(
			"rareDrops.cornerScale",
			"Corner/Large Animation Scale",
			"Per-item scale for corner and large rare-drop animations (multiplies with the global UI scale).",
			CATEGORY_RARE_DROP_ANIMATIONS,
			100,
			25,
			200,
			5,
			"%"
	);

	public static final IntOption RARE_DROP_CENTER_SCALE = new IntOption(
			"rareDrops.centerScale",
			"Center Animation Scale",
			"Per-item scale for center-screen rare-drop animations (multiplies with the global UI scale).",
			CATEGORY_RARE_DROP_ANIMATIONS,
			100,
			25,
			200,
			5,
			"%"
	);

	public static final BooleanOption CHAT_AUTO_PING_REPLY = new BooleanOption(
			"chat.autoPingReply",
			"Auto-Reply To !ping In Party Chat",
			"Automatically reply in party chat with your current ping when another player writes !ping.",
			CATEGORY_CHAT,
			true
	);

	public static final BooleanOption CHAT_SACK_VALUE = new BooleanOption(
			"chat.sackValue",
			"Sack Value Chat Summary",
			"Show the estimated total value in chat when items are added to your sacks.",
			CATEGORY_CHAT,
			true
	);

	public static final BooleanOption PRICE_USE_NPC = new BooleanOption(
			"prices.useNpc",
			"Use NPC Sell Prices",
			"When ON, all displayed item prices use Hypixel NPC sell prices (falling back to market value if not sellable). When OFF, Bazaar/auction market prices are used.",
			CATEGORY_INTERFACE,
			false
	);

	public static final BooleanOption NOTES_ENABLED = new BooleanOption(
			"notes.enabled",
			"Show Inventory Notes",
			"Show the notes panel in the inventory screen.",
			CATEGORY_NOTES,
			true
	);

	public static final IntOption NOTES_X = new IntOption(
			"notes.x",
			"Notes X Position",
			"Horizontal position of the notes panel in the inventory screen.",
			CATEGORY_NOTES,
			8,
			0,
			3840,
			1,
			"px"
	);

	public static final IntOption NOTES_Y = new IntOption(
			"notes.y",
			"Notes Y Position",
			"Vertical position of the notes panel in the inventory screen.",
			CATEGORY_NOTES,
			8,
			0,
			3840,
			1,
			"px"
	);

	public static final IntOption NOTES_SCALE = new IntOption(
			"notes.scale",
			"Notes Panel Scale",
			"Per-item scale for the notes panel (multiplies with the global UI scale).",
			CATEGORY_NOTES,
			100,
			25,
			200,
			5,
			"%"
	);

	public static final IntOption VISUAL_HAND_SCALE = new IntOption(
			"visuals.handScale",
			"Hand Size",
			"Scale of the empty first-person hand model (100% = vanilla).",
			CATEGORY_VIEWMODEL,
			100,
			25,
			150,
			5,
			"%"
	);

	public static final IntOption VISUAL_ITEM_SCALE = new IntOption(
			"visuals.itemScale",
			"Held Item Size",
			"Scale of the item held in first person (100% = vanilla).",
			CATEGORY_VIEWMODEL,
			100,
			25,
			150,
			5,
			"%"
	);

	public static final IntOption VISUAL_ITEM_X = new IntOption(
			"visuals.itemX",
			"Held Item X Offset",
			"Move the held item left or right (0% = vanilla).",
			CATEGORY_VIEWMODEL,
			0,
			-100,
			100,
			5,
			"%"
	);

	public static final IntOption VISUAL_ITEM_Y = new IntOption(
			"visuals.itemY",
			"Held Item Y Offset",
			"Move the held item up or down (0% = vanilla).",
			CATEGORY_VIEWMODEL,
			0,
			-100,
			100,
			5,
			"%"
	);

	public static final IntOption VISUAL_SWING_SPEED = new IntOption(
			"visuals.swingSpeed",
			"Swing Animation Speed",
			"Lower values slow the hand swing animation. New swings restart it; holding attack keeps it looping slowly.",
			CATEGORY_VIEWMODEL,
			100,
			10,
			100,
			5,
			"%"
	);

	public static final BooleanOption DUNGEONS_TERMINAL_TRACKER = new BooleanOption(
			"dungeons.terminalTracker",
			"F7/M7 Terminal Tracker",
			"Track levers, terminals and devices completed by each player in F7/M7 and print a client-side summary in chat when the Core entrance opens.",
			CATEGORY_DUNGEONS,
			true
	);

	public static final BooleanOption PARTY_ENABLED = new BooleanOption(
			"party.enabled",
			"Enable Party Checker",
			"Track your party, scan members' SkyBlock profiles and flag gear/synergy bottlenecks before you warp into a run.",
			CATEGORY_PARTY,
			true
	);

	public static final BooleanOption PARTY_FULL_PROMPT = new BooleanOption(
			"party.fullPrompt",
			"Party Full Chat Prompt",
			"Send a clickable chat message with an Open Party Check button when your party reaches full size while waiting for a lobby.",
			CATEGORY_PARTY,
			true
	);

	public static final StringOption PARTY_API_KEY = new StringOption(
			"party.apiKey",
			"Hypixel API Key",
			"Required to scan party members' gear, pets, Magical Power, inventories and selected dungeon class. Create a key at developer.hypixel.net. Stored locally in config/undefinedsb.json.",
			CATEGORY_PARTY,
			"",
			256,
			true
	);

	public static final IntOption PARTY_MIN_MAGICAL_POWER = new IntOption(
			"party.minMagicalPower",
			"Minimum Magical Power",
			"Flag party members below this Magical Power. Set to 0 to disable the MP check.",
			CATEGORY_PARTY,
			500,
			0,
			3000,
			25,
			"MP"
	);

	public static final BooleanOption PARTY_FLAG_DUPLICATE_CLASSES = new BooleanOption(
			"party.flagDuplicateClasses",
			"Duplicate Class Warning",
			"Flag the team when more than one party member has the same dungeon class selected.",
			CATEGORY_PARTY,
			true
	);

	public static final BooleanOption PARTY_REQUIRE_CLEAR_BOW = new BooleanOption(
			"party.requireClearBow",
			"Require Clear Bow",
			"Flag the team when nobody has a Terminator or Juju Shortbow for clear.",
			CATEGORY_PARTY,
			true
	);

	public static final BooleanOption PARTY_CLASS_CHECKS = new BooleanOption(
			"party.classChecks",
			"Class Gear Checks",
			"Check each member's selected class for essential gear: Mage/Archer/Berserker weapons, Tank healing wand, and Healer support items.",
			CATEGORY_PARTY,
			true
	);

	public static final BooleanOption PARTY_REQUIRE_TANK_SWAP = new BooleanOption(
			"party.requireTankSwap",
			"Tank Armor Swap Check",
			"Flag a Tank who does not have a complete alternate armor set stored in their wardrobe.",
			CATEGORY_PARTY,
			true
	);

	public static final BooleanOption PARTY_REQUIRE_ACTIVE_PET = new BooleanOption(
			"party.requireActivePet",
			"Require Active Pet",
			"Flag party members who do not have an active pet equipped.",
			CATEGORY_PARTY,
			true
	);

	public static final StringListOption PARTY_CUSTOM_ITEMS = new StringListOption(
			"party.customItems",
			"Custom Required Items",
			"Your own gear checks. Use 'Item' so at least one member must have it, 'Tank: Item' so members on that class must have it, or 'All: Item' so everyone must have it. Examples: Terminator, Tank: Wand of Atonement, All: Dungeon Potion.",
			CATEGORY_PARTY,
			java.util.List.of()
	);

	public static final BooleanOption IMUSEUM_ENABLED = new BooleanOption(
			"imuseum.enabled",
			"Enable Ironman Museum Helper",
			"Rank museum donation items by approximate Ironman obtain time using your inventory/sacks, recipes, collection tiers and slayer levels. Uses the Hypixel API Key from Party Checker settings for sack, collection, slayer and inventory data.",
			CATEGORY_IRONMAN_HELPERS,
			true
	);

	public static final BooleanOption IMUSEUM_OPEN_ON_MUSEUM = new BooleanOption(
			"imuseum.openOnMuseum",
			"Museum: Open When Museum Opens",
			"Automatically show the movable Ironman Museum Helper window to the left of the Museum window when you open your Museum. Use /undefinedsb imuseum for the fullscreen overlay.",
			CATEGORY_IRONMAN_HELPERS,
			true
	);

	public static final IntOption IMUSEUM_WINDOW_X = new IntOption(
			"imuseum.windowX",
			"Museum: Window X Position",
			"Horizontal position of the movable Ironman Museum Helper window. -1 places it automatically to the left of the Museum window.",
			CATEGORY_IRONMAN_HELPERS,
			-1,
			-1,
			3840,
			1,
			"px"
	);

	public static final IntOption IMUSEUM_WINDOW_Y = new IntOption(
			"imuseum.windowY",
			"Museum: Window Y Position",
			"Vertical position of the movable Ironman Museum Helper window. -1 places it automatically aligned with the Museum window.",
			CATEGORY_IRONMAN_HELPERS,
			-1,
			-1,
			3840,
			1,
			"px"
	);

	public static final BooleanOption IACCESSORY_ENABLED = new BooleanOption(
			"iaccessory.enabled",
			"Enable Accessory Helper",
			"Rank accessories by approximate Ironman obtain time using your inventory/sacks, recipes, collection tiers and slayer levels. Separate from the Museum helper.",
			CATEGORY_IRONMAN_HELPERS,
			true
	);

	public static final BooleanOption IACCESSORY_OPEN_ON_BAG = new BooleanOption(
			"iaccessory.openOnAccessoryBag",
			"Accessory: Open When Bag Opens",
			"Automatically show the movable Accessory Helper window to the left of the Accessory Bag window when you open it. Use /undefinedsb iaccessories for the fullscreen overlay.",
			CATEGORY_IRONMAN_HELPERS,
			true
	);

	public static final IntOption IACCESSORY_WINDOW_X = new IntOption(
			"iaccessory.windowX",
			"Accessory: Window X Position",
			"Horizontal position of the movable Accessory Helper window. -1 places it automatically to the left of the Accessory Bag window.",
			CATEGORY_IRONMAN_HELPERS,
			-1,
			-1,
			3840,
			1,
			"px"
	);

	public static final IntOption IACCESSORY_WINDOW_Y = new IntOption(
			"iaccessory.windowY",
			"Accessory: Window Y Position",
			"Vertical position of the movable Accessory Helper window. -1 places it automatically aligned with the Accessory Bag window.",
			CATEGORY_IRONMAN_HELPERS,
			-1,
			-1,
			3840,
			1,
			"px"
	);

	private static boolean registered;

	private UndefinedSBConfig() {
	}

	public static void registerAll() {
		if (registered) {
			return;
		}

		registered = true;
		UndefinedConfig config = UndefinedConfig.INSTANCE;
		config.register(UI_ACCENT_COLOR);
		config.register(UI_GLOBAL_SCALE);
		config.register(RARE_DROPS_ENABLED);
		config.register(RARE_DROP_SOUND);
		config.register(RARE_DROP_TIER_CORNER);
		config.register(RARE_DROP_TIER_LARGE);
		config.register(RARE_DROP_TIER_CENTER);
		config.register(RARE_DROP_REFRESH_ON_STARTUP);
		config.register(RARE_DROP_CORNER_X);
		config.register(RARE_DROP_CORNER_Y);
		config.register(RARE_DROP_CENTER_X);
		config.register(RARE_DROP_CENTER_Y);
		config.register(RARE_DROP_CORNER_SCALE);
		config.register(RARE_DROP_CENTER_SCALE);
		config.register(CHAT_AUTO_PING_REPLY);
		config.register(CHAT_SACK_VALUE);
		config.register(PRICE_USE_NPC);
		config.register(NOTES_ENABLED);
		config.register(NOTES_X);
		config.register(NOTES_Y);
		config.register(NOTES_SCALE);
		config.register(VISUAL_HAND_SCALE);
		config.register(VISUAL_ITEM_SCALE);
		config.register(VISUAL_ITEM_X);
		config.register(VISUAL_ITEM_Y);
		config.register(VISUAL_SWING_SPEED);
		config.register(DUNGEONS_TERMINAL_TRACKER);
		config.register(PARTY_ENABLED);
		config.register(PARTY_FULL_PROMPT);
		config.register(PARTY_API_KEY);
		config.register(PARTY_MIN_MAGICAL_POWER);
		config.register(PARTY_FLAG_DUPLICATE_CLASSES);
		config.register(PARTY_REQUIRE_CLEAR_BOW);
		config.register(PARTY_CLASS_CHECKS);
		config.register(PARTY_REQUIRE_TANK_SWAP);
		config.register(PARTY_REQUIRE_ACTIVE_PET);
		config.register(PARTY_CUSTOM_ITEMS);
		config.register(IMUSEUM_ENABLED);
		config.register(IMUSEUM_OPEN_ON_MUSEUM);
		config.register(IMUSEUM_WINDOW_X);
		config.register(IMUSEUM_WINDOW_Y);
		config.register(IACCESSORY_ENABLED);
		config.register(IACCESSORY_OPEN_ON_BAG);
		config.register(IACCESSORY_WINDOW_X);
		config.register(IACCESSORY_WINDOW_Y);
	}
}
