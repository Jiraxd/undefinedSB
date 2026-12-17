package dev.undefinedsb.config;

public final class UndefinedSBConfig {
	public static final String CATEGORY_HUD = "HUD";
	public static final String CATEGORY_RARE_DROP_ANIMATIONS = "Rare Drop Animations";
	public static final String CATEGORY_CHAT = "Chat";
	public static final String CATEGORY_NOTES = "Notes";
	public static final String CATEGORY_VIEWMODEL = "Viewmodel";

	public static final BooleanOption HUD_ENABLED = new BooleanOption(
			"hud.enabled",
			"Enable HUD",
			"Show the undefinedSB HUD while in Hypixel SkyBlock.",
			CATEGORY_HUD,
			true
	);

	public static final IntOption HUD_X = new IntOption(
			"hud.x",
			"HUD X Offset",
			"Distance from the left edge of the screen.",
			CATEGORY_HUD,
			6,
			0,
			3840,
			1,
			"px"
	);

	public static final IntOption HUD_Y = new IntOption(
			"hud.y",
			"HUD Y Offset",
			"Distance from the top edge of the screen.",
			CATEGORY_HUD,
			6,
			0,
			3840,
			1,
			"px"
	);

	public static final BooleanOption RARE_DROPS_ENABLED = new BooleanOption(
			"rareDrops.enabled",
			"Enable Rare Drop Animations",
			"Show pixel-art animations when valuable SkyBlock drops are detected.",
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

	public static final BooleanOption CHAT_AUTO_PING_REPLY = new BooleanOption(
			"chat.autoPingReply",
			"Auto-Reply To !ping In Party Chat",
			"Automatically reply in party chat with your current ping when another player writes !ping.",
			CATEGORY_CHAT,
			true
	);

	public static final BooleanOption NOTES_ENABLED = new BooleanOption(
			"notes.enabled",
			"Show Inventory Notes",
			"Show the notes panel in the top-left corner of your inventory.",
			CATEGORY_NOTES,
			true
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

	private static boolean registered;

	private UndefinedSBConfig() {
	}

	public static void registerAll() {
		if (registered) {
			return;
		}

		registered = true;
		UndefinedConfig config = UndefinedConfig.INSTANCE;
		config.register(HUD_ENABLED);
		config.register(HUD_X);
		config.register(HUD_Y);
		config.register(RARE_DROPS_ENABLED);
		config.register(RARE_DROP_SOUND);
		config.register(RARE_DROP_TIER_CORNER);
		config.register(RARE_DROP_TIER_LARGE);
		config.register(RARE_DROP_TIER_CENTER);
		config.register(RARE_DROP_REFRESH_ON_STARTUP);
		config.register(CHAT_AUTO_PING_REPLY);
		config.register(NOTES_ENABLED);
		config.register(VISUAL_HAND_SCALE);
		config.register(VISUAL_ITEM_SCALE);
		config.register(VISUAL_SWING_SPEED);
	}
}
