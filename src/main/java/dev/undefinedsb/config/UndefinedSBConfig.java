package dev.undefinedsb.config;

import dev.undefinedsb.UndefinedSB;

import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.annotations.Number;
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch;

public final class UndefinedSBConfig extends Config {
	public static final UndefinedSBConfig INSTANCE = new UndefinedSBConfig();

	@Switch(
			title = "Enable HUD",
			description = "Show the undefinedSB HUD while in Hypixel SkyBlock."
	)
	public boolean hudEnabled = true;

	@Number(
			title = "HUD X Offset",
			description = "Distance from the left edge of the screen.",
			min = 0,
			max = 3840
	)
	public int hudX = 6;

	@Number(
			title = "HUD Y Offset",
			description = "Distance from the top edge of the screen.",
			min = 0,
			max = 3840
	)
	public int hudY = 6;

	private UndefinedSBConfig() {
		super(
				UndefinedSB.MOD_ID + ".json",
				"/assets/" + UndefinedSB.MOD_ID + "/icon.png",
				UndefinedSB.MOD_NAME,
				Config.Category.HYPIXEL
		);
	}
}
