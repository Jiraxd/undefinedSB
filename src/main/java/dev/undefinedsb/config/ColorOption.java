package dev.undefinedsb.config;

import java.util.Locale;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class ColorOption extends ConfigOption<Integer> {
	private static final int[] PRESETS = {
			0xFF38BDF8,
			0xFFA855F7,
			0xFFE879F9,
			0xFF22D3EE,
			0xFF34D399,
			0xFFFBBF24,
			0xFFF97316,
			0xFFF87171,
			0xFFF472B6,
			0xFF818CF8,
			0xFFFFFFFF
	};

	public ColorOption(String id, String title, String description, String category, int defaultValue) {
		super(id, title, description, category, defaultValue);
	}

	@Override
	public Kind kind() {
		return Kind.COLOR;
	}

	@Override
	public JsonElement toJson(Integer value) {
		return new JsonPrimitive(formatHex(value));
	}

	@Override
	public Integer fromJson(JsonElement json, Integer fallback) {
		try {
			if (json.isJsonPrimitive()) {
				if (json.getAsJsonPrimitive().isString()) {
					return parseHex(json.getAsString(), fallback);
				}

				if (json.getAsJsonPrimitive().isNumber()) {
					return clamp(json.getAsInt());
				}
			}
		} catch (RuntimeException ignored) {
		}

		return fallback;
	}

	@Override
	protected Integer clamp(Integer value) {
		if (value == null) {
			return this.defaultValue();
		}

		return 0xFF000000 | (value & 0xFFFFFF);
	}

	public void adjust(int direction) {
		int current = this.get();
		int index = -1;

		for (int i = 0; i < PRESETS.length; i++) {
			if (PRESETS[i] == current) {
				index = i;
				break;
			}
		}

		int next = index >= 0
				? Math.floorMod(index + direction, PRESETS.length)
				: (direction >= 0 ? 0 : PRESETS.length - 1);
		this.set(PRESETS[next]);
	}

	@Override
	public String formatValue() {
		return formatHex(this.get());
	}

	public static int[] presets() {
		return PRESETS.clone();
	}

	public static String formatHex(int color) {
		return String.format(Locale.US, "#%06X", color & 0xFFFFFF);
	}

	private static int parseHex(String raw, int fallback) {
		String value = raw.trim();

		if (value.startsWith("#")) {
			value = value.substring(1);
		} else if (value.startsWith("0x") || value.startsWith("0X")) {
			value = value.substring(2);
		}

		if (value.length() == 8) {
			value = value.substring(2);
		}

		try {
			return 0xFF000000 | ((int) Long.parseLong(value, 16) & 0xFFFFFF);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
