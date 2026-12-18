package dev.undefinedsb.client.visual;

import dev.undefinedsb.config.UndefinedSBConfig;

public final class SwingController {
	private static boolean heldMiningSwing;

	private SwingController() {
	}

	public static void setHeldMiningSwing(boolean value) {
		heldMiningSwing = value;
	}

	public static boolean isHeldMiningSwing() {
		return heldMiningSwing;
	}

	public static boolean isSlowSwingEnabled() {
		return UndefinedSBConfig.VISUAL_SWING_SPEED.get() < 100;
	}

	public static float handScale() {
		return UndefinedSBConfig.VISUAL_HAND_SCALE.get() / 100.0F;
	}

	public static float itemScale() {
		return UndefinedSBConfig.VISUAL_ITEM_SCALE.get() / 100.0F;
	}

	public static float itemOffsetX() {
		return UndefinedSBConfig.VISUAL_ITEM_X.get() * 0.002F;
	}

	public static float itemOffsetY() {
		return UndefinedSBConfig.VISUAL_ITEM_Y.get() * 0.002F;
	}

	public static int swingDuration(int baseDuration) {
		int speed = Math.max(1, UndefinedSBConfig.VISUAL_SWING_SPEED.get());
		return Math.max(1, Math.round(Math.max(1, baseDuration) * 100.0F / speed));
	}
}
