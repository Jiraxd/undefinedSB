package dev.undefinedsb.client.drops;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.config.UndefinedConfig;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropRegistry;

import net.minecraft.client.Minecraft;

public final class DropValueManager {
	public static final DropValueManager INSTANCE = new DropValueManager();

	private static final String BAZAAR_URL = "https://api.hypixel.net/v2/skyblock/bazaar";
	private static final String HYPIXEL_ITEMS_URL = "https://api.hypixel.net/v2/resources/skyblock/items";
	private static final String COFLNET_URL = "https://sky.coflnet.com/api/item/price/%s/current";
	private static final String CACHE_FILE = UndefinedSB.MOD_ID + "-prices.json";
	private static final String ITEMS_CACHE_FILE = UndefinedSB.MOD_ID + "-items.json";
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();
	private final AtomicBoolean refreshing = new AtomicBoolean();
	private volatile Map<String, Long> cachedPrices = Map.of();
	private volatile ItemIndex itemIndex = ItemIndex.EMPTY;
	private volatile long lastUpdatedMillis;
	private volatile boolean lastRefreshFailed;

	private DropValueManager() {
	}

	public void loadCache() {
		this.loadPriceCache();
		this.loadItemCache();
		this.applyPriceSource();
	}

	private void loadPriceCache() {
		Path file = cacheFile();

		if (!Files.isRegularFile(file)) {
			return;
		}

		try {
			JsonElement rootElement = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));

			if (!rootElement.isJsonObject()) {
				return;
			}

			JsonObject root = rootElement.getAsJsonObject();
			long updatedAt = root.has("updatedAt") ? root.get("updatedAt").getAsLong() : 0L;
			Map<String, Long> prices = new LinkedHashMap<>();
			JsonElement pricesElement = root.get("prices");

			if (pricesElement != null && pricesElement.isJsonObject()) {
				for (Map.Entry<String, JsonElement> entry : pricesElement.getAsJsonObject().entrySet()) {
					try {
						long value = entry.getValue().getAsLong();

						if (value > 0) {
							prices.put(entry.getKey(), value);
						}
					} catch (RuntimeException e) {
						UndefinedSB.LOGGER.warn("Ignoring invalid cached price for {}", entry.getKey());
					}
				}
			}

			this.cachedPrices = Map.copyOf(prices);
			this.lastUpdatedMillis = updatedAt;
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Failed to read price cache", e);
		}
	}

	private void loadItemCache() {
		Path file = itemsCacheFile();

		if (!Files.isRegularFile(file)) {
			return;
		}

		try {
			JsonElement rootElement = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));

			if (!rootElement.isJsonObject()) {
				return;
			}

			JsonElement itemsElement = rootElement.getAsJsonObject().get("items");

			if (itemsElement == null || !itemsElement.isJsonArray()) {
				return;
			}

			List<ItemEntry> entries = new ArrayList<>();

			for (JsonElement element : itemsElement.getAsJsonArray()) {
				if (!element.isJsonObject()) {
					continue;
				}

				JsonObject object = element.getAsJsonObject();
				String id = object.has("id") ? object.get("id").getAsString() : "";
				String name = object.has("name") ? object.get("name").getAsString() : "";
				long npc = object.has("npc") ? object.get("npc").getAsLong() : 0L;

				if (!id.isBlank()) {
					entries.add(new ItemEntry(id, name, Math.max(0L, npc)));
				}
			}

			this.itemIndex = ItemIndex.from(entries);
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Failed to read item cache", e);
		}
	}

	public void refreshIfEnabled() {
		if (UndefinedSBConfig.RARE_DROP_REFRESH_ON_STARTUP.get()) {
			this.refreshAsync(null);
		}
	}

	public void applyPriceSource() {
		boolean useNpc = UndefinedSBConfig.PRICE_USE_NPC.get();
		Map<String, Long> applied = new LinkedHashMap<>();

		for (DropDefinition drop : DropRegistry.INSTANCE.drops()) {
			long value = this.priceForDrop(drop, useNpc);

			if (value > 0) {
				applied.put(drop.priceKey(), value);
			}
		}

		if (!applied.isEmpty()) {
			DropRegistry.INSTANCE.applyPrices(applied);
		}
	}

	private long priceForDrop(DropDefinition drop, boolean useNpc) {
		long market = this.cachedPrices.getOrDefault(drop.priceKey(), 0L);

		if (market <= 0) {
			market = drop.value();
		}

		if (useNpc) {
			String normalizedName = DropRegistry.normalize(drop.name());
			long npc = this.itemIndex.npcByName().getOrDefault(normalizedName, 0L);

			if (npc <= 0) {
				npc = this.itemIndex.npcById().getOrDefault(drop.priceKey(), 0L);
			}

			if (npc > 0) {
				return npc;
			}
		}

		return market;
	}

	public long priceForItemName(String rawName) {
		if (rawName == null || rawName.isBlank()) {
			return 0L;
		}

		String normalized = DropRegistry.normalize(rawName);
		String id = this.itemIndex.idByName().get(normalized);

		if (UndefinedSBConfig.PRICE_USE_NPC.get()) {
			long npc = this.itemIndex.npcByName().getOrDefault(normalized, 0L);

			if (npc <= 0 && id != null) {
				npc = this.itemIndex.npcById().getOrDefault(id, 0L);
			}

			if (npc > 0) {
				return npc;
			}
		}

		DropDefinition drop = DropRegistry.INSTANCE.find(rawName);

		if (drop != null) {
			long price = this.cachedPrices.getOrDefault(drop.priceKey(), 0L);

			if (price > 0) {
				return price;
			}
		}

		if (id != null) {
			long price = this.cachedPrices.getOrDefault(id, 0L);

			if (price > 0) {
				return price;
			}
		}

		return 0L;
	}

	public String priceSourceLabel() {
		return UndefinedSBConfig.PRICE_USE_NPC.get() ? "NPC" : "Bazaar";
	}

	public boolean refreshAsync(Runnable onComplete) {
		if (!this.refreshing.compareAndSet(false, true)) {
			return false;
		}

		Thread thread = new Thread(() -> {
			boolean pricesSuccess = false;
			boolean itemsSuccess = false;
			Map<String, Long> marketFetched = new LinkedHashMap<>();
			ItemIndex fetchedItems = null;

			try {
				try {
					marketFetched.putAll(this.fetchBazaarAll());
				} catch (Exception e) {
					UndefinedSB.LOGGER.warn("Bazaar price request failed: {}", e.toString());
				}

				Set<String> needed = new LinkedHashSet<>(DropRegistry.INSTANCE.priceKeys().keySet());
				List<String> remaining = new ArrayList<>();

				for (String key : needed) {
					if (!marketFetched.containsKey(key)) {
						remaining.add(key);
					}
				}

				if (!remaining.isEmpty()) {
					this.fetchCoflnet(remaining, marketFetched);
				}

				if (!marketFetched.isEmpty()) {
					pricesSuccess = true;
				}

				try {
					fetchedItems = this.fetchHypixelItems();

					if (fetchedItems != null && !fetchedItems.entries().isEmpty()) {
						itemsSuccess = true;
					}
				} catch (Exception e) {
					UndefinedSB.LOGGER.warn("Hypixel item data request failed: {}", e.toString());
				}

				Map<String, Long> merged = new LinkedHashMap<>(this.cachedPrices);
				merged.putAll(marketFetched);
				Map<String, Long> snapshot = Map.copyOf(merged);

				if (pricesSuccess) {
					this.savePriceCache(snapshot);
				}

				if (itemsSuccess) {
					this.saveItemCache(fetchedItems);
				}

				boolean finalPricesSuccess = pricesSuccess;
				boolean finalItemsSuccess = itemsSuccess;
				ItemIndex finalItems = fetchedItems;
				Minecraft.getInstance().execute(() -> {
					if (finalPricesSuccess) {
						this.cachedPrices = snapshot;
						this.lastUpdatedMillis = System.currentTimeMillis();
					}

					if (finalItemsSuccess && finalItems != null) {
						this.itemIndex = finalItems;
					}

					if (finalPricesSuccess || finalItemsSuccess) {
						this.applyPriceSource();
						this.lastRefreshFailed = false;
					} else {
						this.lastRefreshFailed = true;
						DropRegistry.INSTANCE.notifyValuesChanged();
					}

					this.refreshing.set(false);

					if (onComplete != null) {
						onComplete.run();
					}
				});
			} catch (Exception e) {
				UndefinedSB.LOGGER.warn("Rare drop price refresh failed: {}", e.toString());
				Minecraft.getInstance().execute(() -> {
					DropRegistry.INSTANCE.notifyValuesChanged();
					this.lastRefreshFailed = true;
					this.refreshing.set(false);

					if (onComplete != null) {
						onComplete.run();
					}
				});
			}
		}, "undefinedSB-price-refresh");
		thread.setDaemon(true);
		thread.start();
		return true;
	}

	private Map<String, Long> fetchBazaarAll() throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create(BAZAAR_URL))
				.timeout(Duration.ofSeconds(15))
				.header("User-Agent", "undefinedSB/1.0 (Fabric mod)")
				.GET()
				.build();
		HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString());

		if (response.statusCode() != 200) {
			throw new IllegalStateException("HTTP " + response.statusCode());
		}

		JsonElement rootElement = JsonParser.parseString(response.body());

		if (!rootElement.isJsonObject()) {
			return Map.of();
		}

		JsonElement productsElement = rootElement.getAsJsonObject().get("products");

		if (productsElement == null || !productsElement.isJsonObject()) {
			return Map.of();
		}

		Map<String, Long> prices = new HashMap<>();
		JsonObject products = productsElement.getAsJsonObject();

		for (Map.Entry<String, JsonElement> entry : products.entrySet()) {
			if (!entry.getValue().isJsonObject()) {
				continue;
			}

			JsonElement quickElement = entry.getValue().getAsJsonObject().get("quick_status");

			if (quickElement == null || !quickElement.isJsonObject()) {
				continue;
			}

			JsonObject quick = quickElement.getAsJsonObject();
			double sell = number(quick, "sellPrice");
			double buy = number(quick, "buyPrice");
			double price = sell > 0.0 ? sell : buy;

			if (price > 0.0) {
				prices.put(entry.getKey(), Math.round(price));
			}
		}

		return prices;
	}

	private ItemIndex fetchHypixelItems() throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create(HYPIXEL_ITEMS_URL))
				.timeout(Duration.ofSeconds(35))
				.header("User-Agent", "undefinedSB/1.0 (Fabric mod)")
				.GET()
				.build();
		HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString());

		if (response.statusCode() != 200) {
			throw new IllegalStateException("HTTP " + response.statusCode());
		}

		JsonElement rootElement = JsonParser.parseString(response.body());

		if (!rootElement.isJsonObject()) {
			return null;
		}

		JsonElement itemsElement = rootElement.getAsJsonObject().get("items");

		if (itemsElement == null || !itemsElement.isJsonArray()) {
			return null;
		}

		List<ItemEntry> entries = new ArrayList<>();

		for (JsonElement element : itemsElement.getAsJsonArray()) {
			if (!element.isJsonObject()) {
				continue;
			}

			JsonObject object = element.getAsJsonObject();
			String id = text(object, "id", "");
			String name = text(object, "name", "");

			if (id.isBlank() || name.isBlank()) {
				continue;
			}

			long npc = 0L;
			JsonElement npcElement = object.get("npc_sell_price");

			if (npcElement != null && npcElement.isJsonPrimitive()) {
				try {
					npc = Math.max(0L, Math.round(npcElement.getAsDouble()));
				} catch (RuntimeException ignored) {
				}
			}

			entries.add(new ItemEntry(id, name, npc));
		}

		return ItemIndex.from(entries);
	}

	private void fetchCoflnet(List<String> keys, Map<String, Long> prices) {
		int threads = Math.min(6, keys.size());
		ExecutorService executor = Executors.newFixedThreadPool(threads);

		try {
			List<Callable<String[]>> tasks = new ArrayList<>();

			for (String key : keys) {
				tasks.add(() -> this.fetchCoflnetPrice(key));
			}

			List<Future<String[]>> futures = executor.invokeAll(tasks, 25, TimeUnit.SECONDS);

			for (Future<String[]> future : futures) {
				if (future.isCancelled() || !future.isDone()) {
					continue;
				}

				try {
					String[] result = future.get();

					if (result != null) {
						prices.put(result[0], Long.parseLong(result[1]));
					}
				} catch (Exception e) {
					UndefinedSB.LOGGER.debug("Coflnet price lookup failed", e);
				}
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			executor.shutdownNow();
		}
	}

	private String[] fetchCoflnetPrice(String key) {
		try {
			String encoded = URLEncoder.encode(key, StandardCharsets.UTF_8);
			HttpRequest request = HttpRequest.newBuilder(URI.create(COFLNET_URL.formatted(encoded)))
					.timeout(Duration.ofSeconds(6))
					.header("User-Agent", "undefinedSB/1.0 (Fabric mod)")
					.GET()
					.build();
			HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString());

			if (response.statusCode() != 200) {
				return null;
			}

			JsonElement rootElement = JsonParser.parseString(response.body());

			if (!rootElement.isJsonObject()) {
				return null;
			}

			JsonObject root = rootElement.getAsJsonObject();
			double sell = number(root, "sell");
			double buy = number(root, "buy");
			double price = sell > 0.0 ? sell : buy;

			if (price <= 0.0) {
				return null;
			}

			return new String[]{key, Long.toString(Math.round(price))};
		} catch (Exception e) {
			return null;
		}
	}

	private static String text(JsonObject object, String key, String fallback) {
		JsonElement element = object.get(key);
		return element != null && element.isJsonPrimitive() ? element.getAsString() : fallback;
	}

	private static double number(JsonObject object, String key) {
		try {
			JsonElement element = object.get(key);
			return element != null && element.isJsonPrimitive() ? element.getAsDouble() : 0.0;
		} catch (RuntimeException e) {
			return 0.0;
		}
	}

	private void savePriceCache(Map<String, Long> prices) {
		try {
			JsonObject root = new JsonObject();
			root.addProperty("updatedAt", System.currentTimeMillis());
			JsonObject pricesObject = new JsonObject();

			for (Map.Entry<String, Long> entry : prices.entrySet()) {
				pricesObject.addProperty(entry.getKey(), entry.getValue());
			}

			root.add("prices", pricesObject);
			writeFile(cacheFile(), new GsonBuilder().setPrettyPrinting().create().toJson(root));
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Failed to save price cache", e);
		}
	}

	private void saveItemCache(ItemIndex index) {
		try {
			JsonObject root = new JsonObject();
			root.addProperty("updatedAt", System.currentTimeMillis());
			JsonArray items = new JsonArray();

			for (ItemEntry entry : index.entries()) {
				JsonObject object = new JsonObject();
				object.addProperty("id", entry.id());
				object.addProperty("name", entry.name());
				object.addProperty("npc", entry.npc());
				items.add(object);
			}

			root.add("items", items);
			writeFile(itemsCacheFile(), new GsonBuilder().create().toJson(root));
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Failed to save item cache", e);
		}
	}

	private static void writeFile(Path file, String content) throws Exception {
		if (file.getParent() != null) {
			Files.createDirectories(file.getParent());
		}

		Files.writeString(file, content, StandardCharsets.UTF_8);
	}

	private Path cacheFile() {
		return UndefinedConfig.INSTANCE.configDir().resolve(CACHE_FILE);
	}

	private Path itemsCacheFile() {
		return UndefinedConfig.INSTANCE.configDir().resolve(ITEMS_CACHE_FILE);
	}

	public boolean isRefreshing() {
		return this.refreshing.get();
	}

	public boolean lastRefreshFailed() {
		return this.lastRefreshFailed;
	}

	public long lastUpdatedMillis() {
		return this.lastUpdatedMillis;
	}

	public String statusText() {
		if (this.refreshing.get()) {
			return "Refreshing values...";
		}

		if (this.lastRefreshFailed) {
			return "Refresh failed - using cached values";
		}

		if (this.lastUpdatedMillis > 0L) {
			return "Values updated " + TIME_FORMAT.format(Instant.ofEpochMilli(this.lastUpdatedMillis).atZone(ZoneId.systemDefault()));
		}

		return "Using bundled values";
	}

	private record ItemEntry(String id, String name, long npc) {
	}

	private record ItemIndex(List<ItemEntry> entries, Map<String, Long> npcById, Map<String, Long> npcByName, Map<String, String> idByName) {
		private static final ItemIndex EMPTY = new ItemIndex(List.of(), Map.of(), Map.of(), Map.of());

		private static ItemIndex from(List<ItemEntry> entries) {
			Map<String, Long> npcById = new HashMap<>();
			Map<String, Long> npcByName = new HashMap<>();
			Map<String, String> idByName = new HashMap<>();

			for (ItemEntry entry : entries) {
				String normalized = DropRegistry.normalize(entry.name());

				if (!normalized.isEmpty()) {
					idByName.put(normalized, entry.id());

					if (entry.npc() > 0) {
						npcByName.put(normalized, entry.npc());
					}
				}

				if (entry.npc() > 0) {
					npcById.put(entry.id(), entry.npc());
				}
			}

			return new ItemIndex(List.copyOf(entries), Map.copyOf(npcById), Map.copyOf(npcByName), Map.copyOf(idByName));
		}
	}
}
