package dev.undefinedsb.client.drops;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.config.UndefinedConfig;
import dev.undefinedsb.drops.DropRegistry;

public final class SackTracker {
	public static final SackTracker INSTANCE = new SackTracker();

	private static final String FILE_NAME = UndefinedSB.MOD_ID + "-sacks.json";

	private final Map<String, SackEntry> entries = new LinkedHashMap<>();
	private boolean loaded;
	private boolean dirty;

	private SackTracker() {
	}

	public void load() {
		this.entries.clear();
		this.dirty = false;
		Path file = this.file();

		if (Files.isRegularFile(file)) {
			try {
				JsonElement rootElement = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));

				if (rootElement.isJsonObject()) {
					JsonElement itemsElement = rootElement.getAsJsonObject().get("items");

					if (itemsElement != null && itemsElement.isJsonObject()) {
						for (Map.Entry<String, JsonElement> entry : itemsElement.getAsJsonObject().entrySet()) {
							try {
								JsonObject object = entry.getValue().getAsJsonObject();
								String name = object.has("name") ? object.get("name").getAsString() : entry.getKey();
								int amount = object.has("amount") ? object.get("amount").getAsInt() : 0;
								this.entries.put(entry.getKey(), new SackEntry(name, Math.max(0, amount)));
							} catch (RuntimeException e) {
								UndefinedSB.LOGGER.warn("Ignoring invalid sack entry {}", entry.getKey());
							}
						}
					}
				}
			} catch (Exception e) {
				UndefinedSB.LOGGER.warn("Failed to read sack cache", e);
			}
		}

		this.loaded = true;
	}

	public void setAmount(String name, int amount) {
		String key = key(name);

		if (key.isEmpty()) {
			return;
		}

		int clamped = Math.max(0, amount);
		SackEntry existing = this.entries.get(key);

		if (existing == null || existing.amount != clamped) {
			this.entries.put(key, new SackEntry(name.trim(), clamped));
			this.dirty = true;
		}
	}

	public boolean applyChange(String name, int delta) {
		String key = key(name);
		SackEntry entry = this.entries.get(key);

		if (entry == null) {
			return false;
		}

		int next = Math.max(0, entry.amount + delta);

		if (next != entry.amount) {
			entry.amount = next;
			this.dirty = true;
		}

		return true;
	}

	public Integer remove(String name, int amount) {
		String key = key(name);
		SackEntry entry = this.entries.get(key);

		if (entry == null) {
			return null;
		}

		entry.amount = Math.max(0, entry.amount - Math.max(0, amount));
		this.dirty = true;
		return entry.amount;
	}

	public Integer getAmount(String name) {
		SackEntry entry = this.entries.get(key(name));
		return entry == null ? null : entry.amount;
	}

	public String displayName(String name) {
		SackEntry entry = this.entries.get(key(name));
		return entry != null && entry.name != null && !entry.name.isBlank() ? entry.name : name;
	}

	public Map<String, Integer> amountsByName() {
		Map<String, Integer> result = new LinkedHashMap<>();

		for (SackEntry entry : this.entries.values()) {
			if (entry.name != null && !entry.name.isBlank() && entry.amount > 0) {
				result.merge(entry.name, entry.amount, Integer::sum);
			}
		}

		return result;
	}

	public void save() {
		if (!this.loaded || !this.dirty) {
			return;
		}

		try {
			JsonObject root = new JsonObject();
			JsonObject items = new JsonObject();

			for (Map.Entry<String, SackEntry> entry : this.entries.entrySet()) {
				JsonObject object = new JsonObject();
				object.addProperty("name", entry.getValue().name);
				object.addProperty("amount", entry.getValue().amount);
				items.add(entry.getKey(), object);
			}

			root.add("items", items);
			Path file = this.file();

			if (file.getParent() != null) {
				Files.createDirectories(file.getParent());
			}

			Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root), StandardCharsets.UTF_8);
			this.dirty = false;
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Failed to save sack cache", e);
		}
	}

	private Path file() {
		return UndefinedConfig.INSTANCE.configDir().resolve(FILE_NAME);
	}

	private static String key(String name) {
		return name == null ? "" : DropRegistry.normalize(name);
	}

	private static final class SackEntry {
		private final String name;
		private int amount;

		private SackEntry(String name, int amount) {
			this.name = name;
			this.amount = amount;
		}
	}
}
