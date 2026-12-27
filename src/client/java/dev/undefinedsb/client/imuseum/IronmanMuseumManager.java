package dev.undefinedsb.client.imuseum;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public final class IronmanMuseumManager {
	public static final IronmanMuseumManager INSTANCE = new IronmanMuseumManager();

	private final Map<Screen, IronmanMuseumOverlay> overlays = new WeakHashMap<>();

	private IronmanMuseumManager() {
	}

	public void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (!(screen instanceof AbstractContainerScreen<?> container)) {
				return;
			}

			if (this.overlays.containsKey(screen)) {
				return;
			}

			if (!SkyBlockTracker.INSTANCE.isInSkyBlock()) {
				return;
			}

			if (!UndefinedSBConfig.IMUSEUM_ENABLED.get() || !UndefinedSBConfig.IMUSEUM_OPEN_ON_MUSEUM.get()) {
				return;
			}

			String title = ChatFormatting.stripFormatting(container.getTitle().getString());

			if (title == null || !title.toLowerCase(Locale.ROOT).contains("museum")) {
				return;
			}

			IronmanMuseumOverlay overlay = new IronmanMuseumOverlay();
			this.overlays.put(screen, overlay);
			overlay.register(screen);
			ScreenEvents.remove(screen).register(s -> this.overlays.remove(s));
		});
	}
}
