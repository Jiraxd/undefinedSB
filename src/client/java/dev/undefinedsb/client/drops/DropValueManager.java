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
import java.util.LinkedHashMap;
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
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.config.UndefinedConfig;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.drops.DropRegistry;

import net.minecraft.client.Minecraft;

public final class DropValueManager {
	public static final DropValueManager INSTANCE = new DropValueManager();

	private static final String BAZAAR_URL = "https://api.hypixel.net/v2/skyblock/bazaar";
	private static final String COFLNET_URL = "https://sky.coflnet.com/api/item/price/%s/current";
	private static final String CACHE_FILE = UndefinedSB.MOD_ID + "-prices.json";
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();
	private final AtomicBoolean refreshing = new AtomicBoolean();
	private volatile Map<String, Long> cachedPrices = Map.of();
	private volatile long lastUpdatedMillis;
	private volatile boolean lastRefreshFailed;

	private DropValueManager() {
	}

	public void loadCache() {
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
			DropRegistry.INSTANCE.applyPrices(prices);
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Failed to read price cache", e);
		}
	}

	public void refreshIfEnabled() {
		if (UndefinedSBConfig.RARE_DROP_REFRESH_ON_STARTUP.get()) {
			this.refreshAsync(null);
		}
	}

	public boolean refreshAsync(Runnable onComplete) {
		if (!this.refreshing.compareAndSet(false, true)) {
			return false;
		}

		Thread thread = new Thread(() -> {
			boolean success = false;
			Map<String, Long> fetched = Map.of();

			try {
				fetched = this.fetchPrices();

				if (!fetched.isEmpty()) {
					Map<String, Long> merged = new LinkedHashMap<>(this.cachedPrices);
					merged.putAll(fetched);
					Map<String, Long> snapshot = Map.copyOf(merged);
					this.cachedPrices = snapshot;
					this.saveCache(snapshot);
					long now = System.currentTimeMillis();
					Map<String, Long> applied = snapshot;
					Minecraft.getInstance().execute(() -> {
						DropRegistry.INSTANCE.applyPrices(applied);
						this.lastUpdatedMillis = now;
						this.lastRefreshFailed = false;
					});
					success = true;
				}
			} catch (Exception e) {
				UndefinedSB.LOGGER.warn("Rare drop price refresh failed: {}", e.toString());
			}

			boolean ok = success;
			Minecraft.getInstance().execute(() -> {
				if (!ok) {
					DropRegistry.INSTANCE.notifyValuesChanged();
					this.lastRefreshFailed = true;
				}

				this.refreshing.set(false);

				if (onComplete != null) {
					onComplete.run();
				}
			});
		}, "undefinedSB-price-refresh");
		thread.setDaemon(true);
		thread.start();
		return true;
	}

	private Map<String, Long> fetchPrices() throws Exception {
		Set<String> keys = DropRegistry.INSTANCE.priceKeys().keySet();
		Map<String, Long> prices = new LinkedHashMap<>();

		if (keys.isEmpty()) {
			return prices;
		}

		try {
			this.fetchBazaar(keys, prices);
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Bazaar price request failed: {}", e.toString());
		}

		List<String> remaining = new ArrayList<>();

		for (String key : keys) {
			if (!prices.containsKey(key)) {
				remaining.add(key);
			}
		}

		if (!remaining.isEmpty()) {
			this.fetchCoflnet(remaining, prices);
		}

		return prices;
	}

	private void fetchBazaar(Set<String> keys, Map<String, Long> prices) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create(BAZAAR_URL))
				.timeout(Duration.ofSeconds(15))
				.header("User-Agent", "undefinedSB/1.0 (Fabric mod)")
				.GET()
				.build();
		HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString());

		if (response.statusCode() != 200) {
			UndefinedSB.LOGGER.warn("Bazaar price request returned HTTP {}", response.statusCode());
			return;
		}

		JsonElement rootElement = JsonParser.parseString(response.body());

		if (!rootElement.isJsonObject()) {
			return;
		}

		JsonElement productsElement = rootElement.getAsJsonObject().get("products");

		if (productsElement == null || !productsElement.isJsonObject()) {
			return;
		}

		JsonObject products = productsElement.getAsJsonObject();

		for (String key : keys) {
			JsonElement productElement = products.get(key);

			if (productElement == null || !productElement.isJsonObject()) {
				continue;
			}

			JsonElement quickElement = productElement.getAsJsonObject().get("quick_status");

			if (quickElement == null || !quickElement.isJsonObject()) {
				continue;
			}

			JsonObject quick = quickElement.getAsJsonObject();
			double sell = number(quick, "sellPrice");
			double buy = number(quick, "buyPrice");
			double price = sell > 0.0 ? sell : buy;

			if (price > 0.0) {
				prices.put(key, Math.round(price));
			}
		}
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

	private static double number(JsonObject object, String key) {
		try {
			JsonElement element = object.get(key);
			return element != null && element.isJsonPrimitive() ? element.getAsDouble() : 0.0;
		} catch (RuntimeException e) {
			return 0.0;
		}
	}

	private void saveCache(Map<String, Long> prices) {
		try {
			Path file = cacheFile();

			if (file.getParent() != null) {
				Files.createDirectories(file.getParent());
			}

			JsonObject root = new JsonObject();
			root.addProperty("updatedAt", System.currentTimeMillis());
			JsonObject pricesObject = new JsonObject();

			for (Map.Entry<String, Long> entry : prices.entrySet()) {
				pricesObject.addProperty(entry.getKey(), entry.getValue());
			}

			root.add("prices", pricesObject);
			Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root), StandardCharsets.UTF_8);
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Failed to save price cache", e);
		}
	}

	private Path cacheFile() {
		return UndefinedConfig.INSTANCE.configDir().resolve(CACHE_FILE);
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
}
