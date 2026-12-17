package dev.undefinedsb.drops;

import java.util.List;

public final class DropDefinition {
	private final String id;
	private final String name;
	private final List<String> aliases;
	private final DropCategory category;
	private final DropScene scene;
	private final String priceKey;
	private volatile long value;

	public DropDefinition(String id, String name, List<String> aliases, DropCategory category, DropScene scene, String priceKey, long value) {
		this.id = id;
		this.name = name;
		this.aliases = List.copyOf(aliases);
		this.category = category;
		this.scene = scene;
		this.priceKey = priceKey == null ? "" : priceKey;
		this.value = Math.max(0L, value);
	}

	public String id() {
		return this.id;
	}

	public String name() {
		return this.name;
	}

	public List<String> aliases() {
		return this.aliases;
	}

	public DropCategory category() {
		return this.category;
	}

	public DropScene scene() {
		return this.scene;
	}

	public String priceKey() {
		return this.priceKey;
	}

	public long value() {
		return this.value;
	}

	public void setValue(long value) {
		this.value = Math.max(0L, value);
	}
}
