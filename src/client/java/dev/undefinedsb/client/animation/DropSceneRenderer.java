package dev.undefinedsb.client.animation;

import dev.undefinedsb.drops.DropScene;
import dev.undefinedsb.drops.DropTier;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class DropSceneRenderer {
	private static final int SKIN = 0xFFF2C18D;
	private static final int SKIN_SHADE = 0xFFD9A066;
	private static final int EYE = 0xFF0F172A;
	private static final int PANTS = 0xFF334155;
	private static final int BOOTS = 0xFF111827;
	private static final int STONE = 0xFF475569;
	private static final int STONE_DARK = 0xFF334155;
	private static final int STONE_LIGHT = 0xFF64748B;
	private static final int DIRT = 0xFF78350F;
	private static final int DIRT_DARK = 0xFF451A03;
	private static final int WATER = 0xFF2563EB;
	private static final int WATER_DARK = 0xFF1D4ED8;
	private static final int WATER_LIGHT = 0xFF60A5FA;
	private static final int WOOD = 0xFF92400E;
	private static final int WOOD_DARK = 0xFF5B2608;
	private static final int LEAF = 0xFF15803D;
	private static final int LEAF_LIGHT = 0xFF22C55E;
	private static final int LEAF_DARK = 0xFF0F5132;
	private static final int STEEL = 0xFFCBD5E1;
	private static final int STEEL_DARK = 0xFF64748B;
	private static final int WHITE = 0xFFFFFFFF;

	private static final PixelSprite ANGLER = person(0xFFFBBF24, 0xFFB45309, 0xFF3B82F6, 0xFF1E3A8A);
	private static final PixelSprite MINER = person(0xFFFDE047, 0xFF64748B, 0xFFF97316, 0xFF7C2D12);
	private static final PixelSprite FARMER = person(0xFFFACC15, 0xFFDC2626, 0xFF16A34A, 0xFF14532D);
	private static final PixelSprite LUMBERJACK = person(0xFF3B82F6, 0xFF1D4ED8, 0xFFDC2626, 0xFF7F1D1D);
	private static final PixelSprite HERO = person(0xFF94A3B8, 0xFFEF4444, 0xFF475569, 0xFF1E293B);

	private DropSceneRenderer() {
	}

	private static PixelSprite person(int hat, int hatBand, int shirt, int accent) {
		return PixelSprite.builder()
				.color('H', hat)
				.color('A', hatBand)
				.color('S', SKIN)
				.color('T', shirt)
				.color('P', PANTS)
				.color('B', BOOTS)
				.color('E', EYE)
				.add(
						"..HHHH..",
						".HHAAHH.",
						"..SSSS..",
						"..SESE..",
						"..SSSS..",
						".TTTTTT.",
						"TTTAATTT",
						".TTTTTT.",
						"..PPPP..",
						"..P..P..",
						"..BBBB.."
				)
				.build();
	}

	public static void render(GuiGraphicsExtractor graphics, DropScene scene, int ox, int oy, int scale, float progress, DropTier tier) {
		switch (scene) {
			case FISHING -> renderFishing(graphics, ox, oy, scale, progress, tier);
			case MINING -> renderMining(graphics, ox, oy, scale, progress, tier);
			case FARMING -> renderFarming(graphics, ox, oy, scale, progress, tier);
			case FORAGING -> renderForaging(graphics, ox, oy, scale, progress, tier);
			case COMBAT -> renderCombat(graphics, ox, oy, scale, progress, tier);
			case CHEST -> renderChest(graphics, ox, oy, scale, progress, tier);
		}
	}

	private static void renderFishing(GuiGraphicsExtractor g, int ox, int oy, int s, float p, DropTier tier) {
		rect(g, ox, oy, s, 0, 19, 11, 5, WOOD);
		rect(g, ox, oy, s, 0, 19, 11, 1, 0xFFB45309);
		rect(g, ox, oy, s, 0, 21, 11, 1, WOOD_DARK);
		rect(g, ox, oy, s, 0, 23, 11, 1, WOOD_DARK);
		rect(g, ox, oy, s, 11, 19, 25, 5, WATER);
		rect(g, ox, oy, s, 11, 19, 25, 1, WATER_LIGHT);
		rect(g, ox, oy, s, 11, 23, 25, 1, WATER_DARK);

		int wave = (int) (p * 32.0F);

		for (int x = 12; x < 35; x += 4) {
			int shifted = (x + wave) % 6;

			if (shifted < 2) {
				rect(g, ox, oy, s, x, 20, 2, 1, WATER_LIGHT);
			}

			if (shifted >= 3 && shifted < 5) {
				rect(g, ox, oy, s, x, 22, 1, 1, WATER_LIGHT);
			}
		}

		ANGLER.draw(g, ox + 4 * s, oy + 8 * s, s);
		int handX = 11;
		int handY = 13;
		float action = phase(p, 0.18F, 0.55F);
		int reel = (int) (Math.abs(Math.sin(action * Math.PI * 3.0F)) * 3.0F);
		int tipX = 20 - reel;
		int tipY = 6 + reel;
		line(g, ox, oy, s, handX, handY, tipX, tipY, WOOD_DARK);
		rect(g, ox, oy, s, tipX, tipY, 1, 1, WOOD);
		int bobY = 19 + (((int) (p * 24.0F)) % 2);

		if (p < 0.55F) {
			line(g, ox, oy, s, tipX, tipY, 27, bobY, 0xFFE2E8F0);
			rect(g, ox, oy, s, 27, bobY, 1, 2, 0xFFEF4444);
			rect(g, ox, oy, s, 27, bobY, 1, 1, WHITE);
		}

		float splashT = phase(p, 0.22F, 0.56F);

		if (splashT > 0.0F && splashT < 1.0F) {
			for (int i = 0; i < 6; i++) {
				double angle = Math.PI * (0.2 + i * 0.12);
				int radius = 1 + (int) (splashT * 5.0F);
				int px = 27 + (int) Math.round(Math.cos(angle) * radius);
				int py = 20 - (int) Math.round(Math.sin(angle) * radius * 0.7F);

				if (py < 19) {
					py = 19;
				}

				rect(g, ox, oy, s, px, py, 1, 1, i % 2 == 0 ? WHITE : WATER_LIGHT);
			}
		}

		if (p >= 0.55F) {
			int itemY = revealY(19.0F, 8.0F, p, 0.55F, 0.82F, tier);
			line(g, ox, oy, s, tipX, tipY, 27, itemY - 3, 0xFFE2E8F0);
			drawGem(g, ox, oy, s, 27, itemY, tier);
			drawPullBurst(g, ox, oy, s, 27, itemY, p, tier);
			drawSparkles(g, ox, oy, s, 27, itemY, p, tier);
		}
	}

	private static void renderMining(GuiGraphicsExtractor g, int ox, int oy, int s, float p, DropTier tier) {
		rect(g, ox, oy, s, 0, 20, 36, 4, STONE_DARK);
		rect(g, ox, oy, s, 0, 20, 36, 1, STONE);
		rect(g, ox, oy, s, 2, 22, 4, 1, STONE);
		rect(g, ox, oy, s, 30, 21, 3, 1, STONE);
		int blockX = 21;
		int blockY = 12;

		if (p < 0.58F) {
			rect(g, ox, oy, s, blockX, blockY, 8, 8, STONE);
			rect(g, ox, oy, s, blockX, blockY, 8, 1, STONE_LIGHT);
			rect(g, ox, oy, s, blockX, blockY + 7, 8, 1, 0xFF1E293B);
			rect(g, ox, oy, s, blockX, blockY, 1, 8, STONE_LIGHT);
			rect(g, ox, oy, s, blockX + 7, blockY, 1, 8, 0xFF1E293B);
			drawOre(g, ox, oy, s, tier);

			if (p > 0.25F) {
				int cracks = Math.min(6, 1 + (int) ((p - 0.25F) * 18.0F));
				int[][] crackCells = {{4, 2}, {3, 3}, {4, 4}, {5, 4}, {4, 5}, {3, 6}};

				for (int i = 0; i < cracks && i < crackCells.length; i++) {
					rect(g, ox, oy, s, blockX + crackCells[i][0], blockY + crackCells[i][1], 1, 1, 0xFF0F172A);
				}
			}
		} else {
			float burst = phase(p, 0.58F, 0.82F);

			for (int i = 0; i < 8; i++) {
				double angle = i * Math.PI / 4.0;
				int dist = 2 + (int) (burst * 6.0F);
				int px = 25 + (int) Math.round(Math.cos(angle) * dist);
				int py = 16 + (int) Math.round(Math.sin(angle) * dist * 0.7F);
				rect(g, ox, oy, s, px, py, 1, 1, i % 2 == 0 ? STONE_LIGHT : STONE);
			}
		}

		MINER.draw(g, ox + 4 * s, oy + 9 * s, s);
		int handX = 12;
		int handY = 14;
		float swingT = phase(p, 0.12F, 0.58F);
		float swing = (float) Math.abs(Math.sin(swingT * Math.PI * 3.0F));
		int tipX = Math.round(lerp(15.0F, 21.0F, swing));
		int tipY = Math.round(lerp(4.0F, 13.0F, swing));
		line(g, ox, oy, s, handX, handY, tipX, tipY, WOOD_DARK);
		rect(g, ox, oy, s, tipX - 1, tipY - 1, 3, 2, STEEL);
		rect(g, ox, oy, s, tipX, tipY, 1, 1, WHITE);

		if (p < 0.58F && swing > 0.9F) {
			rect(g, ox, oy, s, 21, 13, 1, 1, WHITE);
			rect(g, ox, oy, s, 20, 12, 1, 1, STEEL);
		}

		if (p >= 0.55F) {
			int itemY = revealY(16.0F, 8.0F, p, 0.55F, 0.82F, tier);
			drawGem(g, ox, oy, s, 25, itemY, tier);
			drawPullBurst(g, ox, oy, s, 25, itemY, p, tier);
			drawSparkles(g, ox, oy, s, 25, itemY, p, tier);
		}
	}

	private static void drawOre(GuiGraphicsExtractor g, int ox, int oy, int s, DropTier tier) {
		int main = tier == DropTier.NONE ? 0xFF38BDF8 : tier.accentColor();
		int light = tier == DropTier.NONE ? 0xFFBAE6FD : tier.lightColor();
		int[][] spots = {{2, 2}, {5, 2}, {3, 4}, {6, 4}, {2, 6}, {5, 6}};

		for (int[] spot : spots) {
			rect(g, ox, oy, s, 21 + spot[0], 12 + spot[1], 1, 1, main);
			rect(g, ox, oy, s, 21 + spot[0] + 1, 12 + spot[1], 1, 1, light);
		}
	}

	private static void renderFarming(GuiGraphicsExtractor g, int ox, int oy, int s, float p, DropTier tier) {
		rect(g, ox, oy, s, 0, 20, 36, 4, DIRT);
		rect(g, ox, oy, s, 0, 20, 36, 1, 0xFFA16207);
		rect(g, ox, oy, s, 0, 22, 36, 1, DIRT_DARK);
		float cut = phase(p, 0.18F, 0.55F);
		int[] stalks = {19, 23, 27, 31};

		for (int i = 0; i < stalks.length; i++) {
			int x = stalks[i];
			boolean cutThis = cut > (i + 1) * 0.2F + 0.05F;

			if (!cutThis) {
				rect(g, ox, oy, s, x, 14, 1, 6, LEAF_LIGHT);
				rect(g, ox, oy, s, x - 1, 16, 1, 1, LEAF);
				rect(g, ox, oy, s, x + 1, 17, 1, 1, LEAF);
				rect(g, ox, oy, s, x - 1, 12, 3, 1, 0xFFFACC15);
				rect(g, ox, oy, s, x, 11, 1, 1, 0xFFFDE047);
			} else {
				float fly = (cut - ((i + 1) * 0.2F + 0.05F)) * 12.0F;
				int px = x + (i % 2 == 0 ? 1 : -1) * (1 + (int) (fly * 0.4F));
				int py = Math.max(2, 12 - (int) (fly * 0.9F));
				rect(g, ox, oy, s, px, py, 2, 1, 0xFFFACC15);
			}
		}

		FARMER.draw(g, ox + 4 * s, oy + 9 * s, s);
		int handX = 12;
		int handY = 14;
		float swingT = phase(p, 0.12F, 0.55F);
		float swing = (float) Math.abs(Math.sin(swingT * Math.PI * 2.0F));
		int tipX = Math.round(lerp(14.0F, 20.0F, swing));
		int tipY = Math.round(lerp(4.0F, 14.0F, swing));
		line(g, ox, oy, s, handX, handY, tipX, tipY, WOOD_DARK);
		rect(g, ox, oy, s, tipX, tipY, 2, 1, STEEL);
		rect(g, ox, oy, s, tipX + 1, tipY + 1, 1, 1, STEEL_DARK);

		if (p >= 0.55F) {
			int itemY = revealY(16.0F, 8.0F, p, 0.55F, 0.82F, tier);
			drawGem(g, ox, oy, s, 25, itemY, tier);
			drawPullBurst(g, ox, oy, s, 25, itemY, p, tier);
			drawSparkles(g, ox, oy, s, 25, itemY, p, tier);
		}
	}

	private static void renderForaging(GuiGraphicsExtractor g, int ox, int oy, int s, float p, DropTier tier) {
		rect(g, ox, oy, s, 0, 20, 36, 4, LEAF_DARK);
		rect(g, ox, oy, s, 0, 20, 36, 1, LEAF_LIGHT);
		int[] leafWidths = {6, 10, 12, 14, 14, 12, 12, 10, 8};
		int leafTop = 2;

		for (int i = 0; i < leafWidths.length; i++) {
			int width = leafWidths[i];
			int x = 26 - width / 2;
			rect(g, ox, oy, s, x, leafTop + i, width, 1, i < 3 ? LEAF_LIGHT : LEAF);
		}

		rect(g, ox, oy, s, 25, 11, 3, 9, WOOD);
		rect(g, ox, oy, s, 25, 11, 1, 9, WOOD_DARK);
		rect(g, ox, oy, s, 26, 14, 1, 2, WOOD_DARK);
		rect(g, ox, oy, s, 27, 17, 1, 2, WOOD_DARK);

		float hitT = phase(p, 0.2F, 0.55F);

		if (hitT > 0.15F && hitT < 0.95F) {
			int frame = (int) (p * 50.0F);
			int[][] chips = {{21, 13}, {22, 10}, {20, 9}, {23, 7}};

			for (int i = 0; i < chips.length; i++) {
				if ((frame + i) % 3 != 0) {
					int dy = (int) (hitT * 4.0F);
					rect(g, ox, oy, s, chips[i][0], Math.max(0, chips[i][1] - dy), 1, 1, i % 2 == 0 ? WOOD : 0xFFF59E0B);
				}
			}
		}

		LUMBERJACK.draw(g, ox + 4 * s, oy + 9 * s, s);
		int handX = 12;
		int handY = 14;
		float swingT = phase(p, 0.12F, 0.55F);
		float swing = (float) Math.abs(Math.sin(swingT * Math.PI * 3.0F));
		int tipX = Math.round(lerp(15.0F, 23.0F, swing));
		int tipY = Math.round(lerp(4.0F, 12.0F, swing));
		line(g, ox, oy, s, handX, handY, tipX, tipY, WOOD_DARK);
		rect(g, ox, oy, s, tipX, tipY - 1, 2, 3, STEEL);
		rect(g, ox, oy, s, tipX + 1, tipY, 1, 1, WHITE);

		if (p >= 0.55F) {
			int itemY = revealY(14.0F, 8.0F, p, 0.55F, 0.82F, tier);
			drawGem(g, ox, oy, s, 26, itemY, tier);
			drawPullBurst(g, ox, oy, s, 26, itemY, p, tier);
			drawSparkles(g, ox, oy, s, 26, itemY, p, tier);
		}
	}

	private static void renderCombat(GuiGraphicsExtractor g, int ox, int oy, int s, float p, DropTier tier) {
		rect(g, ox, oy, s, 0, 20, 36, 4, 0xFF1E1B4B);
		rect(g, ox, oy, s, 0, 20, 36, 1, 0xFF4338CA);
		int[][] slab = {{3, 21, 5}, {22, 22, 6}, {31, 21, 4}};

		for (int[] part : slab) {
			rect(g, ox, oy, s, part[0], part[1], part[2], 1, 0xFF312E81);
		}

		float slash = phase(p, 0.1F, 0.42F);
		int handX = 12;
		int handY = 13;

		if (p < 0.55F) {
			int[] blobWidths = {4, 6, 8, 8, 8, 8, 8, 8};
			boolean flash = slash > 0.42F && slash < 0.6F;
			int body = flash ? WHITE : 0xFF7C3AED;
			int shade = flash ? 0xFFE9D5FF : 0xFF4C1D95;

			for (int i = 0; i < blobWidths.length; i++) {
				int width = blobWidths[i];
				int x = 27 - width / 2;
				rect(g, ox, oy, s, x, 12 + i, width, 1, i >= blobWidths.length - 2 ? shade : body);
			}

			if (!flash) {
				rect(g, ox, oy, s, 25, 14, 1, 2, 0xFFFDE047);
				rect(g, ox, oy, s, 29, 14, 1, 2, 0xFFFDE047);
				rect(g, ox, oy, s, 26, 17, 2, 1, 0xFF1E1B4B);
			}
		} else {
			float poof = phase(p, 0.55F, 0.82F);

			for (int i = 0; i < 8; i++) {
				double angle = i * Math.PI / 4.0 + 0.3;
				int dist = 2 + (int) (poof * 7.0F);
				int px = 27 + (int) Math.round(Math.cos(angle) * dist);
				int py = 15 + (int) Math.round(Math.sin(angle) * dist * 0.7F);
				rect(g, ox, oy, s, px, py, 1, 1, i % 2 == 0 ? 0xFFA78BFA : WHITE);
			}
		}

		HERO.draw(g, ox + 4 * s, oy + 9 * s, s);
		double angle = lerp(-1.2, 1.1, slash);
		int tipX = handX + (int) Math.round(Math.cos(angle) * 11.0);
		int tipY = handY + (int) Math.round(Math.sin(angle) * 11.0);
		tipX = Math.max(13, Math.min(23, tipX));
		tipY = Math.max(3, Math.min(19, tipY));
		line(g, ox, oy, s, handX, handY, tipX, tipY, STEEL);
		rect(g, ox, oy, s, tipX, tipY, 1, 1, WHITE);

		if (slash > 0.05F && slash < 0.85F) {
			for (int i = 1; i <= 3; i++) {
				double trail = angle - i * 0.16 * (slash - 0.05F) * 2.0F;
				int trailX = handX + (int) Math.round(Math.cos(trail) * (11 - i));
				int trailY = handY + (int) Math.round(Math.sin(trail) * (11 - i));

				if (i == 3 || ((int) (p * 60.0F) + i) % 2 == 0) {
					rect(g, ox, oy, s, Math.max(12, Math.min(23, trailX)), Math.max(3, Math.min(19, trailY)), 1, 1, 0xFF67E8F9);
				}
			}
		}

		if (p >= 0.55F) {
			int itemY = revealY(15.0F, 8.0F, p, 0.55F, 0.82F, tier);
			drawGem(g, ox, oy, s, 27, itemY, tier);
			drawPullBurst(g, ox, oy, s, 27, itemY, p, tier);
			drawSparkles(g, ox, oy, s, 27, itemY, p, tier);
		}
	}

	private static void renderChest(GuiGraphicsExtractor g, int ox, int oy, int s, float p, DropTier tier) {
		rect(g, ox, oy, s, 0, 20, 36, 4, STONE_DARK);
		rect(g, ox, oy, s, 0, 20, 36, 1, STONE);
		float open = easeOut(phase(p, 0.18F, 0.42F));
		int lidLift = Math.round(open * 4.0F);
		rect(g, ox, oy, s, 21, 13 - lidLift, 12, 3, 0xFFB45309);
		rect(g, ox, oy, s, 21, 13 - lidLift, 12, 1, 0xFFFBBF24);
		rect(g, ox, oy, s, 21, 13 - lidLift, 1, 3, WOOD_DARK);
		rect(g, ox, oy, s, 32, 13 - lidLift, 1, 3, WOOD_DARK);
		rect(g, ox, oy, s, 22, 16, 10, 5, WOOD);
		rect(g, ox, oy, s, 22, 16, 10, 1, open > 0.4F ? 0xFF1E293B : 0xFFB45309);
		rect(g, ox, oy, s, 22, 20, 10, 1, WOOD_DARK);
		rect(g, ox, oy, s, 22, 16, 1, 5, WOOD_DARK);
		rect(g, ox, oy, s, 31, 16, 1, 5, WOOD_DARK);
		rect(g, ox, oy, s, 26, 17, 2, 2, 0xFFFBBF24);
		rect(g, ox, oy, s, 26, 17, 1, 1, 0xFFFEF3C7);

		if (open > 0.4F) {
			int frame = (int) (p * 36.0F);
			for (int i = 0; i < 4; i++) {
				int beamX = 23 + i * 3;

				if ((frame + i) % 3 != 0) {
					rect(g, ox, oy, s, beamX, 12 - (int) (open * 3.0F), 1, 3, i % 2 == 0 ? tier.lightColor() : WHITE);
				}
			}
		}

		if (p >= 0.4F) {
			int itemY = revealY(15.0F, 7.0F, p, 0.4F, 0.76F, tier);
			drawGem(g, ox, oy, s, 27, itemY, tier);
			drawPullBurst(g, ox, oy, s, 27, itemY, p, tier);
			drawSparkles(g, ox, oy, s, 27, itemY, p, tier);
		}
	}

	private static void drawGem(GuiGraphicsExtractor g, int ox, int oy, int s, int cx, int cy, DropTier tier) {
		int main = tier == DropTier.NONE ? 0xFF38BDF8 : tier.accentColor();
		int light = tier == DropTier.NONE ? 0xFFBAE6FD : tier.lightColor();
		int[] widths = {1, 3, 5, 7, 5, 3, 1};

		for (int row = 0; row < widths.length; row++) {
			int width = widths[row];
			int x = cx - width / 2;
			int y = cy - 3 + row;
			int color = row == 0 ? light : main;
			rect(g, ox, oy, s, x, y, width, 1, color);

			if (row == 2) {
				rect(g, ox, oy, s, x + 1, y, 1, 1, WHITE);
			}

			if (row == 3) {
				rect(g, ox, oy, s, x + 2, y, 1, 1, WHITE);
				rect(g, ox, oy, s, x + 4, y, 1, 1, light);
			}

			if (row == 4) {
				rect(g, ox, oy, s, x, y, 2, 1, light);
			}
		}
	}

	private static int revealY(float fromY, float toY, float p, float start, float end, DropTier tier) {
		float rise = easeOut(phase(p, start, end));
		float y = lerp(fromY, toY, rise);

		if (rise >= 1.0F) {
			float bounce = phase(p, end, end + 0.16F);

			if (tier == DropTier.LARGE || tier == DropTier.CENTER) {
				if (bounce > 0.0F && bounce < 1.0F) {
					y -= (float) (Math.sin(bounce * Math.PI) * 1.8F);
				}
			} else if (((int) (p * 30.0F)) % 2 == 0) {
				y += 1.0F;
			}
		}

		return Math.round(y);
	}

	private static void drawPullBurst(GuiGraphicsExtractor g, int ox, int oy, int s, int cx, int cy, float p, DropTier tier) {
		if (tier != DropTier.LARGE && tier != DropTier.CENTER) {
			return;
		}

		float burst = phase(p, 0.56F, 0.86F);

		if (burst <= 0.0F || burst >= 1.0F) {
			return;
		}

		int radius = 4 + (int) (burst * (tier == DropTier.CENTER ? 7.0F : 5.0F));
		int color = tier.lightColor();
		int innerColor = tier.accentColor();

		for (int i = 0; i < 8; i++) {
			double angle = i * Math.PI / 4.0 + 0.2;
			int px = cx + (int) Math.round(Math.cos(angle) * radius);
			int py = cy + (int) Math.round(Math.sin(angle) * radius * 0.7);

			dot(g, ox, oy, s, px, py, i % 2 == 0 ? color : innerColor);

			if (i % 2 == 0 && radius > 5) {
				int trailX = cx + (int) Math.round(Math.cos(angle) * (radius - 2));
				int trailY = cy + (int) Math.round(Math.sin(angle) * (radius - 2) * 0.7);
				dot(g, ox, oy, s, trailX, trailY, color);
			}
		}
	}

	private static void dot(GuiGraphicsExtractor g, int ox, int oy, int s, int x, int y, int color) {
		if (x >= 0 && x < 36 && y >= 0 && y < 24) {
			rect(g, ox, oy, s, x, y, 1, 1, color);
		}
	}

	private static void drawSparkles(GuiGraphicsExtractor g, int ox, int oy, int s, int cx, int cy, float p, DropTier tier) {
		if (p < 0.7F) {
			return;
		}

		int frame = (int) (p * 46.0F);
		int[][] positions = {{-8, -4}, {8, -5}, {-7, 4}, {7, 5}, {0, -8}, {-2, 6}};
		int sparkleColor = tier == DropTier.NONE ? WHITE : tier.lightColor();

		for (int i = 0; i < positions.length; i++) {
			int f = (frame + i * 2) % 4;

			if (f == 0 || f == 2) {
				int x = Math.max(1, Math.min(34, cx + positions[i][0]));
				int y = Math.max(1, Math.min(22, cy + positions[i][1]));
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
		return Math.max(0.0F, Math.min(1.0F, (progress - start) / (end - start)));
	}

	private static float easeOut(float value) {
		float inverted = 1.0F - value;
		return 1.0F - inverted * inverted;
	}

	private static float lerp(float from, float to, float t) {
		return from + (to - from) * t;
	}

	private static double lerp(double from, double to, double t) {
		return from + (to - from) * t;
	}
}
