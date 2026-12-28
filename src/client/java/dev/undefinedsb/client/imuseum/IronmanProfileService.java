package dev.undefinedsb.client.imuseum;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.client.drops.SackTracker;
import dev.undefinedsb.client.party.PartyItem;
import dev.undefinedsb.config.UndefinedSBConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class IronmanProfileService {
	public static final IronmanProfileService INSTANCE = new IronmanProfileService();

	private static final String PROFILES_URL = "https://api.hypixel.net/v2/skyblock/profiles?uuid=";
	private static final String MUSEUM_URL = "https://api.hypixel.net/v2/skyblock/museum?profile=";
	private static final String USER_AGENT = "undefinedSB/0.1.0 (Fabric)";
	private static final long API_CACHE_MILLIS = 15_000L;
	private static final int[] HOTM_XP = {0, 0, 3000, 9000, 25000, 60000, 100000, 150000, 210000, 290000, 400000};

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();
	private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "undefinedsb-imuseum-profile");
		thread.setDaemon(true);
		return thread;
	});
	private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
	private final AtomicBoolean loading = new AtomicBoolean();
	private volatile MuseumSnapshot snapshot = MuseumSnapshot.empty();
	private volatile ApiData lastApiData;
	private volatile long lastApiSuccessMillis;
	private volatile long lastRequestMillis;

	private IronmanProfileService() {
	}

	public MuseumSnapshot snapshot() {
		return this.snapshot;
	}

	public boolean isLoading() {
		return this.loading.get();
	}

	public void addListener(Runnable listener) {
		this.listeners.add(listener);
	}

	public void refreshAsync(boolean force) {
		Minecraft client = Minecraft.getInstance();
		String apiKey = UndefinedSBConfig.PARTY_API_KEY.get().trim();
		MuseumSnapshot local = this.buildLocalSnapshot(apiKey, false);
		long now = System.currentTimeMillis();

		if (!force && this.lastApiData != null && now - this.lastApiSuccessMillis < API_CACHE_MILLIS) {
			this.emit(this.merge(local, this.lastApiData, this.lastApiData.status));
			return;
		}

		if (apiKey.isEmpty()) {
			this.lastApiData = null;
			this.lastApiSuccessMillis = 0L;
			this.emit(this.buildLocalSnapshot(apiKey, true));
			return;
		}

		if (this.loading.get() || now - this.lastRequestMillis < 1000L && !force) {
			this.emit(local);
			return;
		}

		UUID uuid = client.getUser() == null ? null : client.getUser().getProfileId();

		if (uuid == null) {
			this.emit(this.withStatus(local, "Not logged in to a Minecraft account"));
			return;
		}

		this.lastRequestMillis = now;
		this.loading.set(true);
		this.emit(this.withStatus(local, "Scanning Hypixel profile..."));
		String capturedKey = apiKey;
		this.executor.submit(() -> {
			ApiData data;
			String error = null;

			try {
				FetchOutcome outcome = this.fetchProfile(uuid, capturedKey);
				data = outcome.data;
				error = outcome.error;
			} catch (RuntimeException e) {
				UndefinedSB.LOGGER.debug("Unexpected Ironman museum profile fetch error", e);
				data = null;
				error = "Failed to read profile data.";
			}

			ApiData finalData = data;
			String finalError = error;
			client.execute(() -> this.finishRefresh(finalData, finalError, capturedKey));
		});
	}

	private void finishRefresh(ApiData data, String error, String apiKey) {
		this.loading.set(false);
		MuseumSnapshot local = this.buildLocalSnapshot(apiKey, false);

		if (data == null) {
			this.lastApiData = null;
			this.lastApiSuccessMillis = 0L;
			this.emit(this.withStatus(local, error == null ? "Profile scan failed" : error));
			return;
		}

		this.lastApiData = data;
		this.lastApiSuccessMillis = System.currentTimeMillis();
		this.emit(this.merge(local, data, data.status));
	}

	private void emit(MuseumSnapshot next) {
		this.snapshot = next;

		for (Runnable listener : this.listeners) {
			try {
				listener.run();
			} catch (RuntimeException e) {
				UndefinedSB.LOGGER.warn("Ironman museum listener failed", e);
			}
		}
	}

	private MuseumSnapshot withStatus(MuseumSnapshot local, String status) {
		return new MuseumSnapshot(local.ownedCounts(), local.collectionCounts(), local.slayerXpCounts(), local.hotmTier(), local.apiLoaded(), local.apiKeyConfigured(), local.coinsKnown(), local.coins(), local.updatedAt(), status, local.completedIds());
	}

	private static Set<String> computeCompleted(Map<String, Integer> owned, Set<String> donatedGroups) {
		List<String> ownedIds = new ArrayList<>();

		for (Map.Entry<String, Integer> entry : owned.entrySet()) {
			if (entry.getValue() != null && entry.getValue() > 0) {
				ownedIds.add(entry.getKey());
			}
		}

		Set<String> completed = new HashSet<>();
		completed.addAll(IronmanMuseumCatalog.MUSEUM.recipeAncestors(ownedIds));
		completed.addAll(IronmanMuseumCatalog.ACCESSORIES.recipeAncestors(ownedIds));
		completed.addAll(IronmanMuseumCatalog.MUSEUM.resolveDonatedGroups(donatedGroups));
		return completed;
	}

	private MuseumSnapshot merge(MuseumSnapshot local, ApiData api, String status) {
		Map<String, Integer> owned = new HashMap<>(api.owned);

		for (Map.Entry<String, Integer> entry : local.ownedCounts().entrySet()) {
			if (api.inventoryIncluded) {
				// The API inventory already contains the player's inventory; prefer the fresher local count.
				owned.merge(entry.getKey(), entry.getValue(), Math::max);
			} else {
				owned.merge(entry.getKey(), entry.getValue(), Integer::sum);
			}
		}

		return new MuseumSnapshot(
				owned,
				api.collection,
				api.slayerXp,
				api.hotmTier,
				true,
				true,
				api.coinsKnown,
				api.coins,
				System.currentTimeMillis(),
				status,
				computeCompleted(owned, api.donatedGroups)
		);
	}

	private MuseumSnapshot buildLocalSnapshot(String apiKey, boolean finishedWithoutApi) {
		Map<String, Integer> owned = new HashMap<>();
		Minecraft client = Minecraft.getInstance();
		Player player = client.player;

		if (player != null) {
			Inventory inventory = player.getInventory();

			for (ItemStack stack : inventory.getNonEquipmentItems()) {
				this.addLocalStack(stack, owned);
			}

			for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
				this.addLocalStack(player.getItemBySlot(slot), owned);
			}
		}

		for (Map.Entry<String, Integer> entry : SackTracker.INSTANCE.amountsByName().entrySet()) {
			String id = IronmanMuseumCatalog.findIdByNameAcross(entry.getKey());

			if (id != null && entry.getValue() > 0) {
				owned.merge(id, entry.getValue(), Integer::sum);
			}
		}

		boolean hasKey = apiKey != null && !apiKey.isEmpty();
		String status;

		if (!hasKey) {
			status = "Local inventory + sack cache only - add an API key for sacks, collections & slayer levels";
		} else if (finishedWithoutApi) {
			StringBuilder builder = new StringBuilder("Local inventory + sack cache only - ");
			builder.append(UndefinedSBConfig.PARTY_API_KEY.get().trim().isEmpty() ? "set an API key" : "scanning profile...");
			status = builder.toString();
		} else {
			status = "Local inventory + sack cache";
		}

		return new MuseumSnapshot(owned, Map.of(), Map.of(), -1, false, hasKey, false, 0.0D, System.currentTimeMillis(), status, computeCompleted(owned, Set.of()));
	}

	private void addLocalStack(ItemStack stack, Map<String, Integer> owned) {
		if (stack == null || stack.isEmpty()) {
			return;
		}

		String id = skyblockIdOf(stack);

		if (id.isEmpty()) {
			id = IronmanMuseumCatalog.findIdByNameAcross(stack.getHoverName().getString());
		}

		if (id != null && !id.isEmpty()) {
			owned.merge(id, stack.getCount(), Integer::sum);
		}
	}

	private static String skyblockIdOf(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);

		if (data == null || data.isEmpty()) {
			return "";
		}

		CompoundTag tag = data.copyTag();
		String id = extractSkyBlockId(tag);

		if (!id.isEmpty()) {
			return id;
		}

		CompoundTag nested = tag.getCompoundOrEmpty("custom_data");

		if (!nested.isEmpty()) {
			return extractSkyBlockId(nested);
		}

		return "";
	}

	private static String extractSkyBlockId(CompoundTag tag) {
		CompoundTag extra = tag.getCompoundOrEmpty("ExtraAttributes");

		if (extra.isEmpty()) {
			extra = tag.getCompoundOrEmpty("extra_attributes");
		}

		if (!extra.isEmpty()) {
			String id = extra.getStringOr("id", "");

			if (!id.isEmpty()) {
				return id;
			}
		}

		String direct = tag.getStringOr("id", "");
		return direct.matches("[A-Z0-9_]+") ? direct : "";
	}

	private FetchOutcome fetchProfile(UUID uuid, String apiKey) {
		try {
			String encoded = URLEncoder.encode(uuid.toString(), StandardCharsets.UTF_8);
			HttpRequest request = HttpRequest.newBuilder(URI.create(PROFILES_URL + encoded))
					.header("API-Key", apiKey)
					.header("Accept", "application/json")
					.header("User-Agent", USER_AGENT)
					.timeout(Duration.ofSeconds(20))
					.GET()
					.build();
			HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
			String body = response.body() == null ? "" : response.body();

			if (response.statusCode() == 200) {
				JsonObject root = parseObject(body);

				if (root == null) {
					return FetchOutcome.error("Hypixel API returned an unreadable response.");
				}

				if (root.has("success") && root.get("success").isJsonPrimitive() && !root.get("success").getAsBoolean()) {
					return FetchOutcome.error(stringValue(root, "cause", "Hypixel API request failed."));
				}

				String compactUuid = uuid.toString().replace("-", "").toLowerCase(Locale.ROOT);
				JsonObject profile = selectProfile(root, compactUuid);

				if (profile == null) {
					return FetchOutcome.error("No SkyBlock profile found for your account.");
				}

				JsonObject member = findMember(profile.getAsJsonObject("members"), compactUuid);

				if (member == null) {
					return FetchOutcome.error("Could not find your member data in the selected profile.");
				}

				String profileId = stringValue(profile, "profile_id", "");
				ApiData data = parseMember(member);
				data.donatedGroups = this.fetchMuseumGroups(profileId, compactUuid, apiKey);
				data.status = "Hypixel profile synced";
				return new FetchOutcome(data, null);
			}

			String cause = null;
			JsonObject errorRoot = parseObject(body);

			if (errorRoot != null) {
				cause = stringValue(errorRoot, "cause", null);
			}

			if (response.statusCode() == 401 || response.statusCode() == 403) {
				return FetchOutcome.error(cause == null || cause.isBlank() ? "Hypixel API key was rejected." : cause);
			}

			if (response.statusCode() == 429) {
				return FetchOutcome.error("Hypixel API rate limit reached. Try Refresh in a moment.");
			}

			return FetchOutcome.error("Hypixel API returned HTTP " + response.statusCode() + (cause == null || cause.isBlank() ? "" : ": " + cause));
		} catch (HttpTimeoutException e) {
			return FetchOutcome.error("Hypixel API request timed out.");
		} catch (IOException e) {
			return FetchOutcome.error("Network error while contacting Hypixel API.");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return FetchOutcome.error("Profile scan was cancelled.");
		} catch (RuntimeException e) {
			UndefinedSB.LOGGER.debug("Failed to read Ironman profile", e);
			return FetchOutcome.error("Failed to read profile data.");
		}
	}

	private static JsonObject selectProfile(JsonObject root, String compactUuid) {
		JsonArray profiles = root.getAsJsonArray("profiles");

		if (profiles == null) {
			return null;
		}

		JsonObject chosen = null;
		boolean chosenSelected = false;
		long bestSave = -1L;

		for (JsonElement element : profiles) {
			if (element == null || !element.isJsonObject()) {
				continue;
			}

			JsonObject profile = element.getAsJsonObject();
			JsonObject members = profile.getAsJsonObject("members");

			if (members == null || findMember(members, compactUuid) == null) {
				continue;
			}

			boolean selected = profile.has("selected") && profile.get("selected").isJsonPrimitive() && profile.get("selected").getAsBoolean();
			long lastSave = profile.has("last_save") && profile.get("last_save").isJsonPrimitive() ? profile.get("last_save").getAsLong() : 0L;

			if (selected) {
				if (!chosenSelected) {
					chosen = profile;
					chosenSelected = true;
				}
			} else if (!chosenSelected && (chosen == null || lastSave > bestSave)) {
				chosen = profile;
				bestSave = lastSave;
			}
		}

		return chosen;
	}

	private static JsonObject findMember(JsonObject members, String compactUuid) {
		if (members == null) {
			return null;
		}

		for (Map.Entry<String, JsonElement> entry : members.entrySet()) {
			if (entry.getKey().replace("-", "").equalsIgnoreCase(compactUuid) && entry.getValue() != null && entry.getValue().isJsonObject()) {
				return entry.getValue().getAsJsonObject();
			}
		}

		return null;
	}

	private static ApiData parseMember(JsonObject member) {
		Map<String, Integer> owned = new HashMap<>();
		Map<String, Integer> sackCounts = new LinkedHashMap<>();
		boolean inventoryIncluded = false;
		JsonObject inventory = member.getAsJsonObject("inventory");

		if (inventory != null) {
			String[] keys = {"inv_contents", "inv_armor", "equipment_contents", "ender_chest_contents", "wardrobe_contents", "personal_vault_contents"};

			for (String key : keys) {
				JsonElement container = inventory.get(key);

				if (decodeEncoded(container, owned)) {
					inventoryIncluded = true;
				}
			}

			JsonObject bagContents = inventory.getAsJsonObject("bag_contents");

			if (bagContents != null) {
				for (Map.Entry<String, JsonElement> entry : bagContents.entrySet()) {
					if (decodeEncoded(entry.getValue(), owned)) {
						inventoryIncluded = true;
					}
				}
			}

			JsonObject backpacks = inventory.getAsJsonObject("backpack_contents");

			if (backpacks != null) {
				for (Map.Entry<String, JsonElement> entry : backpacks.entrySet()) {
					if (decodeEncoded(entry.getValue(), owned)) {
						inventoryIncluded = true;
					}
				}
			}

			JsonObject inventorySacks = inventory.getAsJsonObject("sacks_counts");

			if (inventorySacks != null) {
				readSackCounts(inventorySacks, sackCounts);
			}
		}

		JsonObject memberSacks = member.getAsJsonObject("sacks_counts");

		if (memberSacks != null) {
			readSackCounts(memberSacks, sackCounts);
		}

		JsonObject memberSack = member.getAsJsonObject("sack_counts");

		if (memberSack != null) {
			readSackCounts(memberSack, sackCounts);
		}

		JsonObject loadout = member.getAsJsonObject("loadout");

		if (loadout != null) {
			JsonObject armor = loadout.getAsJsonObject("armor");

			if (armor != null) {
				for (Map.Entry<String, JsonElement> setEntry : armor.entrySet()) {
					if (!"equipped_set".equals(setEntry.getKey()) && setEntry.getValue() != null && setEntry.getValue().isJsonObject()) {
						for (Map.Entry<String, JsonElement> piece : setEntry.getValue().getAsJsonObject().entrySet()) {
							decodeEncoded(piece.getValue(), owned);
						}
					}
				}
			}

			JsonObject equipment = loadout.getAsJsonObject("equipment");

			if (equipment != null) {
				for (Map.Entry<String, JsonElement> setEntry : equipment.entrySet()) {
					if (!"equipped_set".equals(setEntry.getKey()) && setEntry.getValue() != null && setEntry.getValue().isJsonObject()) {
						for (Map.Entry<String, JsonElement> piece : setEntry.getValue().getAsJsonObject().entrySet()) {
							decodeEncoded(piece.getValue(), owned);
						}
					}
				}
			}
		}

		for (Map.Entry<String, Integer> entry : sackCounts.entrySet()) {
			String id = IronmanMuseumCatalog.resolveId(entry.getKey());

			if (id != null && entry.getValue() > 0) {
				owned.merge(id, entry.getValue(), Integer::sum);
			}
		}

		Map<String, Integer> collection = new LinkedHashMap<>();
		JsonObject collectionObject = member.getAsJsonObject("collection");

		if (collectionObject != null) {
			for (Map.Entry<String, JsonElement> entry : collectionObject.entrySet()) {
				Integer value = intValue(entry.getValue());

				if (value != null) {
					collection.put(entry.getKey(), value);
				}
			}
		}

		Map<String, Integer> slayerXp = new LinkedHashMap<>();
		JsonObject slayer = member.getAsJsonObject("slayer");

		if (slayer != null) {
			JsonObject bosses = slayer.getAsJsonObject("slayer_bosses");

			if (bosses != null) {
				for (Map.Entry<String, JsonElement> entry : bosses.entrySet()) {
					if (entry.getValue() != null && entry.getValue().isJsonObject()) {
						JsonObject boss = entry.getValue().getAsJsonObject();
						Integer xp = intValue(boss.get("xp"));

						if (xp != null) {
							slayerXp.put(entry.getKey().toLowerCase(Locale.ROOT), xp);
						}
					}
				}
			}
		}

		int hotmTier = -1;
		JsonObject skillTree = member.getAsJsonObject("skill_tree");

		if (skillTree != null) {
			JsonObject experience = skillTree.getAsJsonObject("experience");

			if (experience != null) {
				Integer miningXp = intValue(experience.get("mining"));

				if (miningXp != null) {
					hotmTier = hotmTier(miningXp);
				}
			}
		}

		boolean coinsKnown = false;
		double coins = 0.0D;
		JsonObject currencies = member.getAsJsonObject("currencies");

		if (currencies != null) {
			JsonElement purse = currencies.get("coin_purse");

			if (purse == null) {
				purse = currencies.get("coins");
			}

			Double value = doubleValue(purse);

			if (value != null) {
				coins = value;
				coinsKnown = true;
			}
		}

		return new ApiData(owned, collection, slayerXp, hotmTier, coinsKnown, coins, inventoryIncluded);
	}

	private Set<String> fetchMuseumGroups(String profileId, String compactUuid, String apiKey) {
		if (profileId == null || profileId.isBlank()) {
			return Set.of();
		}

		try {
			String encodedProfile = URLEncoder.encode(profileId, StandardCharsets.UTF_8);
			HttpRequest request = HttpRequest.newBuilder(URI.create(MUSEUM_URL + encodedProfile))
					.header("API-Key", apiKey)
					.header("Accept", "application/json")
					.header("User-Agent", USER_AGENT)
					.timeout(Duration.ofSeconds(20))
					.GET()
					.build();
			HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

			if (response.statusCode() != 200) {
				UndefinedSB.LOGGER.debug("Museum API returned HTTP {}", response.statusCode());
				return Set.of();
			}

			JsonObject root = parseObject(response.body());

			if (root == null) {
				return Set.of();
			}

			JsonObject members = root.getAsJsonObject("members");

			if (members == null) {
				return Set.of();
			}

			JsonObject member = null;

			for (Map.Entry<String, JsonElement> entry : members.entrySet()) {
				if (entry.getKey().replace("-", "").equalsIgnoreCase(compactUuid) && entry.getValue() != null && entry.getValue().isJsonObject()) {
					member = entry.getValue().getAsJsonObject();
					break;
				}
			}

			if (member == null) {
				return Set.of();
			}

			JsonObject items = member.getAsJsonObject("items");

			if (items == null) {
				return Set.of();
			}

			Set<String> groups = new HashSet<>();

			for (String key : items.keySet()) {
				if (key != null && !key.isBlank()) {
					groups.add(key);
				}
			}

			return groups;
		} catch (HttpTimeoutException e) {
			UndefinedSB.LOGGER.debug("Museum API request timed out");
			return Set.of();
		} catch (IOException e) {
			UndefinedSB.LOGGER.debug("Museum API request failed: {}", e.toString());
			return Set.of();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return Set.of();
		} catch (RuntimeException e) {
			UndefinedSB.LOGGER.debug("Failed to read museum API response", e);
			return Set.of();
		}
	}

	private static boolean decodeEncoded(JsonElement element, Map<String, Integer> owned) {
		if (element == null || !element.isJsonObject()) {
			return false;
		}

		JsonObject container = element.getAsJsonObject();
		JsonElement dataElement = container.get("data");

		if (dataElement == null || !dataElement.isJsonPrimitive()) {
			return false;
		}

		String data = dataElement.getAsString();

		if (data == null || data.isEmpty()) {
			return false;
		}

		try {
			byte[] compressed = Base64.getDecoder().decode(data);
			CompoundTag root = NbtIo.readCompressed(new ByteArrayInputStream(compressed), NbtAccounter.unlimitedHeap());
			ListTag list = root.getListOrEmpty("i");

			if (list.isEmpty()) {
				list = root.getListOrEmpty("Items");
			}

			for (int i = 0; i < list.size(); i++) {
				PartyItem item = PartyItem.fromTag(list.getCompoundOrEmpty(i));

				if (item.isEmpty()) {
					continue;
				}

				String id = item.skyblockId();

				if (id.isEmpty()) {
					id = IronmanMuseumCatalog.findIdByNameAcross(item.plainName());
				}

				if (id != null && !id.isEmpty()) {
					owned.merge(id, Math.max(1, item.count()), Integer::sum);
				}
			}

			return true;
		} catch (Exception e) {
			UndefinedSB.LOGGER.debug("Failed to decode Ironman museum inventory data", e);
			return false;
		}
	}

	private static void readSackCounts(JsonObject object, Map<String, Integer> target) {
		for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
			Integer value = intValue(entry.getValue());

			if (value != null && value > 0) {
				target.merge(entry.getKey(), value, Math::max);
			}
		}
	}

	private static int hotmTier(int xp) {
		int tier = 1;

		for (int i = 1; i < HOTM_XP.length; i++) {
			if (xp >= HOTM_XP[i]) {
				tier = i;
			}
		}

		return tier;
	}

	private static JsonObject parseObject(String body) {
		try {
			JsonElement element = JsonParser.parseString(body == null ? "" : body);
			return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static String stringValue(JsonObject object, String key, String fallback) {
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

	private static Integer intValue(JsonElement element) {
		if (element == null || !element.isJsonPrimitive()) {
			return null;
		}

		try {
			return element.getAsInt();
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static Double doubleValue(JsonElement element) {
		if (element == null || !element.isJsonPrimitive()) {
			return null;
		}

		try {
			return element.getAsDouble();
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static final class ApiData {
		private final Map<String, Integer> owned;
		private final Map<String, Integer> collection;
		private final Map<String, Integer> slayerXp;
		private final int hotmTier;
		private final boolean coinsKnown;
		private final double coins;
		private final boolean inventoryIncluded;
		private Set<String> donatedGroups = Set.of();
		private String status = "";

		private ApiData(Map<String, Integer> owned, Map<String, Integer> collection, Map<String, Integer> slayerXp, int hotmTier, boolean coinsKnown, double coins, boolean inventoryIncluded) {
			this.owned = owned;
			this.collection = collection;
			this.slayerXp = slayerXp;
			this.hotmTier = hotmTier;
			this.coinsKnown = coinsKnown;
			this.coins = coins;
			this.inventoryIncluded = inventoryIncluded;
		}
	}

	private static final class FetchOutcome {
		private final ApiData data;
		private final String error;

		private FetchOutcome(ApiData data, String error) {
			this.data = data;
			this.error = error;
		}

		private static FetchOutcome error(String message) {
			return new FetchOutcome(null, message);
		}
	}
}
