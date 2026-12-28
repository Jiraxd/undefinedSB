package dev.undefinedsb.client.imuseum;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.common.collect.LinkedHashMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;

import dev.undefinedsb.UndefinedSB;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

public final class IronmanMuseumCatalog {
	public static final IronmanMuseumCatalog MUSEUM = new IronmanMuseumCatalog("/assets/" + UndefinedSB.MOD_ID + "/imuseum.json", "Museum");
	public static final IronmanMuseumCatalog ACCESSORIES = new IronmanMuseumCatalog("/assets/" + UndefinedSB.MOD_ID + "/iaccessories.json", "Accessories");

	private final String resource;
	private final String label;
	private final Map<String, ItemDef> items = new HashMap<>();
	private final Map<String, String> idByName = new HashMap<>();
	private final List<ItemDef> entries = new ArrayList<>();
	private final Map<String, List<String>> groups = new HashMap<>();
	private final Map<String, List<String>> previousGroups = new HashMap<>();
	private final Map<String, List<String>> lowerTierItems = new HashMap<>();
	private volatile boolean loaded;

	private IronmanMuseumCatalog(String resource, String label) {
		this.resource = resource;
		this.label = label;
	}

	public void loadBundled() {
		if (this.loaded) {
			return;
		}

		synchronized (this) {
			if (this.loaded) {
				return;
			}

			try (InputStream stream = IronmanMuseumCatalog.class.getResourceAsStream(this.resource)) {
				if (stream == null) {
					UndefinedSB.LOGGER.error("Missing bundled Ironman {} catalog {}", this.label, this.resource);
					return;
				}

				String json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
				JsonElement rootElement = JsonParser.parseString(json);

				if (!rootElement.isJsonObject()) {
					UndefinedSB.LOGGER.error("Invalid Ironman {} catalog", this.label);
					return;
				}

				JsonObject root = rootElement.getAsJsonObject();
				JsonObject itemsObject = root.getAsJsonObject("items");

				if (itemsObject == null) {
					UndefinedSB.LOGGER.error("Ironman {} catalog has no items object", this.label);
					return;
				}

				for (Map.Entry<String, JsonElement> entry : itemsObject.entrySet()) {
					if (entry.getValue() != null && entry.getValue().isJsonObject()) {
						ItemDef def = parseItem(entry.getKey(), entry.getValue().getAsJsonObject());
						this.items.put(entry.getKey(), def);
						String normalizedName = normalizeName(def.name);

						if (!normalizedName.isEmpty()) {
							this.idByName.putIfAbsent(normalizedName, def.id);
						}
					}
				}

				JsonArray entryArray = root.getAsJsonArray("entries");

				if (entryArray == null) {
					entryArray = root.getAsJsonArray("accessories");
				}

				if (entryArray != null) {
					for (JsonElement element : entryArray) {
						if (element != null && element.isJsonPrimitive()) {
							ItemDef def = this.items.get(element.getAsString());

							if (def != null) {
								def.tracked = true;
								this.entries.add(def);
							}
						}
					}
				}

				JsonObject groupsObject = root.getAsJsonObject("groups");

				if (groupsObject != null) {
					for (Map.Entry<String, JsonElement> groupEntry : groupsObject.entrySet()) {
						if (groupEntry.getValue() == null || !groupEntry.getValue().isJsonArray()) {
							continue;
						}

						List<String> members = new ArrayList<>();

						for (JsonElement member : groupEntry.getValue().getAsJsonArray()) {
							if (member != null && member.isJsonPrimitive()) {
								members.add(member.getAsString());
							}
						}

						if (!members.isEmpty()) {
							this.groups.put(groupEntry.getKey(), List.copyOf(members));
						}
					}
				}

				JsonObject upgradesObject = root.getAsJsonObject("upgrades");

				if (upgradesObject != null) {
					for (Map.Entry<String, JsonElement> upgradeEntry : upgradesObject.entrySet()) {
						JsonElement higher = upgradeEntry.getValue();

						if (higher != null && higher.isJsonPrimitive()) {
							this.previousGroups.computeIfAbsent(higher.getAsString(), key -> new ArrayList<>()).add(upgradeEntry.getKey());
						}
					}
				}

				this.buildTierChains();
				this.loaded = true;
				UndefinedSB.LOGGER.info("Loaded {} Ironman {} entries and {} recipe items", this.entries.size(), this.label.toLowerCase(Locale.ROOT), this.items.size());
			} catch (Exception e) {
				UndefinedSB.LOGGER.error("Failed to load bundled Ironman {} catalog", this.label, e);
			}
		}
	}

	private static final String[] TIER_SUFFIXES = {"TALISMAN", "RING", "ARTIFACT", "SIGIL", "RELIC", "HEIRLOOM"};

	private void buildTierChains() {
		Map<String, List<ItemDef>> grouped = new HashMap<>();

		for (ItemDef def : this.entries) {
			int rank = tierSuffixRank(def.id);

			if (rank < 0) {
				continue;
			}

			int separator = def.id.lastIndexOf('_');
			String prefix = separator > 0 ? def.id.substring(0, separator) : def.id;
			grouped.computeIfAbsent(prefix, key -> new ArrayList<>()).add(def);
		}

		for (List<ItemDef> group : grouped.values()) {
			if (group.size() < 2) {
				continue;
			}

			group.sort((a, b) -> Integer.compare(tierSuffixRank(a.id), tierSuffixRank(b.id)));

			for (int i = 1; i < group.size(); i++) {
				int currentRank = tierSuffixRank(group.get(i).id);

				for (int j = 0; j < i; j++) {
					if (tierSuffixRank(group.get(j).id) < currentRank) {
						this.lowerTierItems.computeIfAbsent(group.get(i).id, key -> new ArrayList<>()).add(group.get(j).id);
					}
				}
			}
		}
	}

	private static int tierSuffixRank(String id) {
		if (id == null) {
			return -1;
		}

		for (int i = 0; i < TIER_SUFFIXES.length; i++) {
			if (id.endsWith("_" + TIER_SUFFIXES[i])) {
				return i;
			}
		}

		return -1;
	}

	public ItemDef item(String id) {
		return id == null ? null : this.items.get(id);
	}

	public List<ItemDef> entries() {
		return List.copyOf(this.entries);
	}

	public List<ItemDef> accessories() {
		return List.copyOf(this.entries);
	}

	public String findIdByName(String rawName) {
		if (rawName == null) {
			return null;
		}

		return this.idByName.get(normalizeName(rawName));
	}

	public Set<String> recipeAncestors(Collection<String> seeds) {
		Set<String> completed = new HashSet<>();
		ArrayDeque<String> queue = new ArrayDeque<>();

		for (String seed : seeds) {
			ItemDef def = this.item(seed);

			if (def != null && def.tracked && completed.add(seed)) {
				queue.add(seed);
			}
		}

		while (!queue.isEmpty()) {
			String id = queue.poll();
			ItemDef def = this.item(id);

			if (def == null) {
				continue;
			}

			List<String> lowerTiers = this.lowerTierItems.get(id);

			if (lowerTiers != null) {
				for (String lower : lowerTiers) {
					if (completed.add(lower)) {
						queue.add(lower);
					}
				}
			}

			if (def.recipe == null) {
				continue;
			}

			for (Ingredient ingredient : def.recipe.ingredients()) {
				ItemDef child = this.item(ingredient.id());

				if (child != null && child.tracked && completed.add(child.id)) {
					queue.add(child.id);
				}
			}
		}

		return completed;
	}

	public Set<String> resolveDonatedGroups(Collection<String> donatedGroups) {
		Set<String> completed = new HashSet<>();
		ArrayDeque<String> queue = new ArrayDeque<>(donatedGroups);
		Set<String> seen = new HashSet<>();

		while (!queue.isEmpty()) {
			String group = queue.poll();

			if (group == null || !seen.add(group)) {
				continue;
			}

			List<String> members = this.groups.get(group);

			if (members != null) {
				completed.addAll(members);
			} else {
				ItemDef def = this.item(group);

				if (def != null && def.tracked) {
					completed.add(def.id);
				}
			}

			List<String> lower = this.previousGroups.get(group);

			if (lower != null) {
				queue.addAll(lower);
			}
		}

		return completed;
	}

	public static ItemDef findItem(String id) {
		if (id == null) {
			return null;
		}

		ItemDef def = MUSEUM.item(id);
		return def != null ? def : ACCESSORIES.item(id);
	}

	public static String findIdByNameAcross(String rawName) {
		if (rawName == null) {
			return null;
		}

		String id = MUSEUM.findIdByName(rawName);
		return id != null ? id : ACCESSORIES.findIdByName(rawName);
	}

	public static String resolveId(String rawIdOrName) {
		if (rawIdOrName == null || rawIdOrName.isEmpty()) {
			return null;
		}

		if (findItem(rawIdOrName) != null) {
			return rawIdOrName;
		}

		return findIdByNameAcross(rawIdOrName);
	}

	public static String normalizeName(String raw) {
		if (raw == null) {
			return "";
		}

		String stripped = ChatFormatting.stripFormatting(raw);
		StringBuilder builder = new StringBuilder();

		for (int i = 0; i < stripped.length(); i++) {
			char c = stripped.charAt(i);

			if (Character.isLetterOrDigit(c)) {
				builder.append(Character.toLowerCase(c));
			}
		}

		return builder.toString();
	}

	public static int rarityColor(String tier) {
		if (tier == null) {
			return 0xFFCBD5E1;
		}

		return switch (tier.toUpperCase(Locale.ROOT)) {
			case "COMMON" -> 0xFFFFFFFF;
			case "UNCOMMON" -> 0xFF55FF55;
			case "RARE" -> 0xFF5555FF;
			case "EPIC" -> 0xFFAA00AA;
			case "LEGENDARY" -> 0xFFFFAA00;
			case "MYTHIC" -> 0xFFFF55FF;
			case "DIVINE" -> 0xFF55FFFF;
			case "SPECIAL", "VERY_SPECIAL" -> 0xFFFF5555;
			default -> 0xFFCBD5E1;
		};
	}

	public static int rarityLabelColor(String tier) {
		int color = rarityColor(tier);
		// Brighten very dark rarity colors for readable labels on the dark overlay.
		int r = (color >> 16) & 0xFF;
		int g = (color >> 8) & 0xFF;
		int b = color & 0xFF;
		r = Math.min(255, Math.round(r * 1.25F + 35.0F));
		g = Math.min(255, Math.round(g * 1.25F + 35.0F));
		b = Math.min(255, Math.round(b * 1.25F + 35.0F));
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private ItemDef parseItem(String id, JsonObject object) {
		String name = string(object, "name", prettify(id));
		String icon = string(object, "icon", "minecraft:paper");
		String texture = string(object, "tex", "");
		String signature = string(object, "sig", "");
		String tier = string(object, "tier", "");
		String obtainment = string(object, "obtainment", "");
		double baseHours = number(object, "baseHours", 0.0D);
		double otherHours = number(object, "otherHours", 0.0D);
		boolean limited = bool(object, "limited", false);
		boolean upgrade = bool(object, "upgrade", false);
		List<Requirement> requirements = new ArrayList<>();
		JsonArray reqArray = object.getAsJsonArray("requirements");

		if (reqArray != null) {
			for (JsonElement element : reqArray) {
				if (element == null || !element.isJsonObject()) {
					continue;
				}

				JsonObject req = element.getAsJsonObject();
				RequirementType type = RequirementType.parse(string(req, "type", ""));

				if (type == null) {
					continue;
				}

				requirements.add(new Requirement(
						type,
						string(req, "key", ""),
						string(req, "name", ""),
						string(req, "display", string(req, "key", "")),
						integer(req, "level", 0),
						integer(req, "amount", 0),
						bool(req, "event", false)
				));
			}
		}

		RecipeDef recipe = null;
		JsonObject recipeObject = object.getAsJsonObject("recipe");

		if (recipeObject != null) {
			RecipeKind kind = RecipeKind.parse(string(recipeObject, "kind", ""));
			List<Ingredient> ingredients = new ArrayList<>();
			JsonArray ingredientArray = recipeObject.getAsJsonArray("ingredients");

			if (ingredientArray != null) {
				for (JsonElement element : ingredientArray) {
					if (element != null && element.isJsonObject()) {
						JsonObject ing = element.getAsJsonObject();
						String ingId = string(ing, "id", "");
						int count = Math.max(1, integer(ing, "count", 1));

						if (!ingId.isEmpty()) {
							ingredients.add(new Ingredient(ingId, count));
						}
					}
				}
			}

			List<Ingredient> slots = new ArrayList<>();

			for (int i = 0; i < 9; i++) {
				slots.add(null);
			}

			JsonArray slotArray = recipeObject.getAsJsonArray("slots");

			if (slotArray != null) {
				for (int i = 0; i < Math.min(9, slotArray.size()); i++) {
					JsonElement element = slotArray.get(i);

					if (element != null && element.isJsonObject()) {
						JsonObject slot = element.getAsJsonObject();
						String slotId = string(slot, "id", "");

						if (!slotId.isEmpty()) {
							slots.set(i, new Ingredient(slotId, Math.max(1, integer(slot, "count", 1))));
						}
					}
				}
			}

			if (kind != null) {
				recipe = new RecipeDef(
						kind,
						List.copyOf(ingredients),
						java.util.Collections.unmodifiableList(slots),
						Math.max(1, integer(recipeObject, "outputCount", 1)),
						Math.max(0, integer(recipeObject, "forgeSeconds", 0)),
						Math.max(0L, longNumber(recipeObject, "coinCost", 0L))
				);
			}
		}

		return new ItemDef(this, id, name, icon, texture, signature, tier, obtainment, baseHours, otherHours, limited, upgrade, requirements, recipe);
	}

	private static String prettify(String id) {
		String[] parts = id.toLowerCase(Locale.ROOT).replace('-', '_').split("_");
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

		return builder.isEmpty() ? id : builder.toString();
	}

	private static String string(JsonObject object, String key, String fallback) {
		JsonElement element = object == null ? null : object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}

		try {
			return element.getAsString();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	private static int integer(JsonObject object, String key, int fallback) {
		JsonElement element = object == null ? null : object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}

		try {
			return element.getAsInt();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	private static long longNumber(JsonObject object, String key, long fallback) {
		JsonElement element = object == null ? null : object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}

		try {
			return element.getAsLong();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	private static double number(JsonObject object, String key, double fallback) {
		JsonElement element = object == null ? null : object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}

		try {
			return element.getAsDouble();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	private static boolean bool(JsonObject object, String key, boolean fallback) {
		JsonElement element = object == null ? null : object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}

		try {
			return element.getAsBoolean();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	public enum RequirementType {
		SLAYER,
		COLLECTION,
		HOTM,
		OTHER;

		public static RequirementType parse(String raw) {
			if (raw == null) {
				return null;
			}

			try {
				return valueOf(raw.toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException e) {
				return null;
			}
		}
	}

	public enum RecipeKind {
		CRAFT,
		FORGE,
		TRADE;

		public static RecipeKind parse(String raw) {
			if (raw == null) {
				return null;
			}

			try {
				return valueOf(raw.toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException e) {
				return null;
			}
		}
	}

	public record Ingredient(String id, int count) {
	}

	public record Requirement(RequirementType type, String key, String name, String display, int level, int amount, boolean event) {
		public String dedupeKey() {
			return switch (this.type) {
				case SLAYER -> "slayer:" + this.key;
				case COLLECTION -> "collection:" + this.key;
				case HOTM -> "hotm";
				case OTHER -> "other:" + this.display.toLowerCase(Locale.ROOT);
			};
		}
	}

	public record RecipeDef(RecipeKind kind, List<Ingredient> ingredients, List<Ingredient> slots, int outputCount, int forgeSeconds, long coinCost) {
	}

	public static final class ItemDef {
		private final IronmanMuseumCatalog catalog;
		public final String id;
		public final String name;
		public final String icon;
		public final String texture;
		public final String signature;
		public final String tier;
		public final String obtainment;
		public final double baseHours;
		public final double otherHours;
		public final boolean limited;
		public final boolean upgrade;
		public final List<Requirement> requirements;
		public final RecipeDef recipe;
		public boolean tracked;
		private ItemStack cachedIcon;

		private ItemDef(IronmanMuseumCatalog catalog, String id, String name, String icon, String texture, String signature, String tier, String obtainment, double baseHours, double otherHours, boolean limited, boolean upgrade, List<Requirement> requirements, RecipeDef recipe) {
			this.catalog = catalog;
			this.id = id;
			this.name = name;
			this.icon = icon;
			this.texture = texture == null ? "" : texture;
			this.signature = signature == null ? "" : signature;
			this.tier = tier == null ? "" : tier;
			this.obtainment = obtainment == null ? "" : obtainment;
			this.baseHours = baseHours;
			this.otherHours = otherHours;
			this.limited = limited;
			this.upgrade = upgrade;
			this.requirements = List.copyOf(requirements);
			this.recipe = recipe;
		}

		public IronmanMuseumCatalog catalog() {
			return this.catalog;
		}

		public boolean hasRecipe() {
			return this.recipe != null;
		}

		public boolean isUpgrade() {
			return this.upgrade;
		}

		public ItemStack iconStack() {
			if (this.cachedIcon != null) {
				return this.cachedIcon;
			}

			Identifier location = Identifier.tryParse(this.icon);
			Item item = location == null ? null : BuiltInRegistries.ITEM.getOptional(location).orElse(null);

			if (item == null) {
				item = Items.PAPER;
			}

			ItemStack stack = new ItemStack(item);
			stack.set(DataComponents.CUSTOM_NAME, Component.literal(this.name).withStyle(style -> style.withColor(rarityLabelColor(this.tier))));

			if (item == Items.PLAYER_HEAD && !this.texture.isEmpty()) {
				Property property = this.signature.isEmpty()
						? new Property("textures", this.texture)
						: new Property("textures", this.texture, this.signature);
				LinkedHashMultimap<String, Property> properties = LinkedHashMultimap.create();
				properties.put("textures", property);
				GameProfile profile = new GameProfile(
						UUID.nameUUIDFromBytes(this.id.getBytes(StandardCharsets.UTF_8)),
						"MuseumItem",
						new PropertyMap(properties)
				);
				stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
			}

			this.cachedIcon = stack;
			return stack;
		}
	}
}
