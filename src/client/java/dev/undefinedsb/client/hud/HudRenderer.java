package dev.undefinedsb.client.hud;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class HudRenderer {
	private static final int PADDING = 5;
	private static final int ACCENT_WIDTH = 2;
	private static final int LINE_HEIGHT = 10;
	private static final int LINE_GAP = 1;

	private static final int BACKGROUND_COLOR = 0xC80E1117;
	private static final int BORDER_COLOR = 0x8038BDF8;
	private static final int ACCENT_COLOR = 0xFF38BDF8;
	private static final int TITLE_COLOR = 0xFF7DD3FC;
	private static final int LOCATION_COLOR = 0xFFE5E7EB;

	private HudRenderer() {
	}

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, UndefinedSB.id("hud"), HudRenderer::render);
	}

	private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		UndefinedSBConfig config = UndefinedSBConfig.INSTANCE;
		SkyBlockTracker tracker = SkyBlockTracker.INSTANCE;

		if (!config.hudEnabled || !tracker.isInSkyBlock()) {
			return;
		}

		Minecraft client = Minecraft.getInstance();

		if (client.player == null) {
			return;
		}

		Font font = client.font;
		String title = UndefinedSB.MOD_NAME;
		String location = tracker.getLocation();

		if (location == null || location.isBlank()) {
			location = "SkyBlock";
		}

		int hudX = Math.max(0, config.hudX);
		int hudY = Math.max(0, config.hudY);
		int contentX = hudX + ACCENT_WIDTH + PADDING;
		int contentWidth = Math.max(font.width(title), font.width(location));
		int width = ACCENT_WIDTH + PADDING + contentWidth + PADDING;
		int height = PADDING + LINE_HEIGHT + LINE_GAP + LINE_HEIGHT + PADDING;
		int titleY = hudY + PADDING;
		int locationY = titleY + LINE_HEIGHT + LINE_GAP;

		graphics.fill(hudX, hudY, hudX + width, hudY + height, BACKGROUND_COLOR);
		graphics.outline(hudX, hudY, width, height, BORDER_COLOR);
		graphics.fill(hudX, hudY, hudX + ACCENT_WIDTH, hudY + height, ACCENT_COLOR);
		graphics.text(font, title, contentX, titleY, TITLE_COLOR, true);
		graphics.text(font, location, contentX, locationY, LOCATION_COLOR, true);
	}
}
