package dev.undefinedsb.client.config;

import com.mojang.blaze3d.platform.InputConstants;

import dev.undefinedsb.config.UndefinedSBConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class GuiPositionsScreen extends Screen {
	private static final int NOTES_BASE_WIDTH = 160;
	private static final int NOTES_BASE_HEIGHT = 92;
	private static final int CORNER_BASE_WIDTH = 160;
	private static final int CORNER_BASE_HEIGHT = 86;
	private static final int CENTER_BASE_WIDTH = 190;
	private static final int CENTER_BASE_HEIGHT = 98;
	private static final int GLOBAL_BLOCK_WIDTH = 220;
	private static final int TEXT = 0xFFE5E7EB;
	private static final int MUTED = 0xFF94A3B8;
	private static final int PANEL = 0xCC0E1117;
	private static final int HEADER_BG = 0xFF141D29;

	private final boolean returnToConfig;
	private DragTarget dragging;
	private double dragOffsetX;
	private double dragOffsetY;

	public GuiPositionsScreen() {
		this(false);
	}

	public GuiPositionsScreen(boolean returnToConfig) {
		super(Component.literal("undefinedSB UI Positions"));
		this.returnToConfig = returnToConfig;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		Minecraft client = Minecraft.getInstance();

		if (this.returnToConfig) {
			client.setScreenAndShow(new UndefinedConfigScreen());
		} else {
			client.gui.setScreen(null);
		}
	}

	private static int accent() {
		return UndefinedSBConfig.UI_ACCENT_COLOR.get();
	}

	private static int withAlpha(int color, int alpha) {
		return ((alpha & 0xFF) << 24) | (color & 0xFFFFFF);
	}

	private static float effectiveScale(int itemPercent) {
		return Math.max(0.05F, (UndefinedSBConfig.UI_GLOBAL_SCALE.get() / 100.0F) * (itemPercent / 100.0F));
	}

	private static int effectivePercent(int itemPercent) {
		return Math.round(UndefinedSBConfig.UI_GLOBAL_SCALE.get() * itemPercent / 100.0F);
	}

	private float notesScale() {
		return effectiveScale(UndefinedSBConfig.NOTES_SCALE.get());
	}

	private float cornerScale() {
		return effectiveScale(UndefinedSBConfig.RARE_DROP_CORNER_SCALE.get());
	}

	private float centerScale() {
		return effectiveScale(UndefinedSBConfig.RARE_DROP_CENTER_SCALE.get());
	}

	private static int scaled(int base, float scale) {
		return Math.max(8, Math.round(base * scale));
	}

	private int notesWidth() {
		return scaled(NOTES_BASE_WIDTH, this.notesScale());
	}

	private int notesHeight() {
		return scaled(NOTES_BASE_HEIGHT, this.notesScale());
	}

	private int cornerWidth() {
		return scaled(CORNER_BASE_WIDTH, this.cornerScale());
	}

	private int cornerHeight() {
		return scaled(CORNER_BASE_HEIGHT, this.cornerScale());
	}

	private int centerWidth() {
		return scaled(CENTER_BASE_WIDTH, this.centerScale());
	}

	private int centerHeight() {
		return scaled(CENTER_BASE_HEIGHT, this.centerScale());
	}

	private int notesX() {
		return clamp(UndefinedSBConfig.NOTES_X.get(), 0, Math.max(0, this.width - this.notesWidth()));
	}

	private int notesY() {
		return clamp(UndefinedSBConfig.NOTES_Y.get(), 0, Math.max(0, this.height - this.notesHeight()));
	}

	private int cornerX() {
		return clamp(this.width - this.cornerWidth() - UndefinedSBConfig.RARE_DROP_CORNER_X.get(), 0, Math.max(0, this.width - this.cornerWidth()));
	}

	private int cornerY() {
		return clamp(UndefinedSBConfig.RARE_DROP_CORNER_Y.get(), 0, Math.max(0, this.height - this.cornerHeight()));
	}

	private int centerX() {
		int base = (this.width - this.centerWidth()) / 2;
		return clamp(base + UndefinedSBConfig.RARE_DROP_CENTER_X.get(), 0, Math.max(0, this.width - this.centerWidth()));
	}

	private int centerY() {
		int base = (this.height - this.centerHeight()) / 2;
		return clamp(base + UndefinedSBConfig.RARE_DROP_CENTER_Y.get(), 0, Math.max(0, this.height - this.centerHeight()));
	}

	private int globalMinusX() {
		return (this.width - GLOBAL_BLOCK_WIDTH) / 2;
	}

	private int globalPlusX() {
		return (this.width + GLOBAL_BLOCK_WIDTH) / 2 - 12;
	}

	private int globalControlY() {
		return this.height - 58;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fillGradient(0, 0, this.width, this.height, 0xD00B0F17, 0xD0111827);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		int accent = accent();
		int centerX = this.width / 2;
		graphics.fill(0, 0, this.width, 24, 0xAA0E1117);
		graphics.fill(0, 24, this.width, 25, accent);
		graphics.centeredText(this.font, "undefinedSB UI Positions", centerX, 8, accent);
		graphics.centeredText(this.font, "Drag to move  |  Scroll over an item to scale it  |  Esc / Done to finish", centerX, 32, MUTED);

		this.renderNotesPreview(graphics, mouseX, mouseY, accent);
		this.renderCornerPreview(graphics, mouseX, mouseY, accent);
		this.renderCenterPreview(graphics, mouseX, mouseY, accent);
		this.renderGlobalScaleControl(graphics, mouseX, mouseY, accent);
		this.renderButtons(graphics, mouseX, mouseY, accent);
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private void renderNotesPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int accent) {
		int x = this.notesX();
		int y = this.notesY();
		int w = this.notesWidth();
		int h = this.notesHeight();
		boolean hover = inside(mouseX, mouseY, x, y, w, h);
		int border = this.dragging == DragTarget.NOTES ? 0xFFFFFFFF : (hover ? accent : withAlpha(accent, 0xBB));
		float scale = this.notesScale();
		this.drawCaption(graphics, "Notes  " + effectivePercent(UndefinedSBConfig.NOTES_SCALE.get()) + "%", x, y, accent);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		graphics.fill(2, 2, NOTES_BASE_WIDTH + 2, NOTES_BASE_HEIGHT + 2, 0x66000000);
		graphics.fill(0, 0, NOTES_BASE_WIDTH, NOTES_BASE_HEIGHT, PANEL);
		graphics.fill(0, 0, NOTES_BASE_WIDTH, 16, HEADER_BG);
		graphics.fill(0, 0, 2, NOTES_BASE_HEIGHT, accent);
		graphics.text(this.font, "Notes (0)", 8, 4, TEXT, false);
		graphics.text(this.font, "Inventory notes panel", 8, 26, TEXT, false);
		graphics.text(this.font, "Drag to move, scroll to scale", 8, 40, MUTED, false);
		graphics.fill(8, 58, NOTES_BASE_WIDTH - 8, 59, accent);
		graphics.text(this.font, "Drag to move  |  Scroll to scale", 8, 68, MUTED, false);
		graphics.pose().popMatrix();
		graphics.outline(x, y, w, h, border);
	}

	private void renderCornerPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int accent) {
		int x = this.cornerX();
		int y = this.cornerY();
		int w = this.cornerWidth();
		int h = this.cornerHeight();
		boolean hover = inside(mouseX, mouseY, x, y, w, h);
		int border = this.dragging == DragTarget.CORNER ? 0xFFFFFFFF : (hover ? accent : withAlpha(accent, 0xBB));
		float scale = this.cornerScale();
		this.drawCaption(graphics, "Corner / Large  " + effectivePercent(UndefinedSBConfig.RARE_DROP_CORNER_SCALE.get()) + "%", x, y, accent);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		graphics.fill(0, 0, CORNER_BASE_WIDTH, CORNER_BASE_HEIGHT, 0x331E293B);
		graphics.text(this.font, "Corner / Large Drop", 8, 6, accent, true);
		graphics.fakeItem(new ItemStack(Items.NETHERITE_INGOT), 8, 24);
		graphics.text(this.font, "Rare Drop", 30, 26, TEXT, true);
		graphics.text(this.font, "1.71B coins", 30, 38, 0xFFFDE68A, true);
		graphics.text(this.font, "Drag to move  |  Scroll to scale", 8, CORNER_BASE_HEIGHT - 14, MUTED, false);
		graphics.pose().popMatrix();
		graphics.outline(x, y, w, h, border);
	}

	private void renderCenterPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int accent) {
		int x = this.centerX();
		int y = this.centerY();
		int w = this.centerWidth();
		int h = this.centerHeight();
		boolean hover = inside(mouseX, mouseY, x, y, w, h);
		int border = this.dragging == DragTarget.CENTER ? 0xFFFFFFFF : (hover ? accent : withAlpha(accent, 0xBB));
		float scale = this.centerScale();
		this.drawCaption(graphics, "Center  " + effectivePercent(UndefinedSBConfig.RARE_DROP_CENTER_SCALE.get()) + "%", x, y, accent);
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		graphics.fill(0, 0, CENTER_BASE_WIDTH, CENTER_BASE_HEIGHT, 0x331E293B);
		graphics.text(this.font, "Center Drop", 8, 6, accent, true);
		graphics.fakeItem(new ItemStack(Items.DIAMOND), 8, 28);
		graphics.text(this.font, "Insane Drop", 32, 30, TEXT, true);
		graphics.text(this.font, "5.00M coins", 32, 42, 0xFFFDE68A, true);
		graphics.text(this.font, "Drag to move  |  Scroll to scale", 8, CENTER_BASE_HEIGHT - 14, MUTED, false);
		graphics.pose().popMatrix();
		graphics.outline(x, y, w, h, border);
	}

	private void drawCaption(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
		int labelY = y >= 13 ? y - 11 : y + 2;
		int labelX = Math.max(2, Math.min(this.width - this.font.width(text) - 4, x));
		graphics.fill(labelX - 2, labelY - 1, labelX + this.font.width(text) + 2, labelY + 9, 0xAA0B0F17);
		graphics.text(this.font, text, labelX, labelY, color, false);
	}

	private void renderGlobalScaleControl(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int accent) {
		int minusX = this.globalMinusX();
		int plusX = this.globalPlusX();
		int y = this.globalControlY();
		boolean minusHover = inside(mouseX, mouseY, minusX, y, 12, 14);
		boolean plusHover = inside(mouseX, mouseY, plusX, y, 12, 14);
		String label = "Global UI Scale: " + UndefinedSBConfig.UI_GLOBAL_SCALE.get() + "%";
		int labelX = this.width / 2;
		graphics.fill(minusX, y, minusX + 12, y + 14, minusHover ? withAlpha(accent, 0x55) : 0x331E293B);
		graphics.outline(minusX, y, 12, 14, accent);
		graphics.centeredText(this.font, "-", minusX + 6, y + 3, minusHover ? TEXT : accent);
		graphics.centeredText(this.font, label, labelX, y + 3, TEXT);
		graphics.fill(plusX, y, plusX + 12, y + 14, plusHover ? withAlpha(accent, 0x55) : 0x331E293B);
		graphics.outline(plusX, y, 12, 14, accent);
		graphics.centeredText(this.font, "+", plusX + 6, y + 3, plusHover ? TEXT : accent);
	}

	private void renderButtons(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int accent) {
		int centerX = this.width / 2;
		int buttonY = this.height - 32;
		int doneX = centerX + 4;
		int resetX = centerX - 84;
		boolean doneHover = inside(mouseX, mouseY, doneX, buttonY, 80, 20);
		boolean resetHover = inside(mouseX, mouseY, resetX, buttonY, 80, 20);
		graphics.fill(resetX, buttonY, resetX + 80, buttonY + 20, resetHover ? withAlpha(accent, 0x55) : 0x331E293B);
		graphics.outline(resetX, buttonY, 80, 20, accent);
		graphics.centeredText(this.font, "Reset", resetX + 40, buttonY + 6, resetHover ? TEXT : accent);
		graphics.fill(doneX, buttonY, doneX + 80, buttonY + 20, doneHover ? accent : 0x331E293B);
		graphics.outline(doneX, buttonY, 80, 20, accent);
		graphics.centeredText(this.font, "Done", doneX + 40, buttonY + 6, doneHover ? 0xFF0B0F17 : TEXT);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(event, doubleClick);
		}

		double mouseX = event.x();
		double mouseY = event.y();
		int centerX = this.width / 2;
		int buttonY = this.height - 32;
		int doneX = centerX + 4;
		int resetX = centerX - 84;
		int globalY = this.globalControlY();

		if (inside(mouseX, mouseY, doneX, buttonY, 80, 20)) {
			this.onClose();
			return true;
		}

		if (inside(mouseX, mouseY, resetX, buttonY, 80, 20)) {
			this.resetAll();
			return true;
		}

		if (inside(mouseX, mouseY, this.globalMinusX(), globalY, 12, 14)) {
			UndefinedSBConfig.UI_GLOBAL_SCALE.adjust(-1);
			return true;
		}

		if (inside(mouseX, mouseY, this.globalPlusX(), globalY, 12, 14)) {
			UndefinedSBConfig.UI_GLOBAL_SCALE.adjust(1);
			return true;
		}

		if (inside(mouseX, mouseY, this.centerX(), this.centerY(), this.centerWidth(), this.centerHeight())) {
			this.startDrag(DragTarget.CENTER, mouseX, mouseY, this.centerX(), this.centerY());
			return true;
		}

		if (inside(mouseX, mouseY, this.cornerX(), this.cornerY(), this.cornerWidth(), this.cornerHeight())) {
			this.startDrag(DragTarget.CORNER, mouseX, mouseY, this.cornerX(), this.cornerY());
			return true;
		}

		if (inside(mouseX, mouseY, this.notesX(), this.notesY(), this.notesWidth(), this.notesHeight())) {
			this.startDrag(DragTarget.NOTES, mouseX, mouseY, this.notesX(), this.notesY());
			return true;
		}

		return super.mouseClicked(event, doubleClick);
	}

	private void resetAll() {
		UndefinedSBConfig.UI_GLOBAL_SCALE.set(100);
		UndefinedSBConfig.NOTES_X.set(8);
		UndefinedSBConfig.NOTES_Y.set(8);
		UndefinedSBConfig.NOTES_SCALE.set(100);
		UndefinedSBConfig.RARE_DROP_CORNER_X.set(8);
		UndefinedSBConfig.RARE_DROP_CORNER_Y.set(8);
		UndefinedSBConfig.RARE_DROP_CORNER_SCALE.set(100);
		UndefinedSBConfig.RARE_DROP_CENTER_X.set(0);
		UndefinedSBConfig.RARE_DROP_CENTER_Y.set(0);
		UndefinedSBConfig.RARE_DROP_CENTER_SCALE.set(100);
	}

	private void startDrag(DragTarget target, double mouseX, double mouseY, int x, int y) {
		this.dragging = target;
		this.dragOffsetX = mouseX - x;
		this.dragOffsetY = mouseY - y;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (this.dragging == null) {
			return super.mouseDragged(event, dragX, dragY);
		}

		int maxNotesX = Math.max(0, this.width - this.notesWidth());
		int maxNotesY = Math.max(0, this.height - this.notesHeight());
		int maxCornerX = Math.max(0, this.width - this.cornerWidth());
		int maxCornerY = Math.max(0, this.height - this.cornerHeight());
		int maxCenterX = Math.max(0, this.width - this.centerWidth());
		int maxCenterY = Math.max(0, this.height - this.centerHeight());

		switch (this.dragging) {
			case NOTES -> {
				UndefinedSBConfig.NOTES_X.set(clamp((int) Math.round(event.x() - this.dragOffsetX), 0, maxNotesX));
				UndefinedSBConfig.NOTES_Y.set(clamp((int) Math.round(event.y() - this.dragOffsetY), 0, maxNotesY));
			}
			case CORNER -> {
				int x = clamp((int) Math.round(event.x() - this.dragOffsetX), 0, maxCornerX);
				int y = clamp((int) Math.round(event.y() - this.dragOffsetY), 0, maxCornerY);
				UndefinedSBConfig.RARE_DROP_CORNER_X.set(Math.max(0, this.width - this.cornerWidth() - x));
				UndefinedSBConfig.RARE_DROP_CORNER_Y.set(y);
			}
			case CENTER -> {
				int x = clamp((int) Math.round(event.x() - this.dragOffsetX), 0, maxCenterX);
				int y = clamp((int) Math.round(event.y() - this.dragOffsetY), 0, maxCenterY);
				int baseX = (this.width - this.centerWidth()) / 2;
				int baseY = (this.height - this.centerHeight()) / 2;
				UndefinedSBConfig.RARE_DROP_CENTER_X.set(x - baseX);
				UndefinedSBConfig.RARE_DROP_CENTER_Y.set(y - baseY);
			}
		}

		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (this.dragging != null) {
			this.dragging = null;
			return true;
		}

		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (scrollY == 0.0) {
			return false;
		}

		int direction = scrollY > 0.0 ? 1 : -1;

		if (inside(mouseX, mouseY, this.width / 2 - GLOBAL_BLOCK_WIDTH / 2, this.globalControlY(), GLOBAL_BLOCK_WIDTH, 14)) {
			UndefinedSBConfig.UI_GLOBAL_SCALE.adjust(direction);
			return true;
		}

		if (inside(mouseX, mouseY, this.centerX(), this.centerY(), this.centerWidth(), this.centerHeight())) {
			UndefinedSBConfig.RARE_DROP_CENTER_SCALE.adjust(direction);
			return true;
		}

		if (inside(mouseX, mouseY, this.cornerX(), this.cornerY(), this.cornerWidth(), this.cornerHeight())) {
			UndefinedSBConfig.RARE_DROP_CORNER_SCALE.adjust(direction);
			return true;
		}

		if (inside(mouseX, mouseY, this.notesX(), this.notesY(), this.notesWidth(), this.notesHeight())) {
			UndefinedSBConfig.NOTES_SCALE.adjust(direction);
			return true;
		}

		return false;
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private enum DragTarget {
		NOTES,
		CORNER,
		CENTER
	}
}
