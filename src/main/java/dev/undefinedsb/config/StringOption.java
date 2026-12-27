package dev.undefinedsb.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class StringOption extends ConfigOption<String> {
	private final int maxLength;
	private final boolean secret;

	public StringOption(String id, String title, String description, String category, String defaultValue) {
		this(id, title, description, category, defaultValue, 256, false);
	}

	public StringOption(String id, String title, String description, String category, String defaultValue, int maxLength, boolean secret) {
		super(id, title, description, category, defaultValue == null ? "" : defaultValue);
		this.maxLength = Math.max(1, maxLength);
		this.secret = secret;
	}

	@Override
	public Kind kind() {
		return Kind.STRING;
	}

	@Override
	public JsonElement toJson(String value) {
		return new JsonPrimitive(value == null ? "" : value);
	}

	@Override
	public String fromJson(JsonElement json, String fallback) {
		try {
			if (json != null && json.isJsonPrimitive()) {
				return json.getAsString();
			}
		} catch (RuntimeException ignored) {
		}

		return fallback;
	}

	@Override
	protected String clamp(String value) {
		if (value == null) {
			return this.defaultValue();
		}

		String trimmed = value.trim();
		return trimmed.length() > this.maxLength ? trimmed.substring(0, this.maxLength) : trimmed;
	}

	public int maxLength() {
		return this.maxLength;
	}

	public boolean secret() {
		return this.secret;
	}

	public String displayValue() {
		String value = this.get();

		if (value.isEmpty()) {
			return "Not set";
		}

		if (!this.secret) {
			return value;
		}

		if (value.length() <= 4) {
			return "****";
		}

		return "********" + value.substring(value.length() - 4);
	}

	@Override
	public String formatValue() {
		return this.displayValue();
	}
}
