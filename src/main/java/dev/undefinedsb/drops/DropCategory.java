package dev.undefinedsb.drops;

import java.util.Locale;

public enum DropCategory {
	FISHING("Fishing"),
	MINING("Mining"),
	FARMING("Farming"),
	SLAYER("Slayer"),
	DUNGEON("Dungeon"),
	KUUDRA("Kuudra"),
	RIFT("Rift"),
	EXPERIMENT("Experiment Table"),
	FORAGING("Foraging"),
	EVENT("Event"),
	OTHER("Other");

	private final String label;

	DropCategory(String label) {
		this.label = label;
	}

	public String label() {
		return this.label;
	}

	public static DropCategory parse(String value) {
		if (value == null) {
			return OTHER;
		}

		String upper = value.trim().toUpperCase(Locale.ROOT);

		if (upper.equals("COMBAT")) {
			return SLAYER;
		}

		for (DropCategory category : values()) {
			if (category.name().equals(upper)) {
				return category;
			}
		}

		return OTHER;
	}
}
