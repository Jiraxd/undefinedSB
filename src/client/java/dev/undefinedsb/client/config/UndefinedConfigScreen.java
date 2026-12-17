package dev.undefinedsb.client.config;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import dev.undefinedsb.client.animation.DropAnimationManager;
import dev.undefinedsb.client.compat.OneConfigCompat;
import dev.undefinedsb.client.drops.DropValueManager;
import dev.undefinedsb.config.BooleanOption;
import dev.undefinedsb.config.ConfigOption;
import dev.undefinedsb.config.IntOption;
import dev.undefinedsb.config.UndefinedConfig;
import dev.undefinedsb.drops.DropCategory;
import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropFormat;
import dev.undefinedsb.drops.DropRegistry;
import dev.undefinedsb.drops.DropSettings;
import dev.undefinedsb.drops.DropTier;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class UndefinedConfigScreen extends Screen {
	private static final String DROP_PAGE = "Rare Drops";
	private static final int PANEL_BACKGROUND = 0xF00E1117;
	private static final int PANEL_BORDER = 0xFF2A3B52;
	private static final int DIVIDER = 0xFF1F2A3A;
	private static final int ACCENT = 0xFF38BDF8;
	private static final int ACCENT_DARK = 0xFF1E3A5F;
	private static final int TEXT = 0xFFE5E7EB;
	private static final int MUTED = 0xFF94A3B8;
	private static final int DIM = 0xFF64748B;
	private static final int ROW_HOVER = 0x331E293B;
	private static final int ROW_BACKGROUND = 0x181E293B;
	private static final int DROP_ROW_HEIGHT = 16;
	private static final int OPTION_ROW_HEIGHT = 30;

	private final List<ClickZone> clickZones = new ArrayList<>();
	private String selectedPage;
	private EditBox searchBox;
	private String searchQuery = "";
	private DropCategory filterCategory;
	private int dropScroll;
	private int optionsScroll;
	private int maxDropScroll;
	private int maxOptionsScroll;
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
		return this.panelY() + this.panelHeight() - 18;
	}

	@Override
	protected void init() {
		super.init();

		if (this.searchBox == null) {
			this.searchBox = new EditBox(this.font, this.contentX(), this.contentY(), Math.max(40, this.contentWidth() - 2), 14, Component.literal("Search drops"));
			this.searchBox.setHint(Component.literal("Search drops..."));
			this.searchBox.setMaxLength(64);
			this.searchBox.setValue(this.searchQuery);
			this.searchBox.setResponder(value -> {
				this.searchQuery = value;
				this.dropScroll = 0;
			});
		}

		this.layoutSearchBox();
		this.searchBox.setVisible(this.showingDropPage());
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
			this.searchBox.setVisible(this.showingDropPage());
		}

		int px = this.panelX();
		int py = this.panelY();
		int pw = this.panelWidth();
		int ph = this.panelHeight();
		graphics.fill(px + 2, py + 2, px + pw + 2, py + ph + 2, 0x66000000);
		graphics.fill(px, py, px + pw, py + ph, PANEL_BACKGROUND);
		graphics.outline(px, py, pw, ph, PANEL_BORDER);
		graphics.fill(px, py, px + pw, py + 2, ACCENT);
		graphics.text(this.font, "undefinedSB Config", px + 12, py + 10, ACCENT, true);

		int closeX = px + pw - 22;
		int closeY = py + 7;
		boolean closeHover = mouseX >= closeX && mouseX < closeX + 14 && mouseY >= closeY && mouseY < closeY + 14;

		if (closeHover) {
			graphics.fill(closeX, closeY, closeX + 14, closeY + 14, 0x5538BDF8);
		}

		graphics.centeredText(this.font, "x", closeX + 7, closeY + 3, closeHover ? TEXT : MUTED);
		this.clickZones.add(new ClickZone(ZoneType.CLOSE, null, closeX, closeY, 14, 14));
		graphics.fill(px + 8, py + 28, px + pw - 8, py + 29, DIVIDER);
		this.renderSidebar(graphics, mouseX, mouseY);
		graphics.fill(this.sidebarX() + this.sidebarWidth() + 3, this.contentY() - 4, this.sidebarX() + this.sidebarWidth() + 4, ph + py - 20, DIVIDER);

		if (this.showingDropPage()) {
			this.renderDropsPage(graphics, mouseX, mouseY);
		} else {
			this.renderOptionsPage(graphics, mouseX, mouseY);
		}

		graphics.fill(px + 8, py + ph - 16, px + pw - 8, py + ph - 15, DIVIDER);
		SkyBlockTracker tracker = SkyBlockTracker.INSTANCE;
		String location = tracker.getLocation();
		String status = "Hypixel: " + (tracker.isOnHypixel() ? "yes" : "no")
				+ "  |  SkyBlock: " + (tracker.isInSkyBlock() ? "yes" : "no")
				+ (location != null && !location.isBlank() ? " (" + location + ")" : "")
				+ "  |  " + DropValueManager.INSTANCE.statusText();
		String right = this.showingDropPage()
				? "Left-click toggles | Right-click previews"
				: (OneConfigCompat.isAvailable() ? "OneConfig synced" : "Standalone config");
		int rightWidth = this.font.width(right);
		int statusWidth = Math.max(20, pw - 24 - rightWidth - 8);
		graphics.text(this.font, this.fit(status, statusWidth), px + 12, py + ph - 11, MUTED, false);
		graphics.text(this.font, right, px + pw - 12 - rightWidth, py + ph - 11, DIM, false);
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private void renderSidebar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		List<String> entries = this.sidebarEntries();
		int x = this.sidebarX();
		int width = this.sidebarWidth();

		for (int i = 0; i < entries.size(); i++) {
			String entry = entries.get(i);
			int y = this.sidebarY() + i * 19;
			boolean selected = entry.equals(this.selectedPage);
			boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 17;

			if (selected) {
				graphics.fill(x, y, x + width, y + 17, 0xCC16283C);
				graphics.fill(x, y, x + 2, y + 17, ACCENT);
			} else if (hover) {
				graphics.fill(x, y, x + width, y + 17, 0x55202E42);
			}

			String label = this.fit(entry, width - 12);
			graphics.text(this.font, label, x + 8, y + 4, selected ? TEXT : (hover ? 0xFFCBD5E1 : MUTED), true);
			this.clickZones.add(new ClickZone(ZoneType.PAGE, entry, x, y, width, 17));
		}
	}

	private void renderOptionsPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		List<ConfigOption<?>> options = UndefinedConfig.INSTANCE.optionsInCategory(this.selectedPage);
		int cx = this.contentX();
		int cw = this.contentWidth();
		int top = this.contentY();
		int bottom = this.contentBottom();
		graphics.text(this.font, this.selectedPage, cx, top, TEXT, true);
		int rowsTop = top + 16;
		int viewHeight = Math.max(1, bottom - rowsTop);
		int totalHeight = options.size() * OPTION_ROW_HEIGHT;
		this.maxOptionsScroll = Math.max(0, totalHeight - viewHeight);
		this.optionsScroll = Math.max(0, Math.min(this.optionsScroll, this.maxOptionsScroll));
		graphics.enableScissor(cx, rowsTop, cx + cw, bottom);

		for (int i = 0; i < options.size(); i++) {
			int rowY = rowsTop - this.optionsScroll + i * OPTION_ROW_HEIGHT;

			if (rowY + OPTION_ROW_HEIGHT < rowsTop || rowY > bottom) {
				continue;
			}

			ConfigOption<?> option = options.get(i);
			boolean hover = mouseX >= cx && mouseX < cx + cw && mouseY >= Math.max(rowY, rowsTop) && mouseY < Math.min(rowY + OPTION_ROW_HEIGHT - 2, bottom);
			graphics.fill(cx, rowY, cx + cw, rowY + OPTION_ROW_HEIGHT - 2, hover ? ROW_HOVER : ROW_BACKGROUND);

			if (option instanceof BooleanOption bool) {
				this.renderBooleanOption(graphics, bool, cx, rowY, cw, hover);
			} else if (option instanceof IntOption integer) {
				this.renderIntOption(graphics, integer, cx, rowY, cw);
			}
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, rowsTop, viewHeight, totalHeight, this.optionsScroll, this.maxOptionsScroll);
	}

	private void renderBooleanOption(GuiGraphicsExtractor graphics, BooleanOption option, int rowX, int rowY, int rowWidth, boolean hover) {
		int controlWidth = 50;
		graphics.text(this.font, option.title(), rowX + 6, rowY + 4, TEXT, true);
		graphics.text(this.font, this.fit(option.description(), rowWidth - controlWidth - 24), rowX + 6, rowY + 15, MUTED, false);
		int switchX = rowX + rowWidth - 44;
		int switchY = rowY + 7;
		boolean enabled = option.get();
		graphics.fill(switchX, switchY, switchX + 34, switchY + 12, enabled ? ACCENT : 0xFF334155);
		int knobX = enabled ? switchX + 23 : switchX + 2;
		graphics.fill(knobX, switchY + 2, knobX + 9, switchY + 10, enabled ? 0xFF0B1220 : 0xFFCBD5E1);
		graphics.text(this.font, enabled ? "ON" : "OFF", switchX - 22, rowY + 9, enabled ? ACCENT : DIM, false);
		int clippedTop = Math.max(rowY, this.contentY() + 16);
		int clippedBottom = Math.min(rowY + OPTION_ROW_HEIGHT - 2, this.contentBottom());

		if (clippedBottom > clippedTop) {
			this.clickZones.add(new ClickZone(ZoneType.TOGGLE_OPTION, option, rowX, clippedTop, rowWidth, clippedBottom - clippedTop));
		}
	}

	private void renderIntOption(GuiGraphicsExtractor graphics, IntOption option, int rowX, int rowY, int rowWidth) {
		String valueText = option.formatValue();
		int valueWidth = Math.max(46, this.font.width(valueText) + 4);
		int controlWidth = 12 + 3 + valueWidth + 3 + 12;
		int minusX = rowX + rowWidth - controlWidth - 4;
		int plusX = rowX + rowWidth - 16;
		int valueCenter = minusX + 12 + 3 + valueWidth / 2;
		graphics.text(this.font, option.title(), rowX + 6, rowY + 4, TEXT, true);
		graphics.text(this.font, this.fit(option.description(), rowWidth - controlWidth - 18), rowX + 6, rowY + 15, MUTED, false);
		graphics.fill(minusX, rowY + 7, minusX + 12, rowY + 19, 0xFF334155);
		graphics.centeredText(this.font, "-", minusX + 6, rowY + 10, TEXT);
		graphics.centeredText(this.font, valueText, valueCenter, rowY + 10, 0xFFFDE68A);
		graphics.fill(plusX, rowY + 7, plusX + 12, rowY + 19, 0xFF334155);
		graphics.centeredText(this.font, "+", plusX + 6, rowY + 10, TEXT);
		int clippedTop = Math.max(rowY, this.contentY() + 16);
		int clippedBottom = Math.min(rowY + OPTION_ROW_HEIGHT - 2, this.contentBottom());

		if (clippedBottom > clippedTop) {
			this.clickZones.add(new ClickZone(ZoneType.INT_MINUS, option, minusX, clippedTop, 12, clippedBottom - clippedTop));
			this.clickZones.add(new ClickZone(ZoneType.INT_PLUS, option, plusX, clippedTop, 12, clippedBottom - clippedTop));
		}
	}

	private void renderDropsPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int cx = this.contentX();
		int cw = this.contentWidth();
		int top = this.contentY();
		int bottom = this.contentBottom();
		List<DropCategory> categories = this.availableCategories();
		int x = cx;
		int y = top + 20;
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
		graphics.text(this.font, dropsTotal + " drops  |  " + enabled + " on", cx, infoY + 2, MUTED, false);
		int buttonY = infoY;
		int refreshWidth = this.font.width("Refresh") + 8;
		int defaultsWidth = this.font.width("Defaults") + 8;
		int refreshX = cx + cw - refreshWidth;
		int defaultsX = refreshX - defaultsWidth - 4;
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

			DropDefinition drop = filtered.get(i);
			boolean enabledRow = DropSettings.isEnabled(drop);
			DropTier tier = DropRegistry.INSTANCE.tierOf(drop);
			boolean hover = mouseX >= cx && mouseX < cx + cw && mouseY >= Math.max(rowY, listTop) && mouseY < Math.min(rowY + rowHeight, listBottom);

			if (hover) {
				graphics.fill(cx, rowY, cx + cw, rowY + rowHeight, ROW_HOVER);
			}

			this.drawCheckbox(graphics, cx + 2, rowY + 4, enabledRow, tier == DropTier.NONE ? ACCENT : tier.accentColor());
			int tierColor = tier == DropTier.NONE ? 0xFF475569 : tier.accentColor();
			graphics.fill(cx + 15, rowY + 4, cx + 17, rowY + 12, tierColor);
			String valueText = DropFormat.compactCoins(drop.value());
			int valueWidth = this.font.width(valueText);
			int valueX = cx + cw - 4 - valueWidth;
			graphics.text(this.font, valueText, valueX, rowY + 4, tier == DropTier.NONE ? MUTED : tier.lightColor(), false);
			int nameX = cx + 21;
			String categoryLabel = drop.category().label();
			int categoryWidth = this.font.width(categoryLabel);
			int categoryX = valueX - 8 - categoryWidth;
			boolean showCategory = categoryX >= nameX + 30;
			int nameWidth = (showCategory ? categoryX - 6 : valueX - 8) - nameX;

			if (showCategory) {
				graphics.text(this.font, categoryLabel, categoryX, rowY + 4, DIM, false);
			}

			nameWidth = Math.max(16, nameWidth);
			String name = this.fit(drop.name(), nameWidth);
			int nameColor = enabledRow ? (tier == DropTier.NONE ? TEXT : tier.lightColor()) : DIM;
			graphics.text(this.font, name, nameX, rowY + 4, nameColor, false);
			int clippedTop = Math.max(rowY, listTop);
			int clippedBottom = Math.min(rowY + rowHeight, listBottom);

			if (clippedBottom > clippedTop) {
				this.clickZones.add(new ClickZone(ZoneType.DROP_ROW, drop, cx, clippedTop, cw, clippedBottom - clippedTop));
			}
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, listTop, viewHeight, filtered.size() * rowHeight, this.dropScroll, this.maxDropScroll);
	}

	private void drawChip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, String label, DropCategory value, int x, int y, int width) {
		boolean selected = value == null ? this.filterCategory == null : value == this.filterCategory;
		boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 14;

		if (selected) {
			graphics.fill(x, y, x + width, y + 14, ACCENT_DARK);
			graphics.outline(x, y, width, 14, ACCENT);
		} else {
			graphics.fill(x, y, x + width, y + 14, hover ? 0x88202E42 : 0x661E293B);
		}

		graphics.centeredText(this.font, label, x + width / 2, y + 3, selected ? TEXT : (hover ? 0xFFCBD5E1 : MUTED));
		this.clickZones.add(new ClickZone(ZoneType.FILTER, value, x, y, width, 14));
	}

	private void drawTextButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, String label, int x, int y, int width, ZoneType type) {
		boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 12;

		if (hover) {
			graphics.fill(x, y, x + width, y + 12, 0x5538BDF8);
		}

		graphics.text(this.font, label, x + 4, y + 2, hover ? TEXT : ACCENT, false);
		this.clickZones.add(new ClickZone(type, null, x, y, width, 12));
	}

	private void drawCheckbox(GuiGraphicsExtractor graphics, int x, int y, boolean checked, int accent) {
		if (checked) {
			graphics.fill(x, y, x + 9, y + 9, accent);
			graphics.fill(x + 2, y + 4, x + 4, y + 6, 0xFF0B1220);
			graphics.fill(x + 4, y + 5, x + 6, y + 7, 0xFF0B1220);
			graphics.fill(x + 6, y + 3, x + 8, y + 5, 0xFF0B1220);
		} else {
			graphics.fill(x, y, x + 9, y + 9, 0xFF111827);
			graphics.outline(x, y, 9, 9, 0xFF475569);
		}
	}

	private void drawScrollbar(GuiGraphicsExtractor graphics, int top, int viewHeight, int totalHeight, int scroll, int maxScroll) {
		if (maxScroll <= 0 || totalHeight <= 0) {
			return;
		}

		int trackX = this.panelX() + this.panelWidth() - 6;
		graphics.fill(trackX, top, trackX + 2, top + viewHeight, 0x441E293B);
		int thumbHeight = Math.max(12, (int) ((long) viewHeight * viewHeight / totalHeight));
		int thumbY = top + (int) ((long) scroll * (viewHeight - thumbHeight) / maxScroll);
		graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, ACCENT);
	}

	private List<DropCategory> availableCategories() {
		List<DropCategory> categories = new ArrayList<>();

		for (DropDefinition drop : DropRegistry.INSTANCE.drops()) {
			if (!categories.contains(drop.category())) {
				categories.add(drop.category());
			}
		}

		return categories;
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

			if (!query.isEmpty() && !matchesQuery(drop, query)) {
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
			case PAGE -> {
				if (zone.data() instanceof String page) {
					this.selectedPage = page;
					this.dropScroll = 0;
					this.optionsScroll = 0;
					this.clearFocus();

					if (this.searchBox != null) {
						this.searchBox.setVisible(this.showingDropPage());
					}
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
			case ACTION_DEFAULTS -> DropSettings.resetToDefaults();
			case ACTION_REFRESH -> DropValueManager.INSTANCE.refreshAsync(null);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY == 0.0 || mouseX < this.contentX() || mouseX >= this.contentX() + this.contentWidth() || mouseY < this.contentY() || mouseY >= this.contentBottom()) {
			return false;
		}

		int direction = (int) Math.round(scrollY);

		if (direction == 0) {
			direction = scrollY > 0.0 ? 1 : -1;
		}

		if (this.showingDropPage()) {
			if (mouseY < this.dropListTop - 2) {
				return false;
			}

			this.dropScroll = Math.max(0, Math.min(this.maxDropScroll, this.dropScroll - direction * DROP_ROW_HEIGHT * 2));
			return true;
		}

		this.optionsScroll = Math.max(0, Math.min(this.maxOptionsScroll, this.optionsScroll - direction * 24));
		return true;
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
		PAGE,
		FILTER,
		DROP_ROW,
		TOGGLE_OPTION,
		INT_MINUS,
		INT_PLUS,
		ACTION_DEFAULTS,
		ACTION_REFRESH
	}

	private record ClickZone(ZoneType type, Object data, int x, int y, int width, int height) {
	}
}
