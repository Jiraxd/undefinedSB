package dev.undefinedsb.client.notes;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

import com.mojang.blaze3d.platform.InputConstants;

import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.notes.NotesManager;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

public final class NotesOverlay {
	private static final int MARGIN = 8;
	private static final int HEADER_HEIGHT = 16;
	private static final int MIN_WIDTH = 100;
	private static final int MIN_HEIGHT = 70;
	private static final int MAX_NOTE_LENGTH = 300;
	private static final int LINE_HEIGHT = 10;
	private static final int TEXT_PADDING = 5;

	private static final int PANEL_BG = 0xE60E1117;
	private static final int HEADER_BG = 0xFF141D29;
	private static final int BORDER = 0xFF2A3B52;
	private static final int TEXT = 0xFFE5E7EB;
	private static final int MUTED = 0xFF94A3B8;
	private static final int DANGER = 0xFFF87171;
	private static final int ROW_BG = 0x221E293B;
	private static final int ROW_HOVER = 0x55233245;

	private static final WeakHashMap<Screen, NotesOverlay> OVERLAYS = new WeakHashMap<>();

	private final List<NoteHit> noteHits = new ArrayList<>();
	private int scrollOffset;
	private int maxScroll;
	private boolean scrollToEnd;
	private boolean resizing;
	private boolean moving;
	private boolean moveMoved;
	private double moveStartScreenX;
	private double moveStartScreenY;
	private int moveStartPanelX;
	private int moveStartPanelY;

	private long editingNoteId = -1L;
	private String editingText = "";
	private String originalText = "";
	private boolean newNote;
	private int caretPos;

	private int editingTextX;
	private int editingTextTop;
	private List<Integer> editingLineStarts = new ArrayList<>();
	private List<String> editingLines = new ArrayList<>();

	private static int panelX() {
		return UndefinedSBConfig.NOTES_X.get();
	}

	private static int panelY() {
		return UndefinedSBConfig.NOTES_Y.get();
	}

	private static int accent() {
		return UndefinedSBConfig.UI_ACCENT_COLOR.get();
	}

	private static float notesScale() {
		return Math.max(0.05F, (UndefinedSBConfig.UI_GLOBAL_SCALE.get() / 100.0F) * (UndefinedSBConfig.NOTES_SCALE.get() / 100.0F));
	}

	private static double toLocalX(double screenX) {
		float scale = notesScale();
		return panelX() + (screenX - panelX()) / scale;
	}

	private static double toLocalY(double screenY) {
		float scale = notesScale();
		return panelY() + (screenY - panelY()) / scale;
	}

	private NotesOverlay() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (!(screen instanceof InventoryScreen)) {
				return;
			}

			if (OVERLAYS.containsKey(screen)) {
				return;
			}

			NotesOverlay overlay = new NotesOverlay();
			OVERLAYS.put(screen, overlay);
			ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, tickDelta) -> overlay.render(screen, graphics, mouseX, mouseY));
			ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> overlay.mouseClicked(screen, event));
			ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> overlay.mouseReleased(screen, event));
			ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> overlay.mouseDragged(screen, event));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, scrollX, scrollY) -> overlay.mouseScrolled(screen, x, y, scrollY));
			ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> overlay.keyPressed(screen, event));
			ScreenKeyboardEvents.allowCharType(screen).register((s, event) -> overlay.charTyped(screen, event));
			ScreenEvents.remove(screen).register(s -> {
				overlay.onScreenRemoved();
				OVERLAYS.remove(screen);
			});
		});
	}

	private void onScreenRemoved() {
		if (this.editingNoteId != -1L) {
			this.finishEditing(true);
		}
	}

	private int panelWidth(Screen screen) {
		float scale = notesScale();
		int maxWidth = Math.max(40, (int) ((screen.width - panelX() - MARGIN) / scale));
		int minWidth = Math.min(MIN_WIDTH, maxWidth);
		return Math.max(minWidth, Math.min(NotesManager.INSTANCE.panelWidth(), maxWidth));
	}

	private int panelHeight(Screen screen) {
		if (!NotesManager.INSTANCE.isExpanded()) {
			return HEADER_HEIGHT;
		}

		float scale = notesScale();
		int maxHeight = Math.max(HEADER_HEIGHT, (int) ((screen.height - panelY() - MARGIN) / scale));
		int minHeight = Math.min(MIN_HEIGHT, maxHeight);
		return Math.max(minHeight, Math.min(NotesManager.INSTANCE.panelHeight(), maxHeight));
	}

	private int addButtonX(Screen screen) {
		return panelX() + this.panelWidth(screen) - 16;
	}

	private int addButtonY() {
		return panelY() + 2;
	}

	private boolean inAddButton(Screen screen, double mouseX, double mouseY) {
		int x = this.addButtonX(screen);
		int y = this.addButtonY();
		return mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 12;
	}

	private boolean inResizeHandle(Screen screen, double mouseX, double mouseY) {
		int right = panelX() + this.panelWidth(screen);
		int bottom = panelY() + this.panelHeight(screen);
		return mouseX >= right - 12 && mouseX < right && mouseY >= bottom - 12 && mouseY < bottom;
	}

	private boolean inHeader(Screen screen, double mouseX, double mouseY) {
		return mouseX >= panelX() && mouseX < panelX() + this.panelWidth(screen) && mouseY >= panelY() && mouseY < panelY() + HEADER_HEIGHT;
	}

	private void render(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (!UndefinedSBConfig.NOTES_ENABLED.get()) {
			return;
		}

		NotesManager manager = NotesManager.INSTANCE;
		boolean expanded = manager.isExpanded();
		int px = panelX();
		int py = panelY();
		int pw = this.panelWidth(screen);
		int ph = this.panelHeight(screen);
		Font font = Minecraft.getInstance().font;
		float scale = notesScale();
		int localMouseX = (int) Math.round(toLocalX(mouseX));
		int localMouseY = (int) Math.round(toLocalY(mouseY));
		graphics.pose().pushMatrix();
		graphics.pose().translate(px, py);
		graphics.pose().scale(scale, scale);
		graphics.pose().translate(-px, -py);

		graphics.fill(px + 2, py + 2, px + pw + 2, py + ph + 2, 0x66000000);
		graphics.fill(px, py, px + pw, py + ph, PANEL_BG);
		graphics.outline(px, py, pw, ph, BORDER);
		graphics.fill(px, py, px + pw, py + HEADER_HEIGHT, HEADER_BG);
		graphics.fill(px, py, px + 2, py + HEADER_HEIGHT, accent());

		this.drawArrow(graphics, px + 6, py + 5, expanded);
		String title = "Notes (" + manager.notes().size() + ")";
		graphics.text(font, title, px + 15, py + 4, TEXT, false);

		int addX = this.addButtonX(screen);
		int addY = this.addButtonY();
		boolean addHover = localMouseX >= addX && localMouseX < addX + 12 && localMouseY >= addY && localMouseY < addY + 12;

		if (addHover) {
			graphics.fill(addX, addY, addX + 12, addY + 12, 0x5538BDF8);
		}

		graphics.fill(addX + 3, addY + 5, addX + 9, addY + 7, addHover ? 0xFFFFFFFF : accent());
		graphics.fill(addX + 5, addY + 3, addX + 7, addY + 9, addHover ? 0xFFFFFFFF : accent());

		if (!expanded) {
			this.noteHits.clear();
			graphics.pose().popMatrix();
			return;
		}

		this.drawResizeHandle(graphics, px, py, pw, ph, localMouseX, localMouseY);
		this.renderNotes(screen, graphics, font, px, py, pw, ph, localMouseX, localMouseY);
		graphics.pose().popMatrix();
	}

	private void drawArrow(GuiGraphicsExtractor graphics, int x, int y, boolean expanded) {
		if (expanded) {
			graphics.fill(x, y, x + 5, y + 1, accent());
			graphics.fill(x + 1, y + 1, x + 4, y + 2, accent());
			graphics.fill(x + 2, y + 2, x + 3, y + 3, accent());
		} else {
			graphics.fill(x + 1, y, x + 2, y + 5, accent());
			graphics.fill(x + 2, y + 1, x + 3, y + 4, accent());
			graphics.fill(x + 3, y + 2, x + 4, y + 3, accent());
		}
	}

	private void drawResizeHandle(GuiGraphicsExtractor graphics, int px, int py, int pw, int ph, int mouseX, int mouseY) {
		int right = px + pw;
		int bottom = py + ph;
		boolean hover = mouseX >= right - 12 && mouseX < right && mouseY >= bottom - 12 && mouseY < bottom;
		int color = this.resizing || hover ? accent() : MUTED;
		graphics.fill(right - 9, bottom - 4, right - 3, bottom - 3, color);
		graphics.fill(right - 4, bottom - 9, right - 3, bottom - 3, color);
		graphics.fill(right - 7, bottom - 7, right - 5, bottom - 5, color);
	}

	private void renderNotes(Screen screen, GuiGraphicsExtractor graphics, Font font, int px, int py, int pw, int ph, int mouseX, int mouseY) {
		NotesManager manager = NotesManager.INSTANCE;
		this.noteHits.clear();
		int bodyTop = py + HEADER_HEIGHT;
		int bodyBottom = py + ph - 1;
		int viewTop = bodyTop + 2;
		int viewBottom = bodyBottom - 1;
		int viewHeight = Math.max(1, viewBottom - viewTop);
		int textX = px + TEXT_PADDING;
		int deleteX = px + pw - 16;
		int textRight = deleteX - 2;
		int textWidth = Math.max(20, textRight - textX);

		int totalHeight = 0;
		List<List<String>> wrappedNotes = new ArrayList<>();
		List<List<Integer>> wrappedStarts = new ArrayList<>();

		for (NotesManager.Note note : manager.notes()) {
			String text = note.id() == this.editingNoteId ? this.editingText : note.text();
			List<String> lines = new ArrayList<>();
			List<Integer> starts = new ArrayList<>();
			wrapText(font, text, textWidth, lines, starts);
			wrappedNotes.add(lines);
			wrappedStarts.add(starts);
			totalHeight += Math.max(1, lines.size()) * LINE_HEIGHT + 4 + 2;
		}

		this.maxScroll = Math.max(0, totalHeight - viewHeight);

		if (this.scrollToEnd) {
			this.scrollOffset = this.maxScroll;
			this.scrollToEnd = false;
		}

		this.scrollOffset = Math.max(0, Math.min(this.scrollOffset, this.maxScroll));
		graphics.enableScissor(px + 1, bodyTop, px + pw - 1, py + ph);

		if (manager.notes().isEmpty()) {
			graphics.text(font, "No notes yet", textX, viewTop + 2, MUTED, false);
			graphics.text(font, "Click + to add one", textX, viewTop + 13, MUTED, false);
		}

		int y = viewTop - this.scrollOffset;

		for (int i = 0; i < manager.notes().size(); i++) {
			NotesManager.Note note = manager.notes().get(i);
			List<String> lines = wrappedNotes.get(i);
			List<Integer> starts = wrappedStarts.get(i);
			int rowHeight = Math.max(1, lines.size()) * LINE_HEIGHT + 4;
			boolean editing = note.id() == this.editingNoteId;
			boolean visible = y + rowHeight > viewTop && y < viewBottom;

			if (visible) {
				boolean hover = mouseX >= px + 2 && mouseX < px + pw - 3 && mouseY >= Math.max(y, viewTop) && mouseY < Math.min(y + rowHeight, viewBottom);

				if (editing) {
					graphics.fill(px + 2, y, px + pw - 3, y + rowHeight, 0xCC1B2A3A);
					graphics.outline(px + 2, y, pw - 5, rowHeight, accent());
				} else if (hover) {
					graphics.fill(px + 2, y, px + pw - 3, y + rowHeight, ROW_HOVER);
				} else {
					graphics.fill(px + 2, y, px + pw - 3, y + rowHeight, ROW_BG);
				}

				String display = editing ? this.editingText : note.text();
				int lineY = y + 2;

				if (display.isEmpty() && !editing) {
					graphics.text(font, "(empty)", textX, lineY, MUTED, false);
				} else {
					for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
						graphics.text(font, lines.get(lineIndex), textX, lineY + lineIndex * LINE_HEIGHT, editing ? 0xFFF8FAFC : TEXT, false);
					}
				}

				if (editing) {
					this.editingTextX = textX;
					this.editingTextTop = lineY;
					this.editingLineStarts = starts;
					this.editingLines = lines;
					this.drawCaret(graphics, font, textX, lineY, lines, starts);
				}

				int deleteY = y + 2;
				boolean deleteHover = mouseX >= deleteX && mouseX < deleteX + 10 && mouseY >= deleteY && mouseY < deleteY + 10;

				if (deleteHover) {
					graphics.fill(deleteX, deleteY, deleteX + 10, deleteY + 10, 0x55F87171);
				}

				graphics.centeredText(font, "x", deleteX + 5, deleteY + 1, deleteHover ? DANGER : MUTED);
				int clippedTop = Math.max(y, bodyTop);
				int clippedBottom = Math.min(y + rowHeight, py + ph);

				if (clippedBottom > clippedTop) {
					this.noteHits.add(new NoteHit(note.id(), px + 2, clippedTop, pw - 5, clippedBottom - clippedTop, deleteX, Math.max(deleteY, clippedTop), 10, Math.min(deleteY + 10, clippedBottom) - Math.max(deleteY, clippedTop)));
				}
			}

			y += rowHeight + 2;
		}

		graphics.disableScissor();

		if (this.maxScroll > 0) {
			int trackX = px + pw - 4;
			graphics.fill(trackX, viewTop, trackX + 2, viewBottom, 0x441E293B);
			int thumbHeight = Math.max(10, (int) ((long) viewHeight * viewHeight / Math.max(1, totalHeight)));
			int thumbY = viewTop + (int) ((long) this.scrollOffset * (viewHeight - thumbHeight) / this.maxScroll);
			graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, accent());
		}
	}

	private void drawCaret(GuiGraphicsExtractor graphics, Font font, int textX, int lineY, List<String> lines, List<Integer> starts) {
		if ((System.currentTimeMillis() / 500L) % 2L != 0L) {
			return;
		}

		int lineIndex = 0;

		for (int i = 0; i < starts.size(); i++) {
			int start = starts.get(i);
			int end = i + 1 < starts.size() ? starts.get(i + 1) : this.editingText.length();

			if (this.caretPos >= start && this.caretPos <= end) {
				lineIndex = i;
				break;
			}
		}

		if (lineIndex >= lines.size()) {
			lineIndex = Math.max(0, lines.size() - 1);
		}

		int lineStart = starts.isEmpty() ? 0 : starts.get(Math.min(lineIndex, starts.size() - 1));
		int column = Math.max(0, Math.min(this.caretPos - lineStart, lines.get(lineIndex).length()));
		int caretX = textX + font.width(lines.get(lineIndex).substring(0, column));
		int caretY = lineY + lineIndex * LINE_HEIGHT - 1;
		graphics.fill(caretX, caretY, caretX + 1, caretY + LINE_HEIGHT + 1, 0xFFFFFFFF);
	}

	private static void wrapText(Font font, String text, int maxWidth, List<String> lines, List<Integer> starts) {
		if (text.isEmpty()) {
			lines.add("");
			starts.add(0);
			return;
		}

		int index = 0;

		while (index < text.length()) {
			int lineStart = index;
			StringBuilder line = new StringBuilder();

			while (index < text.length()) {
				char c = text.charAt(index);
				String candidate = line.toString() + c;

				if (font.width(candidate) > maxWidth && line.length() > 0) {
					break;
				}

				line.append(c);
				index++;
			}

			lines.add(line.toString());
			starts.add(lineStart);

			if (index == lineStart) {
				index++;
			}
		}
	}

	private boolean mouseClicked(Screen screen, MouseButtonEvent event) {
		if (!UndefinedSBConfig.NOTES_ENABLED.get()) {
			return true;
		}

		double mouseX = toLocalX(event.x());
		double mouseY = toLocalY(event.y());
		int px = panelX();
		int py = panelY();
		int pw = this.panelWidth(screen);
		int ph = this.panelHeight(screen);
		boolean inside = mouseX >= px && mouseX < px + pw && mouseY >= py && mouseY < py + ph;

		if (!inside) {
			if (this.editingNoteId != -1L) {
				this.finishEditing(true);
				return false;
			}

			return true;
		}

		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}

		if (this.inAddButton(screen, mouseX, mouseY)) {
			this.addNewNote();
			return false;
		}

		if (this.inHeader(screen, mouseX, mouseY)) {
			this.moving = true;
			this.moveMoved = false;
			this.moveStartScreenX = event.x();
			this.moveStartScreenY = event.y();
			this.moveStartPanelX = panelX();
			this.moveStartPanelY = panelY();
			return false;
		}

		if (!NotesManager.INSTANCE.isExpanded()) {
			return false;
		}

		if (this.inResizeHandle(screen, mouseX, mouseY)) {
			if (this.editingNoteId != -1L) {
				this.finishEditing(true);
			}

			this.resizing = true;
			return false;
		}

		if (mouseY >= py + HEADER_HEIGHT && mouseY < py + ph) {
			for (NoteHit hit : this.noteHits) {
				if (this.contains(hit.deleteX, hit.deleteY, hit.deleteW, hit.deleteH, mouseX, mouseY)) {
					if (this.editingNoteId == hit.noteId) {
						this.clearEditing();
					}

					NotesManager.INSTANCE.removeNote(hit.noteId);
					return false;
				}
			}

			for (NoteHit hit : this.noteHits) {
				if (this.contains(hit.x, hit.y, hit.w, hit.h, mouseX, mouseY)) {
					if (this.editingNoteId == hit.noteId) {
						this.positionCaret(mouseX, mouseY);
					} else {
						if (this.editingNoteId != -1L) {
							this.finishEditing(true);
						}

						this.startEditing(hit.noteId);
					}

					return false;
				}
			}

			if (this.editingNoteId != -1L) {
				this.finishEditing(true);
			}

			return false;
		}

		return false;
	}

	private boolean contains(int x, int y, int width, int height, double mouseX, double mouseY) {
		return width > 0 && height > 0 && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private boolean mouseReleased(Screen screen, MouseButtonEvent event) {
		if (this.resizing) {
			this.resizing = false;
			NotesManager.INSTANCE.save();
			return false;
		}

		if (this.moving) {
			boolean toggleExpanded = !this.moveMoved;
			this.moving = false;
			this.moveMoved = false;

			if (this.editingNoteId != -1L) {
				this.finishEditing(true);
			}

			if (toggleExpanded) {
				NotesManager.INSTANCE.setExpanded(!NotesManager.INSTANCE.isExpanded());
			}

			return false;
		}

		return true;
	}

	private boolean mouseDragged(Screen screen, MouseButtonEvent event) {
		if (!UndefinedSBConfig.NOTES_ENABLED.get()) {
			return true;
		}

		if (this.resizing) {
			float scale = notesScale();
			double localMouseX = toLocalX(event.x());
			double localMouseY = toLocalY(event.y());
			int maxWidth = Math.max(MIN_WIDTH, (int) ((screen.width - panelX() - MARGIN) / scale));
			int maxHeight = Math.max(MIN_HEIGHT, (int) ((screen.height - panelY() - MARGIN) / scale));
			int width = Math.max(Math.min(MIN_WIDTH, maxWidth), Math.min(maxWidth, (int) Math.round(localMouseX) - panelX()));
			int height = Math.max(Math.min(MIN_HEIGHT, maxHeight), Math.min(maxHeight, (int) Math.round(localMouseY) - panelY()));
			NotesManager.INSTANCE.setPanelSize(width, height);
			return false;
		}

		if (this.moving) {
			double dx = event.x() - this.moveStartScreenX;
			double dy = event.y() - this.moveStartScreenY;

			if (!this.moveMoved && (Math.abs(dx) > 2.0 || Math.abs(dy) > 2.0)) {
				this.moveMoved = true;
			}

			if (this.moveMoved) {
				float scale = notesScale();
				int logicalHeight = NotesManager.INSTANCE.isExpanded() ? NotesManager.INSTANCE.panelHeight() : HEADER_HEIGHT;
				int drawnWidth = Math.max(1, Math.round(NotesManager.INSTANCE.panelWidth() * scale));
				int drawnHeight = Math.max(1, Math.round(logicalHeight * scale));
				int maxX = Math.max(0, screen.width - drawnWidth);
				int maxY = Math.max(0, screen.height - drawnHeight);
				int newX = Math.max(0, Math.min(maxX, (int) Math.round(this.moveStartPanelX + dx)));
				int newY = Math.max(0, Math.min(maxY, (int) Math.round(this.moveStartPanelY + dy)));
				UndefinedSBConfig.NOTES_X.set(newX);
				UndefinedSBConfig.NOTES_Y.set(newY);
			}

			return false;
		}

		return true;
	}

	private boolean mouseScrolled(Screen screen, double mouseX, double mouseY, double scrollY) {
		if (!UndefinedSBConfig.NOTES_ENABLED.get() || !NotesManager.INSTANCE.isExpanded() || scrollY == 0.0) {
			return true;
		}

		double localMouseX = toLocalX(mouseX);
		double localMouseY = toLocalY(mouseY);
		int px = panelX();
		int py = panelY();
		int pw = this.panelWidth(screen);
		int ph = this.panelHeight(screen);

		if (localMouseX < px || localMouseX >= px + pw || localMouseY < py + HEADER_HEIGHT || localMouseY >= py + ph) {
			return true;
		}

		int direction = scrollY > 0.0 ? -1 : 1;
		this.scrollOffset = Math.max(0, Math.min(this.maxScroll, this.scrollOffset + direction * 18));
		return false;
	}

	private boolean keyPressed(Screen screen, KeyEvent event) {
		if (!UndefinedSBConfig.NOTES_ENABLED.get() || this.editingNoteId == -1L) {
			return true;
		}

		if (event.isEscape()) {
			this.finishEditing(false);
			return false;
		}

		if (event.isConfirmation()) {
			this.finishEditing(true);
			return false;
		}

		if (event.isLeft()) {
			this.caretPos = Math.max(0, this.caretPos - 1);
			return false;
		}

		if (event.isRight()) {
			this.caretPos = Math.min(this.editingText.length(), this.caretPos + 1);
			return false;
		}

		int key = event.input();

		if (key == InputConstants.KEY_HOME) {
			this.caretPos = 0;
		} else if (key == InputConstants.KEY_END) {
			this.caretPos = this.editingText.length();
		} else if (key == InputConstants.KEY_BACKSPACE) {
			if (this.caretPos > 0) {
				this.editingText = this.editingText.substring(0, this.caretPos - 1) + this.editingText.substring(this.caretPos);
				this.caretPos--;
			}
		} else if (key == InputConstants.KEY_DELETE) {
			if (this.caretPos < this.editingText.length()) {
				this.editingText = this.editingText.substring(0, this.caretPos) + this.editingText.substring(this.caretPos + 1);
			}
		}

		return false;
	}

	private boolean charTyped(Screen screen, CharacterEvent event) {
		if (!UndefinedSBConfig.NOTES_ENABLED.get() || this.editingNoteId == -1L) {
			return true;
		}

		int codepoint = event.codepoint();

		if (!event.isAllowedChatCharacter() || codepoint == 167 || codepoint < 32 || this.editingText.length() >= MAX_NOTE_LENGTH) {
			return false;
		}

		String character = Character.toString(codepoint);
		this.editingText = this.editingText.substring(0, this.caretPos) + character + this.editingText.substring(this.caretPos);
		this.caretPos += character.length();
		return false;
	}

	private void addNewNote() {
		NotesManager manager = NotesManager.INSTANCE;

		if (this.editingNoteId != -1L) {
			this.finishEditing(true);
		}

		if (!manager.isExpanded()) {
			manager.setExpanded(true);
		}

		NotesManager.Note note = manager.addNote("");
		this.editingNoteId = note.id();
		this.editingText = "";
		this.originalText = "";
		this.newNote = true;
		this.caretPos = 0;
		this.scrollToEnd = true;
	}

	private void startEditing(long noteId) {
		NotesManager.Note note = NotesManager.INSTANCE.note(noteId);

		if (note == null) {
			return;
		}

		this.editingNoteId = noteId;
		this.editingText = note.text();
		this.originalText = note.text();
		this.newNote = false;
		this.caretPos = this.editingText.length();
	}

	private void positionCaret(double mouseX, double mouseY) {
		if (this.editingLineStarts.isEmpty() || this.editingLines.isEmpty()) {
			return;
		}

		int lineIndex = (int) ((mouseY - this.editingTextTop) / LINE_HEIGHT);
		lineIndex = Math.max(0, Math.min(lineIndex, this.editingLineStarts.size() - 1));
		int lineStart = this.editingLineStarts.get(lineIndex);
		int lineEnd = lineIndex + 1 < this.editingLineStarts.size() ? this.editingLineStarts.get(lineIndex + 1) : this.editingText.length();
		String line = this.editingLines.get(Math.min(lineIndex, this.editingLines.size() - 1));
		Font font = Minecraft.getInstance().font;
		int column = 0;
		int targetX = (int) Math.round(mouseX) - this.editingTextX;

		while (column < line.length() && font.width(line.substring(0, column + 1)) <= targetX) {
			column++;
		}

		this.caretPos = Math.max(lineStart, Math.min(lineEnd, lineStart + column));
	}

	private void finishEditing(boolean commit) {
		if (this.editingNoteId == -1L) {
			return;
		}

		NotesManager manager = NotesManager.INSTANCE;
		long id = this.editingNoteId;
		String text = this.editingText;
		boolean wasNew = this.newNote;
		String original = this.originalText;

		if (commit) {
			if (text.isBlank()) {
				manager.removeNote(id);
			} else {
				manager.setNoteText(id, text);
			}
		} else if (wasNew) {
			manager.removeNote(id);
		} else {
			manager.setNoteText(id, original);
		}

		this.clearEditing();
	}

	private void clearEditing() {
		this.editingNoteId = -1L;
		this.editingText = "";
		this.originalText = "";
		this.newNote = false;
		this.caretPos = 0;
		this.editingLineStarts = new ArrayList<>();
		this.editingLines = new ArrayList<>();
	}

	private record NoteHit(long noteId, int x, int y, int w, int h, int deleteX, int deleteY, int deleteW, int deleteH) {
	}
}
