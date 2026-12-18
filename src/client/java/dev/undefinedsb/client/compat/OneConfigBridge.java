package dev.undefinedsb.client.compat;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.polyfrost.compose.render.PolyColor;
import org.polyfrost.oneconfig.api.config.v1.Config;
import org.polyfrost.oneconfig.api.config.v1.MetaKeys;
import org.polyfrost.oneconfig.api.config.v1.MetaKeysKt;
import org.polyfrost.oneconfig.api.config.v1.Properties;
import org.polyfrost.oneconfig.api.config.v1.Property;
import org.polyfrost.oneconfig.api.config.v1.Tree;
import org.polyfrost.oneconfig.api.config.v1.TreeBuilders;
import org.polyfrost.oneconfig.api.config.v1.Visualizer;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.config.BooleanOption;
import dev.undefinedsb.config.ColorOption;
import dev.undefinedsb.config.ConfigOption;
import dev.undefinedsb.config.IntOption;
import dev.undefinedsb.config.UndefinedConfig;
import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropFormat;
import dev.undefinedsb.drops.DropRegistry;
import dev.undefinedsb.drops.DropSettings;

public final class OneConfigBridge extends Config {
	private static final String CONFIG_ID = UndefinedSB.MOD_ID + "-oneconfig.json";
	private static final String CATEGORY_DROPS = "Rare Drops";

	private final Map<String, Property<?>> optionProperties = new HashMap<>();
	private final Map<String, Property<Boolean>> dropProperties = new HashMap<>();
	private final Map<String, DropDefinition> dropsByProperty = new HashMap<>();
	private final Map<String, DropDefinition> dropsById = new HashMap<>();
	private boolean ready;

	private OneConfigBridge() {
		super(
				CONFIG_ID,
				"/assets/" + UndefinedSB.MOD_ID + "/icon.png",
				UndefinedSB.MOD_NAME,
				Config.Category.HYPIXEL
		);
	}

	public static Runnable init() {
		OneConfigBridge bridge = new OneConfigBridge();
		bridge.preload();
		bridge.attachListeners();
		return bridge::syncAll;
	}

	@Override
	protected Tree makeTree() {
		Tree tree = Tree.tree(CONFIG_ID);
		Set<String> usedIds = new HashSet<>();

		for (ConfigOption<?> option : UndefinedConfig.INSTANCE.options()) {
			String propertyId = uniquePropertyId(option.id(), usedIds);
			Property<?> property = null;

			if (option instanceof BooleanOption bool) {
				property = addSwitch(tree, propertyId, bool.title(), bool.defaultValue(), bool.description(), bool.category(), "General");
			} else if (option instanceof IntOption integer) {
				Property<Integer> numberProperty = Properties.simple(
						propertyId,
						integer.title(),
						integer.description(),
						integer.defaultValue(),
						Integer.class
				);
				MetaKeysKt.set(numberProperty, MetaKeys.VISUALIZER, Visualizer.NumberVisualizer.class);
				MetaKeysKt.set(numberProperty, MetaKeys.CATEGORY, integer.category());
				MetaKeysKt.set(numberProperty, MetaKeys.SUBCATEGORY, "General");
				MetaKeysKt.set(numberProperty, MetaKeys.MIN, integer.min());
				MetaKeysKt.set(numberProperty, MetaKeys.MAX, integer.max());

				if (!integer.unit().isEmpty()) {
					MetaKeysKt.set(numberProperty, MetaKeys.UNIT, integer.unit());
				}

				tree.put(numberProperty);
				property = numberProperty;
			} else if (option instanceof ColorOption color) {
				Property<PolyColor> colorProperty = Properties.simple(
						propertyId,
						color.title(),
						color.description(),
						new PolyColor(color.defaultValue()),
						PolyColor.class
				);
				MetaKeysKt.set(colorProperty, MetaKeys.VISUALIZER, Visualizer.ColorVisualizer.class);
				MetaKeysKt.set(colorProperty, MetaKeys.CATEGORY, color.category());
				MetaKeysKt.set(colorProperty, MetaKeys.SUBCATEGORY, "General");
				tree.put(colorProperty);
				property = colorProperty;
			}

			if (property != null) {
				this.optionProperties.put(option.id(), property);
			}
		}

		for (DropDefinition drop : DropRegistry.INSTANCE.sortedByValue()) {
			String propertyId = uniquePropertyId("drop_" + drop.id().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"), usedIds);
			String description = "Show the animation for " + drop.name()
					+ " (" + DropFormat.compactCoins(drop.value()) + " coins, " + drop.category().label() + ").";
			Property<Boolean> property = addSwitch(
					tree,
					propertyId,
					drop.name(),
					DropSettings.isDefaultEnabled(drop),
					description,
					CATEGORY_DROPS,
					drop.category().label()
			);
			this.dropProperties.put(drop.id(), property);
			this.dropsByProperty.put(propertyId, drop);
			this.dropsById.put(drop.id(), drop);
		}

		return tree;
	}

	@SuppressWarnings("unchecked")
	private static Property<Boolean> addSwitch(Tree tree, String id, String title, boolean defaultValue, String description, String category, String subcategory) {
		try {
			Method method = TreeBuilders.class.getMethod(
					"switch",
					Tree.class,
					String.class,
					String.class,
					boolean.class,
					String.class,
					String.class,
					String.class
			);
			return (Property<Boolean>) method.invoke(null, tree, id, title, defaultValue, description, category, subcategory);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Unable to create OneConfig switch property", e);
		}
	}

	private static String uniquePropertyId(String raw, Set<String> usedIds) {
		String base = raw.replaceAll("[^a-zA-Z0-9_]+", "_");
		String id = base;
		int suffix = 2;

		while (!usedIds.add(id)) {
			id = base + "_" + suffix++;
		}

		return id;
	}

	@Override
	protected void onInitialized(Tree tree) {
		for (ConfigOption<?> option : UndefinedConfig.INSTANCE.options()) {
			Property<?> property = this.optionProperties.get(option.id());

			if (property != null) {
				if (option instanceof ColorOption color) {
					bindColorOption(color, property);
				} else {
					bindOption(option, property);
				}
			}
		}

		for (Map.Entry<String, DropDefinition> entry : this.dropsByProperty.entrySet()) {
			Property<Boolean> property = this.dropProperties.get(entry.getValue().id());
			DropDefinition drop = entry.getValue();

			if (property != null) {
				property.setAsSilently(DropSettings.isEnabled(drop));
				property.addCallback(value -> {
					DropSettings.setEnabled(drop, value);
					return false;
				});
			}
		}

		this.ready = true;
	}

	@SuppressWarnings("unchecked")
	private static <T> void bindOption(ConfigOption<T> option, Property<?> rawProperty) {
		Property<T> property = (Property<T>) rawProperty;
		property.setAsSilently(option.get());
		property.addCallback(value -> {
			option.set(value);
			return false;
		});
	}

	@SuppressWarnings("unchecked")
	private static <T> void writeOption(ConfigOption<T> option, Property<?> rawProperty) {
		if (option instanceof ColorOption color && rawProperty instanceof Property<?> rawColorProperty) {
			((Property<PolyColor>) rawColorProperty).setAsSilently(new PolyColor(color.get()));
			return;
		}

		((Property<T>) rawProperty).setAsSilently(option.get());
	}

	@SuppressWarnings("unchecked")
	private static void bindColorOption(ColorOption option, Property<?> rawProperty) {
		Property<PolyColor> property = (Property<PolyColor>) rawProperty;
		property.setAsSilently(new PolyColor(option.get()));
		property.addCallback(value -> {
			if (value != null) {
				option.set(value.getArgb());
			}

			return false;
		});
	}

	private void attachListeners() {
		UndefinedConfig.INSTANCE.addExternalListener(changedId -> {
			if (!this.ready) {
				return;
			}

			if (changedId.startsWith("drop.")) {
				this.syncDrop(changedId.substring("drop.".length()));
			} else if (changedId.equals("drops")) {
				this.syncAllDrops();
			} else {
				this.syncOption(changedId);

				if (changedId.startsWith("rareDrops.tier.")) {
					this.syncAllDrops();
				}
			}
		});
		DropRegistry.INSTANCE.addChangeListener(() -> {
			if (this.ready) {
				this.syncAllDrops();
			}
		});
	}

	private void syncAll() {
		if (!this.ready) {
			return;
		}

		for (ConfigOption<?> option : UndefinedConfig.INSTANCE.options()) {
			Property<?> property = this.optionProperties.get(option.id());

			if (property != null) {
				writeOption(option, property);
			}
		}

		this.syncAllDrops();
	}

	private void syncOption(String optionId) {
		ConfigOption<?> option = UndefinedConfig.INSTANCE.option(optionId);
		Property<?> property = this.optionProperties.get(optionId);

		if (option != null && property != null) {
			writeOption(option, property);
		}
	}

	private void syncAllDrops() {
		for (String dropId : this.dropsById.keySet()) {
			this.syncDrop(dropId);
		}
	}

	private void syncDrop(String dropId) {
		DropDefinition drop = this.dropsById.get(dropId);
		Property<Boolean> property = this.dropProperties.get(dropId);

		if (drop != null && property != null) {
			property.setAsSilently(DropSettings.isEnabled(drop));
		}
	}
}
