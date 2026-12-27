package dev.undefinedsb.client.party;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;

public final class PartyItem {
	public static final PartyItem EMPTY = new PartyItem("", "", List.of(), "", 0, -1, "", "");

	private final String itemId;
	private final String rawName;
	private final String plainName;
	private final List<String> rawLore;
	private final String skyblockId;
	private final int count;
	private final int color;
	private final String textureValue;
	private final String textureSignature;
	private final Set<String> tokens;
	private final String dedupeKey;
	private volatile ItemStack cachedStack;

	private PartyItem(String itemId, String rawName, List<String> rawLore, String skyblockId, int count, int color, String textureValue, String textureSignature) {
		this.itemId = itemId;
		this.rawName = rawName == null ? "" : rawName;
		this.rawLore = List.copyOf(rawLore == null ? List.of() : rawLore);
		this.skyblockId = skyblockId == null ? "" : skyblockId;
		this.count = Math.max(0, count);
		this.color = color;
		this.textureValue = textureValue == null ? "" : textureValue;
		this.textureSignature = textureSignature == null ? "" : textureSignature;
		this.plainName = !this.rawName.isEmpty() ? LegacyText.strip(this.rawName) : prettyName(!this.skyblockId.isEmpty() ? this.skyblockId : pathOf(itemId));
		Set<String> tokenSet = new LinkedHashSet<>();
		addToken(tokenSet, this.skyblockId);
		addToken(tokenSet, this.plainName);
		addToken(tokenSet, pathOf(itemId));
		addToken(tokenSet, itemId);
		this.tokens = Set.copyOf(tokenSet);
		this.dedupeKey = !this.skyblockId.isEmpty() ? normalize(this.skyblockId) : normalize(this.plainName + "|" + itemId);
	}

	public static PartyItem fromTag(CompoundTag tag) {
		if (tag == null || tag.isEmpty()) {
			return EMPTY;
		}

		String id = tag.getStringOr("id", "");
		int numericId = tag.getShortOr("id", (short) 0) & 0xFFFF;

		if (id.isEmpty() && numericId <= 0) {
			return EMPTY;
		}

		int count = tag.contains("Count")
				? Byte.toUnsignedInt(tag.getByteOr("Count", (byte) 1))
				: Math.max(1, tag.getIntOr("count", 1));

		if (count <= 0) {
			return EMPTY;
		}

		int damage = tag.getShortOr("Damage", (short) 0) & 0xFFFF;
		CompoundTag itemTag = tag.getCompoundOrEmpty("tag");
		CompoundTag display = itemTag.contains("display") ? itemTag.getCompoundOrEmpty("display") : tag.getCompoundOrEmpty("display");
		String rawName = display.getStringOr("Name", "");
		List<String> lore = new ArrayList<>();
		ListTag loreTag = display.getListOrEmpty("Lore");

		for (int i = 0; i < loreTag.size(); i++) {
			loreTag.getString(i).ifPresent(lore::add);
		}

		CompoundTag extra = itemTag.contains("ExtraAttributes") ? itemTag.getCompoundOrEmpty("ExtraAttributes") : tag.getCompoundOrEmpty("ExtraAttributes");
		String skyblockId = extra.getStringOr("id", "");
		int color = display.contains("color") ? display.getIntOr("color", -1) : -1;
		String textureValue = "";
		String textureSignature = "";
		CompoundTag skullOwner = itemTag.contains("SkullOwner") ? itemTag.getCompoundOrEmpty("SkullOwner") : tag.getCompoundOrEmpty("SkullOwner");

		if (!skullOwner.isEmpty()) {
			ListTag textures = skullOwner.getCompoundOrEmpty("Properties").getListOrEmpty("textures");

			if (textures.isEmpty()) {
				textures = skullOwner.getListOrEmpty("textures");
			}

			if (!textures.isEmpty()) {
				CompoundTag texture = textures.getCompoundOrEmpty(0);
				textureValue = texture.getStringOr("Value", "");
				textureSignature = texture.getStringOr("Signature", "");
			}
		}

		String itemId = id.isEmpty() ? legacyItemId(numericId, damage) : id;

		if (itemId == null || itemId.isEmpty()) {
			itemId = "minecraft:paper";
		}

		return new PartyItem(itemId, rawName, lore, skyblockId, count, color, textureValue, textureSignature);
	}

	private static String legacyItemId(int id, int damage) {
		if (id >= 298 && id <= 317) {
			String[] materials = {"leather", "chainmail", "iron", "diamond", "golden"};
			String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
			int offset = id - 298;
			return "minecraft:" + materials[offset / 4] + "_" + pieces[offset % 4];
		}

		return switch (id) {
			case 1 -> damage == 1 ? "minecraft:granite" : damage == 2 ? "minecraft:polished_granite" : damage == 3 ? "minecraft:diorite" : damage == 4 ? "minecraft:polished_diorite" : damage == 5 ? "minecraft:andesite" : damage == 6 ? "minecraft:polished_andesite" : "minecraft:stone";
			case 2 -> "minecraft:grass_block";
			case 3 -> damage == 1 ? "minecraft:coarse_dirt" : damage == 2 ? "minecraft:podzol" : "minecraft:dirt";
			case 4 -> "minecraft:cobblestone";
			case 5 -> switch (damage) {
				case 1 -> "minecraft:spruce_planks";
				case 2 -> "minecraft:birch_planks";
				case 3 -> "minecraft:jungle_planks";
				case 4 -> "minecraft:acacia_planks";
				case 5 -> "minecraft:dark_oak_planks";
				default -> "minecraft:oak_planks";
			};
			case 12 -> damage == 1 ? "minecraft:red_sand" : "minecraft:sand";
			case 13 -> "minecraft:gravel";
			case 14 -> "minecraft:gold_ore";
			case 15 -> "minecraft:iron_ore";
			case 16 -> "minecraft:coal_ore";
			case 17 -> switch (damage) {
				case 1, 5, 9 -> "minecraft:spruce_log";
				case 2, 6, 10 -> "minecraft:birch_log";
				case 3, 7, 11 -> "minecraft:jungle_log";
				case 13 -> "minecraft:spruce_wood";
				case 14 -> "minecraft:birch_wood";
				case 15 -> "minecraft:jungle_wood";
				default -> "minecraft:oak_log";
			};
			case 18 -> switch (damage) {
				case 1 -> "minecraft:spruce_leaves";
				case 2 -> "minecraft:birch_leaves";
				case 3 -> "minecraft:jungle_leaves";
				default -> "minecraft:oak_leaves";
			};
			case 19 -> damage == 1 ? "minecraft:wet_sponge" : "minecraft:sponge";
			case 20 -> "minecraft:glass";
			case 21 -> "minecraft:lapis_ore";
			case 22 -> "minecraft:lapis_block";
			case 24 -> "minecraft:sandstone";
			case 35 -> "minecraft:white_wool";
			case 41 -> "minecraft:gold_block";
			case 42 -> "minecraft:iron_block";
			case 45 -> "minecraft:bricks";
			case 46 -> "minecraft:tnt";
			case 47 -> "minecraft:bookshelf";
			case 48 -> "minecraft:mossy_cobblestone";
			case 49 -> "minecraft:obsidian";
			case 50 -> "minecraft:torch";
			case 54 -> "minecraft:chest";
			case 56 -> "minecraft:diamond_ore";
			case 57 -> "minecraft:diamond_block";
			case 58 -> "minecraft:crafting_table";
			case 61 -> "minecraft:furnace";
			case 79 -> "minecraft:ice";
			case 80 -> "minecraft:snow_block";
			case 82 -> "minecraft:clay";
			case 86 -> "minecraft:pumpkin";
			case 87 -> "minecraft:netherrack";
			case 88 -> "minecraft:soul_sand";
			case 89 -> "minecraft:glowstone";
			case 95 -> "minecraft:white_stained_glass";
			case 98 -> "minecraft:stone_bricks";
			case 103 -> "minecraft:melon";
			case 110 -> "minecraft:mycelium";
			case 121 -> "minecraft:end_stone";
			case 129 -> "minecraft:emerald_ore";
			case 133 -> "minecraft:emerald_block";
			case 137 -> "minecraft:command_block";
			case 152 -> "minecraft:redstone_block";
			case 153 -> "minecraft:quartz_block";
			case 159 -> "minecraft:white_terracotta";
			case 160 -> "minecraft:white_stained_glass_pane";
			case 166 -> "minecraft:barrier";
			case 168 -> "minecraft:prismarine";
			case 169 -> "minecraft:sea_lantern";
			case 170 -> "minecraft:hay_block";
			case 172 -> "minecraft:terracotta";
			case 173 -> "minecraft:coal_block";
			case 174 -> "minecraft:packed_ice";
			case 179 -> "minecraft:red_sandstone";
			case 198 -> "minecraft:end_rod";
			case 200 -> "minecraft:chorus_flower";
			case 201 -> "minecraft:purpur_block";
			case 206 -> "minecraft:end_stone_bricks";
			case 213 -> "minecraft:magma_block";
			case 214 -> "minecraft:nether_wart_block";
			case 215 -> "minecraft:red_nether_bricks";
			case 216 -> "minecraft:bone_block";
			case 256 -> "minecraft:iron_shovel";
			case 257 -> "minecraft:iron_pickaxe";
			case 258 -> "minecraft:iron_axe";
			case 259 -> "minecraft:flint_and_steel";
			case 260 -> "minecraft:apple";
			case 261 -> "minecraft:bow";
			case 262 -> "minecraft:arrow";
			case 263 -> damage == 1 ? "minecraft:charcoal" : "minecraft:coal";
			case 264 -> "minecraft:diamond";
			case 265 -> "minecraft:iron_ingot";
			case 266 -> "minecraft:gold_ingot";
			case 267 -> "minecraft:iron_sword";
			case 268 -> "minecraft:wooden_sword";
			case 269 -> "minecraft:wooden_shovel";
			case 270 -> "minecraft:wooden_pickaxe";
			case 271 -> "minecraft:wooden_axe";
			case 272 -> "minecraft:stone_sword";
			case 276 -> "minecraft:diamond_sword";
			case 277 -> "minecraft:diamond_shovel";
			case 278 -> "minecraft:diamond_pickaxe";
			case 279 -> "minecraft:diamond_axe";
			case 280 -> "minecraft:stick";
			case 281 -> "minecraft:bowl";
			case 282 -> "minecraft:mushroom_stew";
			case 283 -> "minecraft:golden_sword";
			case 287 -> "minecraft:string";
			case 288 -> "minecraft:feather";
			case 289 -> "minecraft:gunpowder";
			case 297 -> "minecraft:bread";
			case 318 -> "minecraft:flint";
			case 319 -> "minecraft:porkchop";
			case 320 -> "minecraft:cooked_porkchop";
			case 322 -> damage == 1 ? "minecraft:enchanted_golden_apple" : "minecraft:golden_apple";
			case 325 -> "minecraft:bucket";
			case 326 -> "minecraft:water_bucket";
			case 327 -> "minecraft:lava_bucket";
			case 329 -> "minecraft:saddle";
			case 331 -> "minecraft:redstone";
			case 332 -> "minecraft:snowball";
			case 334 -> "minecraft:leather";
			case 336 -> "minecraft:brick";
			case 337 -> "minecraft:clay_ball";
			case 338 -> "minecraft:sugar_cane";
			case 339 -> "minecraft:paper";
			case 340 -> "minecraft:book";
			case 341 -> "minecraft:slime_ball";
			case 344 -> "minecraft:egg";
			case 345 -> "minecraft:compass";
			case 346 -> "minecraft:fishing_rod";
			case 347 -> "minecraft:clock";
			case 348 -> "minecraft:glowstone_dust";
			case 351 -> "minecraft:ink_sac";
			case 352 -> "minecraft:bone";
			case 353 -> "minecraft:sugar";
			case 354 -> "minecraft:cake";
			case 357 -> "minecraft:cookie";
			case 359 -> "minecraft:shears";
			case 360 -> "minecraft:melon_slice";
			case 363 -> "minecraft:beef";
			case 364 -> "minecraft:cooked_beef";
			case 365 -> "minecraft:chicken";
			case 366 -> "minecraft:cooked_chicken";
			case 367 -> "minecraft:rotten_flesh";
			case 368 -> "minecraft:ender_pearl";
			case 369 -> "minecraft:blaze_rod";
			case 370 -> "minecraft:ghast_tear";
			case 371 -> "minecraft:gold_nugget";
			case 372 -> "minecraft:glass_bottle";
			case 373 -> "minecraft:potion";
			case 375 -> "minecraft:spider_eye";
			case 376 -> "minecraft:fermented_spider_eye";
			case 377 -> "minecraft:blaze_powder";
			case 378 -> "minecraft:magma_cream";
			case 381 -> "minecraft:ender_eye";
			case 382 -> "minecraft:glistering_melon_slice";
			case 384 -> "minecraft:experience_bottle";
			case 385 -> "minecraft:fire_charge";
			case 386 -> "minecraft:writable_book";
			case 387 -> "minecraft:written_book";
			case 388 -> "minecraft:emerald";
			case 391 -> "minecraft:carrot";
			case 392 -> "minecraft:potato";
			case 393 -> "minecraft:baked_potato";
			case 394 -> "minecraft:poisonous_potato";
			case 396 -> "minecraft:golden_carrot";
			case 397 -> switch (damage) {
				case 0 -> "minecraft:skeleton_skull";
				case 1 -> "minecraft:wither_skeleton_skull";
				case 2 -> "minecraft:zombie_head";
				case 4 -> "minecraft:creeper_head";
				case 5 -> "minecraft:dragon_head";
				default -> "minecraft:player_head";
			};
			case 398 -> "minecraft:carrot_on_a_stick";
			case 399 -> "minecraft:nether_star";
			case 400 -> "minecraft:pumpkin_pie";
			case 401 -> "minecraft:firework_rocket";
			case 402 -> "minecraft:firework_star";
			case 403 -> "minecraft:enchanted_book";
			case 404 -> "minecraft:comparator";
			case 405 -> "minecraft:nether_brick";
			case 406 -> "minecraft:quartz";
			case 409 -> "minecraft:prismarine_shard";
			case 410 -> "minecraft:prismarine_crystals";
			case 411 -> "minecraft:rabbit";
			case 412 -> "minecraft:cooked_rabbit";
			case 414 -> "minecraft:rabbit_foot";
			case 415 -> "minecraft:rabbit_hide";
			case 416 -> "minecraft:armor_stand";
			case 417 -> "minecraft:iron_horse_armor";
			case 418 -> "minecraft:golden_horse_armor";
			case 419 -> "minecraft:diamond_horse_armor";
			case 420 -> "minecraft:lead";
			case 421 -> "minecraft:name_tag";
			case 423 -> "minecraft:mutton";
			case 424 -> "minecraft:cooked_mutton";
			case 425 -> "minecraft:white_banner";
			case 426 -> "minecraft:end_crystal";
			default -> "minecraft:paper";
		};
	}

	public boolean isEmpty() {
		return this.itemId.isEmpty();
	}

	public String itemId() {
		return this.itemId;
	}

	public String rawName() {
		return this.rawName;
	}

	public String plainName() {
		return this.plainName;
	}

	public String displayName() {
		return this.plainName;
	}

	public List<String> rawLore() {
		return this.rawLore;
	}

	public String skyblockId() {
		return this.skyblockId;
	}

	public int count() {
		return this.count;
	}

	public Set<String> tokens() {
		return this.tokens;
	}

	public String dedupeKey() {
		return this.dedupeKey;
	}

	public boolean matches(String query) {
		String normalized = normalize(query);

		if (normalized.isEmpty()) {
			return false;
		}

		for (String token : this.tokens) {
			if (token.equals(normalized) || (normalized.length() >= 3 && token.contains(normalized))) {
				return true;
			}
		}

		return false;
	}

	public List<Component> tooltipLines() {
		List<Component> lines = new ArrayList<>();
		lines.add(LegacyText.parse(this.rawName.isEmpty() ? this.plainName : this.rawName));

		for (String line : this.rawLore) {
			lines.add(LegacyText.parse(line));
		}

		return lines;
	}

	public ItemStack stack() {
		ItemStack cached = this.cachedStack;

		if (cached != null) {
			return cached;
		}

		ItemStack built = this.buildStack();
		this.cachedStack = built;
		return built;
	}

	private ItemStack buildStack() {
		if (this.isEmpty()) {
			return ItemStack.EMPTY;
		}

		Identifier location = Identifier.tryParse(this.itemId);
		Item item = location == null ? null : BuiltInRegistries.ITEM.getOptional(location).orElse(null);

		if (item == null) {
			item = Items.PAPER;
		}

		ItemStack stack = new ItemStack(item, Math.max(1, Math.min(64, this.count)));
		stack.set(DataComponents.CUSTOM_NAME, LegacyText.parse(this.rawName.isEmpty() ? this.plainName : this.rawName));

		if (!this.rawLore.isEmpty()) {
			List<Component> lore = new ArrayList<>(this.rawLore.size());

			for (String line : this.rawLore) {
				lore.add(LegacyText.parse(line));
			}

			stack.set(DataComponents.LORE, new ItemLore(lore));
		}

		if (this.color != -1) {
			stack.set(DataComponents.DYED_COLOR, new DyedItemColor(this.color & 0xFFFFFF));
		}

		if (item == Items.PLAYER_HEAD && !this.textureValue.isEmpty()) {
			GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(this.plainName.getBytes(StandardCharsets.UTF_8)), this.plainName);
			Property property = this.textureSignature.isEmpty()
					? new Property("textures", this.textureValue)
					: new Property("textures", this.textureValue, this.textureSignature);
			profile.properties().put("textures", property);
			stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
		}

		return stack;
	}

	public static String normalize(String value) {
		if (value == null || value.isEmpty()) {
			return "";
		}

		StringBuilder builder = new StringBuilder(value.length());

		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);

			if (Character.isLetterOrDigit(c)) {
				builder.append(Character.toUpperCase(c));
			}
		}

		return builder.toString();
	}

	private static void addToken(Set<String> target, String value) {
		String token = normalize(value);

		if (!token.isEmpty()) {
			target.add(token);
		}
	}

	private static String pathOf(String id) {
		if (id == null) {
			return "";
		}

		int separator = id.indexOf(':');
		return separator >= 0 ? id.substring(separator + 1) : id;
	}

	private static String prettyName(String raw) {
		if (raw == null || raw.isEmpty()) {
			return "Unknown item";
		}

		String[] parts = raw.toLowerCase(Locale.ROOT).replace('_', ' ').split(" ");
		StringBuilder builder = new StringBuilder();

		for (String part : parts) {
			if (part.isEmpty()) {
				continue;
			}

			if (!builder.isEmpty()) {
				builder.append(' ');
			}

			builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
		}

		return builder.isEmpty() ? raw : builder.toString();
	}
}
