package dev.undefinedsb.drops;

import dev.undefinedsb.config.UndefinedConfig;

public final class DropSettings {
	private DropSettings() {
	}

	public static boolean isDefaultEnabled(DropDefinition drop) {
		return DropRegistry.INSTANCE.tierOf(drop) != DropTier.NONE;
	}

	public static boolean isEnabled(DropDefinition drop) {
		Boolean override = UndefinedConfig.INSTANCE.dropOverride(drop.id());
		return override != null ? override : isDefaultEnabled(drop);
	}

	public static void setEnabled(DropDefinition drop, boolean enabled) {
		UndefinedConfig.INSTANCE.setDropOverride(drop.id(), enabled);
	}

	public static void resetToDefaults() {
		UndefinedConfig.INSTANCE.clearDropOverrides();
	}

	public static int enabledCount() {
		int count = 0;

		for (DropDefinition drop : DropRegistry.INSTANCE.drops()) {
			if (isEnabled(drop)) {
				count++;
			}
		}

		return count;
	}
}
