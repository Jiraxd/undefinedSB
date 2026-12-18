package dev.undefinedsb.client.animation;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropRegistry;
import dev.undefinedsb.drops.DropSettings;
import dev.undefinedsb.drops.DropTier;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class DropAnimationManager {
	public static final DropAnimationManager INSTANCE = new DropAnimationManager();

	private static final int MAX_QUEUE = 16;
	private static final long DEDUPE_NANOS = 2_500_000_000L;

	private final Deque<PendingDrop> queue = new ArrayDeque<>();
	private final Map<String, Long> lastTriggered = new HashMap<>();
	private DropAnimation active;
	private boolean previewPlaying;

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
		this.submit(new PendingDrop(drop, Math.max(1, amount), tier, false));
	}

	public void preview(DropDefinition drop, DropTier forcedTier) {
		DropTier tier = forcedTier != null ? forcedTier : DropRegistry.INSTANCE.tierOf(drop);

		if (tier == DropTier.NONE) {
			tier = DropTier.CORNER;
		}

		this.queue.clear();
		this.start(new PendingDrop(drop, 1, tier, true));
	}

	public boolean hasActiveAnimation() {
		return this.active != null;
	}

	private void submit(PendingDrop pending) {
		if (this.active == null) {
			this.start(pending);
			return;
		}

		if (this.queue.size() < MAX_QUEUE) {
			this.queue.addLast(pending);
		}
	}

	private void start(PendingDrop pending) {
		this.active = new DropAnimation(pending.drop(), pending.amount(), pending.tier());
		this.previewPlaying = pending.preview();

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
			if (this.active != null && !this.previewPlaying) {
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
			this.previewPlaying = false;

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

		renderActiveVisual(graphics, this.active);
	}

	public void renderOverlay(GuiGraphicsExtractor graphics) {
		if (this.active == null || !this.previewPlaying) {
			return;
		}

		long now = System.nanoTime();
		this.active.advance(now);

		if (this.active.elapsedNanos() >= this.active.durationNanos()) {
			this.active = null;
			this.previewPlaying = false;
			return;
		}

		renderActiveVisual(graphics, this.active);
	}

	private static void renderActiveVisual(GuiGraphicsExtractor graphics, DropAnimation animation) {
		DropTier tier = animation.tier();
		int guiWidth = graphics.guiWidth();
		int guiHeight = graphics.guiHeight();
		long elapsedMs = animation.elapsedNanos() / 1_000_000L;
		long durationMs = animation.durationNanos() / 1_000_000L;
		float progress = clamp01(elapsedMs / 1500.0F);
		float timeSeconds = elapsedMs / 1000.0F;
		float intro = clamp01(elapsedMs / 220.0F);
		float outro = clamp01((durationMs - elapsedMs) / 200.0F);
		int baseScale = tier == DropTier.CENTER ? 4 : (tier == DropTier.LARGE ? 3 : 2);
		float globalScale = UndefinedSBConfig.UI_GLOBAL_SCALE.get() / 100.0F;
		float itemScale = tier == DropTier.CENTER
				? UndefinedSBConfig.RARE_DROP_CENTER_SCALE.get() / 100.0F
				: UndefinedSBConfig.RARE_DROP_CORNER_SCALE.get() / 100.0F;
		float uiScale = Math.max(0.05F, globalScale * itemScale);
		int visualWidth = Math.round(DropSceneRenderer.CANVAS_WIDTH * baseScale * uiScale);
		int textHeight = tier == DropTier.CENTER ? 34 : 24;
		int visualHeight = Math.round((DropSceneRenderer.CANVAS_HEIGHT * baseScale + textHeight) * uiScale);
		int x;
		int y;

		if (tier == DropTier.CENTER) {
			x = (guiWidth - visualWidth) / 2 + UndefinedSBConfig.RARE_DROP_CENTER_X.get();
			y = (guiHeight - visualHeight) / 2 + UndefinedSBConfig.RARE_DROP_CENTER_Y.get();
			y += Math.round((1.0F - easeOut(intro)) * 16.0F) - Math.round((1.0F - easeOut(outro)) * 10.0F);
		} else {
			x = guiWidth - visualWidth - UndefinedSBConfig.RARE_DROP_CORNER_X.get();
			y = UndefinedSBConfig.RARE_DROP_CORNER_Y.get();
			int slide = Math.round((1.0F - easeOut(intro)) * (visualWidth + 16.0F) + (1.0F - easeOut(outro)) * (visualWidth + 16.0F));
			x += slide;
		}

		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(uiScale, uiScale);
		graphics.pose().translate(-x, -y);
		DropSceneRenderer.render(graphics, animation.drop(), animation.amount(), x, y, baseScale, progress, timeSeconds, tier);
		graphics.pose().popMatrix();
	}

	private static float clamp01(float value) {
		return Math.max(0.0F, Math.min(1.0F, value));
	}

	private static float easeOut(float value) {
		float inverted = 1.0F - clamp01(value);
		return 1.0F - inverted * inverted;
	}

	private record PendingDrop(DropDefinition drop, int amount, DropTier tier, boolean preview) {
	}
}
