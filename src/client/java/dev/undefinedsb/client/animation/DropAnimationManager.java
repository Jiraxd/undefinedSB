package dev.undefinedsb.client.animation;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropFormat;
import dev.undefinedsb.drops.DropRegistry;
import dev.undefinedsb.drops.DropSettings;
import dev.undefinedsb.drops.DropTier;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class DropAnimationManager {
	public static final DropAnimationManager INSTANCE = new DropAnimationManager();

	private static final int MAX_QUEUE = 8;
	private static final long DEDUPE_NANOS = 2_500_000_000L;
	private static final int CARD_BACKGROUND = 0xF00E1117;
	private static final int CARD_SHADOW = 0x66000000;
	private static final int TEXT_COLOR = 0xFFE5E7EB;
	private static final int VALUE_COLOR = 0xFFFDE68A;
	private static final int MUTED_COLOR = 0xFF94A3B8;

	private final Deque<PendingDrop> queue = new ArrayDeque<>();
	private final Map<String, Long> lastTriggered = new HashMap<>();
	private DropAnimation active;

	private DropAnimationManager() {
	}

	public void register() {
		HudElementRegistry.addLast(UndefinedSB.id("rare_drop_animation"), DropAnimationManager::render);
	}

	public void trigger(DropDefinition drop, int amount) {
		if (!UndefinedSBConfig.RARE_DROPS_ENABLED.get() || !DropSettings.isEnabled(drop)) {
			return;
		}

		DropTier tier = DropRegistry.INSTANCE.tierOf(drop);

		if (tier == DropTier.NONE) {
			tier = DropTier.CORNER;
		}

		long now = System.nanoTime();
		Long last = this.lastTriggered.get(drop.id());

		if (last != null && now - last < DEDUPE_NANOS) {
			return;
		}

		this.lastTriggered.put(drop.id(), now);
		this.submit(new PendingDrop(drop, Math.max(1, amount), tier));
	}

	public void preview(DropDefinition drop, DropTier forcedTier) {
		DropTier tier = forcedTier != null ? forcedTier : DropRegistry.INSTANCE.tierOf(drop);

		if (tier == DropTier.NONE) {
			tier = DropTier.CORNER;
		}

		this.queue.clear();
		this.start(new PendingDrop(drop, 1, tier));
	}

	public boolean hasActiveAnimation() {
		return this.active != null;
	}

	private void submit(PendingDrop pending) {
		if (this.active == null) {
			this.start(pending);
			return;
		}

		if (pending.tier() == DropTier.CENTER && this.active.tier() != DropTier.CENTER) {
			this.start(pending);
			return;
		}

		if (this.queue.size() >= MAX_QUEUE) {
			this.queue.removeLast();
		}

		this.queue.addLast(pending);
	}

	private void start(PendingDrop pending) {
		this.active = new DropAnimation(pending.drop(), pending.amount(), pending.tier());

		if (UndefinedSBConfig.RARE_DROP_SOUND.get()) {
			this.playSound(pending.tier());
		}
	}

	private void playSound(DropTier tier) {
		SoundEvent sound;
		float pitch;
		float volume;

		switch (tier) {
			case LARGE -> {
				sound = SoundEvents.PLAYER_LEVELUP;
				pitch = 1.15F;
				volume = 0.5F;
			}
			case CENTER -> {
				sound = SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
				pitch = 1.0F;
				volume = 0.7F;
			}
			default -> {
				sound = SoundEvents.EXPERIENCE_ORB_PICKUP;
				pitch = 1.2F;
				volume = 0.45F;
			}
		}

		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		INSTANCE.renderActive(graphics);
	}

	private void renderActive(GuiGraphicsExtractor graphics) {
		if (Minecraft.getInstance().gui.screen() != null) {
			if (this.active != null) {
				this.active.pause();
			}

			return;
		}

		long now = System.nanoTime();

		if (this.active == null) {
			if (!this.queue.isEmpty()) {
				this.start(this.queue.pollFirst());
			} else {
				return;
			}
		}

		this.active.advance(now);

		if (this.active.elapsedNanos() >= this.active.durationNanos()) {
			this.active = null;

			if (!this.queue.isEmpty()) {
				this.start(this.queue.pollFirst());
			} else {
				return;
			}

			this.active.advance(now);

			if (this.active.elapsedNanos() >= this.active.durationNanos()) {
				return;
			}
		}

		renderCard(graphics, this.active, this.active.elapsedNanos(), this.active.durationNanos());
	}

	private static void renderCard(GuiGraphicsExtractor graphics, DropAnimation animation, long elapsedNanos, long durationNanos) {
		DropDefinition drop = animation.drop();
		DropTier tier = animation.tier();
		int guiWidth = graphics.guiWidth();
		int guiHeight = graphics.guiHeight();
		long elapsedMs = elapsedNanos / 1_000_000L;
		long durationMs = durationNanos / 1_000_000L;
		float progress = Math.max(0.0F, Math.min(1.0F, elapsedNanos / (float) durationNanos));
		float intro = clamp01(elapsedMs / 240.0F);
		float outro = clamp01((durationMs - elapsedMs) / 200.0F);
		Font font = Minecraft.getInstance().font;

		if (tier == DropTier.CENTER) {
			float dim = (float) Math.sin(Math.PI * Math.min(1.0F, elapsedMs / 850.0F));
			int dimAlpha = (int) (0x55 * dim) << 24;

			if (dimAlpha != 0) {
				graphics.fill(0, 0, guiWidth, guiHeight, dimAlpha);
			}
		}

		int cardWidth;
		int cardHeight;
		int scale;
		int x;
		int y;

		switch (tier) {
			case CENTER -> {
				cardWidth = Math.min(guiWidth - 16, 340);
				cardHeight = Math.min(guiHeight - 16, 204);
				scale = Math.max(2, Math.min(4, Math.min((cardWidth - 24) / 36, (cardHeight - 86) / 24)));
				x = (guiWidth - cardWidth) / 2;
				y = (guiHeight - cardHeight) / 2 + Math.round((1.0F - easeOut(intro)) * 20.0F) - Math.round((1.0F - easeOut(outro)) * 10.0F);
			}
			case LARGE -> {
				cardWidth = Math.min(guiWidth - 12, 300);
				cardHeight = 84;
				scale = 3;
				x = guiWidth - cardWidth - 8 + Math.round((1.0F - easeOut(intro)) * (cardWidth + 12.0F)) + Math.round((1.0F - easeOut(outro)) * (cardWidth + 12.0F));
				y = 8;
			}
			default -> {
				cardWidth = Math.min(guiWidth - 12, 214);
				cardHeight = 60;
				scale = 2;
				x = guiWidth - cardWidth - 8 + Math.round((1.0F - easeOut(intro)) * (cardWidth + 12.0F)) + Math.round((1.0F - easeOut(outro)) * (cardWidth + 12.0F));
				y = 8;
			}
		}

		int accent = tier.accentColor();
		int light = tier.lightColor();
		int sceneWidth = 36 * scale;
		int sceneHeight = 24 * scale;

		graphics.fill(x + 2, y + 2, x + cardWidth + 2, y + cardHeight + 2, CARD_SHADOW);
		graphics.fill(x, y, x + cardWidth, y + cardHeight, CARD_BACKGROUND);
		graphics.outline(x, y, cardWidth, cardHeight, accent);
		graphics.fill(x, y, x + cardWidth, y + 2, accent);

		if (tier == DropTier.CENTER) {
			renderCenterCard(graphics, font, animation, x, y, cardWidth, cardHeight, scale, sceneWidth, sceneHeight, accent, light, progress, elapsedMs);
		} else if (tier == DropTier.LARGE) {
			renderLargeCard(graphics, font, animation, x, y, cardWidth, cardHeight, scale, sceneWidth, sceneHeight, accent, light, progress);
		} else {
			renderCornerCard(graphics, font, animation, x, y, cardWidth, cardHeight, scale, sceneWidth, sceneHeight, accent, light, progress);
		}
	}

	private static void renderCornerCard(
			GuiGraphicsExtractor graphics,
			Font font,
			DropAnimation animation,
			int x,
			int y,
			int cardWidth,
			int cardHeight,
			int scale,
			int sceneWidth,
			int sceneHeight,
			int accent,
			int light,
			float progress
	) {
		DropDefinition drop = animation.drop();
		int sceneX = x + 6;
		int sceneY = y + (cardHeight - sceneHeight) / 2;
		int textX = sceneX + sceneWidth + 7;
		int textWidth = x + cardWidth - textX - 5;
		DropSceneRenderer.render(graphics, drop.scene(), sceneX, sceneY, scale, progress, animation.tier());
		graphics.text(font, animation.tier().banner(), textX, y + 8, accent, true);
		graphics.text(font, fit(font, drop.name(), textWidth), textX, y + 21, TEXT_COLOR, true);
		graphics.text(font, valueText(animation), textX, y + 34, VALUE_COLOR, true);
		graphics.text(font, drop.category().label(), textX, y + 47, MUTED_COLOR, false);
	}

	private static void renderLargeCard(
			GuiGraphicsExtractor graphics,
			Font font,
			DropAnimation animation,
			int x,
			int y,
			int cardWidth,
			int cardHeight,
			int scale,
			int sceneWidth,
			int sceneHeight,
			int accent,
			int light,
			float progress
	) {
		DropDefinition drop = animation.drop();
		int sceneX = x + 8;
		int sceneY = y + (cardHeight - sceneHeight) / 2;
		int textX = sceneX + sceneWidth + 8;
		int textWidth = x + cardWidth - textX - 6;
		DropSceneRenderer.render(graphics, drop.scene(), sceneX, sceneY, scale, progress, animation.tier());
		graphics.text(font, animation.tier().banner(), textX, y + 11, accent, true);
		graphics.text(font, fit(font, drop.name(), textWidth), textX, y + 26, TEXT_COLOR, true);
		graphics.text(font, valueText(animation), textX, y + 42, VALUE_COLOR, true);
		graphics.text(font, drop.category().label(), textX, y + 58, MUTED_COLOR, false);
		int sparkleFrame = (int) (progress * 40.0F);

		for (int i = 0; i < 4; i++) {
			if ((sparkleFrame + i) % 3 == 0) {
				int sx = x + cardWidth - 8 - i * 5;
				int sy = y + 4 + (i % 2) * 2;
				graphics.fill(sx, sy, sx + 1, sy + 1, light);
			}
		}
	}

	private static void renderCenterCard(
			GuiGraphicsExtractor graphics,
			Font font,
			DropAnimation animation,
			int x,
			int y,
			int cardWidth,
			int cardHeight,
			int scale,
			int sceneWidth,
			int sceneHeight,
			int accent,
			int light,
			float progress,
			long elapsedMs
	) {
		DropDefinition drop = animation.drop();
		int centerX = x + cardWidth / 2;
		int sceneX = x + (cardWidth - sceneWidth) / 2;
		int sceneY = y + 24;
		drawScaledCenteredText(graphics, font, animation.tier().banner(), centerX, y + 9, accent, 1.0F);
		DropSceneRenderer.render(graphics, drop.scene(), sceneX, sceneY, scale, progress, animation.tier());
		String name = drop.name();
		float nameScale = font.width(name) * 2 <= cardWidth - 16 ? 2.0F : 1.0F;

		if (nameScale == 1.0F) {
			name = fit(font, name, cardWidth - 16);
		}

		int nameY = sceneY + sceneHeight + 8;
		drawScaledCenteredText(graphics, font, name, centerX, nameY, TEXT_COLOR, nameScale);
		int valueY = nameY + (nameScale > 1.0F ? 21 : 12);
		drawScaledCenteredText(graphics, font, valueText(animation), centerX, valueY, VALUE_COLOR, 1.0F);
		drawScaledCenteredText(graphics, font, drop.category().label() + " drop", centerX, valueY + 12, MUTED_COLOR, 1.0F);
		int pulse = (int) ((Math.sin(elapsedMs / 110.0) + 1.0) * 0.5 * 3.0 + 1.0);

		for (int i = 0; i < pulse; i++) {
			graphics.fill(x + 8 + i * 6, y + cardHeight - 7, x + 11 + i * 6, y + cardHeight - 6, light);
			graphics.fill(x + cardWidth - 11 - i * 6, y + cardHeight - 7, x + cardWidth - 8 - i * 6, y + cardHeight - 6, light);
		}
	}

	private static void drawScaledCenteredText(GuiGraphicsExtractor graphics, Font font, String text, int centerX, int y, int color, float scale) {
		if (scale == 1.0F) {
			graphics.centeredText(font, text, centerX, y, color);
			return;
		}

		graphics.pose().pushMatrix();
		graphics.pose().translate(centerX, y);
		graphics.pose().scale(scale, scale);
		graphics.centeredText(font, text, 0, 0, color);
		graphics.pose().popMatrix();
	}

	private static String valueText(DropAnimation animation) {
		String coins = DropFormat.compactCoins(animation.drop().value()) + " coins";
		return animation.amount() > 1 ? "x" + animation.amount() + "  " + coins : coins;
	}

	private static String fit(Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}

		String ellipsis = "...";
		int allowed = maxWidth - font.width(ellipsis);

		if (allowed <= 0) {
			return ellipsis;
		}

		return font.plainSubstrByWidth(text, allowed) + ellipsis;
	}

	private static float clamp01(float value) {
		return Math.max(0.0F, Math.min(1.0F, value));
	}

	private static float easeOut(float value) {
		float inverted = 1.0F - value;
		return 1.0F - inverted * inverted;
	}

	private record PendingDrop(DropDefinition drop, int amount, DropTier tier) {
	}
}
