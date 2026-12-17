package dev.undefinedsb.drops;

import java.util.Locale;

public enum DropScene {
	FISHING,
	MINING,
	FARMING,
	FORAGING,
	COMBAT,
	CHEST;

	public static DropScene parse(String value) {
		if (value == null) {
			return CHEST;
		}

		String upper = value.trim().toUpperCase(Locale.ROOT);

		for (DropScene scene : values()) {
			if (scene.name().equals(upper)) {
				return scene;
			}
		}

		return CHEST;
	}
}
