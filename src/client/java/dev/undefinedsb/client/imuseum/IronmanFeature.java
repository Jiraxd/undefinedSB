package dev.undefinedsb.client.imuseum;

import dev.undefinedsb.config.BooleanOption;
import dev.undefinedsb.config.IntOption;

public final class IronmanFeature {
	public final String id;
	public final String title;
	public final String shortTitle;
	public final String itemPlural;
	public final boolean windowedScreen;
	public final String configCategory;
	public final IronmanMuseumCatalog catalog;
	public final IronmanEstimateService service;
	public final BooleanOption enabled;
	public final BooleanOption openOnScreen;
	public final IntOption windowX;
	public final IntOption windowY;

	public IronmanFeature(
			String id,
			String title,
			String shortTitle,
			String itemPlural,
			boolean windowedScreen,
			String configCategory,
			IronmanMuseumCatalog catalog,
			IronmanEstimateService service,
			BooleanOption enabled,
			BooleanOption openOnScreen,
			IntOption windowX,
			IntOption windowY
	) {
		this.id = id;
		this.title = title;
		this.shortTitle = shortTitle;
		this.itemPlural = itemPlural;
		this.windowedScreen = windowedScreen;
		this.configCategory = configCategory;
		this.catalog = catalog;
		this.service = service;
		this.enabled = enabled;
		this.openOnScreen = openOnScreen;
		this.windowX = windowX;
		this.windowY = windowY;
	}
}
