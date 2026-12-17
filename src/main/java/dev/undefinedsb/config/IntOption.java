package dev.undefinedsb.config;

import java.util.Locale;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class IntOption extends ConfigOption<Integer> {
	private final int min;
	private final int max;
	private final int step;
	private final String unit;

	public IntOption(String id, String title, String description, String category, int defaultValue, int min, int max, int step, String unit) {
		super(id, title, description, category, defaultValue);
		this.min = min;
		this.max = max;
		this.step = Math.max(1, step);
		this.unit = unit;
	}

	@Override
	public Kind kind() {
		return Kind.INT;
	}

	@Override
	public JsonElement toJson(Integer value) {
		return new JsonPrimitive(value);
	}

	@Override
	public Integer fromJson(JsonElement json, Integer fallback) {
		try {
			return json.getAsInt();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	@Override
	protected Integer clamp(Integer value) {
		if (value == null) {
			return this.defaultValue();
		}

		return Math.max(this.min, Math.min(this.max, value));
	}

	public int min() {
		return this.min;
	}

	public int max() {
		return this.max;
	}

	public int step() {
		return this.step;
	}

	public String unit() {
		return this.unit;
	}

	public void adjust(int direction) {
		long next = (long) this.get() + (long) direction * this.step;
		this.set((int) Math.max(this.min, Math.min(this.max, next)));
	}

	@Override
	public String formatValue() {
		String number = String.format(Locale.US, "%,d", this.get());

		if (this.unit.isEmpty()) {
			return number;
		}

		return number + ("%".equals(this.unit) ? "" : " ") + this.unit;
	}
}
