package dev.undefinedsb.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import com.google.gson.JsonElement;

public abstract class ConfigOption<T> {
	public enum Kind {
		BOOLEAN,
		INT,
		COLOR,
		STRING,
		STRING_LIST
	}

	private final String id;
	private final String title;
	private final String description;
	private final String category;
	private final T defaultValue;
	private final List<Consumer<T>> listeners = new ArrayList<>();
	private T value;

	protected ConfigOption(String id, String title, String description, String category, T defaultValue) {
		this.id = id;
		this.title = title;
		this.description = description;
		this.category = category;
		this.defaultValue = defaultValue;
		this.value = defaultValue;
	}

	public abstract Kind kind();

	public abstract JsonElement toJson(T value);

	public abstract T fromJson(JsonElement json, T fallback);

	protected abstract T clamp(T value);

	public String id() {
		return this.id;
	}

	public String title() {
		return this.title;
	}

	public String description() {
		return this.description;
	}

	public String category() {
		return this.category;
	}

	public T defaultValue() {
		return this.defaultValue;
	}

	public T get() {
		return this.value;
	}

	public boolean set(T newValue) {
		T clamped = this.clamp(newValue);

		if (Objects.equals(this.value, clamped)) {
			return false;
		}

		this.value = clamped;
		this.notifyListeners();
		return true;
	}

	public void load(T loaded) {
		this.value = this.clamp(loaded);
	}

	public void addListener(Consumer<T> listener) {
		this.listeners.add(listener);
	}

	private void notifyListeners() {
		for (Consumer<T> listener : List.copyOf(this.listeners)) {
			listener.accept(this.value);
		}
	}

	public abstract String formatValue();
}
