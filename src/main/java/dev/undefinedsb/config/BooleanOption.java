package dev.undefinedsb.config;

import com.google.gson.JsonElement;

public final class BooleanOption extends ConfigOption<Boolean> {
	public BooleanOption(String id, String title, String description, String category, boolean defaultValue) {
		super(id, title, description, category, defaultValue);
	}

	@Override
	public Kind kind() {
		return Kind.BOOLEAN;
	}

	@Override
	public JsonElement toJson(Boolean value) {
		return new com.google.gson.JsonPrimitive(value);
	}

	@Override
	public Boolean fromJson(JsonElement json, Boolean fallback) {
		try {
			return json.getAsBoolean();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	@Override
	protected Boolean clamp(Boolean value) {
		return value != null ? value : false;
	}

	@Override
	public String formatValue() {
		return this.get() ? "ON" : "OFF";
	}
}
