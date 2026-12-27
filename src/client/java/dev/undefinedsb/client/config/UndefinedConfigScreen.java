package dev.undefinedsb.client.config;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import dev.undefinedsb.client.animation.DropAnimationManager;
import dev.undefinedsb.client.drops.DropValueManager;
import dev.undefinedsb.config.BooleanOption;
import dev.undefinedsb.config.ColorOption;
import dev.undefinedsb.config.ConfigOption;
import dev.undefinedsb.config.IntOption;
import dev.undefinedsb.config.StringListOption;
import dev.undefinedsb.config.StringOption;
import dev.undefinedsb.config.UndefinedConfig;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.drops.DropCategory;
import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropFormat;
import dev.undefinedsb.drops.DropRegistry;
import dev.undefinedsb.drops.DropSettings;
import dev.undefinedsb.drops.DropTier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class UndefinedConfigScreen extends Screen {
	private static final String DROP_PAGE = "Rare Drops";
	private static final int PANEL_BACKGROUND = 0xF00E1117;
	private static final int SEARCH_HEADER_HEIGHT = 14;
	private static final int TEXT = 0xFFE5E7EB;
	private static final int MUTED = 0xFF94A3B8;
	private static final int DIM = 0xFF64748B;
	private static final int ROW_BACKGROUND = 0x181E293B;
	private static final int CONTROL_BACKGROUND = 0xFF334155;
	private static final int DROP_ROW_HEIGHT = 20;
	private static final int OPTION_ROW_HEIGHT = 30;
	private static final int PICKER_WIDTH = 252;
	private static final int PICKER_HEIGHT = 190;
	private static final int PICKER_SV_X = 14;
	private static final int PICKER_SV_Y = 26;
	private static final int PICKER_SV_W = 132;
	private static final int PICKER_SV_H = 99;
	private static final int PICKER_SV_COLS = 12;
	private static final int PICKER_SV_ROWS = 9;
	private static final int PICKER_HUE_X = 156;
	private static final int PICKER_HUE_Y = 26;
	private static final int PICKER_HUE_W = 16;
	private static final int PICKER_HUE_H = 99;
	private static final int PICKER_PRESET_X = 14;
	private static final int PICKER_PRESET_Y = 136;
	private static final int PICKER_PRESET_SIZE = 12;
	private static final int PICKER_PRESET_GAP = 4;

	private final List<ClickZone> clickZones = new ArrayList<>();
	private String selectedPage;
	private EditBox searchBox;
	private String searchQuery = "";
	private ColorOption pickerOption;
	private float pickerHue;
	private float pickerSat;
	private float pickerVal;
	private int pickerDrag;
	private DropCategory filterCategory;
	private int dropScroll;
	private int optionsScroll;
	private int searchScroll;
	private int maxDropScroll;
	private int maxOptionsScroll;
	private int maxSearchScroll;
	private int dropListTop;
	private int dropListBottom;
	private List<DropDefinition> cachedFilteredDrops;
	private String cachedQuery = "\u0000";
	private DropCategory cachedFilter;
	private int cachedFilterVersion = -1;

	public UndefinedConfigScreen() {
		this(DROP_PAGE);
	}

	public UndefinedConfigScreen(String page) {
		super(Component.literal("undefinedSB Config"));
		this.selectedPage = page != null && this.sidebarEntries().contains(page) ? page : DROP_PAGE;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void setInitialFocus() {
		this.clearFocus();
	}

	private List<String> sidebarEntries() {
		List<String> entries = new ArrayList<>(UndefinedConfig.INSTANCE.categories());

		if (!entries.contains(DROP_PAGE)) {
			entries.add(DROP_PAGE);
		}

		return entries;
	}

	private boolean showingDropPage() {
		return DROP_PAGE.equals(this.selectedPage);
	}

	private int panelWidth() {
		return Math.max(220, Math.min(this.width - 8, 560));
	}

	private int panelHeight() {
		return Math.max(170, Math.min(this.height - 8, 360));
	}

	private int panelX() {
		return (this.width - this.panelWidth()) / 2;
	}

	private int panelY() {
		return (this.height - this.panelHeight()) / 2;
	}

	private int sidebarX() {
		return this.panelX() + 8;
	}

	private int sidebarY() {
		return this.panelY() + 36;
	}

	private int sidebarWidth() {
		return Math.max(74, Math.min(108, this.panelWidth() / 4));
	}

	private int contentX() {
		return this.sidebarX() + this.sidebarWidth() + 8;
	}

	private int contentY() {
		return this.panelY() + 36;
	}

	private int contentWidth() {
		return this.panelX() + this.panelWidth() - 8 - this.contentX();
	}

	private int contentBottom() {
		return this.panelY() + this.panelHeight() - 8;
	}

	private int bodyTop() {
		return this.contentY() + 20;
	}

	private static int accent() {
		return UndefinedSBConfig.UI_ACCENT_COLOR.get();
	}

	private static int accentDark() {
		return mix(accent(), PANEL_BACKGROUND, 0.74F);
	}

	private static int panelBorder() {
		return mix(accent(), PANEL_BACKGROUND, 0.62F);
	}

	private static int dividerColor() {
		return mix(accent(), PANEL_BACKGROUND, 0.8F);
	}

	private static int rowHoverColor() {
		return withAlpha(accent(), 0x48);
	}

	private static int mix(int color, int background, float amount) {
		int cr = (color >> 16) & 0xFF;
		int cg = (color >> 8) & 0xFF;
		int cb = color & 0xFF;
		int br = (background >> 16) & 0xFF;
		int bg = (background >> 8) & 0xFF;
		int bb = background & 0xFF;
		int r = Math.round(cr + (br - cr) * amount);
		int g = Math.round(cg + (bg - cg) * amount);
		int b = Math.round(cb + (bb - cb) * amount);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private static int withAlpha(int color, int alpha) {
		return ((alpha & 0xFF) << 24) | (color & 0xFFFFFF);
	}

	@Override
	protected void init() {
		super.init();

		if (this.searchBox == null) {
			this.searchBox = new EditBox(this.font, this.contentX(), this.contentY(), Math.max(40, this.contentWidth() - 2), 14, Component.literal("Search settings and drops"));
			this.searchBox.setHint(Component.literal("Search settings and drops..."));
			this.searchBox.setMaxLength(64);
			this.searchBox.setValue(this.searchQuery);
			this.searchBox.setResponder(value -> {
				this.searchQuery = value;
				this.dropScroll = 0;
				this.optionsScroll = 0;
				this.searchScroll = 0;
			});
		}

		this.layoutSearchBox();
		this.searchBox.setVisible(true);
		this.addRenderableWidget(this.searchBox);
	}

	private void layoutSearchBox() {
		if (this.searchBox == null) {
			return;
		}

		this.searchBox.setX(this.contentX());
		this.searchBox.setY(this.contentY());
		this.searchBox.setWidth(Math.max(40, this.contentWidth() - 2));
		this.searchBox.setHeight(14);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fillGradient(0, 0, this.width, this.height, 0xEA0B0F17, 0xEA111827);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		this.clickZones.clear();
		this.layoutSearchBox();

		if (this.searchBox != null) {
			this.searchBox.setVisible(true);
		}

		int px = this.panelX();
		int py = this.panelY();
		int pw = this.panelWidth();
		int ph = this.panelHeight();
		int accent = accent();
		graphics.fill(px + 2, py + 2, px + pw + 2, py + ph + 2, 0x66000000);
		graphics.fill(px, py, px + pw, py + ph, PANEL_BACKGROUND);
		graphics.outline(px, py, pw, ph, panelBorder());
		graphics.fill(px, py, px + pw, py + 2, accent);
		graphics.text(this.font, "undefinedSB Config", px + 12, py + 10, accent, true);

		int closeX = px + pw - 22;
		int closeY = py + 7;
		boolean closeHover = mouseX >= closeX && mouseX < closeX + 14 && mouseY >= closeY && mouseY < closeY + 14;

		if (closeHover) {
			graphics.fill(closeX, closeY, closeX + 14, closeY + 14, withAlpha(accent, 0x55));
		}

		graphics.centeredText(this.font, "x", closeX + 7, closeY + 3, closeHover ? TEXT : MUTED);
		this.clickZones.add(new ClickZone(ZoneType.CLOSE, null, closeX, closeY, 14, 14));
		graphics.fill(px + 8, py + 28, px + pw - 8, py + 29, dividerColor());
		this.renderSidebar(graphics, mouseX, mouseY);
		graphics.fill(this.sidebarX() + this.sidebarWidth() + 3, this.contentY() - 4, this.sidebarX() + this.sidebarWidth() + 4, py + ph - 8, dividerColor());

		if (!normalizedSearch().isEmpty()) {
			this.renderSearchResults(graphics, mouseX, mouseY);
		} else if (this.showingDropPage()) {
			this.renderDropsPage(graphics, mouseX, mouseY);
		} else {
			this.renderOptionsPage(graphics, mouseX, mouseY);
		}

		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		if (this.pickerOption != null) {
			this.renderColorPicker(graphics, mouseX, mouseY);
		}

		DropAnimationManager.INSTANCE.renderOverlay(graphics);
	}

	private void renderSidebar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		List<String> entries = this.sidebarEntries();
		int x = this.sidebarX();
		int width = this.sidebarWidth();
		int accent = accent();

		for (int i = 0; i < entries.size(); i++) {
			String entry = entries.get(i);
			int y = this.sidebarY() + i * 19;
			boolean selected = entry.equals(this.selectedPage);
			boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 17;

			if (selected) {
				graphics.fill(x, y, x + width, y + 17, accentDark());
				graphics.fill(x, y, x + 2, y + 17, accent);
			} else if (hover) {
				graphics.fill(x, y, x + width, y + 17, withAlpha(accent, 0x35));
			}

			String label = this.fit(entry, width - 12);
			graphics.text(this.font, label, x + 8, y + 4, selected ? TEXT : (hover ? 0xFFCBD5E1 : MUTED), true);
			this.clickZones.add(new ClickZone(ZoneType.PAGE, entry, x, y, width, 17));
		}

		int buttonY = this.sidebarY() + entries.size() * 19 + 8;
		boolean buttonHover = mouseX >= x && mouseX < x + width && mouseY >= buttonY && mouseY < buttonY + 17;
		graphics.fill(x, buttonY, x + width, buttonY + 17, buttonHover ? withAlpha(accent, 0x55) : 0x33202E42);
		graphics.outline(x, buttonY, width, 17, withAlpha(accent, 0xAA));
		graphics.centeredText(this.font, "Edit UI", x + width / 2, buttonY + 4, accent);
		this.clickZones.add(new ClickZone(ZoneType.OPEN_GUI, null, x, buttonY, width, 17));
	}

	private void renderOptionsPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		List<ConfigOption<?>> options = UndefinedConfig.INSTANCE.optionsInCategory(this.selectedPage);
		int cx = this.contentX();
		int cw = this.contentWidth();
		int top = this.bodyTop();
		int bottom = this.contentBottom();
		int accent = accent();
		graphics.text(this.font, this.selectedPage, cx, top, accent, true);
		int rowsTop = top + 14;
		int viewHeight = Math.max(1, bottom - rowsTop);
		int totalHeight = options.size() * OPTION_ROW_HEIGHT;
		this.maxOptionsScroll = Math.max(0, totalHeight - viewHeight);
		this.optionsScroll = Math.max(0, Math.min(this.optionsScroll, this.maxOptionsScroll));
		graphics.enableScissor(cx, rowsTop, cx + cw, bottom);

		for (int i = 0; i < options.size(); i++) {
			int rowY = rowsTop - this.optionsScroll + i * OPTION_ROW_HEIGHT;

			if (rowY + OPTION_ROW_HEIGHT <= rowsTop || rowY >= bottom) {
				continue;
			}

			boolean hover = mouseX >= cx && mouseX < cx + cw && mouseY >= Math.max(rowY, rowsTop) && mouseY < Math.min(rowY + OPTION_ROW_HEIGHT - 2, bottom);
			this.renderOptionRow(graphics, options.get(i), cx, rowY, cw, hover, rowsTop, bottom);
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, rowsTop, viewHeight, totalHeight, this.optionsScroll, this.maxOptionsScroll);
	}

	private void renderOptionRow(GuiGraphicsExtractor graphics, ConfigOption<?> option, int rowX, int rowY, int rowWidth, boolean hover, int clipTop, int clipBottom) {
		graphics.fill(rowX, rowY, rowX + rowWidth, rowY + OPTION_ROW_HEIGHT - 2, hover ? rowHoverColor() : ROW_BACKGROUND);

		if (option instanceof BooleanOption bool) {
			this.renderBooleanOption(graphics, bool, rowX, rowY, rowWidth, clipTop, clipBottom);
		} else if (option instanceof IntOption integer) {
			this.renderIntOption(graphics, integer, rowX, rowY, rowWidth, clipTop, clipBottom);
		} else if (option instanceof ColorOption color) {
			this.renderColorOption(graphics, color, rowX, rowY, rowWidth, clipTop, clipBottom);
		} else if (option instanceof StringOption stringOption) {
			this.renderStringOption(graphics, stringOption, rowX, rowY, rowWidth, clipTop, clipBottom);
		} else if (option instanceof StringListOption listOption) {
			this.renderStringListOption(graphics, listOption, rowX, rowY, rowWidth, clipTop, clipBottom);
		}
	}

	private void renderStringOption(GuiGraphicsExtractor graphics, StringOption option, int rowX, int rowY, int rowWidth, int clipTop, int clipBottom) {
		int buttonWidth = Math.max(86, Math.min(150, rowWidth / 3));
		int buttonX = rowX + rowWidth - buttonWidth - 6;
		graphics.text(this.font, option.title(), rowX + 6, rowY + 4, TEXT, true);
		graphics.text(this.font, this.fit(option.description(), rowWidth - buttonWidth - 18), rowX + 6, rowY + 15, MUTED, false);
		graphics.fill(buttonX, rowY + 6, buttonX + buttonWidth, rowY + 22, CONTROL_BACKGROUND);
		graphics.outline(buttonX, rowY + 6, buttonWidth, 16, withAlpha(accent(), 0xAA));
		graphics.centeredText(this.font, this.fit(option.displayValue(), buttonWidth - 8), buttonX + buttonWidth / 2, rowY + 10, option.get().isEmpty() ? DIM : 0xFFFDE68A);
		int clippedTop = Math.max(rowY + 6, clipTop);
		int clippedBottom = Math.min(rowY + 22, clipBottom);

		if (clippedBottom > clippedTop) {
			this.clickZones.add(new ClickZone(ZoneType.STRING_OPEN, option, buttonX, clippedTop, buttonWidth, clippedBottom - clippedTop));
		}
	}

	private void renderStringListOption(GuiGraphicsExtractor graphics, StringListOption option, int rowX, int rowY, int rowWidth, int clipTop, int clipBottom) {
		String label = "Edit (" + option.get().size() + ")";
		int buttonWidth = Math.max(66, this.font.width(label) + 14);
		int buttonX = rowX + rowWidth - buttonWidth - 6;
		graphics.text(this.font, option.title(), rowX + 6, rowY + 4, TEXT, true);
		graphics.text(this.font, this.fit(option.description(), rowWidth - buttonWidth - 18), rowX + 6, rowY + 15, MUTED, false);
		graphics.fill(buttonX, rowY + 6, buttonX + buttonWidth, rowY + 22, CONTROL_BACKGROUND);
		graphics.outline(buttonX, rowY + 6, buttonWidth, 16, withAlpha(accent(), 0xAA));
		graphics.centeredText(this.font, label, buttonX + buttonWidth / 2, rowY + 10, accent());
		int clippedTop = Math.max(rowY + 6, clipTop);
		int clippedBottom = Math.min(rowY + 22, clipBottom);

		if (clippedBottom > clippedTop) {
			this.clickZones.add(new ClickZone(ZoneType.STRING_LIST_OPEN, option, buttonX, clippedTop, buttonWidth, clippedBottom - clippedTop));
		}
	}

	private void renderBooleanOption(GuiGraphicsExtractor graphics, BooleanOption option, int rowX, int rowY, int rowWidth, int clipTop, int clipBottom) {
		int controlWidth = 50;
		graphics.text(this.font, option.title(), rowX + 6, rowY + 4, TEXT, true);
		graphics.text(this.font, this.fit(option.description(), rowWidth - controlWidth - 24), rowX + 6, rowY + 15, MUTED, false);
		int switchX = rowX + rowWidth - 44;
		int switchY = rowY + 7;
		boolean enabled = option.get();
		int accent = accent();
		graphics.fill(switchX, switchY, switchX + 34, switchY + 12, enabled ? accent : CONTROL_BACKGROUND);
		int knobX = enabled ? switchX + 23 : switchX + 2;
		graphics.fill(knobX, switchY + 2, knobX + 9, switchY + 10, enabled ? 0xFF0B1220 : 0xFFCBD5E1);
		graphics.text(this.font, enabled ? "ON" : "OFF", switchX - 22, rowY + 9, enabled ? accent : DIM, false);
		this.addClippedOptionZone(ZoneType.TOGGLE_OPTION, option, rowX, rowY, rowWidth, clipTop, clipBottom);
	}

	private void renderIntOption(GuiGraphicsExtractor graphics, IntOption option, int rowX, int rowY, int rowWidth, int clipTop, int clipBottom) {
		String valueText = option.formatValue();
		int valueWidth = Math.max(46, this.font.width(valueText) + 4);
		int controlWidth = 12 + 3 + valueWidth + 3 + 12;
		int minusX = rowX + rowWidth - controlWidth - 4;
		int plusX = rowX + rowWidth - 16;
		int valueCenter = minusX + 12 + 3 + valueWidth / 2;
		graphics.text(this.font, option.title(), rowX + 6, rowY + 4, TEXT, true);
		graphics.text(this.font, this.fit(option.description(), rowWidth - controlWidth - 18), rowX + 6, rowY + 15, MUTED, false);
		graphics.fill(minusX, rowY + 7, minusX + 12, rowY + 19, CONTROL_BACKGROUND);
		graphics.centeredText(this.font, "-", minusX + 6, rowY + 10, TEXT);
		graphics.centeredText(this.font, valueText, valueCenter, rowY + 10, 0xFFFDE68A);
		graphics.fill(plusX, rowY + 7, plusX + 12, rowY + 19, CONTROL_BACKGROUND);
		graphics.centeredText(this.font, "+", plusX + 6, rowY + 10, TEXT);
		int clippedTop = Math.max(rowY, clipTop);
		int clippedBottom = Math.min(rowY + OPTION_ROW_HEIGHT - 2, clipBottom);

		if (clippedBottom > clippedTop) {
			this.clickZones.add(new ClickZone(ZoneType.INT_MINUS, option, minusX, clippedTop, 12, clippedBottom - clippedTop));
			this.clickZones.add(new ClickZone(ZoneType.INT_PLUS, option, plusX, clippedTop, 12, clippedBottom - clippedTop));
		}
	}

	private void renderColorOption(GuiGraphicsExtractor graphics, ColorOption option, int rowX, int rowY, int rowWidth, int clipTop, int clipBottom) {
		String valueText = option.formatValue();
		int buttonWidth = Math.max(88, this.font.width(valueText) + 14);
		int buttonX = rowX + rowWidth - buttonWidth - 6;
		graphics.text(this.font, option.title(), rowX + 6, rowY + 4, TEXT, true);
		graphics.text(this.font, this.fit(option.description(), rowWidth - buttonWidth - 18), rowX + 6, rowY + 15, MUTED, false);
		graphics.fill(buttonX, rowY + 5, buttonX + buttonWidth, rowY + 21, option.get());
		graphics.outline(buttonX, rowY + 5, buttonWidth, 16, 0xCCFFFFFF);
		int textColor = luminance(option.get()) > 0.55F ? 0xFF0B0F17 : 0xFFFFFFFF;
		graphics.centeredText(this.font, valueText, buttonX + buttonWidth / 2, rowY + 9, textColor);
		int clippedTop = Math.max(rowY + 5, clipTop);
		int clippedBottom = Math.min(rowY + 21, clipBottom);

		if (clippedBottom > clippedTop) {
			this.clickZones.add(new ClickZone(ZoneType.COLOR_OPEN, option, buttonX, clippedTop, buttonWidth, clippedBottom - clippedTop));
		}
	}

	private static float luminance(int color) {
		int r = (color >> 16) & 0xFF;
		int g = (color >> 8) & 0xFF;
		int b = color & 0xFF;
		return (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
	}

	private void addClippedOptionZone(ZoneType type, ConfigOption<?> option, int rowX, int rowY, int rowWidth, int clipTop, int clipBottom) {
		int clippedTop = Math.max(rowY, clipTop);
		int clippedBottom = Math.min(rowY + OPTION_ROW_HEIGHT - 2, clipBottom);

		if (clippedBottom > clippedTop) {
			this.clickZones.add(new ClickZone(type, option, rowX, clippedTop, rowWidth, clippedBottom - clippedTop));
		}
	}

	private void renderDropsPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int cx = this.contentX();
		int cw = this.contentWidth();
		int top = this.bodyTop();
		int bottom = this.contentBottom();
		List<DropCategory> categories = this.availableCategories();
		int x = cx;
		int y = top;
		List<String> chipLabels = new ArrayList<>();
		List<DropCategory> chipValues = new ArrayList<>();
		chipLabels.add("All");
		chipValues.add(null);

		for (DropCategory category : categories) {
			chipLabels.add(category.label());
			chipValues.add(category);
		}

		for (int i = 0; i < chipLabels.size(); i++) {
			String label = chipLabels.get(i);
			int width = this.font.width(label) + 10;

			if (x + width > cx + cw && x > cx) {
				x = cx;
				y += 16;
			}

			DropCategory value = chipValues.get(i);
			this.drawChip(graphics, mouseX, mouseY, label, value, x, y, width);
			x += width + 4;
		}

		int infoY = y + 18;
		int dropsTotal = DropRegistry.INSTANCE.drops().size();
		int enabled = DropSettings.enabledCount();
		String countText = dropsTotal + " drops | " + enabled + " on";
		graphics.text(this.font, countText, cx, infoY + 2, MUTED, false);
		int buttonY = infoY;
		int refreshWidth = this.font.width("Refresh") + 8;
		int defaultsWidth = this.font.width("Defaults") + 8;
		int refreshX = cx + cw - refreshWidth;
		int defaultsX = refreshX - defaultsWidth - 4;
		String hint = "Left-click toggles | Right-click previews";
		int hintX = cx + this.font.width(countText) + 8;
		int hintMax = defaultsX - hintX - 6;

		if (hintMax > 36) {
			graphics.text(this.font, this.fit(hint, hintMax), hintX, infoY + 2, DIM, false);
		}

		this.drawTextButton(graphics, mouseX, mouseY, "Defaults", defaultsX, buttonY, defaultsWidth, ZoneType.ACTION_DEFAULTS);
		this.drawTextButton(graphics, mouseX, mouseY, "Refresh", refreshX, buttonY, refreshWidth, ZoneType.ACTION_REFRESH);
		int listTop = infoY + 14;
		int listBottom = bottom;
		this.dropListTop = listTop;
		this.dropListBottom = listBottom;
		List<DropDefinition> filtered = this.filteredDrops();
		int rowHeight = DROP_ROW_HEIGHT;
		int viewHeight = Math.max(1, listBottom - listTop);
		this.maxDropScroll = Math.max(0, filtered.size() * rowHeight - viewHeight);
		this.dropScroll = Math.max(0, Math.min(this.dropScroll, this.maxDropScroll));
		graphics.enableScissor(cx, listTop, cx + cw, listBottom);

		if (filtered.isEmpty()) {
			graphics.centeredText(this.font, "No drops match your search.", cx + cw / 2, listTop + 16, MUTED);
		}

		for (int i = 0; i < filtered.size(); i++) {
			int rowY = listTop - this.dropScroll + i * rowHeight;

			if (rowY + rowHeight <= listTop || rowY >= listBottom) {
				continue;
			}

			boolean hover = mouseX >= cx && mouseX < cx + cw && mouseY >= Math.max(rowY, listTop) && mouseY < Math.min(rowY + rowHeight, listBottom);
			this.renderDropRow(graphics, filtered.get(i), cx, rowY, cw, hover, listTop, listBottom);
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, listTop, viewHeight, filtered.size() * rowHeight, this.dropScroll, this.maxDropScroll);
	}

	private void renderDropRow(GuiGraphicsExtractor graphics, DropDefinition drop, int rowX, int rowY, int rowWidth, boolean hover, int clipTop, int clipBottom) {
		if (hover) {
			graphics.fill(rowX, rowY, rowX + rowWidth, rowY + DROP_ROW_HEIGHT, rowHoverColor());
		}

		boolean enabledRow = DropSettings.isEnabled(drop);
		DropTier tier = DropRegistry.INSTANCE.tierOf(drop);
		graphics.fakeItem(drop.iconStack(), rowX + 2, rowY + 2);

		if (!enabledRow) {
			graphics.fill(rowX + 2, rowY + 2, rowX + 18, rowY + 18, 0x88000000);
		}

		String valueText = DropFormat.compactCoins(drop.value());
		int valueWidth = this.font.width(valueText);
		int valueX = rowX + rowWidth - 4 - valueWidth;
		int textY = rowY + (DROP_ROW_HEIGHT - 8) / 2;
		graphics.text(this.font, valueText, valueX, textY, tier == DropTier.NONE ? MUTED : tier.lightColor(), false);
		int nameX = rowX + 22;
		String categoryLabel = drop.category().label();
		int categoryWidth = this.font.width(categoryLabel);
		int categoryX = valueX - 8 - categoryWidth;
		boolean showCategory = categoryX >= nameX + 24;
		int nameWidth = (showCategory ? categoryX - 6 : valueX - 8) - nameX;

		if (showCategory) {
			graphics.text(this.font, categoryLabel, categoryX, textY, DIM, false);
		}

		nameWidth = Math.max(16, nameWidth);
		String name = this.fit(drop.name(), nameWidth);
		int nameColor = enabledRow ? (tier == DropTier.NONE ? TEXT : tier.lightColor()) : DIM;
		graphics.text(this.font, name, nameX, textY, nameColor, false);
		int clippedTop = Math.max(rowY, clipTop);
		int clippedBottom = Math.min(rowY + DROP_ROW_HEIGHT, clipBottom);

		if (clippedBottom > clippedTop) {
			this.clickZones.add(new ClickZone(ZoneType.DROP_ROW, drop, rowX, clippedTop, rowWidth, clippedBottom - clippedTop));
		}
	}

	private void renderSearchResults(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		String query = this.searchQuery.trim();
		List<ConfigOption<?>> options = this.matchingOptions(query);
		List<DropDefinition> drops = this.matchingDrops(query);
		int cx = this.contentX();
		int cw = this.contentWidth();
		int top = this.bodyTop();
		int bottom = this.contentBottom();

		if (options.isEmpty() && drops.isEmpty()) {
			graphics.centeredText(this.font, this.fit("No settings or drops match \"" + query + "\"", Math.max(20, cw - 16)), cx + cw / 2, top + 18, MUTED);
			return;
		}

		int totalHeight = 0;

		if (!options.isEmpty()) {
			totalHeight += SEARCH_HEADER_HEIGHT + options.size() * OPTION_ROW_HEIGHT;
		}

		if (!drops.isEmpty()) {
			totalHeight += SEARCH_HEADER_HEIGHT + drops.size() * DROP_ROW_HEIGHT;
		}

		int viewHeight = Math.max(1, bottom - top);
		this.maxSearchScroll = Math.max(0, totalHeight - viewHeight);
		this.searchScroll = Math.max(0, Math.min(this.searchScroll, this.maxSearchScroll));
		graphics.enableScissor(cx, top, cx + cw, bottom);
		int y = top - this.searchScroll;

		if (!options.isEmpty()) {
			graphics.text(this.font, "Settings (" + options.size() + ")", cx, y, accent(), true);
			y += SEARCH_HEADER_HEIGHT;

			for (ConfigOption<?> option : options) {
				int rowY = y;

				if (rowY + OPTION_ROW_HEIGHT > top && rowY < bottom) {
					boolean hover = mouseX >= cx && mouseX < cx + cw && mouseY >= Math.max(rowY, top) && mouseY < Math.min(rowY + OPTION_ROW_HEIGHT - 2, bottom);
					this.renderOptionRow(graphics, option, cx, rowY, cw, hover, top, bottom);
				}

				y += OPTION_ROW_HEIGHT;
			}
		}

		if (!drops.isEmpty()) {
			graphics.text(this.font, "Rare Drops (" + drops.size() + ")", cx, y, accent(), true);
			y += SEARCH_HEADER_HEIGHT;

			for (DropDefinition drop : drops) {
				int rowY = y;

				if (rowY + DROP_ROW_HEIGHT > top && rowY < bottom) {
					boolean hover = mouseX >= cx && mouseX < cx + cw && mouseY >= Math.max(rowY, top) && mouseY < Math.min(rowY + DROP_ROW_HEIGHT, bottom);
					this.renderDropRow(graphics, drop, cx, rowY, cw, hover, top, bottom);
				}

				y += DROP_ROW_HEIGHT;
			}
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, top, viewHeight, totalHeight, this.searchScroll, this.maxSearchScroll);
	}

	private List<ConfigOption<?>> matchingOptions(String rawQuery) {
		String query = DropRegistry.normalize(rawQuery);
		List<ConfigOption<?>> results = new ArrayList<>();

		if (query.isEmpty()) {
			return results;
		}

		for (ConfigOption<?> option : UndefinedConfig.INSTANCE.options()) {
			if (DropRegistry.normalize(option.title()).contains(query)
					|| DropRegistry.normalize(option.description()).contains(query)
					|| DropRegistry.normalize(option.id()).contains(query)
					|| DropRegistry.normalize(option.category()).contains(query)) {
				results.add(option);
			}
		}

		return results;
	}

	private List<DropDefinition> matchingDrops(String rawQuery) {
		String query = DropRegistry.normalize(rawQuery);
		List<DropDefinition> results = new ArrayList<>();

		if (query.isEmpty()) {
			return results;
		}

		for (DropDefinition drop : DropRegistry.INSTANCE.sortedByValue()) {
			if (this.matchesQuery(drop, query)) {
				results.add(drop);
			}
		}

		return results;
	}

	private void drawChip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, String label, DropCategory value, int x, int y, int width) {
		boolean selected = value == null ? this.filterCategory == null : value == this.filterCategory;
		boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 14;
		int accent = accent();

		if (selected) {
			graphics.fill(x, y, x + width, y + 14, accentDark());
			graphics.outline(x, y, width, 14, accent);
		} else {
			graphics.fill(x, y, x + width, y + 14, hover ? withAlpha(accent, 0x44) : 0x661E293B);
		}

		graphics.centeredText(this.font, label, x + width / 2, y + 3, selected ? TEXT : (hover ? 0xFFCBD5E1 : MUTED));
		this.clickZones.add(new ClickZone(ZoneType.FILTER, value, x, y, width, 14));
	}

	private void drawTextButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, String label, int x, int y, int width, ZoneType type) {
		boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 12;
		int accent = accent();

		if (hover) {
			graphics.fill(x, y, x + width, y + 12, withAlpha(accent, 0x55));
		}

		graphics.text(this.font, label, x + 4, y + 2, hover ? TEXT : accent, false);
		this.clickZones.add(new ClickZone(type, null, x, y, width, 12));
	}

	private void drawScrollbar(GuiGraphicsExtractor graphics, int top, int viewHeight, int totalHeight, int scroll, int maxScroll) {
		if (maxScroll <= 0 || totalHeight <= 0) {
			return;
		}

		int trackX = this.panelX() + this.panelWidth() - 6;
		graphics.fill(trackX, top, trackX + 2, top + viewHeight, 0x441E293B);
		int thumbHeight = Math.max(12, (int) ((long) viewHeight * viewHeight / totalHeight));
		int thumbY = top + (int) ((long) scroll * (viewHeight - thumbHeight) / maxScroll);
		graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, accent());
	}

	private List<DropCategory> availableCategories() {
		List<DropCategory> categories = new ArrayList<>();

		for (DropDefinition drop : DropRegistry.INSTANCE.drops()) {
			if (!categories.contains(drop.category())) {
				categories.add(drop.category());
			}
		}

		categories.sort((a, b) -> Integer.compare(a.ordinal(), b.ordinal()));
		return categories;
	}

	private String normalizedSearch() {
		return DropRegistry.normalize(this.searchQuery);
	}

	private List<DropDefinition> filteredDrops() {
		int version = DropRegistry.INSTANCE.version();

		if (this.cachedFilteredDrops != null
				&& this.cachedFilterVersion == version
				&& this.cachedFilter == this.filterCategory
				&& this.cachedQuery.equals(this.searchQuery)) {
			return this.cachedFilteredDrops;
		}

		List<DropDefinition> sorted = DropRegistry.INSTANCE.sortedByValue();
		String query = DropRegistry.normalize(this.searchQuery);
		List<DropDefinition> filtered = new ArrayList<>();

		for (DropDefinition drop : sorted) {
			if (this.filterCategory != null && drop.category() != this.filterCategory) {
				continue;
			}

			if (!query.isEmpty() && !this.matchesQuery(drop, query)) {
				continue;
			}

			filtered.add(drop);
		}

		this.cachedFilteredDrops = filtered;
		this.cachedFilterVersion = version;
		this.cachedFilter = this.filterCategory;
		this.cachedQuery = this.searchQuery;
		return filtered;
	}

	private boolean matchesQuery(DropDefinition drop, String query) {
		if (DropRegistry.normalize(drop.name()).contains(query) || DropRegistry.normalize(drop.id()).contains(query)) {
			return true;
		}

		if (DropRegistry.normalize(drop.category().label()).contains(query)) {
			return true;
		}

		for (String alias : drop.aliases()) {
			if (DropRegistry.normalize(alias).contains(query)) {
				return true;
			}
		}

		return false;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (this.pickerOption != null) {
			return this.handlePickerClick(event);
		}

		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		double mouseX = event.x();
		double mouseY = event.y();

		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			for (int i = this.clickZones.size() - 1; i >= 0; i--) {
				ClickZone zone = this.clickZones.get(i);

				if (zone.type() == ZoneType.DROP_ROW
						&& zone.data() instanceof DropDefinition drop
						&& this.contains(zone, mouseX, mouseY)) {
					DropAnimationManager.INSTANCE.preview(drop, null);
					return true;
				}
			}

			return false;
		}

		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}

		for (int i = this.clickZones.size() - 1; i >= 0; i--) {
			ClickZone zone = this.clickZones.get(i);

			if (this.contains(zone, mouseX, mouseY)) {
				this.clearFocus();
				this.onZoneClick(zone);
				return true;
			}
		}

		this.clearFocus();
		return mouseX >= this.panelX() && mouseX < this.panelX() + this.panelWidth() && mouseY >= this.panelY() && mouseY < this.panelY() + this.panelHeight();
	}

	private boolean contains(ClickZone zone, double mouseX, double mouseY) {
		return mouseX >= zone.x() && mouseX < zone.x() + zone.width() && mouseY >= zone.y() && mouseY < zone.y() + zone.height();
	}

	private void onZoneClick(ClickZone zone) {
		switch (zone.type()) {
			case CLOSE -> this.onClose();
			case OPEN_GUI -> Minecraft.getInstance().setScreenAndShow(new GuiPositionsScreen(true));
			case PAGE -> {
				if (zone.data() instanceof String page) {
					this.selectedPage = page;
					this.dropScroll = 0;
					this.optionsScroll = 0;
					this.searchScroll = 0;
					this.searchQuery = "";

					if (this.searchBox != null) {
						this.searchBox.setValue("");
					}

					this.clearFocus();
				}
			}
			case FILTER -> {
				this.filterCategory = zone.data() instanceof DropCategory category ? category : null;
				this.dropScroll = 0;
			}
			case DROP_ROW -> {
				if (zone.data() instanceof DropDefinition drop) {
					DropSettings.setEnabled(drop, !DropSettings.isEnabled(drop));
				}
			}
			case TOGGLE_OPTION -> {
				if (zone.data() instanceof BooleanOption option) {
					option.set(!option.get());
				}
			}
			case INT_MINUS -> {
				if (zone.data() instanceof IntOption option) {
					option.adjust(-1);
				}
			}
			case INT_PLUS -> {
				if (zone.data() instanceof IntOption option) {
					option.adjust(1);
				}
			}
			case COLOR_OPEN -> {
				if (zone.data() instanceof ColorOption option) {
					this.openColorPicker(option);
				}
			}
			case ACTION_DEFAULTS -> DropSettings.resetToDefaults();
			case ACTION_REFRESH -> DropValueManager.INSTANCE.refreshAsync(null);
			case STRING_OPEN -> {
				if (zone.data() instanceof StringOption option) {
					Minecraft.getInstance().setScreenAndShow(new StringOptionScreen(option, () -> new UndefinedConfigScreen(this.selectedPage)));
				}
			}
			case STRING_LIST_OPEN -> {
				if (zone.data() instanceof StringListOption option) {
					Minecraft.getInstance().setScreenAndShow(new StringListOptionScreen(
							option,
							() -> new UndefinedConfigScreen(this.selectedPage),
							"Use 'Item' so at least one member must have it, 'Tank: Item' so members on that class must have it, or 'All: Item' so every member must have it.",
							"Matches SkyBlock item IDs and display names. Examples: Terminator, Tank: Wand of Atonement, All: Dungeon Potion."
					));
				}
			}
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (this.pickerOption != null) {
			return true;
		}

		if (scrollY == 0.0 || mouseX < this.contentX() || mouseX >= this.contentX() + this.contentWidth() || mouseY < this.contentY() || mouseY >= this.contentBottom()) {
			return false;
		}

		int direction = (int) Math.round(scrollY);

		if (direction == 0) {
			direction = scrollY > 0.0 ? 1 : -1;
		}

		if (!this.normalizedSearch().isEmpty()) {
			if (mouseY < this.bodyTop()) {
				return false;
			}

			this.searchScroll = Math.max(0, Math.min(this.maxSearchScroll, this.searchScroll - direction * 24));
			return true;
		}

		if (this.showingDropPage()) {
			if (mouseY < this.dropListTop - 2) {
				return false;
			}

			this.dropScroll = Math.max(0, Math.min(this.maxDropScroll, this.dropScroll - direction * DROP_ROW_HEIGHT * 2));
			return true;
		}

		if (mouseY < this.bodyTop()) {
			return false;
		}

		this.optionsScroll = Math.max(0, Math.min(this.maxOptionsScroll, this.optionsScroll - direction * 24));
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (this.pickerOption != null && this.pickerDrag != 0) {
			if (this.pickerDrag == 1) {
				this.updatePickerSV(event.x(), event.y());
			} else {
				this.updatePickerHue(event.y());
			}

			return true;
		}

		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (this.pickerOption != null && this.pickerDrag != 0) {
			this.pickerDrag = 0;
			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.pickerOption != null) {
			if (event.isEscape()) {
				this.closeColorPicker();
			}

			return true;
		}

		return super.keyPressed(event);
	}

	private int pickerX() {
		return (this.width - PICKER_WIDTH) / 2;
	}

	private int pickerY() {
		return (this.height - PICKER_HEIGHT) / 2;
	}

	private int pickerSvX() {
		return this.pickerX() + PICKER_SV_X;
	}

	private int pickerSvY() {
		return this.pickerY() + PICKER_SV_Y;
	}

	private int pickerHueX() {
		return this.pickerX() + PICKER_HUE_X;
	}

	private int pickerHueY() {
		return this.pickerY() + PICKER_HUE_Y;
	}

	private int pickerPresetX(int index) {
		return this.pickerX() + PICKER_PRESET_X + index * (PICKER_PRESET_SIZE + PICKER_PRESET_GAP);
	}

	private void openColorPicker(ColorOption option) {
		float[] hsv = rgbToHsv(option.get());
		this.pickerHue = hsv[0];
		this.pickerSat = hsv[1];
		this.pickerVal = hsv[2];
		this.pickerOption = option;
		this.pickerDrag = 0;
		this.clearFocus();
	}

	private void closeColorPicker() {
		this.pickerOption = null;
		this.pickerDrag = 0;
	}

	private boolean handlePickerClick(MouseButtonEvent event) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return true;
		}

		double mouseX = event.x();
		double mouseY = event.y();

		if (inside(mouseX, mouseY, this.pickerSvX(), this.pickerSvY(), PICKER_SV_W, PICKER_SV_H)) {
			this.pickerDrag = 1;
			this.updatePickerSV(mouseX, mouseY);
			return true;
		}

		if (inside(mouseX, mouseY, this.pickerHueX(), this.pickerHueY(), PICKER_HUE_W, PICKER_HUE_H)) {
			this.pickerDrag = 2;
			this.updatePickerHue(mouseY);
			return true;
		}

		int[] presets = ColorOption.presets();
		int presetY = this.pickerY() + PICKER_PRESET_Y;

		for (int i = 0; i < presets.length; i++) {
			if (inside(mouseX, mouseY, this.pickerPresetX(i), presetY, PICKER_PRESET_SIZE, PICKER_PRESET_SIZE)) {
				this.setPickerColor(presets[i]);
				return true;
			}
		}

		int doneX = this.pickerX() + PICKER_WIDTH - 74;
		int doneY = this.pickerY() + PICKER_HEIGHT - 26;

		if (inside(mouseX, mouseY, doneX, doneY, 60, 18)
				|| !inside(mouseX, mouseY, this.pickerX(), this.pickerY(), PICKER_WIDTH, PICKER_HEIGHT)) {
			this.closeColorPicker();
		}

		return true;
	}

	private void setPickerColor(int color) {
		float[] hsv = rgbToHsv(color);
		this.pickerHue = hsv[0];
		this.pickerSat = hsv[1];
		this.pickerVal = hsv[2];

		if (this.pickerOption != null) {
			this.pickerOption.set(color);
		}
	}

	private void updatePickerSV(double mouseX, double mouseY) {
		this.pickerSat = clamp01((float) ((mouseX - this.pickerSvX()) / PICKER_SV_W));
		this.pickerVal = 1.0F - clamp01((float) ((mouseY - this.pickerSvY()) / PICKER_SV_H));
		this.applyPickerColor();
	}

	private void updatePickerHue(double mouseY) {
		this.pickerHue = clamp01((float) ((mouseY - this.pickerHueY()) / PICKER_HUE_H));
		this.applyPickerColor();
	}

	private void applyPickerColor() {
		if (this.pickerOption != null) {
			this.pickerOption.set(hsvToRgb(this.pickerHue, this.pickerSat, this.pickerVal));
		}
	}

	private void renderColorPicker(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int px = this.pickerX();
		int py = this.pickerY();
		int accent = accent();
		graphics.fill(0, 0, this.width, this.height, 0x88000000);
		graphics.fill(px + 2, py + 2, px + PICKER_WIDTH + 2, py + PICKER_HEIGHT + 2, 0x66000000);
		graphics.fill(px, py, px + PICKER_WIDTH, py + PICKER_HEIGHT, PANEL_BACKGROUND);
		graphics.outline(px, py, PICKER_WIDTH, PICKER_HEIGHT, panelBorder());
		graphics.fill(px, py, px + PICKER_WIDTH, py + 2, accent);
		graphics.text(this.font, "Accent Color Picker", px + 12, py + 8, accent, true);

		int svX = this.pickerSvX();
		int svY = this.pickerSvY();
		int cellW = PICKER_SV_W / PICKER_SV_COLS;
		int cellH = PICKER_SV_H / PICKER_SV_ROWS;

		for (int col = 0; col < PICKER_SV_COLS; col++) {
			for (int row = 0; row < PICKER_SV_ROWS; row++) {
				float sat = col / (float) (PICKER_SV_COLS - 1);
				float val = 1.0F - row / (float) (PICKER_SV_ROWS - 1);
				graphics.fill(svX + col * cellW, svY + row * cellH, svX + (col + 1) * cellW, svY + (row + 1) * cellH, hsvToRgb(this.pickerHue, sat, val));
			}
		}

		graphics.outline(svX, svY, PICKER_SV_W, PICKER_SV_H, 0xFFFFFFFF);
		int selectedCol = Math.round(this.pickerSat * (PICKER_SV_COLS - 1));
		int selectedRow = Math.round((1.0F - this.pickerVal) * (PICKER_SV_ROWS - 1));
		graphics.outline(svX + selectedCol * cellW, svY + selectedRow * cellH, cellW, cellH, 0xFF000000);
		graphics.outline(svX + selectedCol * cellW + 1, svY + selectedRow * cellH + 1, cellW - 2, cellH - 2, 0xFFFFFFFF);

		int hueX = this.pickerHueX();
		int hueY = this.pickerHueY();
		int hueStrips = PICKER_HUE_H / 3;

		for (int i = 0; i < hueStrips; i++) {
			int stripY = hueY + i * 3;
			int stripBottom = Math.min(hueY + PICKER_HUE_H, stripY + 4);
			graphics.fill(hueX, stripY, hueX + PICKER_HUE_W, stripBottom, hsvToRgb(i / (float) (hueStrips - 1), 1.0F, 1.0F));
		}

		graphics.outline(hueX, hueY, PICKER_HUE_W, PICKER_HUE_H, 0xFFFFFFFF);
		int selectedHueY = hueY + Math.round(this.pickerHue * (PICKER_HUE_H - 2));
		graphics.fill(hueX - 2, selectedHueY, hueX + PICKER_HUE_W + 2, selectedHueY + 2, 0xFFFFFFFF);
		graphics.outline(hueX - 2, selectedHueY, PICKER_HUE_W + 4, 2, 0xFF000000);

		int swatchX = px + 180;
		int swatchY = py + PICKER_SV_Y;
		int swatchW = 56;
		int swatchH = 40;
		graphics.fill(swatchX, swatchY, swatchX + swatchW, swatchY + swatchH, this.pickerOption.get());
		graphics.outline(swatchX, swatchY, swatchW, swatchH, 0xFFFFFFFF);
		int swatchText = luminance(this.pickerOption.get()) > 0.55F ? 0xFF0B0F17 : 0xFFFFFFFF;
		graphics.centeredText(this.font, this.pickerOption.formatValue(), swatchX + swatchW / 2, swatchY + swatchH / 2 - 4, swatchText);

		int[] presets = ColorOption.presets();
		int presetY = py + PICKER_PRESET_Y;

		for (int i = 0; i < presets.length; i++) {
			int presetX = this.pickerPresetX(i);
			graphics.fill(presetX, presetY, presetX + PICKER_PRESET_SIZE, presetY + PICKER_PRESET_SIZE, presets[i]);
			int border = (presets[i] & 0xFFFFFF) == (this.pickerOption.get() & 0xFFFFFF) ? 0xFFFFFFFF : 0x66000000;
			graphics.outline(presetX, presetY, PICKER_PRESET_SIZE, PICKER_PRESET_SIZE, border);
		}

		graphics.text(this.font, "Click or drag the palette to pick any color.", px + 12, py + 151, MUTED, false);
		int doneX = px + PICKER_WIDTH - 74;
		int doneY = py + PICKER_HEIGHT - 26;
		boolean doneHover = inside(mouseX, mouseY, doneX, doneY, 60, 18);
		graphics.fill(doneX, doneY, doneX + 60, doneY + 18, doneHover ? accent : 0x331E293B);
		graphics.outline(doneX, doneY, 60, 18, accent);
		graphics.centeredText(this.font, "Done", doneX + 30, doneY + 5, doneHover ? 0xFF0B0F17 : TEXT);
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private static float clamp01(float value) {
		return Math.max(0.0F, Math.min(1.0F, value));
	}

	private static float[] rgbToHsv(int color) {
		float r = ((color >> 16) & 0xFF) / 255.0F;
		float g = ((color >> 8) & 0xFF) / 255.0F;
		float b = (color & 0xFF) / 255.0F;
		float max = Math.max(r, Math.max(g, b));
		float min = Math.min(r, Math.min(g, b));
		float delta = max - min;
		float hue = 0.0F;

		if (delta > 0.00001F) {
			if (max == r) {
				hue = ((g - b) / delta) % 6.0F;
			} else if (max == g) {
				hue = (b - r) / delta + 2.0F;
			} else {
				hue = (r - g) / delta + 4.0F;
			}

			hue /= 6.0F;

			if (hue < 0.0F) {
				hue += 1.0F;
			}
		}

		float sat = max <= 0.00001F ? 0.0F : delta / max;
		return new float[]{hue, sat, max};
	}

	private static int hsvToRgb(float hue, float sat, float val) {
		float h = ((hue % 1.0F) + 1.0F) % 1.0F;
		float c = val * sat;
		float x = c * (1.0F - Math.abs((h * 6.0F) % 2.0F - 1.0F));
		float m = val - c;
		float r = 0.0F;
		float g = 0.0F;
		float b = 0.0F;

		switch ((int) (h * 6.0F) % 6) {
			case 0 -> {
				r = c;
				g = x;
			}
			case 1 -> {
				r = x;
				g = c;
			}
			case 2 -> {
				g = c;
				b = x;
			}
			case 3 -> {
				g = x;
				b = c;
			}
			case 4 -> {
				r = x;
				b = c;
			}
			default -> {
				r = c;
				b = x;
			}
		}

		int ri = Math.round((r + m) * 255.0F);
		int gi = Math.round((g + m) * 255.0F);
		int bi = Math.round((b + m) * 255.0F);
		return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
	}

	private String fit(String text, int maxWidth) {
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

	private enum ZoneType {
		CLOSE,
		OPEN_GUI,
		PAGE,
		FILTER,
		DROP_ROW,
		TOGGLE_OPTION,
		INT_MINUS,
		INT_PLUS,
		COLOR_OPEN,
		ACTION_DEFAULTS,
		ACTION_REFRESH,
		STRING_OPEN,
		STRING_LIST_OPEN
	}

	private record ClickZone(ZoneType type, Object data, int x, int y, int width, int height) {
	}
}
