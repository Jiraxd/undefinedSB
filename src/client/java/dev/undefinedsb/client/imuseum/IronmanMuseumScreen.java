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
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.Requirement;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.BreakdownLine;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.Estimate;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.EstimateStatus;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.IngredientCheck;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.RequirementCheck;
import dev.undefinedsb.config.UndefinedSBConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

public final class IronmanMuseumScreen extends Screen {
	private final IronmanFeature feature;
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

	private final List<ClickZone> clickZones = new ArrayList<>();
	private Filter filter = Filter.EASIEST;
	private String selectedId;
	private int listScroll;
	private int maxListScroll;
	private int detailScroll;
	private int maxDetailScroll;
	private int leftX;
	private int leftY;
	private int leftW;
	private int leftH;
	private int rightX;
	private int rightY;
	private int rightW;
	private int rightH;
	private int areaX;
	private int areaY;
	private int areaW;
	private int areaH;
	private int filterY;
	private int listTop;
	private int listBottom;
	private int rowHeight;
	private int detailClipTop;
	private int detailClipBottom;
	private int recipeButtonX;
	private int recipeButtonY;
	private int recipeButtonW;
	private int recipeButtonH;
	private EditBox apiKeyInput;
	private boolean apiKeyEditorOpen;
	private int apiKeySaveX;
	private int apiKeySaveY;
	private int apiKeySaveW;
	private int apiKeySaveH;
	private int apiKeyCancelX;
	private int apiKeyCancelY;
	private int apiKeyCancelW;
	private int apiKeyCancelH;

	public IronmanMuseumScreen(IronmanFeature feature) {
		super(Component.literal(feature.title));
		this.feature = feature;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void setInitialFocus() {
		this.clearFocus();
	}

	@Override
	protected void init() {
		super.init();

		if (this.apiKeyInput == null) {
			this.apiKeyInput = new EditBox(this.font, 0, 0, 200, 20, Component.literal("Hypixel API Key"));
			this.apiKeyInput.setMaxLength(UndefinedSBConfig.PARTY_API_KEY.maxLength());
			this.apiKeyInput.setHint(Component.literal("Paste your Hypixel API key..."));
			this.apiKeyInput.setTextColor(0xFFFDE68A);
			this.addRenderableWidget(this.apiKeyInput);
		}

		this.apiKeyInput.setVisible(this.apiKeyEditorOpen);
		this.feature.service.refresh(false);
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

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		if (this.feature.windowedScreen) {
			graphics.fillGradient(0, 0, this.width, this.height, 0x99060A11, 0x990E1727);
		} else {
			graphics.fillGradient(0, 0, this.width, this.height, 0xFF060A11, 0xFF0E1727);
			graphics.fillGradient(0, 0, this.width, 96, withAlpha(accent(), 0x24), 0x00000000);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		this.clickZones.clear();
		int accent = accent();
		int gap = this.width < 600 ? 5 : 8;
		int headerH = 36;

		if (this.feature.windowedScreen) {
			this.areaW = Math.max(260, Math.min(this.width - 16, Math.round(this.width * 0.70F)));
			this.areaH = Math.max(170, Math.min(this.height - 16, Math.round(this.height * 0.70F)));
			this.areaX = (this.width - this.areaW) / 2;
			this.areaY = (this.height - this.areaH) / 2;
		} else {
			this.areaX = 0;
			this.areaY = 0;
			this.areaW = this.width;
			this.areaH = this.height;
		}

		int bodyTop = this.areaY + headerH + gap;
		int bodyH = Math.max(40, this.areaH - headerH - gap);

		this.leftX = this.areaX;
		this.leftY = bodyTop;
		int minLeft = this.feature.windowedScreen ? Math.min(200, Math.max(100, this.areaW / 3)) : 200;
		this.leftW = clamp((int) (this.areaW * 0.44F), minLeft, 460);
		this.leftH = bodyH;
		this.rightX = this.leftX + this.leftW + gap;
		this.rightY = bodyTop;
		this.rightW = Math.max(24, this.areaX + this.areaW - this.rightX);
		this.rightH = bodyH;
		this.filterY = this.leftY + 7;
		int filterRows = this.filterRowCount(this.leftW);
		this.listTop = this.filterY + filterRows * 15 + (filterRows - 1) * 2 + 7;
		this.listBottom = this.leftY + this.leftH - 5;
		this.rowHeight = this.height < 330 ? 26 : 30;

		MuseumSnapshot snapshot = this.feature.service.snapshot();
		List<Estimate> all = this.feature.service.estimates();
		List<Estimate> visible = this.filtered(all);

		this.renderHeader(graphics, mouseX, mouseY, all, snapshot, accent);
		this.renderList(graphics, mouseX, mouseY, all, visible, accent);
		this.renderDetail(graphics, mouseX, mouseY, visible, snapshot, accent);

		if (this.apiKeyEditorOpen) {
			this.clickZones.clear();
			this.renderApiKeyModal(graphics, mouseX, mouseY, accent);
		}

		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private void renderHeader(GuiGraphicsExtractor graphics, int mouseX, int mouseY, List<Estimate> all, MuseumSnapshot snapshot, int accent) {
		int x = this.areaX;
		int y = this.areaY;
		int w = this.areaW;
		int h = 36;
		graphics.fill(x, y, x + w, y + h, PANEL_BG);
		graphics.outline(x, y, w, h, withAlpha(accent, 0x66));
		graphics.fill(x, y, x + w, y + 2, accent);
		boolean loading = this.feature.service.isLoading();
		boolean keyConfigured = !UndefinedSBConfig.PARTY_API_KEY.get().trim().isEmpty();
		int btnY = y + 9;
		int btnH = 18;
		int btnGap = 4;
		int closeW = this.font.width("Close") + 16;
		int refreshW = Math.max(this.font.width("Refreshing..."), this.font.width("Refresh")) + 16;
		int configW = this.font.width("Config") + 16;
		String keyLabel = w < 560 ? "Key" : "API Key";
		int keyW = this.font.width(keyLabel) + 16;
		int cursor = x + w - 10;
		cursor = this.drawHeaderButton(graphics, mouseX, mouseY, "Close", cursor - closeW, btnY, closeW, btnH, ZoneType.CLOSE, accent, false) - btnGap;
		String refreshLabel = loading ? "Refreshing" + ".".repeat(1 + (int) ((System.currentTimeMillis() / 350L) % 3)) : "Refresh";
		cursor = this.drawHeaderButton(graphics, mouseX, mouseY, refreshLabel, cursor - refreshW, btnY, refreshW, btnH, ZoneType.REFRESH, accent, true) - btnGap;
		cursor = this.drawHeaderButton(graphics, mouseX, mouseY, "Config", cursor - configW, btnY, configW, btnH, ZoneType.CONFIG, accent, false) - btnGap;
		cursor = this.drawHeaderButton(graphics, mouseX, mouseY, keyLabel, cursor - keyW, btnY, keyW, btnH, ZoneType.API_KEY, accent, !keyConfigured) - btnGap;
		int titleX = x + 12;
		int available = Math.max(20, cursor - titleX - 8);
		String title = w < 600 ? this.feature.shortTitle : this.feature.title;
		graphics.text(this.font, Component.literal(this.fit(title, available)).withStyle(ChatFormatting.BOLD), titleX, y + 7, accent, true);

		long ready = all.stream().filter(estimate -> estimate.status == EstimateStatus.READY).count();
		long owned = all.stream().filter(estimate -> estimate.status == EstimateStatus.OWNED).count();
		String subtitle = all.size() + " " + this.feature.itemPlural + " · " + ready + " ready · " + owned + " owned";
		graphics.text(this.font, this.fit(subtitle, available), titleX, y + 20, MUTED, false);
	}

	private int drawHeaderButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, String label, int x, int y, int w, int h, ZoneType type, int accent, boolean primary) {
		boolean hover = inside(mouseX, mouseY, x, y, w, h);
		int fill = primary
				? (hover ? accent : withAlpha(accent, 0x3A))
				: (hover ? withAlpha(accent, 0x58) : CONTROL_BG);
		int border = primary || hover ? accent : withAlpha(accent, 0x88);
		int textColor = primary && hover ? 0xFF0B1220 : (hover || primary ? TEXT : accent);
		graphics.fill(x, y, x + w, y + h, fill);
		graphics.outline(x, y, w, h, border);
		graphics.centeredText(this.font, label, x + w / 2, y + 5, textColor);
		this.clickZones.add(new ClickZone(type, "", 0, x, y, w, h));
		return x;
	}

	private void renderList(GuiGraphicsExtractor graphics, int mouseX, int mouseY, List<Estimate> all, List<Estimate> visible, int accent) {
		int x = this.leftX;
		int y = this.leftY;
		int w = this.leftW;
		int h = this.leftH;
		graphics.fill(x, y, x + w, y + h, PANEL_BG);
		graphics.outline(x, y, w, h, withAlpha(accent, 0x55));

		int chipX = x + 6;
		int chipY = this.filterY;
		for (int i = 0; i < Filter.values().length; i++) {
			Filter value = Filter.values()[i];
			String label = FILTER_LABELS[i];
			int chipW = this.font.width(label) + 6;

			if (chipX > x + 6 && chipX + chipW > x + w - 5) {
				chipX = x + 6;
				chipY += 17;
			}

			if (chipX + chipW > x + w - 5) {
				break;
			}

			boolean selected = value == this.filter;
			boolean hover = inside(mouseX, mouseY, chipX, chipY, chipW, 15);
			graphics.fill(chipX, chipY, chipX + chipW, chipY + 15, selected ? mix(accent, CARD_BG, 0.72F) : (hover ? CARD_HOVER : 0xAA131D2C));
			graphics.outline(chipX, chipY, chipW, 15, selected ? accent : withAlpha(accent, 0x44));
			graphics.centeredText(this.font, label, chipX + chipW / 2, chipY + 4, selected ? TEXT : MUTED);
			this.clickZones.add(new ClickZone(ZoneType.FILTER, "", value.ordinal(), chipX, chipY, chipW, 15));
			chipX += chipW + 2;
		}

		if (this.selectedId != null) {
			boolean found = false;

			for (Estimate estimate : visible) {
				if (estimate.id().equals(this.selectedId)) {
					found = true;
					break;
				}
			}

			if (!found) {
				this.selectedId = visible.isEmpty() ? null : visible.get(0).id();
				this.detailScroll = 0;
			}
		} else if (!visible.isEmpty()) {
			this.selectedId = visible.get(0).id();
			this.detailScroll = 0;
		}

		int viewH = Math.max(10, this.listBottom - this.listTop);
		int totalH = visible.size() * this.rowHeight;
		this.maxListScroll = Math.max(0, totalH - viewH);
		this.listScroll = clamp(this.listScroll, 0, this.maxListScroll);
		graphics.enableScissor(x + 4, this.listTop, x + w - 4, this.listBottom);

		if (visible.isEmpty()) {
			graphics.centeredText(this.font, this.fit("No " + this.feature.itemPlural + " match this filter", w - 12), x + w / 2, this.listTop + 18, MUTED);
		}

		String hoveredId = null;

		for (int i = 0; i < visible.size(); i++) {
			Estimate estimate = visible.get(i);
			int rowY = this.listTop - this.listScroll + i * this.rowHeight;
			int rowX = x + 5;
			int rowW = w - 10;
			int rowH = this.rowHeight - 2;

			if (rowY + rowH <= this.listTop || rowY >= this.listBottom) {
				continue;
			}

			int clippedTop = Math.max(rowY, this.listTop);
			int clippedBottom = Math.min(rowY + rowH, this.listBottom);
			boolean hover = inside(mouseX, mouseY, rowX, clippedTop, rowW, clippedBottom - clippedTop);
			boolean selected = estimate.id().equals(this.selectedId);
			boolean owned = estimate.status == EstimateStatus.OWNED;
			int rowAccent = owned ? MUTED : accent;

			if (hover) {
				hoveredId = estimate.id();
			}

			if (selected) {
				graphics.fill(rowX, rowY, rowX + rowW, rowY + rowH, mix(rowAccent, CARD_BG, 0.74F));
				graphics.fill(rowX, rowY, rowX + 2, rowY + rowH, rowAccent);
			} else if (hover) {
				graphics.fill(rowX, rowY, rowX + rowW, rowY + rowH, CARD_HOVER);
			} else {
				graphics.fill(rowX, rowY, rowX + rowW, rowY + rowH, 0xA6131D2C);
			}

			ItemStack icon = estimate.item.iconStack();
			graphics.fakeItem(icon, rowX + 6, rowY + (rowH - 16) / 2);
			int textX = rowX + 26;
			int etaW = Math.min(64, Math.max(38, this.font.width(this.etaText(estimate)) + 2));
			int textW = Math.max(20, rowX + rowW - 6 - etaW - textX);
			int nameY = rowY + (rowH >= 28 ? 4 : 3);
			int subY = nameY + 11;
			int nameColor = owned ? DIM : IronmanMuseumCatalog.rarityLabelColor(estimate.item.tier);
			graphics.text(this.font, this.fit(estimate.name(), textW), textX, nameY, nameColor, false);
			String subline = estimate.methodLabel + " · " + estimate.shortReason;
			graphics.text(this.font, this.fit(subline, textW), textX, subY, this.etaColor(estimate), false);
			String eta = this.etaText(estimate);
			graphics.text(this.font, this.fit(eta, etaW), rowX + rowW - 6 - this.font.width(this.fit(eta, etaW)), nameY, this.etaColor(estimate), false);

			if (clippedBottom > clippedTop) {
				this.clickZones.add(new ClickZone(ZoneType.ROW, estimate.id(), 0, rowX, clippedTop, rowW, clippedBottom - clippedTop));
			}
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, x + w - 4, this.listTop, viewH, totalH, this.listScroll, this.maxListScroll, accent);

		if (hoveredId != null && !this.apiKeyEditorOpen) {
			if (!hoveredId.equals(this.selectedId)) {
				this.detailScroll = 0;
				this.selectedId = hoveredId;
			}
		}
	}

	private void renderDetail(GuiGraphicsExtractor graphics, int mouseX, int mouseY, List<Estimate> visible, MuseumSnapshot snapshot, int accent) {
		int x = this.rightX;
		int y = this.rightY;
		int w = this.rightW;
		int h = this.rightH;
		graphics.fill(x, y, x + w, y + h, PANEL_BG);
		graphics.outline(x, y, w, h, withAlpha(accent, 0x55));
		Estimate selected = null;

		for (Estimate estimate : visible) {
			if (estimate.id().equals(this.selectedId)) {
				selected = estimate;
				break;
			}
		}

		if (selected == null) {
			graphics.centeredText(this.font, "Select an accessory to inspect it", x + w / 2, y + h / 2 - 10, MUTED);
			graphics.centeredText(this.font, "Items are ranked by estimated Ironman obtain time", x + w / 2, y + h / 2 + 2, DIM);
			return;
		}

		int innerX = x + 10;
		int innerW = Math.max(40, w - 20);
		int top = y + 9;
		int iconBox = 34;
		graphics.fill(innerX, top, innerX + iconBox, top + iconBox, CARD_BG);
		graphics.outline(innerX, top, iconBox, iconBox, withAlpha(accent, 0x77));
		graphics.fakeItem(selected.item.iconStack(), innerX + (iconBox - 16) / 2, top + (iconBox - 16) / 2);
		int textX = innerX + iconBox + 8;
		String eta = this.etaText(selected);
		int etaW = this.font.width(eta);
		int etaX = innerX + innerW - etaW;
		int titleW = Math.max(30, etaX - textX - 6);
		int nameColor = selected.status == EstimateStatus.OWNED ? DIM : IronmanMuseumCatalog.rarityLabelColor(selected.item.tier);
		graphics.text(this.font, Component.literal(this.fit(selected.name(), titleW)).withStyle(ChatFormatting.BOLD), textX, top + 1, nameColor, true);
		String meta = (selected.item.tier.isBlank() ? "UNKNOWN" : selected.item.tier) + " · " + selected.methodLabel + (selected.approximate ? " · approx." : "");
		graphics.text(this.font, this.fit(meta, titleW), textX, top + 13, MUTED, false);
		graphics.text(this.font, eta, etaX, top + 14, this.etaColor(selected), true);

		this.recipeButtonX = innerX;
		this.recipeButtonY = top + iconBox + 5;
		this.recipeButtonW = Math.min(innerW, Math.max(110, this.font.width("Open /recipe " + selected.name()) + 18));
		this.recipeButtonH = 18;
		boolean buttonHover = inside(mouseX, mouseY, this.recipeButtonX, this.recipeButtonY, this.recipeButtonW, this.recipeButtonH);
		graphics.fill(this.recipeButtonX, this.recipeButtonY, this.recipeButtonX + this.recipeButtonW, this.recipeButtonY + this.recipeButtonH, buttonHover ? accent : withAlpha(accent, 0x44));
		graphics.outline(this.recipeButtonX, this.recipeButtonY, this.recipeButtonW, this.recipeButtonH, accent);
		graphics.centeredText(this.font, this.fit("Open /recipe " + selected.name(), this.recipeButtonW - 8), this.recipeButtonX + this.recipeButtonW / 2, this.recipeButtonY + 5, buttonHover ? 0xFF0B1220 : TEXT);
		this.clickZones.add(new ClickZone(ZoneType.RECIPE_BUTTON, "", 0, this.recipeButtonX, this.recipeButtonY, this.recipeButtonW, this.recipeButtonH));
		int hintX = this.recipeButtonX + this.recipeButtonW + 8;
		int hintW = innerX + innerW - hintX;

		if (hintW > 30) {
			graphics.text(this.font, this.fit("Click a list item to open its recipe", hintW), hintX, this.recipeButtonY + 5, DIM, false);
		}

		this.detailClipTop = this.recipeButtonY + this.recipeButtonH + 7;
		this.detailClipBottom = y + h - 8;
		int viewH = Math.max(10, this.detailClipBottom - this.detailClipTop);
		int contentH = this.measureDetailContent(selected, innerW);
		this.maxDetailScroll = Math.max(0, contentH - viewH);
		this.detailScroll = clamp(this.detailScroll, 0, this.maxDetailScroll);
		graphics.enableScissor(innerX, this.detailClipTop, innerX + innerW, this.detailClipBottom);
		int cursorY = this.detailClipTop - this.detailScroll;

		// Requirements
		if (!selected.requirements.isEmpty()) {
			graphics.text(this.font, "REQUIREMENTS", innerX, cursorY, accent, true);
			cursorY += 12;

			for (RequirementCheck check : selected.requirements) {
				int color = this.requirementColor(check.status());
				drawDot(graphics, innerX, cursorY + 3, 4, color);
				String text = check.requirement().display() + " · " + check.detail() + (check.hours() > 0.0D ? " · +" + IronmanMuseumEstimator.formatDuration(check.hours()) : "");
				graphics.text(this.font, this.fit(text, innerW - 8), innerX + 8, cursorY + 1, color, false);
				cursorY += 11;
			}

			cursorY += 5;
		}

		// Recipe / source
		RecipeDef recipe = selected.item.recipe;
		graphics.text(this.font, recipe == null ? "SOURCE" : "RECIPE", innerX, cursorY, accent, true);
		cursorY += 12;

		if (recipe != null && recipe.kind() == RecipeKind.CRAFT && recipe.slots().stream().anyMatch(slot -> slot != null)) {
			int slotSize = 25;
			int gridSize = slotSize * 3 + 4;
			int gridX = innerX;
			int gridY = cursorY;

			for (int i = 0; i < 9; i++) {
				int cx = gridX + (i % 3) * (slotSize + 2);
				int cy = gridY + (i / 3) * (slotSize + 2);
				graphics.fill(cx, cy, cx + slotSize, cy + slotSize, SLOT_BG);
				graphics.outline(cx, cy, slotSize, slotSize, SLOT_BORDER);
				Ingredient slot = i < recipe.slots().size() ? recipe.slots().get(i) : null;

				if (slot != null) {
					ItemDef ingredient = this.feature.catalog.item(slot.id());
					int owned = snapshot.owned(slot.id());
					boolean enough = owned >= slot.count();
					graphics.fakeItem(ingredient == null ? new ItemStack(net.minecraft.world.item.Items.PAPER) : ingredient.iconStack(), cx + 4, cy + 4);
					String countText = String.valueOf(slot.count());
					graphics.text(this.font, countText, cx + slotSize - 2 - this.font.width(countText), cy + slotSize - 9, enough ? GREEN : RED, true);
					boolean slotHover = !this.apiKeyEditorOpen && inside(mouseX, mouseY, cx, cy, slotSize, slotSize) && mouseY >= this.detailClipTop && mouseY < this.detailClipBottom;

					if (slotHover) {
						List<Component> tooltip = new ArrayList<>();
						String name = ingredient == null ? slot.id() : ingredient.name;
						int color = ingredient == null ? TEXT : IronmanMuseumCatalog.rarityLabelColor(ingredient.tier);
						tooltip.add(Component.literal(name).withStyle(style -> style.withColor(color).withBold(true)));
						tooltip.add(Component.literal("Needed: " + slot.count() + " · Owned: " + owned).withStyle(owned >= slot.count() ? ChatFormatting.GREEN : ChatFormatting.RED));
						graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
					}
				}
			}

			int infoX = gridX + gridSize + 8;
			int infoW = Math.max(30, innerX + innerW - infoX);
			int infoY = cursorY;
			int lineCount = 0;

			for (Ingredient ingredient : recipe.ingredients()) {
				if (infoY + 11 > this.detailClipBottom && this.detailScroll == 0) {
					break;
				}

				if (lineCount >= 5) {
					break;
				}

				ItemDef ingredientDef = this.feature.catalog.item(ingredient.id());
				int owned = snapshot.owned(ingredient.id());
				boolean enough = owned >= ingredient.count();
				String ingredientName = ingredientDef == null ? ingredient.id() : ingredientDef.name;
				String line = ingredient.count() + "x " + ingredientName + " · " + Math.min(owned, 9999) + "/" + ingredient.count();
				graphics.text(this.font, this.fit(line, infoW), infoX, infoY, enough ? GREEN : AMBER, false);
				infoY += 11;
				lineCount++;
			}

			if (recipe.ingredients().size() > 5) {
				graphics.text(this.font, "+" + (recipe.ingredients().size() - 5) + " more ingredients", infoX, infoY, DIM, false);
			}

			cursorY = gridY + gridSize + 4;
		} else if (recipe != null) {
			if (recipe.coinCost() > 0L) {
				graphics.text(this.font, this.fit("NPC purchase: " + recipe.coinCost() + " coins", innerW), innerX, cursorY, TEXT, false);
				cursorY += 11;
			}

			for (Ingredient ingredient : recipe.ingredients()) {
				ItemDef ingredientDef = this.feature.catalog.item(ingredient.id());
				int owned = snapshot.owned(ingredient.id());
				boolean enough = owned >= ingredient.count();
				String ingredientName = ingredientDef == null ? ingredient.id() : ingredientDef.name;
				graphics.text(this.font, this.fit(ingredient.count() + "x " + ingredientName + " · " + owned + "/" + ingredient.count(), innerW), innerX, cursorY, enough ? GREEN : AMBER, false);
				cursorY += 11;
			}

			if (recipe.kind() == RecipeKind.FORGE && recipe.forgeSeconds() > 0) {
				graphics.text(this.font, this.fit("Forge duration: " + IronmanMuseumEstimator.formatDuration(recipe.forgeSeconds() / 3600.0D), innerW), innerX, cursorY, TEXT, false);
				cursorY += 11;
			}

			cursorY += 4;
		} else {
			String source = selected.item.obtainment.isBlank() ? "No crafting recipe - obtained through world drops or activities." : selected.item.obtainment;
			List<FormattedCharSequence> lines = this.font.split(Component.literal(source), innerW);
			int maxLines = 3;

			for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
				graphics.text(this.font, lines.get(i), innerX, cursorY, MUTED, false);
				cursorY += 10;
			}

			cursorY += 5;
		}

		// Breakdown
		graphics.text(this.font, "TIME BREAKDOWN", innerX, cursorY, accent, true);
		cursorY += 12;

		for (BreakdownLine line : selected.breakdown) {
			int color = this.breakdownColor(line.kind());
			int indent = Math.min(18, Math.max(0, line.depth()) * 5);
			int lineY = cursorY;

			if (lineY + 11 >= this.detailClipTop && lineY <= this.detailClipBottom) {
				String hours = line.hours() > 0.0D ? "+" + IronmanMuseumEstimator.formatDuration(line.hours()) : "";

				if (!hours.isEmpty()) {
					int hoursW = this.font.width(hours);
					graphics.text(this.font, hours, innerX + innerW - hoursW, lineY, color, false);
					graphics.text(this.font, this.fit(line.text(), Math.max(20, innerW - hoursW - indent - 5)), innerX + indent, lineY, color, false);
				} else {
					graphics.text(this.font, this.fit(line.text(), innerW - indent), innerX + indent, lineY, color, false);
				}
			}

			cursorY += 11;
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, x + w - 4, this.detailClipTop, viewH, contentH, this.detailScroll, this.maxDetailScroll, accent);
	}

	private int measureDetailContent(Estimate estimate, int innerW) {
		int height = 0;

		if (!estimate.requirements.isEmpty()) {
			height += 12 + estimate.requirements.size() * 11 + 5;
		}

		height += 12;
		RecipeDef recipe = estimate.item.recipe;

		if (recipe != null && recipe.kind() == RecipeKind.CRAFT && recipe.slots().stream().anyMatch(slot -> slot != null)) {
			height += 25 * 3 + 4 + 4;
		} else if (recipe != null) {
			if (recipe.coinCost() > 0L) {
				height += 11;
			}

			height += recipe.ingredients().size() * 11;

			if (recipe.kind() == RecipeKind.FORGE && recipe.forgeSeconds() > 0) {
				height += 11;
			}

			height += 4;
		} else {
			String source = estimate.item.obtainment.isBlank() ? "No crafting recipe - obtained through world drops or activities." : estimate.item.obtainment;
			height += Math.min(3, this.font.split(Component.literal(source), innerW).size()) * 10 + 5;
		}

		height += 12 + estimate.breakdown.size() * 11 + 4;
		return height;
	}

	private int requirementColor(String status) {
		return switch (status) {
			case "MET" -> GREEN;
			case "COVERED" -> BLUE;
			case "UNMET" -> AMBER;
			default -> MUTED;
		};
	}

	private int breakdownColor(String kind) {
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

	private String etaText(Estimate estimate) {
		return switch (estimate.status) {
			case OWNED -> "Owned";
			case LIMITED -> "Event";
			case READY -> estimate.shortReason.equals("Buy now") ? "Buy now" : "Craft now";
			default -> "~" + IronmanMuseumEstimator.formatDuration(estimate.hours);
		};
	}

	private int etaColor(Estimate estimate) {
		return switch (estimate.status) {
			case READY -> GREEN;
			case OWNED, LIMITED -> DIM;
			default -> estimate.hours <= 0.5D ? GREEN : estimate.hours <= 4.0D ? accent() : estimate.hours <= 24.0D ? AMBER : RED;
		};
	}

	private int filterRowCount(int panelW) {
		int available = Math.max(1, panelW - 11);
		int rowX = 0;
		int rows = 1;

		for (String label : FILTER_LABELS) {
			int chipW = this.font.width(label) + 6;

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

	private void openApiKeyEditor() {
		if (this.apiKeyInput == null) {
			return;
		}

		this.apiKeyEditorOpen = true;
		this.apiKeyInput.setValue(UndefinedSBConfig.PARTY_API_KEY.get());
		this.apiKeyInput.setCursorPosition(this.apiKeyInput.getValue().length());
		this.apiKeyInput.setVisible(true);
		this.setInitialFocus(this.apiKeyInput);
	}

	private void closeApiKeyEditor() {
		this.apiKeyEditorOpen = false;

		if (this.apiKeyInput != null) {
			this.apiKeyInput.setVisible(false);
		}

		this.clearFocus();
	}

	private void saveApiKey() {
		if (this.apiKeyInput == null) {
			return;
		}

		String value = this.apiKeyInput.getValue().trim();
		this.closeApiKeyEditor();

		if (!UndefinedSBConfig.PARTY_API_KEY.set(value)) {
			this.feature.service.refresh(true);
		}
	}

	private void renderApiKeyModal(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int accent) {
		String description = "Enter your Hypixel API key to read sacks, collection progress, slayer XP and inventories for the Ironman estimate. Create a key at developer.hypixel.net. Stored locally in config/undefinedsb.json.";
		int panelW = Math.min(Math.max(240, this.width - 32), 440);
		List<FormattedCharSequence> lines = this.font.split(Component.literal(description), panelW - 28);
		int descH = Math.max(1, lines.size()) * 10;
		int inputOffset = 26 + descH + 8;
		int panelH = inputOffset + 20 + 12 + 18 + 12;
		int panelX = (this.width - panelW) / 2;
		int panelY = (this.height - panelH) / 2;
		int inputY = panelY + inputOffset;
		int buttonY = inputY + 20 + 12;
		int saveW = 72;
		int cancelW = 72;
		this.apiKeySaveX = panelX + panelW - 14 - saveW;
		this.apiKeySaveY = buttonY;
		this.apiKeySaveW = saveW;
		this.apiKeySaveH = 18;
		this.apiKeyCancelX = this.apiKeySaveX - 6 - cancelW;
		this.apiKeyCancelY = buttonY;
		this.apiKeyCancelW = cancelW;
		this.apiKeyCancelH = 18;
		this.apiKeyInput.setX(panelX + 14);
		this.apiKeyInput.setY(inputY);
		this.apiKeyInput.setWidth(panelW - 28);
		this.apiKeyInput.setHeight(20);

		graphics.fill(0, 0, this.width, this.height, 0xCC000000);
		graphics.fill(panelX + 3, panelY + 3, panelX + panelW + 3, panelY + panelH + 3, 0x66000000);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
		graphics.outline(panelX, panelY, panelW, panelH, withAlpha(accent, 0xCC));
		graphics.fill(panelX, panelY, panelX + panelW, panelY + 2, accent);
		graphics.text(this.font, "Hypixel API Key", panelX + 14, panelY + 12, accent, true);
		int lineY = panelY + 26;

		for (FormattedCharSequence line : lines) {
			graphics.text(this.font, line, panelX + 14, lineY, MUTED);
			lineY += 10;
		}

		boolean cancelHover = inside(mouseX, mouseY, this.apiKeyCancelX, this.apiKeyCancelY, cancelW, 18);
		boolean saveHover = inside(mouseX, mouseY, this.apiKeySaveX, this.apiKeySaveY, saveW, 18);
		graphics.fill(this.apiKeyCancelX, buttonY, this.apiKeyCancelX + cancelW, buttonY + 18, cancelHover ? withAlpha(accent, 0x55) : CONTROL_BG);
		graphics.outline(this.apiKeyCancelX, buttonY, cancelW, 18, withAlpha(accent, 0x99));
		graphics.centeredText(this.font, "Cancel", this.apiKeyCancelX + cancelW / 2, buttonY + 5, cancelHover ? TEXT : MUTED);
		graphics.fill(this.apiKeySaveX, buttonY, this.apiKeySaveX + saveW, buttonY + 18, saveHover ? accent : withAlpha(accent, 0x44));
		graphics.outline(this.apiKeySaveX, buttonY, saveW, 18, accent);
		graphics.centeredText(this.font, "Save Key", this.apiKeySaveX + saveW / 2, buttonY + 5, saveHover ? 0xFF0B1220 : TEXT);
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(null);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return true;
		}

		double mouseX = event.x();
		double mouseY = event.y();

		if (this.apiKeyEditorOpen) {
			if (inside(mouseX, mouseY, this.apiKeySaveX, this.apiKeySaveY, this.apiKeySaveW, this.apiKeySaveH)) {
				this.saveApiKey();
				return true;
			}

			if (inside(mouseX, mouseY, this.apiKeyCancelX, this.apiKeyCancelY, this.apiKeyCancelW, this.apiKeyCancelH)) {
				this.closeApiKeyEditor();
				return true;
			}

			super.mouseClicked(event, doubleClick);
			return true;
		}

		for (int i = this.clickZones.size() - 1; i >= 0; i--) {
			ClickZone zone = this.clickZones.get(i);

			if (!inside(mouseX, mouseY, zone.x(), zone.y(), zone.width(), zone.height())) {
				continue;
			}

			switch (zone.type()) {
				case CLOSE -> {
					this.onClose();
					return true;
				}
				case REFRESH -> this.feature.service.refresh(true);
				case API_KEY -> this.openApiKeyEditor();
				case CONFIG -> {
					Minecraft.getInstance().setScreenAndShow(new UndefinedConfigScreen(this.feature.configCategory));
					return true;
				}
				case FILTER -> {
					int index = zone.index();

					if (index >= 0 && index < Filter.values().length) {
						this.filter = Filter.values()[index];
						this.listScroll = 0;
						this.detailScroll = 0;
						this.selectedId = null;
					}
				}
				case ROW -> {
					Estimate estimate = this.findEstimate(zone.data());

					if (estimate != null) {
						this.runRecipe(estimate);
						return true;
					}
				}
				case RECIPE_BUTTON -> {
					Estimate estimate = this.findEstimate(this.selectedId);

					if (estimate != null) {
						this.runRecipe(estimate);
						return true;
					}
				}
			}

			return true;
		}

		return true;
	}

	private Estimate findEstimate(String id) {
		if (id == null) {
			return null;
		}

		for (Estimate estimate : this.feature.service.estimates()) {
			if (estimate.id().equals(id)) {
				return estimate;
			}
		}

		return null;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		return this.apiKeyEditorOpen || super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (this.apiKeyEditorOpen) {
			return true;
		}

		if (scrollY == 0.0D) {
			return false;
		}

		int direction = scrollY > 0.0D ? 1 : -1;

		if (inside(mouseX, mouseY, this.leftX, this.listTop, this.leftW, this.listBottom - this.listTop)) {
			this.listScroll = clamp(this.listScroll - direction * this.rowHeight * 2, 0, this.maxListScroll);
			return true;
		}

		if (inside(mouseX, mouseY, this.rightX, this.detailClipTop, this.rightW, Math.max(1, this.detailClipBottom - this.detailClipTop))) {
			this.detailScroll = clamp(this.detailScroll - direction * 22, 0, this.maxDetailScroll);
			return true;
		}

		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.apiKeyEditorOpen) {
			if (event.isEscape()) {
				this.closeApiKeyEditor();
				return true;
			}

			if (event.isConfirmation()) {
				this.saveApiKey();
				return true;
			}

			return super.keyPressed(event);
		}

		if (event.isEscape()) {
			this.onClose();
			return true;
		}

		return super.keyPressed(event);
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

	private String fit(String text, int maxWidth) {
		if (text == null) {
			return "";
		}

		if (this.font.width(text) <= maxWidth) {
			return text;
		}

		String ellipsis = "...";
		int allowed = maxWidth - this.font.width(ellipsis);

		if (allowed <= 0) {
			return ellipsis;
		}

		return this.font.plainSubstrByWidth(text, allowed) + ellipsis;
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

	private enum Filter {
		EASIEST,
		CRAFTABLE,
		UPGRADABLE,
		OWNED,
		ALL
	}

	private enum ZoneType {
		ROW,
		FILTER,
		REFRESH,
		API_KEY,
		CONFIG,
		CLOSE,
		RECIPE_BUTTON
	}

	private record ClickZone(ZoneType type, String data, int index, int x, int y, int width, int height) {
	}
}
