package dev.undefinedsb.client.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;

import dev.undefinedsb.config.StringListOption;
import dev.undefinedsb.config.UndefinedSBConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class StringListOptionScreen extends Screen {
	private static final int TEXT = 0xFFE5E7EB;
	private static final int MUTED = 0xFF94A3B8;
	private static final int DIM = 0xFF64748B;
	private static final int PANEL_BG = 0xF20F1623;
	private static final int CARD_BG = 0xFF131D2C;
	private static final int CARD_HOVER = 0xFF1B2A40;
	private static final int CONTROL_BG = 0xFF1E293B;
	private static final int DANGER = 0xFFF87171;
	private static final int ROW_HEIGHT = 18;

	private final StringListOption option;
	private final Supplier<Screen> returnScreen;
	private final List<String> helperLines;
	private final List<ClickZone> clickZones = new ArrayList<>();
	private EditBox inputBox;
	private List<FormattedCharSequence> wrappedHelp = List.of();
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int inputY;
	private int listTop;
	private int listBottom;
	private int maxScroll;
	private int scroll;

	public StringListOptionScreen(StringListOption option, Supplier<Screen> returnScreen, String... helperLines) {
		super(Component.literal(option.title()));
		this.option = option;
		this.returnScreen = returnScreen;
		this.helperLines = List.of(helperLines);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static int accent() {
		return UndefinedSBConfig.UI_ACCENT_COLOR.get();
	}

	private static int withAlpha(int color, int alpha) {
		return ((alpha & 0xFF) << 24) | (color & 0xFFFFFF);
	}

	@Override
	protected void setInitialFocus() {
		if (this.inputBox != null) {
			this.setInitialFocus(this.inputBox);
		}
	}

	@Override
	protected void init() {
		super.init();
		this.panelW = Math.max(220, Math.min(this.width - 24, 460));
		this.panelH = Math.max(170, Math.min(this.height - 20, 370));
		this.panelX = (this.width - this.panelW) / 2;
		this.panelY = (this.height - this.panelH) / 2;
		List<FormattedCharSequence> help = new ArrayList<>();

		for (String line : this.helperLines) {
			help.addAll(this.font.split(Component.literal(line), this.panelW - 28));
		}

		this.wrappedHelp = help;
		int helpHeight = Math.max(1, this.wrappedHelp.size()) * 10;
		int helpTop = this.panelY + 26;
		this.inputY = helpTop + helpHeight + 8;
		int listHeaderY = this.inputY + 24;
		this.listTop = listHeaderY + 11;
		this.listBottom = this.panelY + this.panelH - 34;

		if (this.inputBox == null) {
			this.inputBox = new EditBox(this.font, this.panelX + 14, this.inputY, this.panelW - 28 - 56, 18, Component.literal("Add required item"));
			this.inputBox.setMaxLength(80);
			this.inputBox.setHint(Component.literal("Add item name or ID..."));
			this.addRenderableWidget(this.inputBox);
		}

		this.inputBox.setX(this.panelX + 14);
		this.inputBox.setY(this.inputY);
		this.inputBox.setWidth(this.panelW - 28 - 56);
		this.inputBox.setHeight(18);
		this.inputBox.setVisible(true);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fillGradient(0, 0, this.width, this.height, 0xF00A0E16, 0xF0101725);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		this.clickZones.clear();
		int accent = accent();
		graphics.fill(this.panelX + 3, this.panelY + 3, this.panelX + this.panelW + 3, this.panelY + this.panelH + 3, 0x55000000);
		graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, PANEL_BG);
		graphics.outline(this.panelX, this.panelY, this.panelW, this.panelH, withAlpha(accent, 0xAA));
		graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + 2, accent);
		graphics.text(this.font, this.option.title(), this.panelX + 14, this.panelY + 10, accent, true);

		int helpY = this.panelY + 26;

		for (FormattedCharSequence line : this.wrappedHelp) {
			graphics.text(this.font, line, this.panelX + 14, helpY, MUTED);
			helpY += 10;
		}

		int addX = this.panelX + this.panelW - 14 - 50;
		boolean addHover = inside(mouseX, mouseY, addX, this.inputY, 50, 18);
		graphics.fill(addX, this.inputY, addX + 50, this.inputY + 18, addHover ? withAlpha(accent, 0x66) : CONTROL_BG);
		graphics.outline(addX, this.inputY, 50, 18, withAlpha(accent, 0xAA));
		graphics.centeredText(this.font, "Add", addX + 25, this.inputY + 5, addHover ? TEXT : accent);
		this.clickZones.add(new ClickZone(ZoneType.ADD, -1, addX, this.inputY, 50, 18));

		List<String> items = this.option.get();
		int listHeaderY = this.inputY + 24;
		graphics.text(this.font, "CHECKLIST (" + items.size() + ")", this.panelX + 14, listHeaderY, DIM, false);

		int viewHeight = Math.max(1, this.listBottom - this.listTop);
		int totalHeight = items.size() * ROW_HEIGHT;
		this.maxScroll = Math.max(0, totalHeight - viewHeight);
		this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll));
		graphics.fill(this.panelX + 12, this.listTop - 2, this.panelX + this.panelW - 12, this.listTop - 1, withAlpha(accent, 0x44));
		graphics.enableScissor(this.panelX + 12, this.listTop, this.panelX + this.panelW - 12, this.listBottom);

		if (items.isEmpty()) {
			graphics.centeredText(this.font, "No custom items yet. Add one above or use the built-in checks.", this.panelX + this.panelW / 2, this.listTop + 14, DIM);
		}

		for (int i = 0; i < items.size(); i++) {
			int rowY = this.listTop - this.scroll + i * ROW_HEIGHT;

			if (rowY + ROW_HEIGHT <= this.listTop || rowY >= this.listBottom) {
				continue;
			}

			int rowX = this.panelX + 14;
			int rowW = this.panelW - 28;
			int clippedTop = Math.max(rowY, this.listTop);
			int clippedBottom = Math.min(rowY + ROW_HEIGHT - 2, this.listBottom);
			boolean hover = mouseX >= rowX && mouseX < rowX + rowW && mouseY >= clippedTop && mouseY < clippedBottom;
			graphics.fill(rowX, rowY, rowX + rowW, rowY + ROW_HEIGHT - 2, hover ? CARD_HOVER : CARD_BG);
			graphics.text(this.font, String.valueOf(i + 1), rowX + 5, rowY + 5, DIM, false);
			graphics.text(this.font, this.fit(items.get(i), rowW - 38), rowX + 17, rowY + 5, TEXT, false);

			if (clippedBottom > clippedTop) {
				int removeX = rowX + rowW - 16;
				boolean removeHover = inside(mouseX, mouseY, removeX, clippedTop, 14, clippedBottom - clippedTop);
				graphics.fill(removeX, rowY + 2, removeX + 14, rowY + ROW_HEIGHT - 4, removeHover ? withAlpha(DANGER, 0x55) : withAlpha(DANGER, 0x18));
				graphics.centeredText(this.font, "x", removeX + 7, rowY + 5, removeHover ? TEXT : DANGER);
				this.clickZones.add(new ClickZone(ZoneType.REMOVE, i, removeX, clippedTop, 14, clippedBottom - clippedTop));
			}
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, accent, viewHeight, totalHeight);

		int doneW = 62;
		int doneX = this.panelX + this.panelW - 14 - doneW;
		int doneY = this.panelY + this.panelH - 25;
		boolean doneHover = inside(mouseX, mouseY, doneX, doneY, doneW, 18);
		graphics.fill(doneX, doneY, doneX + doneW, doneY + 18, doneHover ? accent : withAlpha(accent, 0x44));
		graphics.outline(doneX, doneY, doneW, 18, accent);
		graphics.centeredText(this.font, "Done", doneX + doneW / 2, doneY + 5, doneHover ? 0xFF0B1220 : TEXT);
		this.clickZones.add(new ClickZone(ZoneType.DONE, -1, doneX, doneY, doneW, 18));

		if (items.isEmpty()) {
			int tipWidth = doneX - (this.panelX + 14) - 8;
			graphics.text(this.font, this.fit("Tip: 'Tank: Wand of Atonement' applies only to players on Tank.", tipWidth), this.panelX + 14, doneY + 5, DIM, false);
		}

		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private void drawScrollbar(GuiGraphicsExtractor graphics, int accent, int viewHeight, int totalHeight) {
		if (this.maxScroll <= 0 || totalHeight <= 0) {
			return;
		}

		int trackX = this.panelX + this.panelW - 10;
		graphics.fill(trackX, this.listTop, trackX + 2, this.listBottom, 0x441E293B);
		int thumbHeight = Math.max(12, (int) ((long) viewHeight * viewHeight / totalHeight));
		int thumbY = this.listTop + (int) ((long) this.scroll * (viewHeight - thumbHeight) / this.maxScroll);
		graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, accent);
	}

	private void addCurrent() {
		String value = this.inputBox.getValue();

		if (this.option.addItem(value)) {
			this.inputBox.setValue("");
			this.scroll = Integer.MAX_VALUE;
			this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, this.option.get().size() * ROW_HEIGHT - Math.max(1, this.listBottom - this.listTop))));
		}

		this.setInitialFocus(this.inputBox);
	}

	private void close() {
		Minecraft client = Minecraft.getInstance();

		if (this.returnScreen != null) {
			Screen target = this.returnScreen.get();

			if (target != null) {
				client.setScreenAndShow(target);
				return;
			}
		}

		client.gui.setScreen(null);
	}

	@Override
	public void onClose() {
		this.close();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}

		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(event, doubleClick);
		}

		double mouseX = event.x();
		double mouseY = event.y();

		for (int i = this.clickZones.size() - 1; i >= 0; i--) {
			ClickZone zone = this.clickZones.get(i);

			if (!inside(mouseX, mouseY, zone.x(), zone.y(), zone.width(), zone.height())) {
				continue;
			}

			switch (zone.type()) {
				case ADD -> this.addCurrent();
				case REMOVE -> {
					this.option.removeAt(zone.index());
					this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, this.option.get().size() * ROW_HEIGHT - Math.max(1, this.listBottom - this.listTop))));
				}
				case DONE -> this.close();
			}

			return true;
		}

		return inside(mouseX, mouseY, this.panelX, this.panelY, this.panelW, this.panelH);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY == 0.0 || mouseX < this.panelX || mouseX >= this.panelX + this.panelW || mouseY < this.listTop || mouseY >= this.listBottom) {
			return false;
		}

		int direction = scrollY > 0.0 ? 1 : -1;
		this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll - direction * ROW_HEIGHT * 2));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			this.close();
			return true;
		}

		if (event.isConfirmation() && this.inputBox != null && this.inputBox.isFocused()) {
			this.addCurrent();
			return true;
		}

		return super.keyPressed(event);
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

	private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private enum ZoneType {
		ADD,
		REMOVE,
		DONE
	}

	private record ClickZone(ZoneType type, int index, int x, int y, int width, int height) {
	}
}
