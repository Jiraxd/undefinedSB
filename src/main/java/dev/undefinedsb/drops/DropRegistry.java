package dev.undefinedsb.drops;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.config.UndefinedSBConfig;

public final class DropRegistry {
	public static final DropRegistry INSTANCE = new DropRegistry();

	private static final String RESOURCE = "/assets/" + UndefinedSB.MOD_ID + "/drops.json";

	private final List<DropDefinition> drops = new ArrayList<>();
	private final Map<String, DropDefinition> byAlias = new HashMap<>();
	private final List<Runnable> changeListeners = new ArrayList<>();
	private volatile int version;

	private DropRegistry() {
	}

	public void loadBundled() {
		this.drops.clear();
		this.byAlias.clear();

		try (InputStream stream = DropRegistry.class.getResourceAsStream(RESOURCE)) {
			if (stream == null) {
				UndefinedSB.LOGGER.error("Missing bundled drop table {}", RESOURCE);
				return;
			}

			String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
			JsonElement rootElement = JsonParser.parseString(json);

			if (!rootElement.isJsonObject()) {
				UndefinedSB.LOGGER.error("Invalid bundled drop table");
				return;
			}

			JsonElement dropsElement = rootElement.getAsJsonObject().get("drops");

			if (dropsElement == null || !dropsElement.isJsonArray()) {
				UndefinedSB.LOGGER.error("Bundled drop table has no drops array");
				return;
			}

			for (JsonElement element : dropsElement.getAsJsonArray()) {
				if (!element.isJsonObject()) {
					continue;
				}

				JsonObject object = element.getAsJsonObject();
				String id = string(object, "id", "");
				String name = string(object, "name", id);

				if (id.isBlank() || name.isBlank()) {
					continue;
				}

				List<String> aliases = new ArrayList<>();
				JsonElement aliasesElement = object.get("aliases");

				if (aliasesElement != null && aliasesElement.isJsonArray()) {
					for (JsonElement alias : aliasesElement.getAsJsonArray()) {
						if (alias.isJsonPrimitive()) {
							aliases.add(alias.getAsString());
						}
					}
				}

				DropDefinition drop = new DropDefinition(
						id,
						name,
						aliases,
						DropCategory.parse(string(object, "category", "")),
						DropScene.parse(string(object, "scene", "")),
						string(object, "priceKey", id),
						string(object, "icon", ""),
						number(object, "value", 0L)
				);
				this.addDrop(drop);
			}
		} catch (Exception e) {
			UndefinedSB.LOGGER.error("Failed to load bundled drop table", e);
		}

		UndefinedSB.LOGGER.info("Loaded {} bundled rare drops", this.drops.size());
	}

	private static String string(JsonObject object, String key, String fallback) {
		JsonElement element = object.get(key);
		return element != null && element.isJsonPrimitive() ? element.getAsString() : fallback;
	}

	private static long number(JsonObject object, String key, long fallback) {
		try {
			JsonElement element = object.get(key);
			return element != null && element.isJsonPrimitive() ? element.getAsLong() : fallback;
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	private void addDrop(DropDefinition drop) {
		this.drops.add(drop);
		this.indexAlias(drop.id(), drop);
		this.indexAlias(drop.name(), drop);

		for (String alias : drop.aliases()) {
			this.indexAlias(alias, drop);
		}
	}

	private void indexAlias(String alias, DropDefinition drop) {
		String normalized = normalize(alias);

		if (!normalized.isEmpty()) {
			this.byAlias.putIfAbsent(normalized, drop);
		}
	}

	public static String normalize(String text) {
		if (text == null) {
			return "";
		}

		String stripped = text.replaceAll("(?i)\u00a7[0-9a-fk-or]", "");
		return stripped.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
	}

	public DropDefinition find(String name) {
		if (name == null) {
			return null;
		}

		String normalized = normalize(name);
		DropDefinition drop = this.byAlias.get(normalized);

		if (drop != null) {
			return drop;
		}

		int paren = name.lastIndexOf(" (");

		if (paren > 0 && name.endsWith(")")) {
			drop = this.byAlias.get(normalize(name.substring(0, paren)));

			if (drop != null) {
				return drop;
			}
		}

		if (normalized.endsWith("shards")) {
			drop = this.byAlias.get(normalized.substring(0, normalized.length() - 1));

			if (drop != null) {
				return drop;
			}
		}

		return null;
	}

	public List<DropDefinition> drops() {
		return Collections.unmodifiableList(this.drops);
	}

	public List<DropDefinition> sortedByValue() {
		List<DropDefinition> sorted = new ArrayList<>(this.drops);
		sorted.sort(Comparator.comparingLong(DropDefinition::value).reversed()
				.thenComparing(DropDefinition::name, String.CASE_INSENSITIVE_ORDER));
		return sorted;
	}

	public Map<String, Long> priceKeys() {
		Map<String, Long> keys = new LinkedHashMap<>();

		for (DropDefinition drop : this.drops) {
			if (!drop.priceKey().isBlank()) {
				keys.putIfAbsent(drop.priceKey(), drop.value());
			}
		}

		return keys;
	}

	public DropTier tierOf(DropDefinition drop) {
		long value = drop.value();
		long corner = UndefinedSBConfig.RARE_DROP_TIER_CORNER.get();
		long large = UndefinedSBConfig.RARE_DROP_TIER_LARGE.get();
		long center = UndefinedSBConfig.RARE_DROP_TIER_CENTER.get();

		if (value >= center) {
			return DropTier.CENTER;
		}

		if (value >= large) {
			return DropTier.LARGE;
		}

		if (value >= corner) {
			return DropTier.CORNER;
		}

		return DropTier.NONE;
	}

	public int applyPrices(Map<String, Long> prices) {
		if (prices.isEmpty()) {
			return 0;
		}

		int changed = 0;

		for (DropDefinition drop : this.drops) {
			Long price = prices.get(drop.priceKey());

			if (price != null && price > 0 && price != drop.value()) {
				drop.setValue(price);
				changed++;
			}
		}

		if (changed > 0) {
			this.fireChanged();
		}

		return changed;
	}

	public void notifyValuesChanged() {
		this.fireChanged();
	}

	public void addChangeListener(Runnable listener) {
		this.changeListeners.add(listener);
	}

	public int version() {
		return this.version;
	}

	private void fireChanged() {
		this.version++;
		for (Runnable listener : List.copyOf(this.changeListeners)) {
			try {
				listener.run();
			} catch (RuntimeException e) {
				UndefinedSB.LOGGER.error("Drop registry listener failed", e);
			}
		}
	}
}
