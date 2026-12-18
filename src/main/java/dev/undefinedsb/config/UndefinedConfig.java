package dev.undefinedsb.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.undefinedsb.UndefinedSB;

import net.fabricmc.loader.api.FabricLoader;

public final class UndefinedConfig {
	public static final UndefinedConfig INSTANCE = new UndefinedConfig();

	private static final String FILE_NAME = UndefinedSB.MOD_ID + ".json";
	private static final int SCHEMA_VERSION = 2;
	private static final int OLD_PURPLE_ACCENT = 0xFFA855F7;
	private static final int DEFAULT_BLUE_ACCENT = 0xFF38BDF8;

	private final Map<String, ConfigOption<?>> options = new LinkedHashMap<>();
	private final Map<String, Boolean> dropOverrides = new LinkedHashMap<>();
	private final List<Consumer<String>> externalListeners = new ArrayList<>();
	private boolean loaded;

	private UndefinedConfig() {
	}

	public <T extends ConfigOption<?>> T register(T option) {
		if (this.options.containsKey(option.id())) {
			throw new IllegalStateException("Duplicate config option: " + option.id());
		}

		this.options.put(option.id(), option);
		option.addListener(value -> {
			this.save();
			this.fireChanged(option.id());
		});
		return option;
	}

	public Collection<ConfigOption<?>> options() {
		return this.options.values();
	}

	public ConfigOption<?> option(String id) {
		return this.options.get(id);
	}

	public List<String> categories() {
		List<String> categories = new ArrayList<>();

		for (ConfigOption<?> option : this.options.values()) {
			if (!categories.contains(option.category())) {
				categories.add(option.category());
			}
		}

		return categories;
	}

	public List<ConfigOption<?>> optionsInCategory(String category) {
		List<ConfigOption<?>> result = new ArrayList<>();

		for (ConfigOption<?> option : this.options.values()) {
			if (option.category().equals(category)) {
				result.add(option);
			}
		}

		return result;
	}

	public Boolean dropOverride(String dropId) {
		return this.dropOverrides.get(dropId);
	}

	public boolean hasDropOverrides() {
		return !this.dropOverrides.isEmpty();
	}

	public void setDropOverride(String dropId, boolean enabled) {
		Boolean previous = this.dropOverrides.put(dropId, enabled);

		if (previous == null || previous != enabled) {
			this.save();
			this.fireChanged("drop." + dropId);
		}
	}

	public void clearDropOverrides() {
		if (this.dropOverrides.isEmpty()) {
			return;
		}

		this.dropOverrides.clear();
		this.save();
		this.fireChanged("drops");
	}

	public void addExternalListener(Consumer<String> listener) {
		this.externalListeners.add(listener);
	}

	public void load() {
		Path file = this.file();

		for (ConfigOption<?> option : this.options.values()) {
			resetOption(option);
		}

		int loadedSchema = SCHEMA_VERSION;

		if (Files.isRegularFile(file)) {
			try {
				String json = Files.readString(file, StandardCharsets.UTF_8);
				JsonElement rootElement = JsonParser.parseString(json);

				if (rootElement.isJsonObject()) {
					JsonObject root = rootElement.getAsJsonObject();

					if (root.has("schemaVersion")) {
						try {
							loadedSchema = root.get("schemaVersion").getAsInt();
						} catch (RuntimeException ignored) {
							loadedSchema = 0;
						}
					} else {
						loadedSchema = 0;
					}

					JsonElement optionsElement = root.get("options");

					if (optionsElement != null && optionsElement.isJsonObject()) {
						JsonObject optionsObject = optionsElement.getAsJsonObject();

						for (ConfigOption<?> option : this.options.values()) {
							JsonElement value = optionsObject.get(option.id());

							if (value != null) {
								loadOption(option, value);
							}
						}
					}

					JsonElement dropsElement = root.get("dropOverrides");

					if (dropsElement != null && dropsElement.isJsonObject()) {
						for (Map.Entry<String, JsonElement> entry : dropsElement.getAsJsonObject().entrySet()) {
							try {
								this.dropOverrides.put(entry.getKey(), entry.getValue().getAsBoolean());
							} catch (RuntimeException e) {
								UndefinedSB.LOGGER.warn("Ignoring invalid drop override for {}", entry.getKey());
							}
						}
					}
				}
			} catch (Exception e) {
				UndefinedSB.LOGGER.error("Failed to read {}", file, e);
			}
		}

		if (loadedSchema < 2) {
			ConfigOption<?> accent = this.options.get("ui.accentColor");

			if (accent instanceof ColorOption color && color.get() == OLD_PURPLE_ACCENT) {
				color.load(DEFAULT_BLUE_ACCENT);
			}
		}

		this.loaded = true;
		this.save();
	}

	private static <T> void loadOption(ConfigOption<T> option, JsonElement element) {
		option.load(option.fromJson(element, option.defaultValue()));
	}

	private static <T> void resetOption(ConfigOption<T> option) {
		option.load(option.defaultValue());
	}

	private static <T> JsonElement serializeOption(ConfigOption<T> option) {
		return option.toJson(option.get());
	}

	public void save() {
		if (!this.loaded) {
			return;
		}

		JsonObject root = new JsonObject();
		root.addProperty("schemaVersion", SCHEMA_VERSION);

		JsonObject optionsObject = new JsonObject();

		for (ConfigOption<?> option : this.options.values()) {
			optionsObject.add(option.id(), serializeOption(option));
		}

		root.add("options", optionsObject);

		JsonObject dropsObject = new JsonObject();
		for (Map.Entry<String, Boolean> entry : this.dropOverrides.entrySet()) {
			dropsObject.addProperty(entry.getKey(), entry.getValue());
		}
		root.add("dropOverrides", dropsObject);

		try {
			Path file = this.file();

			if (file.getParent() != null) {
				Files.createDirectories(file.getParent());
			}

			String json = new GsonBuilder().setPrettyPrinting().create().toJson(root);
			Files.writeString(file, json, StandardCharsets.UTF_8);
		} catch (IOException e) {
			UndefinedSB.LOGGER.error("Failed to save config", e);
		}
	}

	public Path configDir() {
		return FabricLoader.getInstance().getConfigDir();
	}

	private Path file() {
		return this.configDir().resolve(FILE_NAME);
	}

	private void fireChanged(String id) {
		for (Consumer<String> listener : List.copyOf(this.externalListeners)) {
			try {
				listener.accept(id);
			} catch (RuntimeException e) {
				UndefinedSB.LOGGER.error("Config listener failed for {}", id, e);
			}
		}
	}
}
