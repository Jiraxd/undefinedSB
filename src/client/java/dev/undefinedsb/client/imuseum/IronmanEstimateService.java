package dev.undefinedsb.client.imuseum;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.ItemDef;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.Estimate;
import dev.undefinedsb.client.imuseum.IronmanMuseumEstimator.EstimateStatus;

public final class IronmanEstimateService {
	private static final Comparator<Estimate> ORDER = Comparator
			.comparingInt(IronmanEstimateService::rank)
			.thenComparingDouble(estimate -> estimate.status == EstimateStatus.LIMITED ? 0.0D : estimate.hours)
			.thenComparing(estimate -> estimate.item.name, String.CASE_INSENSITIVE_ORDER);

	private final IronmanMuseumCatalog catalog;
	private final List<Estimate> estimates = new ArrayList<>();
	private int version;
	private boolean initialized;

	public IronmanEstimateService(IronmanMuseumCatalog catalog) {
		this.catalog = catalog;
	}

	public IronmanMuseumCatalog catalog() {
		return this.catalog;
	}

	public void init() {
		if (this.initialized) {
			return;
		}

		this.initialized = true;
		this.catalog.loadBundled();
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

	public void notifyProfileChanged() {
		this.recompute();
	}

	private void recompute() {
		MuseumSnapshot snapshot = IronmanProfileService.INSTANCE.snapshot();
		List<Estimate> computed = new ArrayList<>();

		for (ItemDef item : this.catalog.entries()) {
			Estimate estimate = IronmanMuseumEstimator.INSTANCE.estimate(item, snapshot);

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
