package dev.undefinedsb.client.imuseum;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.Estimate;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.EstimateStatus;

public final class IronmanMuseumService {
	public static final IronmanMuseumService INSTANCE = new IronmanMuseumService();

	private static final Comparator<Estimate> ORDER = Comparator
			.comparingInt(IronmanMuseumService::rank)
			.thenComparingDouble(estimate -> estimate.status == EstimateStatus.LIMITED ? 0.0D : estimate.hours)
			.thenComparing(estimate -> estimate.item.name, String.CASE_INSENSITIVE_ORDER);

	private final List<Estimate> estimates = new ArrayList<>();
	private int version;
	private boolean initialized;

	private IronmanMuseumService() {
	}

	public void init() {
		if (this.initialized) {
			return;
		}

		this.initialized = true;
		IronmanMuseumCatalog.INSTANCE.loadBundled();
		IronmanProfileService.INSTANCE.addListener(this::recompute);
	}

	public void refresh(boolean force) {
		this.init();
		IronmanProfileService.INSTANCE.refreshAsync(force);
	}

	public MuseumSnapshot snapshot() {
		return IronmanProfileService.INSTANCE.snapshot();
	}

	public boolean isLoading() {
		return IronmanProfileService.INSTANCE.isLoading();
	}

	public int version() {
		return this.version;
	}

	public List<Estimate> estimates() {
		synchronized (this) {
			return List.copyOf(this.estimates);
		}
	}

	private void recompute() {
		MuseumSnapshot snapshot = IronmanProfileService.INSTANCE.snapshot();
		List<Estimate> computed = new ArrayList<>();

		for (IronmanMuseumCatalog.ItemDef accessory : IronmanMuseumCatalog.INSTANCE.accessories()) {
			Estimate estimate = IronmanMuseumEstimator.INSTANCE.estimate(accessory, snapshot);

			if (estimate != null) {
				computed.add(estimate);
			}
		}

		computed.sort(ORDER);

		synchronized (this) {
			this.estimates.clear();
			this.estimates.addAll(computed);
			this.version++;
		}
	}

	private static int rank(Estimate estimate) {
		return switch (estimate.status) {
			case READY -> 0;
			case CRAFTABLE, OTHER -> 1;
			case LIMITED -> 2;
			case OWNED -> 3;
		};
	}
}
