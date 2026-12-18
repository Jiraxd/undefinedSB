package dev.undefinedsb.client.animation;

import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropFormat;
import dev.undefinedsb.drops.DropScene;
import dev.undefinedsb.drops.DropTier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;

public final class DropSceneRenderer {
	public static final int CANVAS_WIDTH = 48;
	public static final int CANVAS_HEIGHT = 36;

	private static final float ACTION_END = 0.58F;
	private static final float REVEAL_START = 0.54F;
	private static final float REVEAL_END = 0.84F;
	private static final float TEXT_START = REVEAL_START;

	private static final int WHITE = 0xFFFFFFFF;
	private static final int TEXT_COLOR = 0xFFE5E7EB;
	private static final int MUTED = 0xFF94A3B8;
	private static final int VALUE_COLOR = 0xFFFDE68A;

	private static final int STONE = 0xFF7C8799;
	private static final int STONE_LIGHT = 0xFFA4B0C2;
	private static final int STONE_DARK = 0xFF495468;
	private static final int DIRT = 0xFF8B5A2B;
	private static final int DIRT_DARK = 0xFF5C3A1A;
	private static final int WOOD = 0xFF9A6B3F;
	private static final int WOOD_DARK = 0xFF5B3A1E;
	private static final int LEAF = 0xFF3F8B3D;
	private static final int LEAF_LIGHT = 0xFF6BC45C;
	private static final int WATER = 0xFF2F7DE1;
	private static final int WATER_LIGHT = 0xFF8CC8FF;
	private static final int WATER_DARK = 0xFF1D4FA8;
	private static final int STEEL = 0xFFD7DEE8;
	private static final int STEEL_DARK = 0xFF8C97A8;
	private static final int GOLD = 0xFFF7C948;
	private static final int GOLD_DARK = 0xFFB8860B;
	private static final int SLIME = 0xFF8B5CF6;
	private static final int SLIME_DARK = 0xFF5B21B6;

	private DropSceneRenderer() {
	}

	public static void render(GuiGraphicsExtractor graphics, DropDefinition drop, int amount, int ox, int oy, int scale, float progress, float timeSeconds, DropTier tier) {
		float p = clamp(progress);
		SkinVisual skin = currentSkin();

		switch (drop.scene()) {
			case FISHING -> renderFishing(graphics, drop, skin, ox, oy, scale, p, timeSeconds, tier);
			case MINING -> renderMining(graphics, drop, skin, ox, oy, scale, p, timeSeconds, tier);
			case FARMING -> renderFarming(graphics, drop, skin, ox, oy, scale, p, timeSeconds, tier);
			case FORAGING -> renderForaging(graphics, drop, skin, ox, oy, scale, p, timeSeconds, tier);
			case COMBAT -> renderCombat(graphics, drop, skin, ox, oy, scale, p, timeSeconds, tier);
			case CHEST -> renderChest(graphics, drop, skin, ox, oy, scale, p, timeSeconds, tier);
		}

		renderText(graphics, drop, amount, ox, oy, scale, p, tier);
	}

	private static void renderMining(GuiGraphicsExtractor g, DropDefinition drop, SkinVisual skin, int ox, int oy, int s, float p, float time, DropTier tier) {
		int bx = 30;
		int by = 21;

		if (p < ACTION_END) {
			drawStoneBlock(g, ox, oy, s, bx, by, 8, 8, tier);
			float damage = phase(p, 0.08F, ACTION_END);
			int crackCount = Math.min(7, (int) (damage * 8.0F));
			int[][] cracks = {{3, 2}, {4, 3}, {3, 4}, {5, 4}, {4, 5}, {2, 5}, {5, 6}};

			for (int i = 0; i < crackCount && i < cracks.length; i++) {
				rect(g, ox, oy, s, bx + cracks[i][0], by + cracks[i][1], 1, 1, 0xFF1A2230);
			}

			if (damage > 0.3F) {
				int sparkX = bx + 4 + ((int) (p * 80.0F) % 3 - 1);
				int sparkY = by + 2 + ((int) (p * 60.0F) % 4);
				rect(g, ox, oy, s, sparkX, sparkY, 1, 1, tier == DropTier.NONE ? WHITE : tier.lightColor());
			}
		} else {
			drawBurst(g, ox, oy, s, bx + 4, by + 4, p, ACTION_END, 0.88F, tier == DropTier.NONE ? WHITE : tier.lightColor(), tier == DropTier.NONE ? STONE_LIGHT : tier.accentColor(), 8);
		}

		drawPerson(g, skin, ox, oy, s, DropScene.MINING, p);
		drawRevealedItem(g, drop, ox, oy, s, p, time, tier, 34, 24, 10);
	}

	private static void renderFarming(GuiGraphicsExtractor g, DropDefinition drop, SkinVisual skin, int ox, int oy, int s, float p, float time, DropTier tier) {
		int bx = 30;
		int by = 27;
		rect(g, ox, oy, s, bx, by, 8, 7, DIRT);
		rect(g, ox, oy, s, bx, by, 8, 1, 0xFFB98550);
		rect(g, ox, oy, s, bx, by + 6, 8, 1, DIRT_DARK);
		float cut = phase(p, 0.1F, 0.55F);
		int[] stalks = {31, 34, 37};

		for (int i = 0; i < stalks.length; i++) {
			int x = stalks[i];
			boolean cutNow = cut > (i + 1) * 0.26F + 0.08F;

			if (!cutNow) {
				rect(g, ox, oy, s, x, 18, 1, 9, LEAF_LIGHT);
				rect(g, ox, oy, s, x - 1, 21, 1, 2, LEAF);
				rect(g, ox, oy, s, x + 1, 23, 1, 2, LEAF);
				rect(g, ox, oy, s, x - 1, 16, 3, 2, GOLD);
				rect(g, ox, oy, s, x, 15, 1, 1, WHITE);
			} else if (p < ACTION_END + 0.08F) {
				float fly = phase(p, 0.1F + i * 0.1F, 0.62F);
				int px = x + (i % 2 == 0 ? 2 : -2);
				int py = Math.max(6, 16 - (int) (fly * 10.0F));
				rect(g, ox, oy, s, px, py, 2, 1, GOLD);
			}
		}

		drawPerson(g, skin, ox, oy, s, DropScene.FARMING, p);
		drawRevealedItem(g, drop, ox, oy, s, p, time, tier, 34, 23, 9);
	}

	private static void renderForaging(GuiGraphicsExtractor g, DropDefinition drop, SkinVisual skin, int ox, int oy, int s, float p, float time, DropTier tier) {
		int bx = 30;
		int by = 16;
		int bw = 8;
		int bh = 16;

		if (p < ACTION_END) {
			rect(g, ox, oy, s, bx, by, bw, bh, WOOD);
			rect(g, ox, oy, s, bx, by, 1, bh, 0xFFB68450);
			rect(g, ox, oy, s, bx + bw - 1, by, 1, bh, WOOD_DARK);
			rect(g, ox, oy, s, bx + 3, by + 2, 1, 10, WOOD_DARK);
			rect(g, ox, oy, s, bx + 5, by + 5, 1, 8, WOOD_DARK);
			float damage = phase(p, 0.1F, ACTION_END);
			int marks = (int) (damage * 5.0F);

			for (int i = 0; i < marks; i++) {
				rect(g, ox, oy, s, bx + 2 + (i % 3), by + 7 + i * 2 % 8, 1, 1, 0xFF2E1B0C);
			}

			if (damage > 0.25F) {
				int frame = (int) (p * 70.0F);
				int[] chipX = {34, 36, 33, 37};
				int[] chipY = {20, 17, 15, 22};

				for (int i = 0; i < chipX.length; i++) {
					if ((frame + i) % 3 != 0) {
						rect(g, ox, oy, s, chipX[i], chipY[i], 1, 1, i % 2 == 0 ? GOLD : WOOD);
					}
				}
			}
		} else {
			drawBurst(g, ox, oy, s, bx + 4, by + 9, p, ACTION_END, 0.88F, tier == DropTier.NONE ? WHITE : tier.lightColor(), WOOD_DARK, 9);
		}

		rect(g, ox, oy, s, 28, 10, 2, 4, LEAF_LIGHT);
		rect(g, ox, oy, s, 39, 9, 2, 4, LEAF);
		drawPerson(g, skin, ox, oy, s, DropScene.FORAGING, p);
		drawRevealedItem(g, drop, ox, oy, s, p, time, tier, 34, 23, 9);
	}

	private static void renderCombat(GuiGraphicsExtractor g, DropDefinition drop, SkinVisual skin, int ox, int oy, int s, float p, float time, DropTier tier) {
		int bx = 30;
		int by = 23;
		float slash = phase(p, 0.08F, 0.54F);
		boolean flash = slash > 0.28F && slash < 0.48F;

		if (p < ACTION_END) {
			int body = flash ? WHITE : SLIME;
			int shade = flash ? 0xFFEDE9FE : SLIME_DARK;
			rect(g, ox, oy, s, bx + 1, by, 6, 8, body);
			rect(g, ox, oy, s, bx, by + 2, 8, 4, body);
			rect(g, ox, oy, s, bx + 1, by + 7, 6, 1, shade);
			rect(g, ox, oy, s, bx + 2, by + 2, 2, 2, 0xFF1B1035);
			rect(g, ox, oy, s, bx + 4, by + 2, 2, 2, 0xFF1B1035);
		} else {
			drawBurst(g, ox, oy, s, bx + 4, by + 4, p, ACTION_END, 0.88F, tier == DropTier.NONE ? WHITE : tier.lightColor(), SLIME, 9);
		}

		drawPerson(g, skin, ox, oy, s, DropScene.COMBAT, p);
		drawSlashTrail(g, ox, oy, s, p);
		drawRevealedItem(g, drop, ox, oy, s, p, time, tier, 34, 23, 9);
	}

	private static void renderFishing(GuiGraphicsExtractor g, DropDefinition drop, SkinVisual skin, int ox, int oy, int s, float p, float time, DropTier tier) {
		int poolX = 29;
		int poolY = 29;
		int poolW = 11;
		int poolH = 4;
		rect(g, ox, oy, s, poolX, poolY, poolW, poolH, WATER);
		rect(g, ox, oy, s, poolX, poolY, poolW, 1, WATER_LIGHT);
		rect(g, ox, oy, s, poolX, poolY + poolH - 1, poolW, 1, WATER_DARK);
		int wave = (int) (time * 18.0F);

		for (int x = poolX + 1; x < poolX + poolW - 1; x += 3) {
			if ((x + wave) % 5 < 2) {
				rect(g, ox, oy, s, x, poolY + 1, 2, 1, WATER_LIGHT);
			}
		}

		float bob = phase(p, 0.0F, ACTION_END);
		int bobX = 34;
		int bobY = poolY - 1 + (((int) (time * 16.0F)) % 2);
		int tipX = 26;
		int tipY = 7;
		line(g, ox, oy, s, 19, 20, tipX, tipY, WOOD_DARK);
		rect(g, ox, oy, s, tipX, tipY, 1, 1, WOOD);
		boolean splashTime = splashActive(p);

		if (!splashTime) {
			line(g, ox, oy, s, tipX, tipY, bobX, bobY, 0xFFE2E8F0);
			rect(g, ox, oy, s, bobX, bobY, 1, 2, 0xFFEF4444);
			rect(g, ox, oy, s, bobX, bobY, 1, 1, WHITE);
		} else {
			float splash = phase(p, 0.48F, 0.72F);

			for (int i = 0; i < 7; i++) {
				double angle = Math.PI * (0.15 + i * 0.115);
				int radius = 1 + (int) (splash * 5.0F);
				int px = bobX + (int) Math.round(Math.cos(angle) * radius);
				int py = poolY - (int) Math.round(Math.sin(angle) * radius * 0.7F);
				rect(g, ox, oy, s, px, Math.max(poolY - 6, py), 1, 1, i % 2 == 0 ? WHITE : WATER_LIGHT);
			}
		}

		drawPerson(g, skin, ox, oy, s, DropScene.FISHING, p);
		drawRevealedItem(g, drop, ox, oy, s, p, time, tier, 34, 25, 10);
	}

	private static void renderChest(GuiGraphicsExtractor g, DropDefinition drop, SkinVisual skin, int ox, int oy, int s, float p, float time, DropTier tier) {
		int bx = 29;
		int by = 26;
		float open = easeOut(phase(p, 0.14F, 0.44F));
		int lidLift = Math.round(open * 4.0F);
		rect(g, ox, oy, s, bx, by, 10, 7, WOOD);
		rect(g, ox, oy, s, bx, by, 10, 1, WOOD_DARK);
		rect(g, ox, oy, s, bx, by + 6, 10, 1, WOOD_DARK);
		rect(g, ox, oy, s, bx, by, 1, 7, WOOD_DARK);
		rect(g, ox, oy, s, bx + 9, by, 1, 7, WOOD_DARK);
		rect(g, ox, oy, s, bx + 4, by + 2, 2, 2, GOLD);
		rect(g, ox, oy, s, bx + 4, by + 2, 1, 1, WHITE);
		rect(g, ox, oy, s, bx, by - 3 - lidLift, 10, 3, 0xFFB98550);
		rect(g, ox, oy, s, bx, by - 3 - lidLift, 10, 1, GOLD);
		rect(g, ox, oy, s, bx, by - 3 - lidLift, 1, 3, WOOD_DARK);
		rect(g, ox, oy, s, bx + 9, by - 3 - lidLift, 1, 3, WOOD_DARK);

		if (open > 0.4F && p < REVEAL_END + 0.08F) {
			int frame = (int) (time * 30.0F);

			for (int i = 0; i < 4; i++) {
				if ((frame + i) % 3 != 0) {
					rect(g, ox, oy, s, bx + 1 + i * 2, by - 5 - lidLift - (i % 2), 1, 2, i % 2 == 0 ? WHITE : GOLD);
				}
			}
		}

		drawPerson(g, skin, ox, oy, s, DropScene.CHEST, p);
		drawRevealedItem(g, drop, ox, oy, s, p, time, tier, 34, 27, 9);
	}

	private static void drawRevealedItem(GuiGraphicsExtractor g, DropDefinition drop, int ox, int oy, int s, float p, float time, DropTier tier, int cx, float fromY, float toY) {
		if (p < REVEAL_START) {
			return;
		}

		int itemY = revealY(fromY, toY, p, REVEAL_START, REVEAL_END, tier);
		drawItem(g, drop, cx, itemY, ox, oy, s);
		int radius = tier == DropTier.CENTER ? 9 : (tier == DropTier.LARGE ? 7 : 5);
		drawBurst(g, ox, oy, s, cx, itemY, p, REVEAL_START + 0.02F, 0.86F,
				tier == DropTier.NONE ? WHITE : tier.lightColor(),
				tier == DropTier.NONE ? 0xFF38BDF8 : tier.accentColor(),
				radius);
		drawSparkles(g, ox, oy, s, cx, itemY, p, time, tier);
	}

	private static void drawStoneBlock(GuiGraphicsExtractor g, int ox, int oy, int s, int x, int y, int w, int h, DropTier tier) {
		rect(g, ox, oy, s, x, y, w, h, STONE);
		rect(g, ox, oy, s, x, y, w, 1, STONE_LIGHT);
		rect(g, ox, oy, s, x, y + h - 1, w, 1, STONE_DARK);
		rect(g, ox, oy, s, x, y, 1, h, STONE_LIGHT);
		rect(g, ox, oy, s, x + w - 1, y, 1, h, STONE_DARK);
		int oreMain = tier == DropTier.NONE ? 0xFF38BDF8 : tier.accentColor();
		int oreLight = tier == DropTier.NONE ? 0xFFBAE6FD : tier.lightColor();
		int[][] spots = {{2, 2}, {5, 2}, {3, 4}, {6, 4}, {2, 6}, {5, 6}};

		for (int[] spot : spots) {
			rect(g, ox, oy, s, x + spot[0], y + spot[1], 1, 1, oreMain);
			rect(g, ox, oy, s, x + spot[0] + 1, y + spot[1], 1, 1, oreLight);
		}
	}

	private static void drawPerson(GuiGraphicsExtractor g, SkinVisual skin, int ox, int oy, int s, DropScene scene, float p) {
		int armW = skin.slim() ? 3 : 4;
		int armX = 17;
		// Back arm (screen left)
		skinPart(g, skin, ox, oy, s, 9 - armW, 10, armW, 12, 44, 20, 44, 36);
		// Legs
		skinPart(g, skin, ox, oy, s, 9, 22, 4, 12, 4, 20, 4, 36);
		skinPart(g, skin, ox, oy, s, 13, 22, 4, 12, 20, 52, 4, 52);
		// Body
		skinPart(g, skin, ox, oy, s, 9, 10, 8, 12, 20, 20, 20, 36);
		// Head
		skinPart(g, skin, ox, oy, s, 9, 2, 8, 8, 8, 8, 40, 8);
		// Action arm (screen right) rotates around the shoulder
		float pivotX = armX + armW / 2.0F;
		float pivotY = 11.0F;
		float angle = armAngle(scene, p);
		float pivotPx = ox + pivotX * s;
		float pivotPy = oy + pivotY * s;
		g.pose().pushMatrix();
		g.pose().translate(pivotPx, pivotPy);
		g.pose().rotate(angle);
		g.pose().translate(-pivotPx, -pivotPy);
		skinPart(g, skin, ox, oy, s, armX, 10, armW, 12, 36, 52, 52, 52);

		if (scene != DropScene.FISHING && scene != DropScene.CHEST) {
			drawTool(g, ox, oy, s, scene, armX + armW / 2.0F, 20.5F);
		}

		g.pose().popMatrix();
	}

	private static float armAngle(DropScene scene, float p) {
		float action = phase(p, 0.06F, 0.54F);

		if (scene == DropScene.FISHING) {
			return -0.35F + (float) Math.sin(action * Math.PI * 2.0F) * 0.05F;
		}

		if (scene == DropScene.CHEST) {
			float open = easeOut(phase(p, 0.1F, 0.45F));
			return -0.25F - open * 0.8F;
		}

		int swings = scene == DropScene.FARMING ? 2 : 3;
		float swing = (float) Math.abs(Math.sin(action * Math.PI * swings));
		return -0.15F - swing * 1.2F;
	}

	private static void drawTool(GuiGraphicsExtractor g, int ox, int oy, int s, DropScene scene, float handX, float handY) {
		int hx = Math.round(handX);
		int hy = Math.round(handY);

		switch (scene) {
			case MINING -> {
				line(g, ox, oy, s, hx, hy, hx + 8, hy - 3, WOOD_DARK);
				line(g, ox, oy, s, hx + 5, hy - 7, hx + 11, hy - 3, STEEL);
				line(g, ox, oy, s, hx + 6, hy - 8, hx + 10, hy - 5, STEEL_DARK);
				rect(g, ox, oy, s, hx + 8, hy - 4, 1, 1, WHITE);
			}
			case FARMING -> {
				line(g, ox, oy, s, hx, hy, hx + 9, hy - 2, WOOD_DARK);
				line(g, ox, oy, s, hx + 8, hy - 4, hx + 12, hy - 2, STEEL);
				line(g, ox, oy, s, hx + 9, hy - 4, hx + 12, hy - 3, STEEL_DARK);
			}
			case FORAGING -> {
				line(g, ox, oy, s, hx, hy, hx + 8, hy - 3, WOOD_DARK);
				rect(g, ox, oy, s, hx + 7, hy - 7, 4, 4, STEEL);
				rect(g, ox, oy, s, hx + 10, hy - 6, 1, 4, STEEL_DARK);
				rect(g, ox, oy, s, hx + 8, hy - 7, 2, 1, WHITE);
			}
			case COMBAT -> {
				line(g, ox, oy, s, hx, hy, hx + 3, hy - 5, WOOD_DARK);
				line(g, ox, oy, s, hx + 2, hy - 4, hx + 10, hy - 9, STEEL);
				line(g, ox, oy, s, hx + 3, hy - 3, hx + 10, hy - 8, STEEL_DARK);
				line(g, ox, oy, s, hx + 1, hy - 6, hx + 5, hy - 3, GOLD);
			}
			default -> {
			}
		}
	}

	private static void drawSlashTrail(GuiGraphicsExtractor g, int ox, int oy, int s, float p) {
		float slash = phase(p, 0.08F, 0.54F);

		if (slash <= 0.05F || slash >= 0.9F) {
			return;
		}

		int centerX = 25;
		int centerY = 15;
		int radius = 12;

		for (int i = 0; i < 4; i++) {
			double angle = -0.7 + slash * 1.5 + i * 0.12;
			int px = centerX + (int) Math.round(Math.cos(angle) * radius);
			int py = centerY + (int) Math.round(Math.sin(angle) * radius);
			rect(g, ox, oy, s, px, py, 1, 1, i % 2 == 0 ? WHITE : 0xFF67E8F9);
		}
	}

	private static void drawBurst(GuiGraphicsExtractor g, int ox, int oy, int s, int cx, int cy, float p, float start, float end, int color, int innerColor, int radiusMax) {
		float burst = phase(p, start, end);

		if (burst <= 0.0F || burst >= 1.0F) {
			return;
		}

		int radius = 2 + (int) (burst * radiusMax);

		for (int i = 0; i < 8; i++) {
			double angle = i * Math.PI / 4.0 + 0.2;
			int px = cx + (int) Math.round(Math.cos(angle) * radius);
			int py = cy + (int) Math.round(Math.sin(angle) * radius * 0.72);
			rect(g, ox, oy, s, px, py, 1, 1, i % 2 == 0 ? color : innerColor);

			if (i % 2 == 0 && radius > 4) {
				int trailX = cx + (int) Math.round(Math.cos(angle) * (radius - 2));
				int trailY = cy + (int) Math.round(Math.sin(angle) * (radius - 2) * 0.72);
				rect(g, ox, oy, s, trailX, trailY, 1, 1, color);
			}
		}
	}

	private static void drawSparkles(GuiGraphicsExtractor g, int ox, int oy, int s, int cx, int cy, float p, float time, DropTier tier) {
		if (p < 0.7F) {
			return;
		}

		int frame = (int) (time * 24.0F);
		int[][] positions = {{-7, -4}, {7, -4}, {-6, 4}, {6, 4}, {0, -7}, {-1, 6}};
		int sparkleColor = tier == DropTier.NONE ? WHITE : tier.lightColor();

		for (int i = 0; i < positions.length; i++) {
			int f = (frame + i * 2) % 4;

			if (f == 0 || f == 2) {
				int x = cx + positions[i][0];
				int y = cy + positions[i][1];
				rect(g, ox, oy, s, x, y, 1, 1, WHITE);

				if (f == 0) {
					rect(g, ox, oy, s, x - 1, y, 1, 1, sparkleColor);
					rect(g, ox, oy, s, x + 1, y, 1, 1, sparkleColor);
					rect(g, ox, oy, s, x, y - 1, 1, 1, sparkleColor);
					rect(g, ox, oy, s, x, y + 1, 1, 1, sparkleColor);
				}
			}
		}
	}

	private static void drawItem(GuiGraphicsExtractor g, DropDefinition drop, int cx, int cy, int ox, int oy, int s) {
		ItemStack stack = drop.iconStack();

		if (stack.isEmpty()) {
			return;
		}

		float itemScale = s / 2.0F;
		int px = ox + Math.round((cx - 4.0F) * s);
		int py = oy + Math.round((cy - 4.0F) * s);
		g.pose().pushMatrix();
		g.pose().translate(px, py);
		g.pose().scale(itemScale, itemScale);
		g.fakeItem(stack, 0, 0);
		g.pose().popMatrix();
	}

	private static void renderText(GuiGraphicsExtractor g, DropDefinition drop, int amount, int ox, int oy, int s, float p, DropTier tier) {
		if (p < TEXT_START) {
			return;
		}

		Font font = Minecraft.getInstance().font;
		int centerX = ox + (CANVAS_WIDTH / 2) * s;
		int baseY = oy + CANVAS_HEIGHT * s + 2;
		String name = drop.name();
		float nameScale = 1.0F;

		if (tier == DropTier.CENTER && font.width(name) * 2 + 16 <= g.guiWidth()) {
			nameScale = 2.0F;
		}

		int nameColor = tier == DropTier.NONE ? TEXT_COLOR : tier.lightColor();
		drawScaledCenteredText(g, font, name, centerX, baseY, nameColor, nameScale);
		int valueY = baseY + (nameScale > 1.0F ? 22 : 14);
		String value = valueText(drop, amount) + "  |  " + drop.category().label();
		drawScaledCenteredText(g, font, value, centerX, valueY, VALUE_COLOR, 1.0F);
	}

	private static String valueText(DropDefinition drop, int amount) {
		String coins = DropFormat.compactCoins(drop.value()) + " coins";
		return amount > 1 ? "x" + amount + "  " + coins : coins;
	}

	private static void drawScaledCenteredText(GuiGraphicsExtractor g, Font font, String text, int centerX, int y, int color, float scale) {
		if (scale == 1.0F) {
			g.centeredText(font, text, centerX, y, color);
			return;
		}

		g.pose().pushMatrix();
		g.pose().translate(centerX, y);
		g.pose().scale(scale, scale);
		g.centeredText(font, text, 0, 0, color);
		g.pose().popMatrix();
	}

	private static void skinPart(GuiGraphicsExtractor g, SkinVisual skin, int ox, int oy, int s, int x, int y, int w, int h, int u, int v, int overlayU, int overlayV) {
		blitSkin(g, skin.texture(), ox, oy, s, x, y, w, h, u, v);
		blitSkin(g, skin.texture(), ox, oy, s, x, y, w, h, overlayU, overlayV);
	}

	private static void blitSkin(GuiGraphicsExtractor g, Identifier texture, int ox, int oy, int s, int x, int y, int w, int h, int u, int v) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, ox + x * s, oy + y * s, (float) u, (float) v, w * s, h * s, w, h, 64, 64);
	}

	private static SkinVisual currentSkin() {
		Minecraft client = Minecraft.getInstance();

		if (client.player != null) {
			PlayerSkin skin = client.player.getSkin();

			if (skin != null && skin.body() != null) {
				Identifier texture = skin.body().texturePath();

				if (texture != null) {
					return new SkinVisual(texture, skin.model() == PlayerModelType.SLIM);
				}
			}
		}

		return new SkinVisual(DefaultPlayerSkin.getDefaultTexture(), false);
	}

	private static boolean splashActive(float p) {
		return p >= 0.48F && p < 0.78F;
	}

	private static int revealY(float fromY, float toY, float p, float start, float end, DropTier tier) {
		float rise = easeOut(phase(p, start, end));
		float y = lerp(fromY, toY, rise);

		if (rise >= 1.0F) {
			float bounce = phase(p, end, Math.min(1.0F, end + 0.14F));

			if (bounce > 0.0F && bounce < 1.0F) {
				if (tier == DropTier.LARGE || tier == DropTier.CENTER) {
					y -= (float) (Math.sin(bounce * Math.PI) * 1.6F);
				} else if (((int) (p * 30.0F)) % 2 == 0) {
					y -= 0.8F;
				}
			}
		}

		return Math.round(y);
	}

	private static void rect(GuiGraphicsExtractor g, int ox, int oy, int s, int x, int y, int w, int h, int color) {
		g.fill(ox + x * s, oy + y * s, ox + (x + w) * s, oy + (y + h) * s, color);
	}

	private static void line(GuiGraphicsExtractor g, int ox, int oy, int s, int x0, int y0, int x1, int y1, int color) {
		int dx = Math.abs(x1 - x0);
		int sx = x0 < x1 ? 1 : -1;
		int dy = -Math.abs(y1 - y0);
		int sy = y0 < y1 ? 1 : -1;
		int err = dx + dy;

		while (true) {
			rect(g, ox, oy, s, x0, y0, 1, 1, color);

			if (x0 == x1 && y0 == y1) {
				break;
			}

			int e2 = 2 * err;

			if (e2 >= dy) {
				err += dy;
				x0 += sx;
			}

			if (e2 <= dx) {
				err += dx;
				y0 += sy;
			}
		}
	}

	private static float phase(float progress, float start, float end) {
		return clamp((progress - start) / (end - start));
	}

	private static float clamp(float value) {
		return Math.max(0.0F, Math.min(1.0F, value));
	}

	private static float easeOut(float value) {
		float inverted = 1.0F - clamp(value);
		return 1.0F - inverted * inverted;
	}

	private static float lerp(float from, float to, float t) {
		return from + (to - from) * t;
	}

	private record SkinVisual(Identifier texture, boolean slim) {
	}
}
