package dev.undefinedsb.client.imuseum;

import java.util.List;

import dev.undefinedsb.config.UndefinedSBConfig;

public final class IronmanFeatures {
	public static final IronmanFeature MUSEUM = new IronmanFeature(
			"museum",
			"Ironman Museum Helper",
			"Ironman Museum",
			"museum items",
			false,
			UndefinedSBConfig.CATEGORY_IRONMAN_HELPERS,
			IronmanMuseumCatalog.MUSEUM,
			new IronmanEstimateService(IronmanMuseumCatalog.MUSEUM),
			UndefinedSBConfig.IMUSEUM_ENABLED,
			UndefinedSBConfig.IMUSEUM_OPEN_ON_MUSEUM,
			UndefinedSBConfig.IMUSEUM_WINDOW_X,
			UndefinedSBConfig.IMUSEUM_WINDOW_Y
	);

	public static final IronmanFeature ACCESSORIES = new IronmanFeature(
			"accessories",
			"Ironman Accessory Helper",
			"Accessory Helper",
			"accessories",
			true,
			UndefinedSBConfig.CATEGORY_IRONMAN_HELPERS,
			IronmanMuseumCatalog.ACCESSORIES,
			new IronmanEstimateService(IronmanMuseumCatalog.ACCESSORIES),
			UndefinedSBConfig.IACCESSORY_ENABLED,
			UndefinedSBConfig.IACCESSORY_OPEN_ON_BAG,
			UndefinedSBConfig.IACCESSORY_WINDOW_X,
			UndefinedSBConfig.IACCESSORY_WINDOW_Y
	);

	public static final List<IronmanFeature> ALL = List.of(MUSEUM, ACCESSORIES);

	private IronmanFeatures() {
	}

	public static void init() {
		for (IronmanFeature feature : ALL) {
			feature.service.init();
		}
	}

	public static void refreshAll(boolean force) {
		IronmanProfileService.INSTANCE.refreshAsync(force);
	}
}
