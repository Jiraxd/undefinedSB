package dev.undefinedsb.client.compat;

import dev.undefinedsb.UndefinedSB;

import net.fabricmc.loader.api.FabricLoader;

public final class OneConfigCompat {
	private static Runnable syncAction = () -> {
	};
	private static boolean available;

	private OneConfigCompat() {
	}

	public static void init() {
		if (!FabricLoader.getInstance().isModLoaded("oneconfig")) {
			UndefinedSB.LOGGER.info("OneConfig not installed; using the built-in config menu only");
			return;
		}

		try {
			Class<?> bridge = Class.forName("dev.undefinedsb.client.compat.OneConfigBridge");
			Object result = bridge.getMethod("init").invoke(null);

			if (result instanceof Runnable runnable) {
				syncAction = runnable;
				available = true;
				UndefinedSB.LOGGER.info("OneConfig integration enabled");
			}
		} catch (Throwable throwable) {
			UndefinedSB.LOGGER.warn("Failed to enable OneConfig integration", throwable);
		}
	}

	public static void syncDrops() {
		if (!available) {
			return;
		}

		try {
			syncAction.run();
		} catch (Throwable throwable) {
			UndefinedSB.LOGGER.warn("Failed to sync config to OneConfig", throwable);
		}
	}

	public static boolean isAvailable() {
		return available;
	}
}
