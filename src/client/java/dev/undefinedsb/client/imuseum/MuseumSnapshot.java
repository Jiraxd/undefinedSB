package dev.undefinedsb.client.imuseum;

import java.util.Map;
import java.util.Set;

public final class MuseumSnapshot {
	private final Map<String, Integer> owned;
	private final Map<String, Integer> collection;
	private final Map<String, Integer> slayerXp;
	private final int hotmTier;
	private final boolean apiLoaded;
	private final boolean apiKeyConfigured;
	private final boolean coinsKnown;
	private final double coins;
	private final long updatedAt;
	private final String status;
	private final Set<String> completed;

	public MuseumSnapshot(
			Map<String, Integer> owned,
			Map<String, Integer> collection,
			Map<String, Integer> slayerXp,
			int hotmTier,
			boolean apiLoaded,
			boolean apiKeyConfigured,
			boolean coinsKnown,
			double coins,
			long updatedAt,
			String status
	) {
		this(owned, collection, slayerXp, hotmTier, apiLoaded, apiKeyConfigured, coinsKnown, coins, updatedAt, status, Set.of());
	}

	public MuseumSnapshot(
			Map<String, Integer> owned,
			Map<String, Integer> collection,
			Map<String, Integer> slayerXp,
			int hotmTier,
			boolean apiLoaded,
			boolean apiKeyConfigured,
			boolean coinsKnown,
			double coins,
			long updatedAt,
			String status,
			Set<String> completed
	) {
		this.owned = Map.copyOf(owned);
		this.collection = Map.copyOf(collection);
		this.slayerXp = Map.copyOf(slayerXp);
		this.hotmTier = hotmTier;
		this.apiLoaded = apiLoaded;
		this.apiKeyConfigured = apiKeyConfigured;
		this.coinsKnown = coinsKnown;
		this.coins = coins;
		this.updatedAt = updatedAt;
		this.status = status == null ? "" : status;
		this.completed = Set.copyOf(completed);
	}

	public static MuseumSnapshot empty() {
		return new MuseumSnapshot(Map.of(), Map.of(), Map.of(), -1, false, false, false, 0.0D, 0L, "No scan yet");
	}

	public int owned(String id) {
		return id == null ? 0 : this.owned.getOrDefault(id, 0);
	}

	public Map<String, Integer> ownedCounts() {
		return this.owned;
	}

	public int collection(String key) {
		return key == null ? 0 : this.collection.getOrDefault(key, 0);
	}

	public Map<String, Integer> collectionCounts() {
		return this.collection;
	}

	public int slayerXp(String boss) {
		return boss == null ? 0 : this.slayerXp.getOrDefault(boss, 0);
	}

	public Map<String, Integer> slayerXpCounts() {
		return this.slayerXp;
	}

	public int hotmTier() {
		return this.hotmTier;
	}

	public boolean apiLoaded() {
		return this.apiLoaded;
	}

	public boolean apiKeyConfigured() {
		return this.apiKeyConfigured;
	}

	public boolean coinsKnown() {
		return this.coinsKnown;
	}

	public double coins() {
		return this.coins;
	}

	public long updatedAt() {
		return this.updatedAt;
	}

	public String status() {
		return this.status;
	}

	public boolean completed(String id) {
		return id != null && this.completed.contains(id);
	}

	public Set<String> completedIds() {
		return this.completed;
	}
}
