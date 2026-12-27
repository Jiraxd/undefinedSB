package dev.undefinedsb.client.party;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.config.UndefinedConfig;
import dev.undefinedsb.config.UndefinedSBConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;

public final class PartyProfileService {
	public static final PartyProfileService INSTANCE = new PartyProfileService();

	private static final String UUID_URL = "https://api.mojang.com/users/profiles/minecraft/";
	private static final String SESSION_URL = "https://sessionserver.mojang.com/session/minecraft/profile/";
	private static final String HYPIXEL_PROFILES_URL = "https://api.hypixel.net/v2/skyblock/profiles?uuid=";
	private static final String CACHE_FILE = "undefinedsb-party-cache.json";
	private static final String USER_AGENT = "undefinedSB/0.1.0 (Fabric)";

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();
	private final ExecutorService executor = Executors.newFixedThreadPool(4, runnable -> {
		Thread thread = new Thread(runnable, "undefinedsb-party-scan");
		thread.setDaemon(true);
		return thread;
	});
	private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
	private final Map<String, PartyMemberProfile> profiles = new ConcurrentHashMap<>();
	private final Map<String, Supplier<PlayerSkin>> skins = new ConcurrentHashMap<>();
	private final java.util.Set<String> resolvedSkins = ConcurrentHashMap.newKeySet();
	private final Map<String, String> uuidCache = new ConcurrentHashMap<>();
	private final Map<String, TextureData> textureCache = new ConcurrentHashMap<>();
	private final List<String> rosterNames = new CopyOnWriteArrayList<>();
	private final java.util.Set<String> inFlight = ConcurrentHashMap.newKeySet();
	private final AtomicBoolean cacheDirty = new AtomicBoolean();
	private final Object uuidLookupLock = new Object();
	private long lastUuidLookupMillis;

	private PartyProfileService() {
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
			JsonObject uuids = root.getAsJsonObject("uuids");

			if (uuids != null) {
				for (Map.Entry<String, JsonElement> entry : uuids.entrySet()) {
					try {
						String uuid = dashUuid(entry.getValue().getAsString());

						if (uuid != null) {
							this.uuidCache.put(key(entry.getKey()), uuid);
						}
					} catch (RuntimeException ignored) {
					}
				}
			}

			JsonObject textures = root.getAsJsonObject("textures");

			if (textures != null) {
				for (Map.Entry<String, JsonElement> entry : textures.entrySet()) {
					try {
						JsonObject texture = entry.getValue().getAsJsonObject();
						String value = texture.get("value").getAsString();
						String signature = texture.has("signature") ? texture.get("signature").getAsString() : "";

						if (!value.isEmpty()) {
							this.textureCache.put(key(entry.getKey()), new TextureData(value, signature));
						}
					} catch (RuntimeException ignored) {
					}
				}
			}
		} catch (Exception e) {
			UndefinedSB.LOGGER.warn("Failed to read party profile cache", e);
		}
	}

	private void saveCache() {
		JsonObject root = new JsonObject();
		JsonObject uuids = new JsonObject();
		JsonObject textures = new JsonObject();

		for (Map.Entry<String, String> entry : this.uuidCache.entrySet()) {
			uuids.addProperty(entry.getKey(), entry.getValue());
		}

		for (Map.Entry<String, TextureData> entry : this.textureCache.entrySet()) {
			JsonObject texture = new JsonObject();
			texture.addProperty("value", entry.getValue().value());
			texture.addProperty("signature", entry.getValue().signature());
			textures.add(entry.getKey(), texture);
		}

		root.add("uuids", uuids);
		root.add("textures", textures);

		try {
			Path file = cacheFile();

			if (file.getParent() != null) {
				Files.createDirectories(file.getParent());
			}

			Files.writeString(file, this.gson.toJson(root), StandardCharsets.UTF_8);
		} catch (IOException e) {
			UndefinedSB.LOGGER.warn("Failed to save party profile cache", e);
		}
	}

	private static Path cacheFile() {
		return UndefinedConfig.INSTANCE.configDir().resolve(CACHE_FILE);
	}

	public PartyMemberProfile profile(String name) {
		return name == null ? null : this.profiles.get(key(name));
	}

	public Supplier<PlayerSkin> skin(String name) {
		if (name == null) {
			return () -> DefaultPlayerSkin.get(UUID.randomUUID());
		}

		String key = key(name);
		Supplier<PlayerSkin> supplier = this.skins.get(key);

		if (supplier != null) {
			return supplier;
		}

		UUID fallback = offlineUuid(name);
		return () -> DefaultPlayerSkin.get(fallback);
	}

	public boolean isLoading(String name) {
		return name != null && this.inFlight.contains(key(name));
	}

	public boolean anyLoading() {
		return !this.inFlight.isEmpty();
	}

	public void onRosterChanged(List<PartyMember> members) {
		List<String> names = new ArrayList<>();

		for (PartyMember member : members) {
			names.add(member.name());
		}

		this.rosterNames.clear();
		this.rosterNames.addAll(names);

		for (String name : names) {
			this.refreshMember(name, false);
		}
	}

	public void refreshAll(boolean force) {
		for (String name : List.copyOf(this.rosterNames)) {
			this.refreshMember(name, force);
		}
	}

	public void refreshMember(String name, boolean force) {
		if (name == null || name.isBlank()) {
			return;
		}

		String key = key(name);
		Minecraft client = Minecraft.getInstance();
		PlayerInfo playerInfo = client.getConnection() == null ? null : client.getConnection().getPlayerInfo(name);
		String knownUuid = playerInfo != null ? playerInfo.getProfile().id().toString() : this.uuidCache.get(key);
		String apiKey = UndefinedSBConfig.PARTY_API_KEY.get().trim();
		PartyMemberProfile existing = this.profiles.get(key);

		if (this.inFlight.contains(key)) {
			return;
		}

		if (!force && existing != null) {
			long age = System.currentTimeMillis() - existing.updatedAt();

			switch (existing.status()) {
				case LOADING -> {
					return;
				}
				case READY -> {
					if (age < 45_000L) {
						return;
					}
				}
				case NO_API_KEY -> {
					if (apiKey.isEmpty()) {
						return;
					}
				}
				case KEY_INVALID, RATE_LIMITED, ERROR -> {
					if (age < 15_000L) {
						return;
					}
				}
				case NOT_FOUND -> {
					if (age < 120_000L) {
						return;
					}
				}
			}
		}

		boolean tabSkin = false;
		String effectiveUuid = knownUuid;

		if (playerInfo != null) {
			try {
				playerInfo.getSkin();
				this.skins.put(key, playerInfo::getSkin);
				this.resolvedSkins.add(key);
				tabSkin = true;
				effectiveUuid = playerInfo.getProfile().id().toString();
			} catch (RuntimeException e) {
				UndefinedSB.LOGGER.debug("Could not read tab-list skin for {}", name, e);
			}
		}

		if (!tabSkin) {
			UUID fallbackUuid = parseUuid(effectiveUuid);

			if (fallbackUuid == null) {
				fallbackUuid = offlineUuid(name);
			}

			if (!this.skins.containsKey(key)) {
				UUID finalFallback = fallbackUuid;
				this.skins.put(key, () -> DefaultPlayerSkin.get(finalFallback));
			}
		}

		if (existing == null) {
			this.profiles.put(key, PartyMemberProfile.loading(name, effectiveUuid == null ? "" : effectiveUuid));
		}

		this.inFlight.add(key);
		String capturedUuid = knownUuid;
		boolean capturedTabSkin = tabSkin;
		String capturedApiKey = apiKey;

		try {
			this.executor.submit(() -> {
				FetchResult result;

				try {
					result = this.fetch(name, capturedUuid, capturedTabSkin, capturedApiKey);
				} catch (RuntimeException e) {
					UndefinedSB.LOGGER.debug("Unexpected party scan error for {}", name, e);
					result = new FetchResult(name, capturedUuid, null, capturedTabSkin, PartyMemberProfile.pending(name, capturedUuid == null ? "" : capturedUuid, PartyMemberProfile.Status.ERROR, "Unexpected error while scanning this player."));
				}

				FetchResult finalResult = result;
				client.execute(() -> this.applyResult(finalResult));
			});
		} catch (RuntimeException e) {
			this.inFlight.remove(key);
			this.profiles.put(key, PartyMemberProfile.pending(name, effectiveUuid == null ? "" : effectiveUuid, PartyMemberProfile.Status.ERROR, "Could not start profile scan."));
		}
	}

	private FetchResult fetch(String name, String knownUuid, boolean tabSkin, String apiKey) {
		String key = key(name);
		String uuid = knownUuid != null && parseUuid(knownUuid) != null ? knownUuid : this.uuidCache.get(key);
		boolean changed = false;

		if (uuid == null) {
			try {
				uuid = this.fetchMojangUuid(name);
			} catch (LookupException e) {
				return new FetchResult(name, "", null, tabSkin, PartyMemberProfile.pending(name, "", PartyMemberProfile.Status.ERROR, e.getMessage()));
			}

			if (uuid == null) {
				return new FetchResult(name, "", null, tabSkin, PartyMemberProfile.pending(name, "", PartyMemberProfile.Status.NOT_FOUND, "Player not found on Mojang."));
			}

			this.uuidCache.put(key, uuid);
			changed = true;
		} else if (!uuid.equals(this.uuidCache.get(key))) {
			this.uuidCache.put(key, uuid);
			changed = true;
		}

		TextureData texture = this.textureCache.get(key);

		if (!tabSkin && texture == null) {
			texture = this.fetchTexture(uuid);

			if (texture != null) {
				this.textureCache.put(key, texture);
				changed = true;
			}
		}

		if (changed) {
			this.cacheDirty.set(true);
		}

		if (apiKey.isEmpty()) {
			PartyMemberProfile profile = PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.NO_API_KEY, "Set your Hypixel API key in Party Checker config to scan gear, pets, MP and inventories.");
			return new FetchResult(name, uuid, texture, tabSkin, profile);
		}

		try {
			HttpRequest request = HttpRequest.newBuilder(URI.create(HYPIXEL_PROFILES_URL + URLEncoder.encode(uuid, StandardCharsets.UTF_8)))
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
					return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.ERROR, "Hypixel API returned an unreadable response."));
				}

				if (root.has("success") && root.get("success").isJsonPrimitive() && !root.get("success").getAsBoolean()) {
					String cause = stringValue(root, "cause", "Hypixel API request failed.");
					return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.ERROR, cause));
				}

				try {
					PartyMemberProfile profile = SkyBlockProfileParser.parse(name, uuid, root);
					return new FetchResult(name, uuid, texture, tabSkin, profile);
				} catch (IllegalArgumentException e) {
					return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.NOT_FOUND, e.getMessage() == null ? "No SkyBlock profile found." : e.getMessage()));
				}
			}

			String cause = parseCause(body);

			if (response.statusCode() == 401 || response.statusCode() == 403) {
				return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.KEY_INVALID, cause == null || cause.isBlank() ? "Hypixel rejected the API key. Check it in Party Checker config." : cause));
			}

			if (response.statusCode() == 429) {
				return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.RATE_LIMITED, "Hypixel API rate limit reached. Wait a moment and press Refresh."));
			}

			if (response.statusCode() == 404) {
				return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.NOT_FOUND, "Player has no SkyBlock profiles."));
			}

			return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.ERROR, "Hypixel API returned HTTP " + response.statusCode() + (cause == null || cause.isBlank() ? "" : ": " + cause)));
		} catch (HttpTimeoutException e) {
			return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.ERROR, "Hypixel API request timed out."));
		} catch (IOException e) {
			return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.ERROR, "Network error while contacting Hypixel API."));
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.ERROR, "Profile scan was cancelled."));
		} catch (RuntimeException e) {
			UndefinedSB.LOGGER.debug("Failed to scan party member {}", name, e);
			return new FetchResult(name, uuid, texture, tabSkin, PartyMemberProfile.pending(name, uuid, PartyMemberProfile.Status.ERROR, "Failed to read profile data from Hypixel API."));
		}
	}

	private void applyResult(FetchResult result) {
		String key = key(result.name());
		this.inFlight.remove(key);

		if (result.uuid() != null && !result.uuid().isBlank()) {
			this.uuidCache.put(key, result.uuid());
		}

		if (result.texture() != null) {
			this.textureCache.put(key, result.texture());
		}

		if (!result.tabSkin() && result.texture() != null && result.uuid() != null && !result.uuid().isBlank()) {
			UUID uuid = parseUuid(result.uuid());

			if (uuid != null) {
				try {
					GameProfile profile = new GameProfile(uuid, result.name());
					Property property = result.texture().signature() == null || result.texture().signature().isEmpty()
							? new Property("textures", result.texture().value())
							: new Property("textures", result.texture().value(), result.texture().signature());
					profile.properties().put("textures", property);
					Supplier<PlayerSkin> lookup = Minecraft.getInstance().getSkinManager().createLookup(profile, false);
					this.skins.put(key, lookup);
					this.resolvedSkins.add(key);
				} catch (RuntimeException e) {
					UndefinedSB.LOGGER.debug("Failed to prepare skin for {}", result.name(), e);
				}
			}
		} else if (!result.tabSkin() && result.uuid() != null && !result.uuid().isBlank() && !this.resolvedSkins.contains(key)) {
			UUID uuid = parseUuid(result.uuid());

			if (uuid != null) {
				UUID finalUuid = uuid;
				this.skins.put(key, () -> DefaultPlayerSkin.get(finalUuid));
			}
		}

		if (result.profile() != null) {
			this.profiles.put(key, result.profile());
		}

		if (this.cacheDirty.getAndSet(false)) {
			this.saveCache();
		}
	}

	private String fetchMojangUuid(String name) {
		synchronized (this.uuidLookupLock) {
			long wait = 350L - (System.currentTimeMillis() - this.lastUuidLookupMillis);

			if (wait > 0L) {
				try {
					Thread.sleep(wait);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					throw new LookupException("UUID lookup was cancelled.");
				}
			}

			this.lastUuidLookupMillis = System.currentTimeMillis();

			try {
				String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8);
				HttpRequest request = HttpRequest.newBuilder(URI.create(UUID_URL + encoded))
						.header("Accept", "application/json")
						.header("User-Agent", USER_AGENT)
						.timeout(Duration.ofSeconds(12))
						.GET()
						.build();
				HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

				if (response.statusCode() == 200) {
					JsonObject root = parseObject(response.body());
					String id = root == null ? null : stringValue(root, "id", null);
					return dashUuid(id);
				}

				if (response.statusCode() == 204 || response.statusCode() == 404) {
					return null;
				}

				if (response.statusCode() == 429) {
					throw new LookupException("Mojang UUID lookup is rate limited. Try again shortly.");
				}

				throw new LookupException("Mojang UUID lookup failed (HTTP " + response.statusCode() + ").");
			} catch (HttpTimeoutException e) {
				throw new LookupException("Mojang UUID lookup timed out.");
			} catch (IOException e) {
				throw new LookupException("Network error while looking up player UUID.");
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new LookupException("UUID lookup was cancelled.");
			}
		}
	}

	private TextureData fetchTexture(String uuid) {
		try {
			String compact = uuid.replace("-", "");
			HttpRequest request = HttpRequest.newBuilder(URI.create(SESSION_URL + URLEncoder.encode(compact, StandardCharsets.UTF_8)))
					.header("Accept", "application/json")
					.header("User-Agent", USER_AGENT)
					.timeout(Duration.ofSeconds(12))
					.GET()
					.build();
			HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

			if (response.statusCode() != 200) {
				return null;
			}

			JsonObject root = parseObject(response.body());

			if (root == null || !root.has("properties") || !root.get("properties").isJsonArray()) {
				return null;
			}

			for (JsonElement element : root.getAsJsonArray("properties")) {
				if (!element.isJsonObject()) {
					continue;
				}

				JsonObject property = element.getAsJsonObject();
				String name = stringValue(property, "name", "");
				String value = stringValue(property, "value", "");

				if ("textures".equals(name) && !value.isEmpty()) {
					String signature = stringValue(property, "signature", "");
					return new TextureData(value, signature);
				}
			}
		} catch (Exception e) {
			UndefinedSB.LOGGER.debug("Failed to fetch skin texture for {}", uuid, e);
		}

		return null;
	}

	private static JsonObject parseObject(String body) {
		try {
			JsonElement element = JsonParser.parseString(body == null ? "" : body);
			return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static String parseCause(String body) {
		JsonObject root = parseObject(body);
		return root == null ? null : stringValue(root, "cause", null);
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

	private static String key(String name) {
		return name == null ? "" : name.toLowerCase(Locale.ROOT);
	}

	private static String dashUuid(String raw) {
		if (raw == null) {
			return null;
		}

		String compact = raw.replace("-", "").trim().toLowerCase(Locale.ROOT);

		if (compact.length() != 32 || !compact.matches("[0-9a-f]{32}")) {
			return null;
		}

		return compact.substring(0, 8) + "-" + compact.substring(8, 12) + "-" + compact.substring(12, 16) + "-" + compact.substring(16, 20) + "-" + compact.substring(20);
	}

	private static UUID parseUuid(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}

		try {
			return UUID.fromString(raw);
		} catch (IllegalArgumentException e) {
			String dashed = dashUuid(raw);

			if (dashed == null) {
				return null;
			}

			try {
				return UUID.fromString(dashed);
			} catch (IllegalArgumentException ignored) {
				return null;
			}
		}
	}

	private static UUID offlineUuid(String name) {
		return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
	}

	private record TextureData(String value, String signature) {
	}

	private record FetchResult(String name, String uuid, TextureData texture, boolean tabSkin, PartyMemberProfile profile) {
	}

	private static final class LookupException extends RuntimeException {
		private LookupException(String message) {
			super(message);
		}
	}
}
