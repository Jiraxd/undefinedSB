package dev.undefinedsb.client.config;

import java.util.List;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;

import dev.undefinedsb.config.StringOption;
import dev.undefinedsb.config.UndefinedSBConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class StringOptionScreen extends Screen {
	private static final int TEXT = 0xFFE5E7EB;
	private static final int MUTED = 0xFF94A3B8;
	private static final int PANEL_BG = 0xF20F1623;
	private static final int CONTROL_BG = 0xFF1E293B;

	private final StringOption option;
	private final Supplier<Screen> returnScreen;
	private EditBox inputBox;
	private List<FormattedCharSequence> descriptionLines = List.of();
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int inputY;
	private int buttonY;

	public StringOptionScreen(StringOption option, Supplier<Screen> returnScreen) {
		super(Component.literal(option.title()));
		this.option = option;
		this.returnScreen = returnScreen;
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
		this.panelW = Math.max(180, Math.min(this.width - 24, 420));
		this.descriptionLines = this.font.split(Component.literal(this.option.description()), this.panelW - 28);
		int descHeight = Math.max(1, this.descriptionLines.size()) * 10;
		this.panelH = 12 + 10 + 6 + descHeight + 10 + 20 + 10 + 18 + 10;
		this.panelX = (this.width - this.panelW) / 2;
		this.panelY = (this.height - this.panelH) / 2;
		this.inputY = this.panelY + 12 + 10 + 6 + descHeight + 10;
		this.buttonY = this.panelY + this.panelH - 28;

		if (this.inputBox == null) {
			this.inputBox = new EditBox(this.font, this.panelX + 14, this.inputY, this.panelW - 28, 20, Component.literal(this.option.title()));
			this.inputBox.setMaxLength(this.option.maxLength());
			this.inputBox.setValue(this.option.get());
			this.inputBox.setHint(Component.literal("Type or paste here..."));
			this.inputBox.setTextColor(0xFFFDE68A);
			this.addRenderableWidget(this.inputBox);
		}

		this.inputBox.setX(this.panelX + 14);
		this.inputBox.setY(this.inputY);
		this.inputBox.setWidth(this.panelW - 28);
		this.inputBox.setHeight(20);
		this.inputBox.setVisible(true);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fillGradient(0, 0, this.width, this.height, 0xF00A0E16, 0xF0101725);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		int accent = accent();
		graphics.fill(this.panelX + 3, this.panelY + 3, this.panelX + this.panelW + 3, this.panelY + this.panelH + 3, 0x55000000);
		graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, PANEL_BG);
		graphics.outline(this.panelX, this.panelY, this.panelW, this.panelH, withAlpha(accent, 0xAA));
		graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + 2, accent);
		graphics.text(this.font, this.option.title(), this.panelX + 14, this.panelY + 12, accent, true);

		int textY = this.panelY + 28;

		for (FormattedCharSequence line : this.descriptionLines) {
			graphics.text(this.font, line, this.panelX + 14, textY, MUTED);
			textY += 10;
		}

		graphics.text(this.font, "Stored locally in config/undefinedsb.json", this.panelX + 14, this.inputY + 25, 0xFF64748B, false);

		int saveX = this.panelX + this.panelW - 14 - 72;
		int cancelX = saveX - 6 - 72;
		boolean saveHover = inside(mouseX, mouseY, saveX, this.buttonY, 72, 18);
		boolean cancelHover = inside(mouseX, mouseY, cancelX, this.buttonY, 72, 18);
		graphics.fill(cancelX, this.buttonY, cancelX + 72, this.buttonY + 18, cancelHover ? withAlpha(accent, 0x55) : CONTROL_BG);
		graphics.outline(cancelX, this.buttonY, 72, 18, withAlpha(accent, 0x99));
		graphics.centeredText(this.font, "Cancel", cancelX + 36, this.buttonY + 5, cancelHover ? TEXT : MUTED);
		graphics.fill(saveX, this.buttonY, saveX + 72, this.buttonY + 18, saveHover ? accent : withAlpha(accent, 0x44));
		graphics.outline(saveX, this.buttonY, 72, 18, accent);
		graphics.centeredText(this.font, "Save", saveX + 36, this.buttonY + 5, saveHover ? 0xFF0B1220 : TEXT);

		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private void save() {
		this.option.set(this.inputBox.getValue());
		this.close();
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
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			double mouseX = event.x();
			double mouseY = event.y();
			int saveX = this.panelX + this.panelW - 14 - 72;
			int cancelX = saveX - 6 - 72;

			if (inside(mouseX, mouseY, saveX, this.buttonY, 72, 18)) {
				this.save();
				return true;
			}

			if (inside(mouseX, mouseY, cancelX, this.buttonY, 72, 18)) {
				this.close();
				return true;
			}
		}

		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			this.close();
			return true;
		}

		if (event.isConfirmation()) {
			this.save();
			return true;
		}

		return super.keyPressed(event);
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}
}
