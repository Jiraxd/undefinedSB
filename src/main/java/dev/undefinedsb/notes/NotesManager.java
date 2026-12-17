package dev.undefinedsb.notes;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.undefinedsb.UndefinedSB;

import net.fabricmc.loader.api.FabricLoader;

public final class NotesManager {
	public static final NotesManager INSTANCE = new NotesManager();

	private static final String FILE_NAME = UndefinedSB.MOD_ID + "-notes.json";
	private static final int DEFAULT_WIDTH = 160;
	private static final int DEFAULT_HEIGHT = 128;

	private final List<Note> notes = new ArrayList<>();
	private boolean expanded = true;
	private int panelWidth = DEFAULT_WIDTH;
	private int panelHeight = DEFAULT_HEIGHT;
	private long nextId = 1L;
	private boolean loaded;

	private NotesManager() {
	}

	public void load() {
		this.notes.clear();
		this.expanded = true;
		this.panelWidth = DEFAULT_WIDTH;
		this.panelHeight = DEFAULT_HEIGHT;
		this.nextId = 1L;

		Path file = this.file();

		if (Files.isRegularFile(file)) {
			try {
				JsonElement rootElement = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));

				if (rootElement.isJsonObject()) {
					JsonObject root = rootElement.getAsJsonObject();

					if (root.has("expanded")) {
						this.expanded = root.get("expanded").getAsBoolean();
					}

					if (root.has("width")) {
						this.panelWidth = clampSize(root.get("width").getAsInt(), 90, 600);
					}

					if (root.has("height")) {
						this.panelHeight = clampSize(root.get("height").getAsInt(), 70, 600);
					}

					JsonElement notesElement = root.get("notes");

					if (notesElement != null && notesElement.isJsonArray()) {
						for (JsonElement element : notesElement.getAsJsonArray()) {
							if (!element.isJsonObject()) {
								continue;
							}

							JsonObject object = element.getAsJsonObject();
							long id = object.has("id") ? object.get("id").getAsLong() : this.nextId;
							String text = object.has("text") ? object.get("text").getAsString() : "";
							this.notes.add(new Note(id, text));
							this.nextId = Math.max(this.nextId, id + 1L);
						}
					}
				}
			} catch (Exception e) {
				UndefinedSB.LOGGER.warn("Failed to read notes file, starting with empty notes", e);
				this.notes.clear();
			}
		}

		this.loaded = true;
	}

	private static int clampSize(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	public List<Note> notes() {
		return Collections.unmodifiableList(this.notes);
	}

	public Note note(long id) {
		for (Note note : this.notes) {
			if (note.id == id) {
				return note;
			}
		}

		return null;
	}

	public Note addNote(String text) {
		Note note = new Note(this.nextId++, text == null ? "" : text);
		this.notes.add(note);
		this.save();
		return note;
	}

	public void removeNote(long id) {
		if (this.notes.removeIf(note -> note.id == id)) {
			this.save();
		}
	}

	public void setNoteText(long id, String text) {
		Note note = this.note(id);

		if (note != null) {
			String value = text == null ? "" : text;

			if (!note.text.equals(value)) {
				note.text = value;
				this.save();
			}
		}
	}

	public boolean isExpanded() {
		return this.expanded;
	}

	public void setExpanded(boolean expanded) {
		if (this.expanded != expanded) {
			this.expanded = expanded;
			this.save();
		}
	}

	public int panelWidth() {
		return this.panelWidth;
	}

	public int panelHeight() {
		return this.panelHeight;
	}

	public void setPanelSize(int width, int height) {
		this.panelWidth = clampSize(width, 90, 600);
		this.panelHeight = clampSize(height, 70, 600);
	}

	public void save() {
		if (!this.loaded) {
			return;
		}

		try {
			Path file = this.file();

			if (file.getParent() != null) {
				Files.createDirectories(file.getParent());
			}

			JsonObject root = new JsonObject();
			root.addProperty("expanded", this.expanded);
			root.addProperty("width", this.panelWidth);
			root.addProperty("height", this.panelHeight);
			JsonArray notesArray = new JsonArray();

			for (Note note : this.notes) {
				JsonObject object = new JsonObject();
				object.addProperty("id", note.id);
				object.addProperty("text", note.text);
				notesArray.add(object);
			}

			root.add("notes", notesArray);
			Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root), StandardCharsets.UTF_8);
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Failed to save notes", e);
		}
	}

	private Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	public static final class Note {
		private final long id;
		private String text;

		private Note(long id, String text) {
			this.id = id;
			this.text = text;
		}

		public long id() {
			return this.id;
		}

		public String text() {
			return this.text;
		}
	}
}
