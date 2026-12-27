package dev.undefinedsb.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class StringListOption extends ConfigOption<List<String>> {
	private static final int MAX_ITEMS = 64;
	private static final int MAX_ITEM_LENGTH = 80;

	public StringListOption(String id, String title, String description, String category, List<String> defaultValue) {
		super(id, title, description, category, sanitize(defaultValue));
	}

	@Override
	public Kind kind() {
		return Kind.STRING_LIST;
	}

	@Override
	public JsonElement toJson(List<String> value) {
		JsonArray array = new JsonArray();

		if (value != null) {
			for (String item : value) {
				array.add(item);
			}
		}

		return array;
	}

	@Override
	public List<String> fromJson(JsonElement json, List<String> fallback) {
		if (json == null || !json.isJsonArray()) {
			return fallback;
		}

		List<String> values = new ArrayList<>();

		for (JsonElement element : json.getAsJsonArray()) {
			try {
				if (element != null && element.isJsonPrimitive()) {
					values.add(element.getAsString());
				}
			} catch (RuntimeException ignored) {
			}
		}

		return sanitize(values);
	}

	@Override
	protected List<String> clamp(List<String> value) {
		return sanitize(value);
	}

	public boolean addItem(String raw) {
		String value = sanitizeEntry(raw);

		if (value.isEmpty()) {
			return false;
		}

		List<String> next = new ArrayList<>(this.get());

		if (next.stream().anyMatch(existing -> existing.equalsIgnoreCase(value))) {
			return false;
		}

		next.add(value);
		this.set(next);
		return true;
	}

	public void removeAt(int index) {
		List<String> current = this.get();

		if (index < 0 || index >= current.size()) {
			return;
		}

		List<String> next = new ArrayList<>(current);
		next.remove(index);
		this.set(next);
	}

	@Override
	public String formatValue() {
		int count = this.get().size();
		return count + (count == 1 ? " item" : " items");
	}

	public static String sanitizeEntry(String raw) {
		if (raw == null) {
			return "";
		}

		String value = raw.replaceAll("\\s+", " ").trim();

		if (value.length() > MAX_ITEM_LENGTH) {
			value = value.substring(0, MAX_ITEM_LENGTH).trim();
		}

		return value;
	}

	private static List<String> sanitize(List<String> input) {
		if (input == null || input.isEmpty()) {
			return List.of();
		}

		List<String> result = new ArrayList<>();
		List<String> seen = new ArrayList<>();

		for (String raw : input) {
			String value = sanitizeEntry(raw);

			if (value.isEmpty()) {
				continue;
			}

			String key = value.toLowerCase(Locale.ROOT);

			if (seen.contains(key)) {
				continue;
			}

			seen.add(key);
			result.add(value);

			if (result.size() >= MAX_ITEMS) {
				break;
			}
		}

		return List.copyOf(result);
	}
}
