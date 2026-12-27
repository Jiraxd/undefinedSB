package dev.undefinedsb.client.imuseum;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;

import dev.undefinedsb.client.config.UndefinedConfigScreen;
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.Ingredient;
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.ItemDef;
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.RecipeDef;
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.RecipeKind;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.BreakdownLine;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.Estimate;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.EstimateStatus;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.RequirementCheck;
import dev.undefinedsb.client.mixin.AbstractContainerScreenAccessor;
import dev.undefinedsb.config.UndefinedSBConfig;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class IronmanMuseumOverlay {
	private static final int MARGIN = 8;
	private static final int HEADER_H = 22;
	private static final int FOOTER_H = 12;
	private static final int FILTER_H = 15;
	private static final int ROW_H = 30;

	private static final int TEXT = 0xFFE5E7EB;
	private static final int MUTED = 0xFF94A3B8;
	private static final int DIM = 0xFF64748B;
	private static final int RED = 0xFFF87171;
	private static final int AMBER = 0xFFFBBF24;
	private static final int GREEN = 0xFF34D399;
	private static final int BLUE = 0xFF60A5FA;
	private static final int PANEL_BG = 0xFF0F1725;
	private static final int CARD_BG = 0xFF131D2C;
	private static final int CARD_HOVER = 0xFF1B2A41;
	private static final int CONTROL_BG = 0xFF162131;
	private static final int SLOT_BG = 0xFF0C1320;
	private static final int SLOT_BORDER = 0xFF253449;
	private static final String[] FILTER_LABELS = {"Easiest", "Craftable", "Upgradable", "Owned", "All"};

	private final List<HitZone> zones = new ArrayList<>();
	private Filter filter = Filter.EASIEST;
	private String selectedId;
	private int listScroll;
	private int maxListScroll;
	private int detailScroll;
	private int maxDetailScroll;
	private boolean moving;
	private boolean moveMoved;
	private boolean captured;
	private boolean hidden;
	private double moveStartMouseX;
	private double moveStartMouseY;
	private int moveStartPanelX;
	private int moveStartPanelY;
	private int dragPanelX;
	private int dragPanelY;
	private boolean apiKeyEditorOpen;
	private String apiKeyText = "";

	private int px;
	private int py;
	private int pw;
	private int ph;
	private int listTop;
	private int listBottom;
	private int detailTop;
	private int detailBottom;
	private int detailScrollTop;
	private int detailScrollBottom;
	private int detailInnerX;
	private int detailInnerW;

	public void register(Screen screen) {
		IronmanMuseumService.INSTANCE.refresh(false);
		ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, tickDelta) -> this.render(s, graphics, mouseX, mouseY));
		ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> this.mouseClicked(s, event));
		ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> this.mouseReleased(s, event));
		ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> this.mouseDragged(s, event));
		ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, scrollX, scrollY) -> this.mouseScrolled(s, x, y, scrollY));
		ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> this.keyPressed(s, event));
		ScreenKeyboardEvents.allowCharType(screen).register((s, event) -> this.charTyped(s, event));
	}

	private static int accent() {
		return UndefinedSBConfig.UI_ACCENT_COLOR.get();
	}

	private static int withAlpha(int color, int alpha) {
		return ((alpha & 0xFF) << 24) | (color & 0xFFFFFF);
	}

	private static int mix(int a, int b, float amount) {
		int ar = (a >> 16) & 0xFF;
		int ag = (a >> 8) & 0xFF;
		int ab = a & 0xFF;
		int br = (b >> 16) & 0xFF;
		int bg = (b >> 8) & 0xFF;
		int bb = b & 0xFF;
		int r = Math.round(ar + (br - ar) * amount);
		int g = Math.round(ag + (bg - ag) * amount);
		int bl = Math.round(ab + (bb - ab) * amount);
		return 0xFF000000 | (r << 16) | (g << 8) | bl;
	}

	private void updateLayout(Screen screen) {
		MuseumBounds bounds = museumBounds(screen);
		int h = Math.max(120, Math.min(360, screen.height - MARGIN * 2));
		int availableLeft = bounds.left() - MARGIN - 8;
		int w = Math.max(140, Math.min(300, availableLeft));
		int defaultX = bounds.left() - w - 8;
		int defaultY = bounds.top();
		int storedX = UndefinedSBConfig.IMUSEUM_WINDOW_X.get();
		int storedY = UndefinedSBConfig.IMUSEUM_WINDOW_Y.get();
		int x = storedX >= 0 ? storedX : defaultX;
		int y = storedY >= 0 ? storedY : defaultY;

		if (this.moving) {
			x = this.dragPanelX;
			y = this.dragPanelY;
		}

		int maxX = Math.max(0, screen.width - w - MARGIN);
		int maxY = Math.max(0, screen.height - h - MARGIN);
		this.px = clamp(x, 0, maxX);
		this.py = clamp(y, 0, maxY);
		this.pw = w;
		this.ph = h;

		Font font = Minecraft.getInstance().font;
		int filterRows = this.filterRowCount(font, w);
		int contentTop = this.py + 25 + filterRows * FILTER_H + (filterRows - 1) * 2 + 4;
		int contentBottom = this.py + this.ph - FOOTER_H - 1;
		int contentH = Math.max(24, contentBottom - contentTop);
		int minDetail = Math.min(64, Math.max(8, contentH / 2));
		int listH = Math.round(contentH * 0.40F);
		listH = Math.max(24, Math.min(contentH - minDetail, listH));
		this.listTop = contentTop;
		this.listBottom = contentTop + Math.max(12, listH);
		this.detailTop = this.listBottom + 4;
		this.detailBottom = contentBottom;
		this.detailInnerX = this.px + 6;
		this.detailInnerW = Math.max(30, this.pw - 18);
		this.detailScrollTop = this.detailTop + 43;
		this.detailScrollBottom = Math.max(this.detailScrollTop + 6, this.detailBottom - 2);
	}

	private static MuseumBounds museumBounds(Screen screen) {
		if (screen instanceof AbstractContainerScreenAccessor accessor) {
			int width = Math.max(1, accessor.undefinedsb$imageWidth());
			int height = Math.max(1, accessor.undefinedsb$imageHeight());
			return new MuseumBounds(accessor.undefinedsb$leftPos(), accessor.undefinedsb$topPos(), width, height);
		}

		int width = 176;
		int height = 166;
		return new MuseumBounds((screen.width - width) / 2, (screen.height - height) / 2, width, height);
	}

	private void render(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (this.hidden || !UndefinedSBConfig.IMUSEUM_ENABLED.get()) {
			return;
		}

		this.updateLayout(screen);
		Font font = Minecraft.getInstance().font;
		int accent = accent();
		this.zones.clear();

		graphics.fill(this.px + 3, this.py + 3, this.px + this.pw + 3, this.py + this.ph + 3, 0x66000000);
		graphics.fill(this.px, this.py, this.px + this.pw, this.py + this.ph, PANEL_BG);
		graphics.outline(this.px, this.py, this.pw, this.ph, withAlpha(accent, 0xCC));
		graphics.fill(this.px, this.py, this.px + this.pw, this.py + 2, accent);
		graphics.fill(this.px + 1, this.py + 2, this.px + this.pw - 1, this.py + HEADER_H, CARD_BG);

		this.renderHeader(graphics, font, mouseX, mouseY, accent);
		this.renderFilters(graphics, font, mouseX, mouseY, accent);

		graphics.fill(this.px + 4, this.listTop - 3, this.px + this.pw - 4, this.detailBottom + 2, SLOT_BG);
		graphics.fill(this.px + 4, this.detailTop - 2, this.px + this.pw - 4, this.detailTop - 1, withAlpha(accent, 0x44));

		MuseumSnapshot snapshot = IronmanMuseumService.INSTANCE.snapshot();
		List<Estimate> all = IronmanMuseumService.INSTANCE.estimates();
		List<Estimate> visible = this.filtered(all);
		this.ensureSelection(visible);
		this.renderList(graphics, font, mouseX, mouseY, visible, accent);
		this.renderDetail(graphics, font, mouseX, mouseY, visible, snapshot, accent);
		this.renderFooter(graphics, font, snapshot, accent);

		if (this.apiKeyEditorOpen) {
			this.zones.clear();
			this.renderApiKeyModal(graphics, font, screen, mouseX, mouseY, accent);
		}
	}

	private void renderHeader(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, int accent) {
		for (int col = 0; col < 2; col++) {
			for (int row = 0; row < 3; row++) {
				graphics.fill(this.px + 5 + col * 3, this.py + 7 + row * 3, this.px + 6 + col * 3, this.py + 8 + row * 3, withAlpha(accent, 0xAA));
			}
		}

		String[] labels = this.pw >= 270
				? new String[]{"Key", "Config", "Refresh", "X"}
				: new String[]{"Key", "Cfg", "Ref", "X"};
		String[] keys = {"key", "config", "refresh", "close"};
		int buttonH = 14;
		int buttonY = this.py + 4;
		int cursor = this.px + this.pw - 5;
		int leftMost = cursor;
		for (int i = labels.length - 1; i >= 0; i--) {
			int buttonW = font.width(labels[i]) + 7;
			cursor -= buttonW;
			leftMost = cursor;
			boolean hover = !this.apiKeyEditorOpen && inside(mouseX, mouseY, cursor, buttonY, buttonW, buttonH);
			graphics.fill(cursor, buttonY, cursor + buttonW, buttonY + buttonH, hover ? withAlpha(accent, 0x66) : CONTROL_BG);
			graphics.outline(cursor, buttonY, buttonW, buttonH, hover ? accent : withAlpha(accent, 0x77));
			graphics.centeredText(font, labels[i], cursor + buttonW / 2, buttonY + 3, hover ? TEXT : accent);
			this.zones.add(new HitZone(ZoneType.HEADER_BUTTON, keys[i], i, cursor, buttonY, buttonW, buttonH));
			cursor -= 3;
		}

		int titleX = this.px + 14;
		int titleMax = leftMost - titleX - 4;
		if (titleMax > 20) {
			graphics.text(font, Component.literal(this.fit(font, "Ironman Museum", titleMax)).withStyle(ChatFormatting.BOLD), titleX, this.py + 7, accent, true);
		}
	}

	private int filterRowCount(Font font, int panelW) {
		int available = Math.max(1, panelW - 11);
		int rowX = 0;
		int rows = 1;

		for (String label : FILTER_LABELS) {
			int chipW = font.width(label) + 6;

			if (rowX > 0 && rowX + chipW > available) {
				rows++;
				rowX = 0;
			}

			if (chipW > available) {
				continue;
			}

			rowX += chipW + 2;
		}

		return rows;
	}

	private void renderFilters(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, int accent) {
		int chipX = this.px + 6;
		int chipY = this.py + 25;

		for (int i = 0; i < Filter.values().length; i++) {
			String label = FILTER_LABELS[i];
			int chipW = font.width(label) + 6;

			if (chipX > this.px + 6 && chipX + chipW > this.px + this.pw - 5) {
				chipX = this.px + 6;
				chipY += FILTER_H + 2;
			}

			if (chipX + chipW > this.px + this.pw - 5) {
				break;
			}

			boolean selected = Filter.values()[i] == this.filter;
			boolean hover = !this.apiKeyEditorOpen && inside(mouseX, mouseY, chipX, chipY, chipW, FILTER_H);
			graphics.fill(chipX, chipY, chipX + chipW, chipY + FILTER_H, selected ? mix(accent, CARD_BG, 0.72F) : (hover ? CARD_HOVER : 0xAA131D2C));
			graphics.outline(chipX, chipY, chipW, FILTER_H, selected ? accent : withAlpha(accent, 0x44));
			graphics.centeredText(font, label, chipX + chipW / 2, chipY + 3, selected ? TEXT : MUTED);
			this.zones.add(new HitZone(ZoneType.FILTER, "", i, chipX, chipY, chipW, FILTER_H));
			chipX += chipW + 2;
		}
	}

	private void ensureSelection(List<Estimate> visible) {
		if (this.selectedId != null) {
			for (Estimate estimate : visible) {
				if (estimate.id().equals(this.selectedId)) {
					return;
				}
			}
		}

		this.selectedId = visible.isEmpty() ? null : visible.get(0).id();
		this.detailScroll = 0;
	}

	private void renderList(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, List<Estimate> visible, int accent) {
		int viewTop = this.listTop;
		int viewBottom = this.listBottom;
		int viewH = Math.max(1, viewBottom - viewTop);
		int totalH = visible.size() * ROW_H;
		this.maxListScroll = Math.max(0, totalH - viewH);
		this.listScroll = clamp(this.listScroll, 0, this.maxListScroll);
		int rowX = this.px + 4;
		int rowW = this.pw - 14;

		graphics.enableScissor(this.px + 4, viewTop, this.px + this.pw - 4, viewBottom);

		if (visible.isEmpty()) {
			graphics.centeredText(font, "No accessories match this filter", this.px + this.pw / 2, viewTop + 12, MUTED);
		}

		String hoveredId = null;
		for (int i = 0; i < visible.size(); i++) {
			Estimate estimate = visible.get(i);
			int rowY = viewTop - this.listScroll + i * ROW_H;
			int rowH = ROW_H - 2;

			if (rowY + rowH <= viewTop || rowY >= viewBottom) {
				continue;
			}

			int clippedTop = Math.max(rowY, viewTop);
			int clippedBottom = Math.min(rowY + rowH, viewBottom);
			boolean hover = !this.apiKeyEditorOpen && inside(mouseX, mouseY, rowX, clippedTop, rowW, clippedBottom - clippedTop);
			boolean selected = estimate.id().equals(this.selectedId);
			boolean owned = estimate.status == EstimateStatus.OWNED;
			int rowAccent = owned ? MUTED : accent;

			if (hover) {
				hoveredId = estimate.id();
			}

			if (selected) {
				graphics.fill(rowX, rowY, rowX + rowW, rowY + rowH, mix(rowAccent, CARD_BG, 0.78F));
				graphics.fill(rowX, rowY, rowX + 2, rowY + rowH, rowAccent);
			} else if (hover) {
				graphics.fill(rowX, rowY, rowX + rowW, rowY + rowH, CARD_HOVER);
			} else {
				graphics.fill(rowX, rowY, rowX + rowW, rowY + rowH, CARD_BG);
			}

			graphics.fakeItem(estimate.item.iconStack(), rowX + 5, rowY + (rowH - 16) / 2);
			int textX = rowX + 24;
			int etaW = Math.min(58, Math.max(34, font.width(this.etaText(estimate)) + 2));
			int textW = Math.max(12, rowX + rowW - 4 - etaW - textX);
			int nameY = rowY + 4;
			int subY = nameY + 11;
			int nameColor = owned ? DIM : IronmanMuseumCatalog.rarityLabelColor(estimate.item.tier);
			graphics.text(font, this.fit(font, estimate.name(), textW), textX, nameY, nameColor, false);
			String subline = estimate.methodLabel + " · " + estimate.shortReason;
			graphics.text(font, this.fit(font, subline, textW), textX, subY, this.etaColor(estimate, accent), false);
			String eta = this.etaText(estimate);
			String etaFit = this.fit(font, eta, etaW);
			graphics.text(font, etaFit, rowX + rowW - 4 - font.width(etaFit), nameY, this.etaColor(estimate, accent), false);
			this.zones.add(new HitZone(ZoneType.ROW, estimate.id(), 0, rowX, clippedTop, rowW, clippedBottom - clippedTop));
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, this.px + this.pw - 6, viewTop, viewH, totalH, this.listScroll, this.maxListScroll, accent);

		if (hoveredId != null && !hoveredId.equals(this.selectedId)) {
			this.selectedId = hoveredId;
			this.detailScroll = 0;
		}
	}

	private void renderDetail(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, List<Estimate> visible, MuseumSnapshot snapshot, int accent) {
		Estimate selected = null;

		for (Estimate estimate : visible) {
			if (estimate.id().equals(this.selectedId)) {
				selected = estimate;
				break;
			}
		}

		int x = this.detailInnerX;
		int w = this.detailInnerW;

		if (selected == null) {
			graphics.centeredText(font, "Select an accessory", this.px + this.pw / 2, this.detailTop + 22, MUTED);
			graphics.centeredText(font, "Hover or click an item", this.px + this.pw / 2, this.detailTop + 34, DIM);
			this.maxDetailScroll = 0;
			return;
		}

		int iconBox = 20;
		int headerY = this.detailTop + 2;
		graphics.fill(x, headerY, x + iconBox, headerY + iconBox, CARD_BG);
		graphics.outline(x, headerY, iconBox, iconBox, withAlpha(accent, 0x77));
		graphics.fakeItem(selected.item.iconStack(), x + 2, headerY + 2);
		String eta = this.etaText(selected);
		int etaW = font.width(eta);
		int etaX = x + w - etaW;
		int textX = x + iconBox + 5;
		int titleW = Math.max(20, etaX - textX - 4);
		int nameColor = selected.status == EstimateStatus.OWNED ? DIM : IronmanMuseumCatalog.rarityLabelColor(selected.item.tier);
		graphics.text(font, Component.literal(this.fit(font, selected.name(), titleW)).withStyle(ChatFormatting.BOLD), textX, headerY, nameColor, true);
		String meta = (selected.item.tier.isBlank() ? "UNKNOWN" : selected.item.tier) + " · " + selected.methodLabel + (selected.approximate ? " · approx." : "");
		graphics.text(font, this.fit(font, meta, titleW), textX, headerY + 11, MUTED, false);
		graphics.text(font, eta, etaX, headerY + 5, this.etaColor(selected, accent), true);

		int buttonY = this.detailTop + 25;
		int buttonH = 15;
		String buttonLabel = "Open /recipe " + selected.name();
		int buttonW = Math.min(w, Math.max(90, font.width(buttonLabel) + 12));
		boolean buttonHover = !this.apiKeyEditorOpen && inside(mouseX, mouseY, x, buttonY, buttonW, buttonH);
		graphics.fill(x, buttonY, x + buttonW, buttonY + buttonH, buttonHover ? accent : withAlpha(accent, 0x44));
		graphics.outline(x, buttonY, buttonW, buttonH, accent);
		graphics.centeredText(font, this.fit(font, buttonLabel, buttonW - 6), x + buttonW / 2, buttonY + 4, buttonHover ? 0xFF0B1220 : TEXT);
		this.zones.add(new HitZone(ZoneType.RECIPE_BUTTON, "", 0, x, buttonY, buttonW, buttonH));

		if (w - buttonW > 48) {
			graphics.text(font, this.fit(font, "Click row for recipe", w - buttonW - 6), x + buttonW + 6, buttonY + 4, DIM, false);
		}

		int scrollTop = this.detailScrollTop;
		int scrollBottom = this.detailScrollBottom;
		int viewH = Math.max(4, scrollBottom - scrollTop);
		int contentH = this.measureDetailContent(font, selected, w);
		this.maxDetailScroll = Math.max(0, contentH - viewH);
		this.detailScroll = clamp(this.detailScroll, 0, this.maxDetailScroll);
		graphics.enableScissor(x, scrollTop, x + w, scrollBottom);
		int cursorY = scrollTop - this.detailScroll;

		if (!selected.requirements.isEmpty()) {
			if (cursorY + 11 >= scrollTop && cursorY <= scrollBottom) {
				graphics.text(font, "REQUIREMENTS", x, cursorY, accent, true);
			}
			cursorY += 11;

			for (RequirementCheck check : selected.requirements) {
				if (cursorY + 10 >= scrollTop && cursorY <= scrollBottom) {
					int color = requirementColor(check.status());
					drawDot(graphics, x, cursorY + 2, 4, color);
					String text = check.requirement().display() + " · " + check.detail() + (check.hours() > 0.0D ? " · +" + IronmanMuseumEstimator.formatDuration(check.hours()) : "");
					graphics.text(font, this.fit(font, text, w - 7), x + 7, cursorY, color, false);
				}
				cursorY += 10;
			}

			cursorY += 4;
		}

		RecipeDef recipe = selected.item.recipe;
		if (cursorY + 11 >= scrollTop && cursorY <= scrollBottom) {
			graphics.text(font, recipe == null ? "SOURCE" : "RECIPE", x, cursorY, accent, true);
		}
		cursorY += 11;

		if (recipe != null && recipe.kind() == RecipeKind.CRAFT && recipe.slots().stream().anyMatch(slot -> slot != null)) {
			int slotSize = 22;
			int gap = 1;
			int gridSize = slotSize * 3 + gap * 2;
			int gridX = x;
			int gridY = cursorY;

			if (gridY + gridSize >= scrollTop && gridY <= scrollBottom) {
				for (int i = 0; i < 9; i++) {
					int cx = gridX + (i % 3) * (slotSize + gap);
					int cy = gridY + (i / 3) * (slotSize + gap);
					graphics.fill(cx, cy, cx + slotSize, cy + slotSize, PANEL_BG);
					graphics.outline(cx, cy, slotSize, slotSize, SLOT_BORDER);
					Ingredient slot = i < recipe.slots().size() ? recipe.slots().get(i) : null;

					if (slot != null) {
						ItemDef ingredient = IronmanMuseumCatalog.INSTANCE.item(slot.id());
						int owned = snapshot.owned(slot.id());
						boolean enough = owned >= slot.count();
						graphics.fakeItem(ingredient == null ? new ItemStack(Items.PAPER) : ingredient.iconStack(), cx + 3, cy + 3);
						String countText = String.valueOf(slot.count());
						graphics.text(font, countText, cx + slotSize - 1 - font.width(countText), cy + slotSize - 8, enough ? GREEN : RED, true);
					}
				}
			}

			int infoX = gridX + gridSize + 6;
			int infoW = Math.max(10, x + w - infoX);
			int infoY = gridY;
			int shown = 0;

			for (Ingredient ingredient : recipe.ingredients()) {
				if (shown >= 4) {
					break;
				}

				if (infoY + 10 >= scrollTop && infoY <= scrollBottom) {
					ItemDef ingredientDef = IronmanMuseumCatalog.INSTANCE.item(ingredient.id());
					int owned = snapshot.owned(ingredient.id());
					boolean enough = owned >= ingredient.count();
					String ingredientName = ingredientDef == null ? ingredient.id() : ingredientDef.name;
					String line = ingredient.count() + "x " + ingredientName + " · " + Math.min(owned, 9999) + "/" + ingredient.count();
					graphics.text(font, this.fit(font, line, infoW), infoX, infoY, enough ? GREEN : AMBER, false);
				}

				infoY += 10;
				shown++;
			}

			if (recipe.ingredients().size() > 4 && infoY + 10 >= scrollTop && infoY <= scrollBottom) {
				graphics.text(font, "+" + (recipe.ingredients().size() - 4) + " more ingredients", infoX, infoY, DIM, false);
			}

			cursorY = gridY + gridSize + 4;
		} else if (recipe != null) {
			if (recipe.coinCost() > 0L) {
				if (cursorY + 10 >= scrollTop && cursorY <= scrollBottom) {
					graphics.text(font, this.fit(font, "NPC purchase: " + recipe.coinCost() + " coins", w), x, cursorY, TEXT, false);
				}
				cursorY += 10;
			}

			for (Ingredient ingredient : recipe.ingredients()) {
				if (cursorY + 10 >= scrollTop && cursorY <= scrollBottom) {
					ItemDef ingredientDef = IronmanMuseumCatalog.INSTANCE.item(ingredient.id());
					int owned = snapshot.owned(ingredient.id());
					boolean enough = owned >= ingredient.count();
					String ingredientName = ingredientDef == null ? ingredient.id() : ingredientDef.name;
					graphics.text(font, this.fit(font, ingredient.count() + "x " + ingredientName + " · " + owned + "/" + ingredient.count(), w), x, cursorY, enough ? GREEN : AMBER, false);
				}
				cursorY += 10;
			}

			if (recipe.kind() == RecipeKind.FORGE && recipe.forgeSeconds() > 0) {
				if (cursorY + 10 >= scrollTop && cursorY <= scrollBottom) {
					graphics.text(font, this.fit(font, "Forge duration: " + IronmanMuseumEstimator.formatDuration(recipe.forgeSeconds() / 3600.0D), w), x, cursorY, TEXT, false);
				}
				cursorY += 10;
			}

			cursorY += 4;
		} else {
			String source = selected.item.obtainment.isBlank() ? "No crafting recipe - obtained through world drops or activities." : selected.item.obtainment;
			List<FormattedCharSequence> lines = font.split(Component.literal(source), w);

			for (FormattedCharSequence line : lines) {
				if (cursorY + 10 >= scrollTop && cursorY <= scrollBottom) {
					graphics.text(font, line, x, cursorY, MUTED, false);
				}
				cursorY += 10;
			}

			cursorY += 4;
		}

		if (cursorY + 11 >= scrollTop && cursorY <= scrollBottom) {
			graphics.text(font, "TIME BREAKDOWN", x, cursorY, accent, true);
		}
		cursorY += 11;

		for (BreakdownLine line : selected.breakdown) {
			if (cursorY + 10 >= scrollTop && cursorY <= scrollBottom) {
				int color = breakdownColor(line.kind());
				int indent = Math.min(14, Math.max(0, line.depth()) * 4);

				if (line.hours() > 0.0D) {
					String hours = "+" + IronmanMuseumEstimator.formatDuration(line.hours());
					int hoursW = font.width(hours);
					graphics.text(font, hours, x + w - hoursW, cursorY, color, false);
					graphics.text(font, this.fit(font, line.text(), Math.max(10, w - hoursW - indent - 4)), x + indent, cursorY, color, false);
				} else {
					graphics.text(font, this.fit(font, line.text(), Math.max(10, w - indent)), x + indent, cursorY, color, false);
				}
			}

			cursorY += 10;
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, this.px + this.pw - 6, scrollTop, viewH, contentH, this.detailScroll, this.maxDetailScroll, accent);
	}

	private int measureDetailContent(Font font, Estimate estimate, int innerW) {
		int height = 0;

		if (!estimate.requirements.isEmpty()) {
			height += 11 + estimate.requirements.size() * 10 + 4;
		}

		height += 11;
		RecipeDef recipe = estimate.item.recipe;

		if (recipe != null && recipe.kind() == RecipeKind.CRAFT && recipe.slots().stream().anyMatch(slot -> slot != null)) {
			height += 68 + 4;
		} else if (recipe != null) {
			if (recipe.coinCost() > 0L) {
				height += 10;
			}

			height += recipe.ingredients().size() * 10;

			if (recipe.kind() == RecipeKind.FORGE && recipe.forgeSeconds() > 0) {
				height += 10;
			}

			height += 4;
		} else {
			String source = estimate.item.obtainment.isBlank() ? "No crafting recipe - obtained through world drops or activities." : estimate.item.obtainment;
			height += Math.max(1, font.split(Component.literal(source), innerW).size()) * 10 + 4;
		}

		height += 11 + estimate.breakdown.size() * 10;
		return height;
	}

	private void renderFooter(GuiGraphicsExtractor graphics, Font font, MuseumSnapshot snapshot, int accent) {
		int y = this.py + this.ph - FOOTER_H;
		graphics.fill(this.px + 4, y, this.px + this.pw - 4, y + 1, withAlpha(accent, 0x33));
		boolean loading = IronmanMuseumService.INSTANCE.isLoading();
		String status = loading ? "Refreshing profile..." : snapshot.status();
		if (status == null || status.isBlank()) {
			status = "Ready";
		}
		graphics.text(font, this.fit(font, status, this.pw - 12), this.px + 6, y + 2, loading ? BLUE : DIM, false);
	}

	private void renderApiKeyModal(GuiGraphicsExtractor graphics, Font font, Screen screen, int mouseX, int mouseY, int accent) {
		String description = "Enter your Hypixel API key to read sacks, collection progress, slayer XP and inventories for the Ironman estimate. Create a key at developer.hypixel.net. Stored locally in config/undefinedsb.json.";
		int panelW = Math.min(Math.max(240, screen.width - 32), 420);
		List<FormattedCharSequence> lines = font.split(Component.literal(description), panelW - 28);
		int descH = Math.max(1, lines.size()) * 10;
		int inputOffset = 26 + descH + 8;
		int panelH = inputOffset + 20 + 12 + 18 + 12;
		int panelX = (screen.width - panelW) / 2;
		int panelY = (screen.height - panelH) / 2;
		int inputX = panelX + 14;
		int inputY = panelY + inputOffset;
		int inputW = panelW - 28;
		int buttonY = inputY + 20 + 12;
		int buttonW = 72;
		int saveX = panelX + panelW - 14 - buttonW;
		int cancelX = saveX - 6 - buttonW;

		graphics.fill(0, 0, screen.width, screen.height, 0xCC000000);
		graphics.fill(panelX + 3, panelY + 3, panelX + panelW + 3, panelY + panelH + 3, 0x66000000);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
		graphics.outline(panelX, panelY, panelW, panelH, withAlpha(accent, 0xCC));
		graphics.fill(panelX, panelY, panelX + panelW, panelY + 2, accent);
		graphics.text(font, "Hypixel API Key", panelX + 14, panelY + 12, accent, true);
		int lineY = panelY + 26;

		for (FormattedCharSequence line : lines) {
			graphics.text(font, line, panelX + 14, lineY, MUTED, false);
			lineY += 10;
		}

		graphics.fill(inputX, inputY, inputX + inputW, inputY + 20, SLOT_BG);
		graphics.outline(inputX, inputY, inputW, 20, accent);

		if (this.apiKeyText.isEmpty()) {
			graphics.text(font, "Paste your Hypixel API key...", inputX + 5, inputY + 6, DIM, false);
		} else {
			String shown = this.fit(font, this.apiKeyText, inputW - 10);
			graphics.text(font, shown, inputX + 5, inputY + 6, 0xFFFDE68A, false);

			if ((System.currentTimeMillis() / 500L) % 2L == 0L) {
				int caretX = Math.min(inputX + inputW - 4, inputX + 5 + font.width(shown));
				graphics.fill(caretX, inputY + 5, caretX + 1, inputY + 15, TEXT);
			}
		}

		boolean cancelHover = inside(mouseX, mouseY, cancelX, buttonY, buttonW, 18);
		boolean saveHover = inside(mouseX, mouseY, saveX, buttonY, buttonW, 18);
		graphics.fill(cancelX, buttonY, cancelX + buttonW, buttonY + 18, cancelHover ? withAlpha(accent, 0x55) : CONTROL_BG);
		graphics.outline(cancelX, buttonY, buttonW, 18, withAlpha(accent, 0x99));
		graphics.centeredText(font, "Cancel", cancelX + buttonW / 2, buttonY + 5, cancelHover ? TEXT : MUTED);
		graphics.fill(saveX, buttonY, saveX + buttonW, buttonY + 18, saveHover ? accent : withAlpha(accent, 0x44));
		graphics.outline(saveX, buttonY, buttonW, 18, accent);
		graphics.centeredText(font, "Save Key", saveX + buttonW / 2, buttonY + 5, saveHover ? 0xFF0B1220 : TEXT);
		this.zones.add(new HitZone(ZoneType.MODAL_CANCEL, "", 0, cancelX, buttonY, buttonW, 18));
		this.zones.add(new HitZone(ZoneType.MODAL_SAVE, "", 0, saveX, buttonY, buttonW, 18));
	}

	private boolean mouseClicked(Screen screen, MouseButtonEvent event) {
		if (this.hidden || !UndefinedSBConfig.IMUSEUM_ENABLED.get()) {
			return true;
		}

		this.updateLayout(screen);
		double mouseX = event.x();
		double mouseY = event.y();

		if (this.apiKeyEditorOpen) {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
				for (HitZone zone : this.zones) {
					if (!inside(mouseX, mouseY, zone.x(), zone.y(), zone.width(), zone.height())) {
						continue;
					}

					if (zone.type() == ZoneType.MODAL_SAVE) {
						this.saveApiKey();
						return false;
					}

					if (zone.type() == ZoneType.MODAL_CANCEL) {
						this.apiKeyEditorOpen = false;
						return false;
					}
				}
			}

			return false;
		}

		if (!inside(mouseX, mouseY, this.px, this.py, this.pw, this.ph)) {
			return true;
		}

		this.captured = true;

		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}

		for (HitZone zone : this.zones) {
			if (!inside(mouseX, mouseY, zone.x(), zone.y(), zone.width(), zone.height())) {
				continue;
			}

			switch (zone.type()) {
				case HEADER_BUTTON -> {
					this.handleHeaderButton(zone.data());
					return false;
				}
				case FILTER -> {
					int index = zone.index();

					if (index >= 0 && index < Filter.values().length) {
						this.filter = Filter.values()[index];
						this.listScroll = 0;
						this.detailScroll = 0;
						this.selectedId = null;
					}

					return false;
				}
				case RECIPE_BUTTON -> {
					this.runRecipe(this.findEstimate(this.selectedId));
					return false;
				}
				case ROW -> {
					this.runRecipe(this.findEstimate(zone.data()));
					return false;
				}
				default -> {
					return false;
				}
			}
		}

		if (mouseY < this.py + HEADER_H) {
			this.moving = true;
			this.moveMoved = false;
			this.moveStartMouseX = event.x();
			this.moveStartMouseY = event.y();
			this.moveStartPanelX = this.px;
			this.moveStartPanelY = this.py;
			this.dragPanelX = this.px;
			this.dragPanelY = this.py;
		}

		return false;
	}

	private void handleHeaderButton(String key) {
		switch (key) {
			case "close" -> {
				this.hidden = true;
				this.captured = false;
			}
			case "refresh" -> IronmanMuseumService.INSTANCE.refresh(true);
			case "config" -> Minecraft.getInstance().setScreenAndShow(new UndefinedConfigScreen(UndefinedSBConfig.CATEGORY_IMUSEUM));
			case "key" -> {
				this.apiKeyEditorOpen = true;
				this.captured = false;
				this.apiKeyText = UndefinedSBConfig.PARTY_API_KEY.get();
			}
			default -> {
			}
		}
	}

	private boolean mouseReleased(Screen screen, MouseButtonEvent event) {
		if (this.hidden || !UndefinedSBConfig.IMUSEUM_ENABLED.get()) {
			return true;
		}

		if (this.apiKeyEditorOpen) {
			return false;
		}

		if (this.moving) {
			this.moving = false;
			this.captured = false;
			boolean moved = this.moveMoved;
			this.moveMoved = false;

			if (moved) {
				UndefinedSBConfig.IMUSEUM_WINDOW_X.set(this.dragPanelX);
				UndefinedSBConfig.IMUSEUM_WINDOW_Y.set(this.dragPanelY);
			}

			return false;
		}

		if (this.captured) {
			this.captured = false;
			return false;
		}

		return true;
	}

	private boolean mouseDragged(Screen screen, MouseButtonEvent event) {
		if (this.hidden || !UndefinedSBConfig.IMUSEUM_ENABLED.get()) {
			return true;
		}

		if (this.apiKeyEditorOpen) {
			return false;
		}

		if (this.moving) {
			double dx = event.x() - this.moveStartMouseX;
			double dy = event.y() - this.moveStartMouseY;

			if (!this.moveMoved && (Math.abs(dx) > 2.0D || Math.abs(dy) > 2.0D)) {
				this.moveMoved = true;
			}

			if (this.moveMoved) {
				int maxX = Math.max(0, screen.width - this.pw - MARGIN);
				int maxY = Math.max(0, screen.height - this.ph - MARGIN);
				this.dragPanelX = clamp((int) Math.round(this.moveStartPanelX + dx), 0, maxX);
				this.dragPanelY = clamp((int) Math.round(this.moveStartPanelY + dy), 0, maxY);
				this.px = this.dragPanelX;
				this.py = this.dragPanelY;
			}

			return false;
		}

		return !this.captured;
	}

	private boolean mouseScrolled(Screen screen, double mouseX, double mouseY, double scrollY) {
		if (this.hidden || !UndefinedSBConfig.IMUSEUM_ENABLED.get()) {
			return true;
		}

		if (this.apiKeyEditorOpen) {
			return false;
		}

		this.updateLayout(screen);

		if (!inside(mouseX, mouseY, this.px, this.py, this.pw, this.ph)) {
			return true;
		}

		if (scrollY == 0.0D) {
			return false;
		}

		int direction = scrollY > 0.0D ? -1 : 1;

		if (inside(mouseX, mouseY, this.px + 4, this.listTop, this.pw - 8, Math.max(1, this.listBottom - this.listTop))) {
			this.listScroll = clamp(this.listScroll + direction * ROW_H, 0, this.maxListScroll);
		} else if (inside(mouseX, mouseY, this.detailInnerX, this.detailScrollTop, this.detailInnerW, Math.max(1, this.detailScrollBottom - this.detailScrollTop))) {
			this.detailScroll = clamp(this.detailScroll + direction * 18, 0, this.maxDetailScroll);
		}

		return false;
	}

	private boolean keyPressed(Screen screen, KeyEvent event) {
		if (this.hidden || !UndefinedSBConfig.IMUSEUM_ENABLED.get()) {
			return true;
		}

		if (!this.apiKeyEditorOpen) {
			return true;
		}

		if (event.isEscape()) {
			this.apiKeyEditorOpen = false;
			return false;
		}

		if (event.isConfirmation()) {
			this.saveApiKey();
			return false;
		}

		if (event.isPaste()) {
			this.appendApiKey(Minecraft.getInstance().keyboardHandler.getClipboard());
			return false;
		}

		if (event.input() == InputConstants.KEY_BACKSPACE && !this.apiKeyText.isEmpty()) {
			int end = this.apiKeyText.length();
			int start = end - 1;

			if (Character.isLowSurrogate(this.apiKeyText.charAt(start)) && start > 0 && Character.isHighSurrogate(this.apiKeyText.charAt(start - 1))) {
				start--;
			}

			this.apiKeyText = this.apiKeyText.substring(0, start);
		}

		return false;
	}

	private boolean charTyped(Screen screen, CharacterEvent event) {
		if (this.hidden || !UndefinedSBConfig.IMUSEUM_ENABLED.get()) {
			return true;
		}

		if (!this.apiKeyEditorOpen) {
			return true;
		}

		int codepoint = event.codepoint();

		if (codepoint >= 32 && codepoint != 167 && event.isAllowedChatCharacter()) {
			int max = UndefinedSBConfig.PARTY_API_KEY.maxLength();

			if (codepoint > 126) {
				return false;
			}

			String character = Character.toString(codepoint);

			if (this.apiKeyText.length() + character.length() <= max) {
				this.apiKeyText += character;
			}
		}

		return false;
	}

	private void appendApiKey(String raw) {
		if (raw == null) {
			return;
		}

		int max = UndefinedSBConfig.PARTY_API_KEY.maxLength();

		for (int i = 0; i < raw.length() && this.apiKeyText.length() < max; ) {
			int codepoint = raw.codePointAt(i);
			i += Character.charCount(codepoint);

			if (codepoint < 33 || codepoint > 126) {
				continue;
			}

			String character = Character.toString(codepoint);

			if (this.apiKeyText.length() + character.length() <= max) {
				this.apiKeyText += character;
			}
		}
	}

	private void saveApiKey() {
		String value = this.apiKeyText.trim();
		this.apiKeyEditorOpen = false;

		if (!UndefinedSBConfig.PARTY_API_KEY.set(value)) {
			IronmanMuseumService.INSTANCE.refresh(true);
		}
	}

	private void runRecipe(Estimate estimate) {
		if (estimate == null) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		client.gui.setScreen(null);

		if (client.getConnection() != null) {
			client.getConnection().sendCommand("recipe " + estimate.name());
		}
	}

	private Estimate findEstimate(String id) {
		if (id == null) {
			return null;
		}

		for (Estimate estimate : IronmanMuseumService.INSTANCE.estimates()) {
			if (estimate.id().equals(id)) {
				return estimate;
			}
		}

		return null;
	}

	private List<Estimate> filtered(List<Estimate> all) {
		List<Estimate> result = new ArrayList<>();

		for (Estimate estimate : all) {
			switch (this.filter) {
				case EASIEST -> {
					if (estimate.status != EstimateStatus.LIMITED) {
						result.add(estimate);
					}
				}
				case CRAFTABLE -> {
					if (estimate.item.hasRecipe() && estimate.status != EstimateStatus.LIMITED) {
						result.add(estimate);
					}
				}
				case UPGRADABLE -> {
					if (estimate.item.isUpgrade() && estimate.status != EstimateStatus.LIMITED) {
						result.add(estimate);
					}
				}
				case OWNED -> {
					if (estimate.status == EstimateStatus.OWNED) {
						result.add(estimate);
					}
				}
				case ALL -> result.add(estimate);
			}
		}

		return result;
	}

	private String etaText(Estimate estimate) {
		return switch (estimate.status) {
			case OWNED -> "Owned";
			case LIMITED -> "Event";
			case READY -> estimate.shortReason.equals("Buy now") ? "Buy now" : "Craft now";
			default -> "~" + IronmanMuseumEstimator.formatDuration(estimate.hours);
		};
	}

	private int etaColor(Estimate estimate, int accent) {
		return switch (estimate.status) {
			case READY -> GREEN;
			case OWNED, LIMITED -> DIM;
			default -> estimate.hours <= 0.5D ? GREEN : estimate.hours <= 4.0D ? accent : estimate.hours <= 24.0D ? AMBER : RED;
		};
	}

	private static int requirementColor(String status) {
		return switch (status) {
			case "MET" -> GREEN;
			case "COVERED" -> BLUE;
			case "UNMET" -> AMBER;
			default -> MUTED;
		};
	}

	private static int breakdownColor(String kind) {
		return switch (kind) {
			case "requirement" -> AMBER;
			case "covered" -> BLUE;
			case "forge", "trade" -> 0xFFFDE68A;
			case "base" -> TEXT;
			case "craft" -> accent();
			case "owned" -> DIM;
			default -> MUTED;
		};
	}

	private void drawScrollbar(GuiGraphicsExtractor graphics, int trackX, int top, int viewHeight, int totalHeight, int scroll, int maxScroll, int accent) {
		if (maxScroll <= 0 || totalHeight <= 0) {
			return;
		}

		graphics.fill(trackX, top, trackX + 2, top + viewHeight, 0x441E293B);
		int thumbHeight = Math.max(10, (int) ((long) viewHeight * viewHeight / totalHeight));
		int thumbY = top + (int) ((long) scroll * (viewHeight - thumbHeight) / maxScroll);
		graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, accent);
	}

	private String fit(Font font, String text, int maxWidth) {
		if (text == null) {
			return "";
		}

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

	private static void drawDot(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
		graphics.fill(x, y, x + size, y + size, color);
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return width > 0 && height > 0 && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private record MuseumBounds(int left, int top, int width, int height) {
	}

	private record HitZone(ZoneType type, String data, int index, int x, int y, int width, int height) {
	}

	private enum Filter {
		EASIEST,
		CRAFTABLE,
		UPGRADABLE,
		OWNED,
		ALL
	}

	private enum ZoneType {
		HEADER_BUTTON,
		FILTER,
		ROW,
		RECIPE_BUTTON,
		MODAL_SAVE,
		MODAL_CANCEL
	}
}
