package dev.undefinedsb.client.imuseum;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public final class IronmanOverlayManager {
	public static final IronmanOverlayManager INSTANCE = new IronmanOverlayManager();

	private final Map<Screen, IronmanMuseumOverlay> overlays = new WeakHashMap<>();

	private IronmanOverlayManager() {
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

			String title = ChatFormatting.stripFormatting(container.getTitle().getString());

			if (title == null) {
				return;
			}

			String lower = title.toLowerCase(Locale.ROOT);
			IronmanFeature feature;

			if (lower.contains("museum")) {
				feature = IronmanFeatures.MUSEUM;
			} else if (lower.contains("accessory bag") || lower.contains("accessories")) {
				feature = IronmanFeatures.ACCESSORIES;
			} else {
				return;
			}

			if (!feature.enabled.get() || !feature.openOnScreen.get()) {
				return;
			}

			IronmanMuseumOverlay overlay = new IronmanMuseumOverlay(feature);
			this.overlays.put(screen, overlay);
			overlay.register(screen);
			ScreenEvents.remove(screen).register(s -> this.overlays.remove(s));
		});
	}
}
