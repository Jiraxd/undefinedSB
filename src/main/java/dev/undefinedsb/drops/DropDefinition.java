package dev.undefinedsb.drops;

import java.util.List;
import java.util.Locale;

import dev.undefinedsb.UndefinedSB;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class DropDefinition {
	private final String id;
	private final String name;
	private final List<String> aliases;
	private final DropCategory category;
	private final DropScene scene;
	private final String priceKey;
	private final String iconId;
	private volatile long value;
	private volatile ItemStack iconStack;

	public DropDefinition(String id, String name, List<String> aliases, DropCategory category, DropScene scene, String priceKey, String iconId, long value) {
		this.id = id;
		this.name = name;
		this.aliases = List.copyOf(aliases);
		this.category = category;
		this.scene = scene;
		this.priceKey = priceKey == null ? "" : priceKey;
		this.iconId = iconId == null ? "" : iconId;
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

	public String iconId() {
		return this.iconId;
	}

	public ItemStack iconStack() {
		ItemStack stack = this.iconStack;

		if (stack == null) {
			stack = this.resolveIconStack();
			this.iconStack = stack;
		}

		return stack;
	}

	private ItemStack resolveIconStack() {
		String slug = iconSlug(this.id);

		if (DropDefinition.class.getResource("/assets/undefinedsb/items/" + slug + ".json") != null) {
			ItemStack stack = new ItemStack(Items.PAPER);
			stack.set(DataComponents.ITEM_MODEL, UndefinedSB.id(slug));
			return stack;
		}

		Item item = this.resolveItem(this.iconId);

		if (item == null || item == Items.AIR) {
			item = this.resolveItem(this.fallbackIconId());
		}

		return item == null ? ItemStack.EMPTY : new ItemStack(item);
	}

	public static String iconSlug(String id) {
		if (id == null) {
			return "";
		}

		String slug = id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");

		while (slug.startsWith("_")) {
			slug = slug.substring(1);
		}

		while (slug.endsWith("_")) {
			slug = slug.substring(0, slug.length() - 1);
		}

		return slug;
	}

	private static Item resolveItem(String rawId) {
		if (rawId == null || rawId.isBlank()) {
			return null;
		}

		Identifier id = Identifier.tryParse(rawId);

		if (id == null) {
			return null;
		}

		Item item = BuiltInRegistries.ITEM.getValue(id);
		return item == null || item == Items.AIR ? null : item;
	}

	private String fallbackIconId() {
		return switch (this.category) {
			case FISHING -> "minecraft:cod";
			case MINING -> "minecraft:diamond_pickaxe";
			case FARMING -> "minecraft:wheat";
			case SLAYER -> "minecraft:netherite_sword";
			case DUNGEON -> "minecraft:chest";
			case KUUDRA -> "minecraft:prismarine_shard";
			case RIFT -> "minecraft:ender_pearl";
			case EXPERIMENT -> "minecraft:enchanted_book";
			case FORAGING -> "minecraft:oak_log";
			case EVENT -> "minecraft:nether_star";
			case OTHER -> "minecraft:chest";
		};
	}
}
