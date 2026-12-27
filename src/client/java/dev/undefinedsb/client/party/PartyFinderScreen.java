package dev.undefinedsb.client.party;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.platform.InputConstants;

import dev.undefinedsb.client.config.StringListOptionScreen;
import dev.undefinedsb.client.config.UndefinedConfigScreen;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

public final class PartyFinderScreen extends Screen {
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
	private static final String[] TAB_LABELS = {"Gear", "Inventory", "Wardrobe", "Ender"};
	private static final String[] ARMOR_LABELS = {"Helmet", "Chestplate", "Leggings", "Boots"};

	private final List<ClickZone> clickZones = new ArrayList<>();
	private String selectedName;
	private int selectedTab;
	private int memberScroll;
	private int teamFlagScroll;
	private int profileScroll;
	private int maxMemberScroll;
	private int maxTeamScroll;
	private int maxProfileScroll;
	private float skinRotationX = -5.0F;
	private float skinRotationY = 26.0F;
	private boolean draggingSkin;
	private long lastFrameNanos;
	private Model.Simple wideModel;
	private Model.Simple slimModel;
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

	private int sidebarX;
	private int sidebarY;
	private int sidebarW;
	private int sidebarH;
	private int memberListTop;
	private int memberListBottom;
	private int memberListHeight;
	private int memberRowH;
	private int teamBoxX;
	private int teamBoxY;
	private int teamBoxW;
	private int teamBoxH;
	private int profileX;
	private int profileY;
	private int profileW;
	private int profileH;
	private int detailX;
	private int detailY;
	private int detailW;
	private int detailH;
	private int stageX;
	private int stageY;
	private int stageW;
	private int stageH;
	private int detailContentTop;
	private int detailContentBottom;

	public PartyFinderScreen() {
		super(Component.literal("Party Checker"));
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
		this.ensureModels();

		if (this.apiKeyInput == null) {
			this.apiKeyInput = new EditBox(this.font, 0, 0, 200, 20, Component.literal("Hypixel API Key"));
			this.apiKeyInput.setMaxLength(UndefinedSBConfig.PARTY_API_KEY.maxLength());
			this.apiKeyInput.setHint(Component.literal("Paste your Hypixel API key..."));
			this.apiKeyInput.setTextColor(0xFFFDE68A);
			this.addRenderableWidget(this.apiKeyInput);
		}

		this.apiKeyInput.setVisible(this.apiKeyEditorOpen);
		PartyManager.INSTANCE.requestRosterSync();
		PartyProfileService.INSTANCE.refreshAll(false);
	}

	private void ensureModels() {
		if (this.wideModel == null || this.slimModel == null) {
			this.wideModel = new Model.Simple(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
			this.slimModel = new Model.Simple(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
		}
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
		graphics.fillGradient(0, 0, this.width, this.height, 0xFF060A11, 0xFF0E1727);
		graphics.fillGradient(0, 0, this.width, 96, withAlpha(accent(), 0x24), 0x00000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		this.clickZones.clear();
		long now = System.nanoTime();

		if (this.lastFrameNanos != 0L && !this.draggingSkin) {
			float delta = (float) Math.min(0.1D, (now - this.lastFrameNanos) / 1_000_000_000.0D);
			this.skinRotationY += delta * 12.0F;

			if (this.skinRotationY > 360.0F) {
				this.skinRotationY -= 360.0F;
			}
		}

		this.lastFrameNanos = now;
		int accent = accent();
		int gap = this.width < 600 ? 5 : 8;
		int headerX = 0;
		int headerY = 0;
		int headerW = this.width;
		int headerH = 36;
		int bodyTop = headerH + gap;
		int bodyBottom = this.height;
		int bodyH = Math.max(40, bodyBottom - bodyTop);

		this.sidebarX = 0;
		this.sidebarY = bodyTop;
		this.sidebarW = clamp((int) (this.width * 0.23F), 112, 200);
		this.sidebarH = bodyH;

		int profileWidth = clamp((int) ((this.width - (this.sidebarX + this.sidebarW + gap)) * 0.40F), 100, 230);
		this.profileX = this.sidebarX + this.sidebarW + gap;
		this.profileY = bodyTop;
		this.profileW = profileWidth;
		this.profileH = bodyH;

		this.detailX = this.profileX + this.profileW + gap;
		this.detailY = bodyTop;
		this.detailW = Math.max(24, this.width - this.detailX);
		this.detailH = bodyH;

		List<PartyMember> members = PartyManager.INSTANCE.snapshot();

		if (members.isEmpty()) {
			this.selectedName = null;
		} else {
			boolean found = false;

			for (PartyMember member : members) {
				if (key(member.name()).equals(this.selectedName)) {
					found = true;
					break;
				}
			}

			if (!found) {
				this.selectedName = key(members.get(0).name());
				this.selectedTab = 0;
				this.profileScroll = 0;
				this.skinRotationX = -5.0F;
				this.skinRotationY = 26.0F;
			}
		}

		PartyAnalyzer.Analysis analysis = PartyAnalyzer.analyze(members, PartyProfileService.INSTANCE);
		this.renderHeader(graphics, mouseX, mouseY, members, analysis, headerX, headerY, headerW, headerH, accent);
		this.renderSidebar(graphics, mouseX, mouseY, members, analysis, accent);
		this.renderProfileCard(graphics, mouseX, mouseY, members, analysis, accent);
		this.renderDetails(graphics, mouseX, mouseY, members, accent);

		if (this.apiKeyEditorOpen) {
			this.clickZones.clear();
			this.renderApiKeyModal(graphics, mouseX, mouseY, accent);
		}

		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	private void renderHeader(GuiGraphicsExtractor graphics, int mouseX, int mouseY, List<PartyMember> members, PartyAnalyzer.Analysis analysis, int x, int y, int w, int h, int accent) {
		graphics.fill(x, y, x + w, y + h, PANEL_BG);
		graphics.outline(x, y, w, h, withAlpha(accent, 0x66));
		graphics.fill(x, y, x + w, y + 2, accent);

		boolean loading = PartyProfileService.INSTANCE.anyLoading();
		boolean keyConfigured = !UndefinedSBConfig.PARTY_API_KEY.get().trim().isEmpty();
		int refreshWidth = Math.max(this.font.width("Refreshing..."), this.font.width("Refresh")) + 16;
		int closeWidth = this.font.width("Close") + 16;
		int configWidth = this.font.width("Config") + 16;
		int itemsWidth = this.font.width("Items") + 16;
		String keyLabel = this.width < 560 ? "Key" : "API Key";
		int keyWidth = this.font.width(keyLabel) + 16;
		int btnGap = 4;
		int btnY = y + 9;
		int btnH = 18;
		int cursor = x + w - 10;
		cursor = this.drawHeaderButton(graphics, mouseX, mouseY, "Close", cursor - closeWidth, btnY, closeWidth, btnH, ZoneType.CLOSE, accent, false, 0) - btnGap;
		String refreshLabel = loading ? "Refreshing" + ".".repeat(1 + (int) ((System.currentTimeMillis() / 350L) % 3)) : "Refresh";
		cursor = this.drawHeaderButton(graphics, mouseX, mouseY, refreshLabel, cursor - refreshWidth, btnY, refreshWidth, btnH, ZoneType.REFRESH, accent, true, 0) - btnGap;
		cursor = this.drawHeaderButton(graphics, mouseX, mouseY, "Config", cursor - configWidth, btnY, configWidth, btnH, ZoneType.CONFIG, accent, false, 0) - btnGap;
		cursor = this.drawHeaderButton(graphics, mouseX, mouseY, "Items", cursor - itemsWidth, btnY, itemsWidth, btnH, ZoneType.RULES, accent, false, 0) - btnGap;
		cursor = this.drawHeaderButton(graphics, mouseX, mouseY, keyLabel, cursor - keyWidth, btnY, keyWidth, btnH, ZoneType.SET_API_KEY, accent, !keyConfigured, 0) - btnGap;
		int titleX = x + 12;
		int available = Math.max(20, cursor - titleX - 8);
		graphics.text(this.font, Component.literal(this.fit("Party Checker", available)).withStyle(ChatFormatting.BOLD), titleX, y + 7, accent, true);

		String location = SkyBlockTracker.INSTANCE.getLocation();
		String subtitle;

		if (members.isEmpty()) {
			subtitle = "No party tracked · run /p list or wait for Party Finder";
		} else {
			int capacity = Math.max(PartyManager.INSTANCE.maxPartySize(), members.size());
			subtitle = members.size() + "/" + capacity + " party · " + (location == null || location.isBlank() ? "SkyBlock" : location) + " · " + analysis.readyCount() + " scanned";
		}

		graphics.text(this.font, this.fit(subtitle, available), titleX, y + 20, MUTED, false);
	}

	private int drawHeaderButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, String label, int x, int y, int w, int h, ZoneType type, int accent, boolean primary, int index) {
		boolean hover = inside(mouseX, mouseY, x, y, w, h);
		int fill = primary
				? (hover ? accent : withAlpha(accent, 0x3A))
				: (hover ? withAlpha(accent, 0x58) : CONTROL_BG);
		int border = primary || hover ? accent : withAlpha(accent, 0x88);
		int textColor = primary && hover ? 0xFF0B1220 : (hover || primary ? TEXT : accent);
		graphics.fill(x, y, x + w, y + h, fill);
		graphics.outline(x, y, w, h, border);
		graphics.centeredText(this.font, label, x + w / 2, y + 5, textColor);
		this.clickZones.add(new ClickZone(type, "", index, x, y, w, h));
		return x;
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
		UndefinedSBConfig.PARTY_API_KEY.set(value);
		PartyProfileService.INSTANCE.refreshAll(true);
	}

	private void renderApiKeyModal(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int accent) {
		String description = "Enter your Hypixel API key to scan party members' gear, pets, Magical Power and inventories. Create a key at developer.hypixel.net. Stored locally in config/undefinedsb.json.";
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

	private void renderSidebar(GuiGraphicsExtractor graphics, int mouseX, int mouseY, List<PartyMember> members, PartyAnalyzer.Analysis analysis, int accent) {
		graphics.fill(this.sidebarX, this.sidebarY, this.sidebarX + this.sidebarW, this.sidebarY + this.sidebarH, PANEL_BG);
		graphics.outline(this.sidebarX, this.sidebarY, this.sidebarW, this.sidebarH, withAlpha(accent, 0x55));
		graphics.text(this.font, "PARTY", this.sidebarX + 8, this.sidebarY + 6, accent, true);
		String count = members.size() + "/" + Math.max(PartyManager.INSTANCE.maxPartySize(), members.size());
		graphics.text(this.font, count, this.sidebarX + this.sidebarW - 8 - this.font.width(count), this.sidebarY + 6, MUTED, false);

		this.teamBoxW = this.sidebarW - 10;
		this.teamBoxH = clamp((int) (this.sidebarH * 0.27F), 54, 106);
		this.teamBoxX = this.sidebarX + 5;
		this.teamBoxY = this.sidebarY + this.sidebarH - this.teamBoxH - 5;
		this.memberListTop = this.sidebarY + 18;
		this.memberListBottom = this.teamBoxY - 4;
		this.memberListHeight = Math.max(24, this.memberListBottom - this.memberListTop);
		this.memberRowH = this.sidebarH < 300 ? 27 : 34;
		int totalMemberHeight = members.size() * this.memberRowH;
		this.maxMemberScroll = Math.max(0, totalMemberHeight - this.memberListHeight);
		this.memberScroll = clamp(this.memberScroll, 0, this.maxMemberScroll);

		graphics.enableScissor(this.sidebarX + 4, this.memberListTop, this.sidebarX + this.sidebarW - 4, this.memberListBottom);

		if (members.isEmpty()) {
			graphics.centeredText(this.font, "No party tracked", this.sidebarX + this.sidebarW / 2, this.memberListTop + 12, MUTED);
			graphics.centeredText(this.font, "/p list to sync", this.sidebarX + this.sidebarW / 2, this.memberListTop + 24, DIM);
		}

		for (int i = 0; i < members.size(); i++) {
			PartyMember member = members.get(i);
			String memberKey = key(member.name());
			int rowY = this.memberListTop - this.memberScroll + i * this.memberRowH;
			int rowX = this.sidebarX + 5;
			int rowW = this.sidebarW - 10;
			int rowH = this.memberRowH - 2;

			if (rowY + rowH <= this.memberListTop || rowY >= this.memberListBottom) {
				continue;
			}

			int clippedTop = Math.max(rowY, this.memberListTop);
			int clippedBottom = Math.min(rowY + rowH, this.memberListBottom);
			boolean hover = inside(mouseX, mouseY, rowX, clippedTop, rowW, clippedBottom - clippedTop);
			boolean selected = memberKey.equals(this.selectedName);
			PartyMemberProfile profile = PartyProfileService.INSTANCE.profile(member.name());
			List<PartyAnalyzer.Finding> findings = analysis.memberFindings(member.name());
			int statusColor = memberStatusColor(profile, findings);

			if (selected) {
				graphics.fill(rowX, rowY, rowX + rowW, rowY + rowH, mix(accent, CARD_BG, 0.74F));
				graphics.fill(rowX, rowY, rowX + 2, rowY + rowH, accent);
			} else if (hover) {
				graphics.fill(rowX, rowY, rowX + rowW, rowY + rowH, CARD_HOVER);
			} else {
				graphics.fill(rowX, rowY, rowX + rowW, rowY + rowH, 0xA6131D2C);
			}

			int faceSize = clamp(rowH - 8, 14, 20);
			PlayerSkin skin = PartyProfileService.INSTANCE.skin(member.name()).get();
			this.drawFace(graphics, skin == null ? DefaultPlayerSkin.getDefaultSkin() : skin, rowX + 5, rowY + (rowH - faceSize) / 2, faceSize);
			int textX = rowX + 8 + faceSize;
			int textW = Math.max(20, rowX + rowW - textX - 10);
			int nameY = rowY + (rowH >= 30 ? 5 : 4);
			int subY = nameY + 11;
			graphics.text(this.font, this.fit(member.name(), textW), textX, nameY, selected ? TEXT : 0xFFCBD5E1, false);
			String subline = this.memberSubline(member, profile, findings);
			graphics.text(this.font, this.fit(subline, textW), textX, subY, statusColor, false);
			drawDot(graphics, rowX + rowW - 7, rowY + 6, 4, statusColor);

			if (clippedBottom > clippedTop) {
				this.clickZones.add(new ClickZone(ZoneType.MEMBER, memberKey, 0, rowX, clippedTop, rowW, clippedBottom - clippedTop));
			}
		}

		graphics.disableScissor();
		this.drawScrollbar(graphics, this.sidebarX + this.sidebarW - 4, this.memberListTop, this.memberListHeight, totalMemberHeight, this.memberScroll, this.maxMemberScroll, accent);
		this.renderTeamBox(graphics, mouseX, mouseY, members, analysis, accent);
	}

	private void renderTeamBox(GuiGraphicsExtractor graphics, int mouseX, int mouseY, List<PartyMember> members, PartyAnalyzer.Analysis analysis, int accent) {
		int x = this.teamBoxX;
		int y = this.teamBoxY;
		int w = this.teamBoxW;
		int h = this.teamBoxH;
		boolean hasRed = analysis.count(PartyAnalyzer.Severity.RED) > 0;
		graphics.fill(x, y, x + w, y + h, CARD_BG);
		graphics.outline(x, y, w, h, hasRed ? withAlpha(RED, 0x99) : withAlpha(accent, 0x66));
		graphics.text(this.font, "TEAM SYNERGY", x + 6, y + 5, MUTED, false);
		int scoreColor = analysis.readyCount() == 0 ? MUTED : (analysis.score() >= 80 ? GREEN : (analysis.score() >= 55 ? AMBER : RED));
		String scoreText = analysis.readyCount() == 0 ? "--" : String.valueOf(analysis.score());
		graphics.text(this.font, scoreText, x + w - 6 - this.font.width(scoreText), y + 5, scoreColor, true);
		int barX = x + 6;
		int barY = y + 16;
		int barW = w - 12;
		graphics.fill(barX, barY, barX + barW, barY + 3, 0x661E293B);

		if (analysis.readyCount() > 0) {
			int fill = Math.round(barW * (analysis.score() / 100.0F));
			graphics.fill(barX, barY, barX + Math.max(1, fill), barY + 3, scoreColor);
		}

		int flagsTop = y + 23;
		int flagsBottom = y + h - 4;
		int flagsHeight = Math.max(1, flagsBottom - flagsTop);
		List<PartyAnalyzer.Finding> findings = analysis.alertFindings();
		int rowH = 11;
		this.maxTeamScroll = Math.max(0, findings.size() * rowH - flagsHeight);
		this.teamFlagScroll = clamp(this.teamFlagScroll, 0, this.maxTeamScroll);
		PartyAnalyzer.Finding hoveredFinding = null;

		if (findings.isEmpty()) {
			String message = members.isEmpty() ? "Waiting for a party" : (analysis.readyCount() == 0 && analysis.loadingCount() > 0 ? "Scanning team..." : "No team red flags found");
			int color = members.isEmpty() ? DIM : (analysis.readyCount() == 0 && analysis.loadingCount() > 0 ? accent : GREEN);
			graphics.text(this.font, this.fit(message, w - 12), x + 6, flagsTop + 1, color, false);
		} else {
			graphics.enableScissor(x + 2, flagsTop, x + w - 2, flagsBottom);

			for (int i = 0; i < findings.size(); i++) {
				PartyAnalyzer.Finding finding = findings.get(i);
				int rowY = flagsTop - this.teamFlagScroll + i * rowH;

				if (rowY + rowH <= flagsTop || rowY >= flagsBottom) {
					continue;
				}

				int color = severityColor(finding.severity());
				drawDot(graphics, x + 6, rowY + 3, 3, color);
				graphics.text(this.font, this.fit(finding.title(), w - 18), x + 12, rowY + 1, color, false);

				if (mouseX >= x && mouseX < x + w && mouseY >= flagsTop && mouseY < flagsBottom) {
					int hoveredIndex = (mouseY - flagsTop + this.teamFlagScroll) / rowH;

					if (hoveredIndex >= 0 && hoveredIndex < findings.size()) {
						hoveredFinding = findings.get(hoveredIndex);
					}
				}
			}

			graphics.disableScissor();
			this.drawScrollbar(graphics, x + w - 4, flagsTop, flagsHeight, findings.size() * rowH, this.teamFlagScroll, this.maxTeamScroll, accent);
		}

		if (hoveredFinding != null && !this.apiKeyEditorOpen) {
			this.showFindingTooltip(graphics, hoveredFinding, mouseX, mouseY);
		}
	}

	private void showFindingTooltip(GuiGraphicsExtractor graphics, PartyAnalyzer.Finding finding, int mouseX, int mouseY) {
		int color = severityColor(finding.severity());
		List<Component> tooltip = new ArrayList<>();
		tooltip.add(Component.literal(finding.title()).withStyle(style -> style.withColor(color).withBold(true)));

		if (!finding.detail().isBlank()) {
			tooltip.add(Component.literal(finding.detail()).withStyle(ChatFormatting.GRAY));
		}

		graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
	}

	private void renderProfileCard(GuiGraphicsExtractor graphics, int mouseX, int mouseY, List<PartyMember> members, PartyAnalyzer.Analysis analysis, int accent) {
		int x = this.profileX;
		int y = this.profileY;
		int w = this.profileW;
		int h = this.profileH;
		graphics.fill(x, y, x + w, y + h, PANEL_BG);
		graphics.outline(x, y, w, h, withAlpha(accent, 0x55));
		PartyMember selected = this.selectedMember(members);

		if (selected == null) {
			graphics.centeredText(this.font, "No member selected", x + w / 2, y + h / 2 - 12, MUTED);
			graphics.centeredText(this.font, "Join a party to inspect it", x + w / 2, y + h / 2, DIM);
			this.stageW = 0;
			return;
		}

		PartyMemberProfile profile = PartyProfileService.INSTANCE.profile(selected.name());
		int innerX = x + 7;
		int innerW = w - 14;
		int stageHeight = Math.min(clamp((int) (h * 0.32F), 58, 146), Math.max(38, h - 118));
		this.stageX = innerX;
		this.stageY = y + 7;
		this.stageW = innerW;
		this.stageH = stageHeight;
		graphics.fillGradient(this.stageX, this.stageY, this.stageX + this.stageW, this.stageY + this.stageH, 0xFF132033, 0xFF0A111D);
		graphics.fillGradient(this.stageX + 1, this.stageY + this.stageH - 18, this.stageX + this.stageW - 1, this.stageY + this.stageH - 1, withAlpha(accent, 0), withAlpha(accent, 0x30));
		graphics.outline(this.stageX, this.stageY, this.stageW, this.stageH, withAlpha(accent, 0x66));
		PlayerSkin skin = PartyProfileService.INSTANCE.skin(selected.name()).get();

		if (skin == null) {
			skin = DefaultPlayerSkin.getDefaultSkin();
		}

		Model.Simple model = skin.model() == PlayerModelType.SLIM ? this.slimModel : this.wideModel;
		float skinScale = 0.97F * this.stageH / 2.125F;
		graphics.skin(model, skin.body().texturePath(), skinScale, this.skinRotationX, this.skinRotationY, -1.0625F, this.stageX, this.stageY, this.stageX + this.stageW, this.stageY + this.stageH);

		int cursorY = this.stageY + this.stageH + 5;
		int leaderBadgeW = selected.leader() ? this.font.width("LEADER") + 8 : 0;
		int nameMax = innerW - (selected.leader() ? leaderBadgeW + 4 : 0);
		graphics.text(this.font, Component.literal(this.fit(selected.name(), nameMax)).withStyle(ChatFormatting.BOLD), innerX, cursorY, TEXT, true);

		if (selected.leader()) {
			int badgeX = innerX + innerW - leaderBadgeW;
			graphics.fill(badgeX, cursorY - 1, badgeX + leaderBadgeW, cursorY + 9, withAlpha(accent, 0x33));
			graphics.outline(badgeX, cursorY - 1, leaderBadgeW, 10, withAlpha(accent, 0x99));
			graphics.centeredText(this.font, "LEADER", badgeX + leaderBadgeW / 2, cursorY + 1, accent);
		}

		cursorY += 11;
		String statusText;
		int statusColor;

		if (profile == null || profile.status() == PartyMemberProfile.Status.LOADING) {
			statusText = "Scanning profile" + ".".repeat(1 + (int) ((System.currentTimeMillis() / 350L) % 3));
			statusColor = accent;
		} else if (!profile.isReady()) {
			statusText = this.statusLabel(profile.status());
			statusColor = this.statusColor(profile.status());
		} else if (profile.selectedClass() == null) {
			statusText = profile.inventoryAvailable() ? "No dungeon class selected" : "Inventory API hidden";
			statusColor = profile.inventoryAvailable() ? MUTED : AMBER;
		} else {
			statusText = profile.selectedClass() + (profile.inventoryAvailable() ? " loadout" : " · inventory hidden");
			statusColor = classColor(profile.selectedClass());
		}

		graphics.text(this.font, this.fit(statusText, innerW), innerX, cursorY, statusColor, false);
		cursorY += 11;

		int tileH = h < 280 ? 22 : 26;
		int tileGap = 4;
		int tileW = (innerW - tileGap) / 2;
		int minMp = UndefinedSBConfig.PARTY_MIN_MAGICAL_POWER.get();
		boolean ready = profile != null && profile.isReady();
		String mpValue = "--";
		int mpColor = DIM;

		if (ready) {
			if (profile.magicalPower() < 0) {
				mpValue = "--";
				mpColor = MUTED;
			} else {
				mpValue = formatNumber(profile.magicalPower());
				mpColor = minMp > 0 && profile.magicalPower() < minMp ? RED : TEXT;
			}
		}

		this.drawStatTile(graphics, innerX, cursorY, tileW, tileH, "MAGICAL POWER", mpValue, mpColor);
		this.drawStatTile(graphics, innerX + tileW + tileGap, cursorY, tileW, tileH, "CLASS", ready ? (profile.selectedClass() == null ? "None" : profile.selectedClass()) : "--", ready ? classColor(profile.selectedClass()) : DIM);
		cursorY += tileH + tileGap;
		String petValue = "--";
		int petColor = DIM;

		if (ready) {
			petValue = profile.activePet() == null ? "None" : profile.activePet();
			petColor = profile.activePet() == null ? (UndefinedSBConfig.PARTY_REQUIRE_ACTIVE_PET.get() ? AMBER : MUTED) : 0xFFFDE68A;
		}

		this.drawStatTile(graphics, innerX, cursorY, innerW, Math.max(20, tileH - 2), "ACTIVE PET", petValue, petColor);
		cursorY += Math.max(20, tileH - 2) + 6;

		int flagsHeaderY = cursorY;
		graphics.text(this.font, "RED FLAGS & MISSING", innerX, flagsHeaderY, MUTED, false);
		int flagsTop = flagsHeaderY + 11;
		int flagsBottom = y + h - 6;
		int flagsHeight = Math.max(8, flagsBottom - flagsTop);
		List<PartyAnalyzer.Finding> findings = analysis.memberFindings(selected.name());
		this.maxProfileScroll = 0;
		PartyAnalyzer.Finding hoveredFinding = null;

		if (profile == null || profile.status() == PartyMemberProfile.Status.LOADING) {
			graphics.text(this.font, this.fit("Scanning gear & stats...", innerW), innerX, flagsTop + 1, accent, false);
		} else if (!profile.isReady()) {
			graphics.text(this.font, this.fit(this.statusLabel(profile.status()), innerW), innerX, flagsTop + 1, this.statusColor(profile.status()), false);
			graphics.text(this.font, this.fit(profile.message(), innerW), innerX, flagsTop + 12, DIM, false);
		} else if (findings.isEmpty()) {
			drawDot(graphics, innerX, flagsTop + 3, 4, GREEN);
			graphics.text(this.font, this.fit("No missing essentials", innerW - 8), innerX + 8, flagsTop + 1, GREEN, false);
			graphics.text(this.font, this.fit("Gear checks passed for your rules", innerW), innerX, flagsTop + 12, DIM, false);
		} else {
			int findingRowH = 14;
			this.maxProfileScroll = Math.max(0, findings.size() * findingRowH - flagsHeight);
			this.profileScroll = clamp(this.profileScroll, 0, this.maxProfileScroll);
			graphics.enableScissor(innerX, flagsTop, innerX + innerW, flagsBottom);

			for (int i = 0; i < findings.size(); i++) {
				PartyAnalyzer.Finding finding = findings.get(i);
				int rowY = flagsTop - this.profileScroll + i * findingRowH;

				if (rowY + findingRowH <= flagsTop || rowY >= flagsBottom) {
					continue;
				}

				int color = severityColor(finding.severity());
				drawDot(graphics, innerX, rowY + 3, 4, color);
				graphics.text(this.font, this.fit(finding.title(), innerW - 8), innerX + 8, rowY + 1, color, false);

				if (mouseX >= innerX && mouseX < innerX + innerW && mouseY >= flagsTop && mouseY < flagsBottom) {
					int hoveredIndex = (mouseY - flagsTop + this.profileScroll) / findingRowH;

					if (hoveredIndex >= 0 && hoveredIndex < findings.size()) {
						hoveredFinding = findings.get(hoveredIndex);
					}
				}
			}

			graphics.disableScissor();
			this.drawScrollbar(graphics, x + w - 4, flagsTop, flagsHeight, findings.size() * findingRowH, this.profileScroll, this.maxProfileScroll, accent);
		}

		if (hoveredFinding != null && !this.apiKeyEditorOpen) {
			this.showFindingTooltip(graphics, hoveredFinding, mouseX, mouseY);
		}
	}

	private void drawStatTile(GuiGraphicsExtractor graphics, int x, int y, int w, int h, String label, String value, int valueColor) {
		graphics.fill(x, y, x + w, y + h, CARD_BG);
		graphics.outline(x, y, w, h, withAlpha(0xFF3B4C66, 0x99));
		graphics.text(this.font, this.fit(label, w - 8), x + 4, y + 3, DIM, false);
		graphics.text(this.font, this.fit(value, w - 8), x + 4, y + Math.min(h - 9, 12), valueColor, false);
	}

	private void renderDetails(GuiGraphicsExtractor graphics, int mouseX, int mouseY, List<PartyMember> members, int accent) {
		int x = this.detailX;
		int y = this.detailY;
		int w = this.detailW;
		int h = this.detailH;
		graphics.fill(x, y, x + w, y + h, PANEL_BG);
		graphics.outline(x, y, w, h, withAlpha(accent, 0x55));
		PartyMember selected = this.selectedMember(members);

		if (selected == null) {
			graphics.centeredText(this.font, "Party members will appear here", x + w / 2, y + h / 2 - 8, MUTED);
			graphics.centeredText(this.font, "Use /p list or wait for a party join", x + w / 2, y + h / 2 + 4, DIM);
			return;
		}

		int tabsX = x + 6;
		int tabsY = y + 6;
		int tabsW = Math.max(40, w - 12);
		int tabGap = 4;
		int tabH = 16;
		int tabW = Math.max(18, (tabsW - tabGap * 3) / 4);

		for (int i = 0; i < TAB_LABELS.length; i++) {
			int tabX = tabsX + i * (tabW + tabGap);
			boolean selectedTab = i == this.selectedTab;
			boolean hover = inside(mouseX, mouseY, tabX, tabsY, tabW, tabH);
			int fill = selectedTab ? mix(accent, CARD_BG, 0.74F) : (hover ? CARD_HOVER : 0xFF101927);
			graphics.fill(tabX, tabsY, tabX + tabW, tabsY + tabH, fill);
			graphics.outline(tabX, tabsY, tabW, tabH, selectedTab ? accent : withAlpha(accent, 0x44));
			graphics.centeredText(this.font, this.fit(TAB_LABELS[i], tabW - 4), tabX + tabW / 2, tabsY + 4, selectedTab ? TEXT : MUTED);

			if (selectedTab) {
				graphics.fill(tabX, tabsY + tabH - 2, tabX + tabW, tabsY + tabH, accent);
			}

			this.clickZones.add(new ClickZone(ZoneType.TAB, "", i, tabX, tabsY, tabW, tabH));
		}

		int subtitleY = tabsY + tabH + 5;
		String subtitle = switch (this.selectedTab) {
			case 0 -> "Active armor, equipment & pet";
			case 1 -> "Inventory & hotbar";
			case 2 -> "Wardrobe storage & armor swap";
			default -> "Ender chest contents";
		};
		graphics.text(this.font, this.fit(subtitle, w - 12), x + 6, subtitleY, MUTED, false);
		this.detailContentTop = subtitleY + 11;
		this.detailContentBottom = y + h - 6;
		PartyMemberProfile profile = PartyProfileService.INSTANCE.profile(selected.name());

		if (profile == null || profile.status() == PartyMemberProfile.Status.LOADING) {
			this.renderLoadingState(graphics, x, w, accent);
			return;
		}

		if (!profile.isReady()) {
			this.renderProfileStatus(graphics, mouseX, mouseY, profile, x, w, accent);
			return;
		}

		if (!profile.inventoryAvailable()) {
			this.renderInventoryHiddenState(graphics, x, w);
			return;
		}

		switch (this.selectedTab) {
			case 0 -> this.renderGearTab(graphics, mouseX, mouseY, profile, accent);
			case 1 -> this.renderInventoryTab(graphics, mouseX, mouseY, profile, accent);
			case 2 -> this.renderWardrobeTab(graphics, mouseX, mouseY, profile, accent);
			default -> this.renderEnderChestTab(graphics, mouseX, mouseY, profile, accent);
		}
	}

	private void renderLoadingState(GuiGraphicsExtractor graphics, int panelX, int panelW, int accent) {
		int centerX = panelX + panelW / 2;
		int centerY = (this.detailContentTop + this.detailContentBottom) / 2;
		int dots = 1 + (int) ((System.currentTimeMillis() / 350L) % 3);
		graphics.centeredText(this.font, "Scanning profile" + ".".repeat(dots), centerX, centerY - 10, accent);
		graphics.centeredText(this.font, "Fetching gear, pet, MP and inventory", centerX, centerY + 2, MUTED);
	}

	private void renderInventoryHiddenState(GuiGraphicsExtractor graphics, int panelX, int panelW) {
		int contentW = Math.max(40, panelW - 16);
		int centerX = panelX + panelW / 2;
		int available = Math.max(30, this.detailContentBottom - this.detailContentTop);
		List<FormattedCharSequence> lines = this.font.split(Component.literal("This player has hidden their SkyBlock inventory from the API. Ask them to enable Inventory API in SkyBlock settings to inspect gear and inventories."), contentW);
		int blockHeight = 10 + 4 + Math.min(lines.size(), 5) * 10;
		int startY = this.detailContentTop + Math.max(6, (available - blockHeight) / 2);
		graphics.centeredText(this.font, "Inventory API hidden", centerX, startY, AMBER);
		int lineY = startY + 14;

		for (int i = 0; i < Math.min(lines.size(), 5); i++) {
			graphics.centeredText(this.font, lines.get(i), centerX, lineY, MUTED);
			lineY += 10;
		}
	}

	private void renderProfileStatus(GuiGraphicsExtractor graphics, int mouseX, int mouseY, PartyMemberProfile profile, int panelX, int panelW, int accent) {
		int contentX = panelX + 8;
		int contentW = Math.max(40, panelW - 16);
		int centerX = panelX + panelW / 2;
		int available = Math.max(30, this.detailContentBottom - this.detailContentTop);
		String title = this.statusLabel(profile.status());
		String body = profile.message();
		int color = this.statusColor(profile.status());
		List<FormattedCharSequence> lines = body == null || body.isBlank() ? List.of() : this.font.split(Component.literal(body), contentW);
		int bodyHeight = Math.min(lines.size(), 5) * 10;
		int blockHeight = 10 + 4 + bodyHeight + 10 + 18;
		int startY = this.detailContentTop + Math.max(6, (available - blockHeight) / 2);
		graphics.centeredText(this.font, this.fit(title, contentW), centerX, startY, color);
		int lineY = startY + 14;

		for (int i = 0; i < Math.min(lines.size(), 5); i++) {
			graphics.centeredText(this.font, lines.get(i), centerX, lineY, MUTED);
			lineY += 10;
		}

		ZoneType actionType = profile.status() == PartyMemberProfile.Status.NO_API_KEY || profile.status() == PartyMemberProfile.Status.KEY_INVALID
				? ZoneType.SET_API_KEY
				: ZoneType.REFRESH;
		String actionLabel = actionType == ZoneType.SET_API_KEY
				? (profile.status() == PartyMemberProfile.Status.KEY_INVALID ? "Update API Key" : "Set API Key")
				: "Refresh";

		int buttonW = Math.max(86, this.font.width(actionLabel) + 20);
		int buttonX = centerX - buttonW / 2;
		int buttonY = Math.min(lineY + 8, this.detailContentBottom - 20);
		this.drawActionButton(graphics, mouseX, mouseY, actionLabel, buttonX, buttonY, buttonW, 18, actionType, accent);
	}

	private void drawActionButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, String label, int x, int y, int w, int h, ZoneType type, int accent) {
		boolean hover = inside(mouseX, mouseY, x, y, w, h);
		graphics.fill(x, y, x + w, y + h, hover ? accent : withAlpha(accent, 0x44));
		graphics.outline(x, y, w, h, accent);
		graphics.centeredText(this.font, label, x + w / 2, y + 5, hover ? 0xFF0B1220 : TEXT);
		this.clickZones.add(new ClickZone(type, "", 0, x, y, w, h));
	}

	private void renderGearTab(GuiGraphicsExtractor graphics, int mouseX, int mouseY, PartyMemberProfile profile, int accent) {
		int x = this.detailX + 6;
		int w = Math.max(40, this.detailW - 12);
		int top = this.detailContentTop;
		int bottom = this.detailContentBottom;
		int availH = Math.max(30, bottom - top);
		int gap = 5;
		int armorSlot = clamp(Math.min((w - gap * 3) / 4, availH / 5), 16, 34);
		int equipSlot = clamp(Math.min((w - gap * 3) / 4, armorSlot - 6), 16, 28);
		graphics.text(this.font, "ARMOR", x, top, MUTED, false);
		int armorY = top + 11;
		int armorTotal = armorSlot * 4 + gap * 3;
		int armorStart = x + Math.max(0, (w - armorTotal) / 2);

		for (int i = 0; i < 4; i++) {
			this.drawItemSlot(graphics, mouseX, mouseY, profile.armorAt(i), armorStart + i * (armorSlot + gap), armorY, armorSlot, accent);
		}

		int namesY = armorY + armorSlot + 4;
		int cellW = Math.max(20, (w - 4) / 2);

		for (int i = 0; i < 4; i++) {
			PartyItem item = profile.armorAt(i);
			int col = i % 2;
			int row = i / 2;
			String label = ARMOR_LABELS[i] + ": " + (item.isEmpty() ? "Empty" : item.plainName());
			graphics.text(this.font, this.fit(label, cellW), x + col * (cellW + 4), namesY + row * 10, item.isEmpty() ? DIM : TEXT, false);
		}

		int cursorY = namesY + 24;
		graphics.text(this.font, "EQUIPMENT", x, cursorY, MUTED, false);
		int equipY = cursorY + 11;
		int equipTotal = equipSlot * 4 + gap * 3;
		int equipStart = x + Math.max(0, (w - equipTotal) / 2);

		for (int i = 0; i < 4; i++) {
			this.drawItemSlot(graphics, mouseX, mouseY, profile.equipmentAt(i), equipStart + i * (equipSlot + gap), equipY, equipSlot, accent);
		}

		cursorY = equipY + equipSlot + 4;
		StringBuilder equipNames = new StringBuilder();

		for (int i = 0; i < 4; i++) {
			PartyItem item = profile.equipmentAt(i);

			if (!item.isEmpty()) {
				if (!equipNames.isEmpty()) {
					equipNames.append(", ");
				}

				equipNames.append(item.plainName());
			}
		}

		graphics.text(this.font, this.fit(equipNames.isEmpty() ? "Equipment: None" : "Equipment: " + equipNames, w), x, cursorY, equipNames.isEmpty() ? DIM : MUTED, false);
		cursorY += 11;
		if (cursorY + 9 <= bottom) {
			String petText = "Pet: " + (profile.hasActivePet() ? profile.activePet() : "None");
			int petColor = profile.hasActivePet() ? 0xFFFDE68A : (UndefinedSBConfig.PARTY_REQUIRE_ACTIVE_PET.get() ? AMBER : MUTED);
			graphics.text(this.font, this.fit(petText, w), x, cursorY, petColor, false);
		}
	}

	private void renderInventoryTab(GuiGraphicsExtractor graphics, int mouseX, int mouseY, PartyMemberProfile profile, int accent) {
		int x = this.detailX + 6;
		int w = Math.max(40, this.detailW - 12);
		int top = this.detailContentTop;
		int bottom = this.detailContentBottom;
		int availH = Math.max(30, bottom - top);
		int gap = 2;
		int slot = clamp((w - 8 - gap * 8) / 9, 10, 24);
		int maxByHeight = Math.max(8, (availH - 8) / 5 - gap);
		slot = Math.min(slot, maxByHeight);
		slot = Math.max(8, slot);
		int gridW = slot * 9 + gap * 8;
		int startX = x + Math.max(0, (w - gridW) / 2);
		int gridTop = top + 2;

		for (int i = 0; i < 36; i++) {
			if (i == 27) {
				gridTop += 6;
			}

			int col = i % 9;
			int row = (i < 27 ? i / 9 : 3 + (i - 27) / 9);
			int slotX = startX + col * (slot + gap);
			int slotY = gridTop + row * (slot + gap);
			this.drawItemSlot(graphics, mouseX, mouseY, profile.inventoryAt(i), slotX, slotY, slot, accent);
		}
	}

	private void renderWardrobeTab(GuiGraphicsExtractor graphics, int mouseX, int mouseY, PartyMemberProfile profile, int accent) {
		int x = this.detailX + 6;
		int w = Math.max(40, this.detailW - 12);
		int top = this.detailContentTop;
		int bottom = this.detailContentBottom;
		String swapText = profile.hasArmorSwap() ? "Alternate armor set detected" : "No alternate armor set detected";
		graphics.text(this.font, this.fit(swapText, w), x, top, profile.hasArmorSwap() ? GREEN : AMBER, false);
		int availH = Math.max(24, bottom - top - 12);
		int gap = 1;
		int slot = clamp((w - 8 - gap * 8) / 9, 8, 22);
		int maxByHeight = Math.max(7, (availH - 2) / 4 - gap);
		slot = Math.max(7, Math.min(slot, maxByHeight));
		int gridW = slot * 9 + gap * 8;
		int startX = x + Math.max(0, (w - gridW) / 2);
		int gridTop = top + 12;

		for (int i = 0; i < 36; i++) {
			int col = i % 9;
			int row = i / 9;
			this.drawItemSlot(graphics, mouseX, mouseY, profile.wardrobeAt(i), startX + col * (slot + gap), gridTop + row * (slot + gap), slot, accent);
		}
	}

	private void renderEnderChestTab(GuiGraphicsExtractor graphics, int mouseX, int mouseY, PartyMemberProfile profile, int accent) {
		int x = this.detailX + 6;
		int w = Math.max(40, this.detailW - 12);
		int top = this.detailContentTop;
		int bottom = this.detailContentBottom;
		int availH = Math.max(24, bottom - top);
		int gap = 1;
		int slot = clamp((w - 8 - gap * 8) / 9, 8, 20);
		int maxByHeight = Math.max(7, (availH - 2) / 6 - gap);
		slot = Math.max(7, Math.min(slot, maxByHeight));
		int gridW = slot * 9 + gap * 8;
		int startX = x + Math.max(0, (w - gridW) / 2);
		int gridTop = top + 1;

		for (int i = 0; i < 54; i++) {
			int col = i % 9;
			int row = i / 9;
			this.drawItemSlot(graphics, mouseX, mouseY, profile.enderChestAt(i), startX + col * (slot + gap), gridTop + row * (slot + gap), slot, accent);
		}
	}

	private void drawItemSlot(GuiGraphicsExtractor graphics, int mouseX, int mouseY, PartyItem item, int x, int y, int size, int accent) {
		boolean hover = inside(mouseX, mouseY, x, y, size, size);
		graphics.fill(x, y, x + size, y + size, SLOT_BG);
		graphics.outline(x, y, size, size, hover ? accent : SLOT_BORDER);

		if (item == null || item.isEmpty()) {
			if (size >= 16) {
				graphics.centeredText(this.font, "-", x + size / 2, y + size / 2 - 3, withAlpha(DIM, 0x99));
			}

			return;
		}

		int iconSize = 16;
		int iconX = x + (size - iconSize) / 2;
		int iconY = y + (size - iconSize) / 2;
		graphics.fakeItem(item.stack(), iconX, iconY);

		if (hover && !this.apiKeyEditorOpen) {
			List<Component> tooltip = item.tooltipLines();

			if (!tooltip.isEmpty()) {
				graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
			}
		}
	}

	private PartyMember selectedMember(List<PartyMember> members) {
		if (this.selectedName == null) {
			return null;
		}

		for (PartyMember member : members) {
			if (key(member.name()).equals(this.selectedName)) {
				return member;
			}
		}

		return null;
	}

	private String memberSubline(PartyMember member, PartyMemberProfile profile, List<PartyAnalyzer.Finding> findings) {
		String prefix = member.leader() ? "Leader · " : "";

		if (profile == null || profile.status() == PartyMemberProfile.Status.LOADING) {
			return prefix + "Scanning...";
		}

		if (!profile.isReady()) {
			return prefix + this.statusLabel(profile.status());
		}

		String role = profile.selectedClass() == null ? "No class" : profile.selectedClass();

		if (PartyProfileService.INSTANCE.isLoading(member.name())) {
			return prefix + role + " · refreshing";
		}

		if (!findings.isEmpty()) {
			long red = findings.stream().filter(finding -> finding.severity() == PartyAnalyzer.Severity.RED).count();
			long amber = findings.stream().filter(finding -> finding.severity() == PartyAnalyzer.Severity.AMBER).count();
			int count = (int) (red + amber);
			return prefix + role + (count > 0 ? " · " + count + (count == 1 ? " flag" : " flags") : " · ready");
		}

		return prefix + role + " · ready";
	}

	private int memberStatusColor(PartyMemberProfile profile, List<PartyAnalyzer.Finding> findings) {
		if (profile == null || profile.status() == PartyMemberProfile.Status.LOADING) {
			return accent();
		}

		if (!profile.isReady()) {
			return this.statusColor(profile.status());
		}

		boolean hasRed = false;
		boolean hasAmber = false;

		for (PartyAnalyzer.Finding finding : findings) {
			if (finding.severity() == PartyAnalyzer.Severity.RED) {
				hasRed = true;
			} else if (finding.severity() == PartyAnalyzer.Severity.AMBER) {
				hasAmber = true;
			}
		}

		if (hasRed) {
			return RED;
		}

		if (hasAmber) {
			return AMBER;
		}

		return GREEN;
	}

	private String statusLabel(PartyMemberProfile.Status status) {
		return switch (status) {
			case LOADING -> "Scanning...";
			case READY -> "Scanned";
			case NO_API_KEY -> "API key needed";
			case KEY_INVALID -> "API key rejected";
			case NOT_FOUND -> "No profile found";
			case RATE_LIMITED -> "Rate limited";
			case ERROR -> "Scan failed";
		};
	}

	private int statusColor(PartyMemberProfile.Status status) {
		return switch (status) {
			case READY -> GREEN;
			case NO_API_KEY, RATE_LIMITED -> AMBER;
			case KEY_INVALID, ERROR, NOT_FOUND -> RED;
			case LOADING -> accent();
		};
	}

	private void drawFace(GuiGraphicsExtractor graphics, PlayerSkin skin, int x, int y, int size) {
		Identifier texture = skin.body().texturePath();
		float scale = size / 8.0F;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 8.0F, 8.0F, 8, 8, 64, 64);
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 40.0F, 8.0F, 8, 8, 64, 64);
		graphics.pose().popMatrix();
	}

	private static void drawDot(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
		graphics.fill(x, y, x + size, y + size, color);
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

	private static int severityColor(PartyAnalyzer.Severity severity) {
		return switch (severity) {
			case RED -> RED;
			case AMBER -> AMBER;
			case INFO -> BLUE;
			case GREEN -> GREEN;
		};
	}

	private static int classColor(String className) {
		if (className == null) {
			return MUTED;
		}

		return switch (className.toLowerCase(Locale.ROOT)) {
			case "mage" -> BLUE;
			case "archer" -> GREEN;
			case "berserker", "berserk" -> RED;
			case "healer" -> 0xFFF472B6;
			case "tank" -> AMBER;
			default -> TEXT;
		};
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
				case MEMBER -> {
					if (!zone.data().equals(this.selectedName)) {
						this.selectedName = zone.data();
						this.selectedTab = 0;
						this.profileScroll = 0;
						this.skinRotationX = -5.0F;
						this.skinRotationY = 26.0F;
					}
				}
				case TAB -> this.selectedTab = zone.index();
				case REFRESH -> {
					PartyManager.INSTANCE.requestRosterSync();
					PartyProfileService.INSTANCE.refreshAll(true);
				}
				case RULES -> {
					Minecraft.getInstance().setScreenAndShow(new StringListOptionScreen(
							UndefinedSBConfig.PARTY_CUSTOM_ITEMS,
							PartyFinderScreen::new,
							"Use 'Item' so at least one member must have it, 'Tank: Item' so members on that class must have it, or 'All: Item' so every member must have it.",
							"Matches SkyBlock item IDs and display names. Examples: Terminator, Tank: Wand of Atonement, All: Dungeon Potion."
					));
					return true;
				}
				case CONFIG -> {
					Minecraft.getInstance().setScreenAndShow(new UndefinedConfigScreen(UndefinedSBConfig.CATEGORY_PARTY));
					return true;
				}
				case SET_API_KEY -> {
					this.openApiKeyEditor();
					return true;
				}
				case CLOSE -> {
					this.onClose();
					return true;
				}
			}

			return true;
		}

		if (inside(mouseX, mouseY, this.stageX, this.stageY, this.stageW, this.stageH)) {
			this.draggingSkin = true;
		}

		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (this.apiKeyEditorOpen) {
			return true;
		}

		if (this.draggingSkin) {
			this.skinRotationY += (float) dragX * 2.5F;
			this.skinRotationX = clamp(this.skinRotationX - (float) dragY * 2.5F, -45.0F, 45.0F);
			return true;
		}

		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (this.draggingSkin) {
			this.draggingSkin = false;
			return true;
		}

		return super.mouseReleased(event);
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

		if (inside(mouseX, mouseY, this.sidebarX, this.memberListTop, this.sidebarW, this.memberListHeight)) {
			this.memberScroll = clamp(this.memberScroll - direction * this.memberRowH * 2, 0, this.maxMemberScroll);
			return true;
		}

		if (inside(mouseX, mouseY, this.teamBoxX, this.teamBoxY, this.teamBoxW, this.teamBoxH)) {
			this.teamFlagScroll = clamp(this.teamFlagScroll - direction * 22, 0, this.maxTeamScroll);
			return true;
		}

		if (inside(mouseX, mouseY, this.profileX, this.profileY, this.profileW, this.profileH)) {
			this.profileScroll = clamp(this.profileScroll - direction * 28, 0, this.maxProfileScroll);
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

	private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return width > 0 && height > 0 && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static float clamp(float value, float min, float max) {
		return Math.max(min, Math.min(max, value));
	}

	private static String key(String name) {
		return name == null ? "" : name.toLowerCase(Locale.ROOT);
	}

	private static String formatNumber(int value) {
		return String.format(Locale.US, "%,d", value);
	}

	private enum ZoneType {
		MEMBER,
		TAB,
		REFRESH,
		RULES,
		CONFIG,
		SET_API_KEY,
		CLOSE
	}

	private record ClickZone(ZoneType type, String data, int index, int x, int y, int width, int height) {
	}
}
