package dev.undefinedsb.client.party;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.undefinedsb.UndefinedSB;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

public final class SkyBlockProfileParser {
	private static final int ARMOR_SIZE = 4;
	private static final int EQUIPMENT_SIZE = 4;
	private static final int INVENTORY_SIZE = 36;
	private static final int WARDROBE_SIZE = 36;
	private static final int ENDER_CHEST_SIZE = 54;

	private SkyBlockProfileParser() {
	}

	public static PartyMemberProfile parse(String name, String uuid, JsonObject root) {
		JsonArray profiles = arrayAt(root, "profiles");

		if (profiles == null || profiles.isEmpty()) {
			throw new IllegalArgumentException("No SkyBlock profiles found for this player.");
		}

		String compactUuid = uuid == null ? "" : uuid.replace("-", "").toLowerCase(Locale.ROOT);
		JsonObject chosenProfile = null;
		JsonObject chosenMember = null;
		boolean chosenSelected = false;
		long bestLastSave = -1L;

		for (JsonElement element : profiles) {
			JsonObject profile = asObject(element);

			if (profile == null) {
				continue;
			}

			JsonObject members = objectAt(profile, "members");
			JsonObject member = members == null ? null : findMember(members, compactUuid);

			if (member == null) {
				continue;
			}

			boolean selected = booleanAt(profile, "selected", false);
			long lastSave = longAt(profile, "last_save", 0L);

			if (selected) {
				if (!chosenSelected) {
					chosenProfile = profile;
					chosenMember = member;
					chosenSelected = true;
				}
			} else if (!chosenSelected && (chosenProfile == null || lastSave > bestLastSave)) {
				chosenProfile = profile;
				chosenMember = member;
				bestLastSave = lastSave;
			}
		}

		if (chosenProfile == null || chosenMember == null) {
			throw new IllegalArgumentException("This player has no SkyBlock profile on the selected account.");
		}

		JsonObject member = chosenMember;
		JsonObject dungeons = objectAt(member, "dungeons");
		String selectedClass = formatClass(stringAt(dungeons, "selected_dungeon_class"));

		if (selectedClass == null) {
			selectedClass = formatClass(stringAt(member, "selected_dungeon_class"));
		}

		int magicalPower = -1;
		JsonObject accessories = objectAt(member, "accessory_bag_storage");

		if (accessories != null) {
			magicalPower = intAt(accessories, "highest_magical_power", -1);
		}

		if (magicalPower < 0) {
			magicalPower = intAt(member, "highest_magical_power", -1);
		}

		if (magicalPower < 0) {
			JsonObject accessoriesLegacy = objectAt(member, "accessories");

			if (accessoriesLegacy != null) {
				magicalPower = intAt(accessoriesLegacy, "highest_magical_power", -1);
			}
		}

		String activePet = parseActivePet(member);
		long secrets = parseSecrets(member, dungeons);
		double cataXp = parseCataXp(dungeons);
		JsonObject inventory = objectAt(member, "inventory");
		boolean inventoryAvailable = hasInventoryData(inventory);

		List<PartyItem> armor = reorderArmor(decodeRaw(inventory, "inv_armor"));
		List<PartyItem> equipment = pad(decodeFirstRaw(inventory, "equipment_contents", "equipment"), EQUIPMENT_SIZE);
		List<PartyItem> inventoryItems = pad(decodeRaw(inventory, "inv_contents"), INVENTORY_SIZE);
		List<PartyItem> wardrobe = decodeLoadoutArmor(member);

		if (wardrobe.isEmpty()) {
			wardrobe = decodeRaw(inventory, "wardrobe_contents");
		}

		wardrobe = pad(wardrobe, WARDROBE_SIZE);
		List<PartyItem> enderChest = pad(decodeFirstRaw(inventory, "ender_chest_contents", "enderchest_contents", "ender_chest"), ENDER_CHEST_SIZE);
		boolean armorSwap = computeArmorSwap(armor, wardrobe);

		return new PartyMemberProfile(
				name,
				uuid,
				PartyMemberProfile.Status.READY,
				"",
				System.currentTimeMillis(),
				selectedClass,
				magicalPower,
				activePet,
				secrets,
				cataXp,
				inventoryAvailable,
				armor,
				equipment,
				inventoryItems,
				wardrobe,
				enderChest,
				armorSwap
		);
	}

	private static JsonObject findMember(JsonObject members, String compactUuid) {
		for (String key : members.keySet()) {
			if (key.replace("-", "").equalsIgnoreCase(compactUuid)) {
				return asObject(members.get(key));
			}
		}

		return null;
	}

	private static String parseActivePet(JsonObject member) {
		JsonObject petsObject = objectAt(member, "pets_data");

		if (petsObject == null) {
			petsObject = objectAt(member, "pets");
		}

		if (petsObject == null) {
			return null;
		}

		JsonArray pets = arrayAt(petsObject, "pets");

		if (pets == null) {
			return null;
		}

		for (JsonElement element : pets) {
			JsonObject pet = asObject(element);

			if (pet == null || !booleanAt(pet, "active", false)) {
				continue;
			}

			String type = stringAt(pet, "type");
			String tier = stringAt(pet, "tier");

			if (type == null || type.isBlank()) {
				return null;
			}

			String prettyType = prettyEnum(type);
			return tier == null || tier.isBlank() ? prettyType : prettyType + " (" + prettyEnum(tier) + ")";
		}

		return null;
	}

	private static long parseSecrets(JsonObject member, JsonObject dungeons) {
		long secrets = dungeons == null ? -1L : longAt(dungeons, "secrets", -1L);

		if (secrets < 0) {
			secrets = longAt(member, "secrets", -1L);
		}

		if (secrets < 0 && dungeons != null) {
			JsonObject types = objectAt(dungeons, "dungeon_types");
			JsonObject catacombs = types == null ? null : objectAt(types, "catacombs");

			if (catacombs != null) {
				secrets = longAt(catacombs, "secrets", -1L);
			}
		}

		return secrets;
	}

	private static double parseCataXp(JsonObject dungeons) {
		if (dungeons == null) {
			return -1;
		}

		JsonObject types = objectAt(dungeons, "dungeon_types");
		JsonObject catacombs = types == null ? null : objectAt(types, "catacombs");

		if (catacombs == null) {
			return -1;
		}

		return doubleAt(catacombs, "experience", -1);
	}

	private static boolean hasInventoryData(JsonObject inventory) {
		if (inventory == null) {
			return false;
		}

		String[] keys = {"inv_contents", "inv_armor", "equipment_contents", "equipment", "wardrobe_contents", "ender_chest_contents", "enderchest_contents"};

		for (String key : keys) {
			JsonObject container = objectAt(inventory, key);

			if (container != null) {
				String data = stringAt(container, "data");

				if (data != null && !data.isEmpty()) {
					return true;
				}
			}
		}

		return false;
	}

	private static List<PartyItem> decodeFirstRaw(JsonObject inventory, String... keys) {
		if (inventory == null) {
			return List.of();
		}

		for (String key : keys) {
			List<PartyItem> decoded = decodeRaw(inventory, key);

			if (!decoded.isEmpty()) {
				return decoded;
			}
		}

		return List.of();
	}

	private static List<PartyItem> decodeLoadoutArmor(JsonObject member) {
		JsonObject loadout = objectAt(member, "loadout");
		JsonObject armor = loadout == null ? null : objectAt(loadout, "armor");

		if (armor == null) {
			return List.of();
		}

		List<String> setKeys = new ArrayList<>();

		for (String key : armor.keySet()) {
			if (!"equipped_set".equals(key) && armor.get(key) != null && armor.get(key).isJsonObject()) {
				setKeys.add(key);
			}
		}

		setKeys.sort(Comparator.comparingInt(SkyBlockProfileParser::parseIntSafe));
		List<PartyItem> pieces = new ArrayList<>();
		String[] slots = {"HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS"};

		for (String key : setKeys) {
			JsonObject set = armor.getAsJsonObject(key);

			if (set == null) {
				continue;
			}

			for (String slot : slots) {
				PartyItem piece = decodeSingleEncoded(set.get(slot));
				pieces.add(piece == null ? PartyItem.EMPTY : piece);
			}
		}

		return pieces;
	}

	private static int parseIntSafe(String raw) {
		try {
			return Integer.parseInt(raw);
		} catch (NumberFormatException e) {
			return Integer.MAX_VALUE;
		}
	}

	private static PartyItem decodeSingleEncoded(JsonElement element) {
		JsonObject container = asObject(element);

		if (container == null) {
			return PartyItem.EMPTY;
		}

		String data = stringAt(container, "data");

		if (data == null || data.isEmpty()) {
			return PartyItem.EMPTY;
		}

		for (PartyItem item : decodeData(data, "loadout")) {
			if (item != null && !item.isEmpty()) {
				return item;
			}
		}

		return PartyItem.EMPTY;
	}

	private static List<PartyItem> decodeRaw(JsonObject inventory, String key) {
		if (inventory == null) {
			return List.of();
		}

		JsonObject container = objectAt(inventory, key);

		if (container == null) {
			return List.of();
		}

		String data = stringAt(container, "data");

		if (data == null || data.isEmpty()) {
			return List.of();
		}

		return decodeData(data, key);
	}

	private static List<PartyItem> decodeData(String data, String label) {
		try {
			byte[] compressed = Base64.getDecoder().decode(data);
			CompoundTag root = NbtIo.readCompressed(new ByteArrayInputStream(compressed), NbtAccounter.unlimitedHeap());
			List<PartyItem> items = new ArrayList<>();

			if (root.contains("i")) {
				ListTag list = root.getListOrEmpty("i");

				for (int i = 0; i < list.size(); i++) {
					items.add(PartyItem.fromTag(list.getCompoundOrEmpty(i)));
				}
			} else if (root.contains("Items")) {
				ListTag list = root.getListOrEmpty("Items");

				for (int i = 0; i < list.size(); i++) {
					items.add(PartyItem.fromTag(list.getCompoundOrEmpty(i)));
				}
			} else if (root.contains("id")) {
				items.add(PartyItem.fromTag(root));
			}

			return items;
		} catch (Exception e) {
			UndefinedSB.LOGGER.debug("Failed to decode SkyBlock inventory '{}'", label, e);
			return List.of();
		}
	}

	private static List<PartyItem> pad(List<PartyItem> decoded, int expectedSize) {
		List<PartyItem> result = new ArrayList<>(expectedSize);

		for (int i = 0; i < expectedSize; i++) {
			result.add(i < decoded.size() && decoded.get(i) != null ? decoded.get(i) : PartyItem.EMPTY);
		}

		return List.copyOf(result);
	}

	private static List<PartyItem> reorderArmor(List<PartyItem> raw) {
		PartyItem[] slots = {PartyItem.EMPTY, PartyItem.EMPTY, PartyItem.EMPTY, PartyItem.EMPTY};

		for (int i = 0; i < raw.size(); i++) {
			PartyItem item = raw.get(i);

			if (item == null || item.isEmpty()) {
				continue;
			}

			int slot = armorSlot(item);

			if (slot < 0) {
				slot = 3 - Math.min(i, 3);
			}

			if (!slots[slot].isEmpty()) {
				for (int candidate = 0; candidate < slots.length; candidate++) {
					if (slots[candidate].isEmpty()) {
						slot = candidate;
						break;
					}
				}
			}

			if (slots[slot].isEmpty()) {
				slots[slot] = item;
			}
		}

		return List.of(slots[0], slots[1], slots[2], slots[3]);
	}

	private static int armorSlot(PartyItem item) {
		String haystack = (item.itemId() + " " + item.skyblockId() + " " + item.plainName()).toLowerCase(Locale.ROOT);

		if (haystack.contains("helmet") || haystack.contains("head") || haystack.contains("hood") || haystack.contains("mask")
				|| haystack.contains("crown") || haystack.contains("goggles") || haystack.contains("hat")) {
			return 0;
		}

		if (haystack.contains("chestplate") || haystack.contains("chest") || haystack.contains("tunic") || haystack.contains("robe")
				|| haystack.contains("jacket") || haystack.contains("cloak")) {
			return 1;
		}

		if (haystack.contains("leggings") || haystack.contains("pants") || haystack.contains("greaves") || haystack.contains("legs")) {
			return 2;
		}

		if (haystack.contains("boots") || haystack.contains("shoes") || haystack.contains("feet")) {
			return 3;
		}

		return -1;
	}

	private static boolean computeArmorSwap(List<PartyItem> armor, List<PartyItem> wardrobe) {
		Set<String> active = new HashSet<>();

		for (PartyItem item : armor) {
			if (item != null && !item.isEmpty()) {
				active.add(item.dedupeKey());
			}
		}

		Set<String> alternate = new HashSet<>();

		for (PartyItem item : wardrobe) {
			if (item == null || item.isEmpty() || isFiller(item)) {
				continue;
			}

			if (!active.contains(item.dedupeKey())) {
				alternate.add(item.dedupeKey());
			}
		}

		return alternate.size() >= 4;
	}

	private static boolean isFiller(PartyItem item) {
		String id = item.itemId().toLowerCase(Locale.ROOT);
		int separator = id.indexOf(':');
		String path = separator >= 0 ? id.substring(separator + 1) : id;

		if (path.contains("stained_glass") || path.contains("glass_pane") || path.equals("barrier") || path.equals("air")) {
			return true;
		}

		return item.rawName().isBlank() && item.rawLore().isEmpty();
	}

	private static String formatClass(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}

		String lower = raw.toLowerCase(Locale.ROOT);

		return switch (lower) {
			case "berserk", "berserker" -> "Berserker";
			case "mage" -> "Mage";
			case "archer" -> "Archer";
			case "healer" -> "Healer";
			case "tank" -> "Tank";
			default -> Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
		};
	}

	private static String prettyEnum(String raw) {
		String[] parts = raw.toLowerCase(Locale.ROOT).split("_");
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

	private static JsonObject asObject(JsonElement element) {
		return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
	}

	private static JsonObject objectAt(JsonObject object, String key) {
		return object == null ? null : asObject(object.get(key));
	}

	private static JsonArray arrayAt(JsonObject object, String key) {
		JsonElement element = object == null ? null : object.get(key);
		return element != null && element.isJsonArray() ? element.getAsJsonArray() : null;
	}

	private static String stringAt(JsonObject object, String key) {
		if (object == null) {
			return null;
		}

		JsonElement element = object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return null;
		}

		try {
			return element.getAsString();
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static boolean booleanAt(JsonObject object, String key, boolean fallback) {
		if (object == null) {
			return fallback;
		}

		JsonElement element = object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}

		try {
			return element.getAsBoolean();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	private static int intAt(JsonObject object, String key, int fallback) {
		if (object == null) {
			return fallback;
		}

		JsonElement element = object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}

		try {
			return element.getAsInt();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	private static long longAt(JsonObject object, String key, long fallback) {
		if (object == null) {
			return fallback;
		}

		JsonElement element = object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}

		try {
			return element.getAsLong();
		} catch (RuntimeException e) {
			return fallback;
		}
	}

	private static double doubleAt(JsonObject object, String key, double fallback) {
		if (object == null) {
			return fallback;
		}

		JsonElement element = object.get(key);

		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}

		try {
			return element.getAsDouble();
		} catch (RuntimeException e) {
			return fallback;
		}
	}
}
