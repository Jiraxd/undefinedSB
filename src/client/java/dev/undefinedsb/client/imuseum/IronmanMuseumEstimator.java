package dev.undefinedsb.client.imuseum;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.Ingredient;
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.ItemDef;
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.RecipeDef;
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.RecipeKind;
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.Requirement;
import dev.undefinedsb.client.imuseum.IronmanMuseumCatalog.RequirementType;

public final class IronmanMuseumEstimator {
	public static final IronmanMuseumEstimator INSTANCE = new IronmanMuseumEstimator();

	private static final double LIMITED_HOURS = 1000.0D;
	private static final double COINS_PER_HOUR = 2_000_000.0D;
	private static final double HOTM_XP_PER_HOUR = 30_000.0D;
	private static final int[] HOTM_XP = {0, 0, 3000, 9000, 25000, 60000, 100000, 150000, 210000, 290000, 400000};

	private static final Map<String, int[]> SLAYER_XP = Map.of(
			"zombie", new int[]{0, 5, 15, 200, 1000, 5000, 20000, 100000, 400000, 1000000},
			"spider", new int[]{0, 5, 25, 200, 1000, 5000, 20000, 100000, 400000, 1000000},
			"wolf", new int[]{0, 10, 30, 250, 1500, 5000, 20000, 100000, 400000, 1000000},
			"enderman", new int[]{0, 10, 30, 250, 1500, 5000, 20000, 100000, 400000, 1000000},
			"blaze", new int[]{0, 10, 30, 250, 1500, 5000, 20000, 100000, 400000, 1000000},
			"vampire", new int[]{0, 20, 75, 240, 840, 2400}
	);

	private static final Map<String, String> SLAYER_NAMES = Map.of(
			"zombie", "Revenant Horror",
			"spider", "Tarantula Broodfather",
			"wolf", "Sven Packmaster",
			"enderman", "Voidgloom Seraph",
			"blaze", "Inferno Demonlord",
			"vampire", "Riftstalker Bloodfiend"
	);

	private IronmanMuseumEstimator() {
	}

	public Estimate estimate(ItemDef item, MuseumSnapshot snapshot) {
		if (item == null) {
			return null;
		}

		if (snapshot.owned(item.id) > 0 || snapshot.completed(item.id)) {
			return this.ownedEstimate(item);
		}

		if (item.limited) {
			return this.limitedEstimate(item);
		}

		IronmanMuseumCatalog catalog = item.catalog();
		EvalContext ctx = new EvalContext(snapshot, catalog);
		Map<String, Requirement> requirements = new LinkedHashMap<>();
		collectRequirements(item, requirements, new HashSet<>(), snapshot);
		Set<String> freeSlayers = new HashSet<>();

		for (Requirement requirement : requirements.values()) {
			if (requirement.type() == RequirementType.SLAYER && snapshot.apiLoaded()) {
				int currentLevel = slayerLevel(snapshot.slayerXp(requirement.key()), requirement.key());

				if (currentLevel < requirement.level()) {
					freeSlayers.add(requirement.key());
				}
			}
		}

		if (item.recipe != null) {
			ctx.costFor(item.id, 1, freeSlayers, 0);
		} else {
			double base = item.otherHours > 0.0D ? item.otherHours : Math.max(0.05D, item.baseHours);
			ctx.ingredientHours += base;
			ctx.breakdown.add(new BreakdownLine("Obtain " + item.name + " (" + (item.obtainment.isBlank() ? "world drop / activity" : item.obtainment) + ")", base, 0, "base"));
		}

		List<RequirementCheck> requirementChecks = evaluateRequirements(requirements, ctx, snapshot, catalog);
		double total = ctx.ingredientHours + ctx.requirementHours;
		List<IngredientCheck> ingredientChecks = buildIngredientChecks(item, snapshot);
		EstimateStatus status = item.recipe != null ? (total <= 0.001D ? EstimateStatus.READY : EstimateStatus.CRAFTABLE) : EstimateStatus.OTHER;
		double displayHours = status == EstimateStatus.READY ? 0.0D : total;
		String method = methodLabel(item);
		String reason = buildReason(catalog, item, status, total, requirementChecks, ingredientChecks, ctx);
		boolean approximate = !snapshot.apiLoaded() || item.recipe == null || "OTHER".equals(recipeKindLabel(item));

		return new Estimate(item, displayHours, status, method, reason, List.copyOf(requirementChecks), List.copyOf(ingredientChecks), List.copyOf(ctx.breakdown), approximate);
	}

	private Estimate ownedEstimate(ItemDef item) {
		List<BreakdownLine> lines = List.of(new BreakdownLine("Already obtained, owned or donated", 0.0D, 0, "owned"));
		return new Estimate(item, 0.0D, EstimateStatus.OWNED, "Owned", "Already obtained", List.of(), List.of(), lines, false);
	}

	private Estimate limitedEstimate(ItemDef item) {
		List<BreakdownLine> lines = List.of(new BreakdownLine("Event / limited-time item - availability depends on the event calendar", LIMITED_HOURS, 0, "limited"));
		return new Estimate(item, LIMITED_HOURS, EstimateStatus.LIMITED, "Limited / Event", "Event / limited", List.of(), List.of(), lines, true);
	}

	private static void collectRequirements(ItemDef item, Map<String, Requirement> out, Set<String> visited, MuseumSnapshot snapshot) {
		if (item == null || !visited.add(item.id)) {
			return;
		}

		for (Requirement requirement : item.requirements) {
			mergeRequirement(out, requirement);
		}

		if (item.recipe != null) {
			for (Ingredient ingredient : item.recipe.ingredients()) {
				if (snapshot.owned(ingredient.id()) >= ingredient.count()) {
					// Already owned ingredients do not require unlocking their craft again.
					continue;
				}

				ItemDef child = item.catalog().item(ingredient.id());

				if (child != null) {
					collectRequirements(child, out, visited, snapshot);
				}
			}
		}
	}

	private static void mergeRequirement(Map<String, Requirement> out, Requirement requirement) {
		String key = requirement.dedupeKey();
		Requirement existing = out.get(key);

		if (existing == null) {
			out.put(key, requirement);
			return;
		}

		if (requirement.type() == RequirementType.SLAYER && requirement.level() > existing.level()) {
			out.put(key, requirement);
		} else if (requirement.type() == RequirementType.COLLECTION && requirement.amount() > existing.amount()) {
			out.put(key, requirement);
		} else if (requirement.type() == RequirementType.HOTM && requirement.level() > existing.level()) {
			out.put(key, requirement);
		}
	}

	private static List<RequirementCheck> evaluateRequirements(Map<String, Requirement> requirements, EvalContext ctx, MuseumSnapshot snapshot, IronmanMuseumCatalog catalog) {
		List<RequirementCheck> checks = new ArrayList<>();

		for (Requirement requirement : requirements.values()) {
			if (requirement.type() == RequirementType.SLAYER) {
				String boss = requirement.key().toLowerCase(Locale.ROOT);
				int targetLevel = requirement.level();
				int targetXp = slayerXpForLevel(boss, targetLevel);

				if (!snapshot.apiLoaded()) {
					checks.add(new RequirementCheck(requirement, "UNKNOWN", "Add API key to check slayer progress", 0.0D));
					continue;
				}

				int currentXp = snapshot.slayerXp(boss);
				int currentLevel = slayerLevel(currentXp, boss);

				if (currentLevel >= targetLevel) {
					checks.add(new RequirementCheck(requirement, "MET", "Level " + currentLevel + " / " + targetLevel, 0.0D));
					continue;
				}

				double hours = Math.max(0.0D, targetXp - currentXp) / slayerXpPerHour(boss, targetLevel);
				ctx.requirementHours += hours;
				ctx.breakdown.add(new BreakdownLine("Level " + requirement.display() + " (" + currentLevel + " → " + targetLevel + ")", hours, 0, "requirement"));
				checks.add(new RequirementCheck(requirement, "UNMET", "Level " + currentLevel + " / " + targetLevel + " · " + formatXp(currentXp) + "/" + formatXp(targetXp) + " XP", hours));
			} else if (requirement.type() == RequirementType.COLLECTION) {
				if (!snapshot.apiLoaded()) {
					checks.add(new RequirementCheck(requirement, "UNKNOWN", "Add API key to check collection progress", 0.0D));
					continue;
				}

				int current = snapshot.collection(requirement.key());
				int amount = Math.max(1, requirement.amount());

				if (current >= amount) {
					checks.add(new RequirementCheck(requirement, "MET", "Collection " + formatXp(current) + " / " + formatXp(amount), 0.0D));
					continue;
				}

				int missing = amount - current;
				int gathered = ctx.gatheredForCollection(requirement.key());
				int covered = Math.min(missing, gathered);
				int extra = Math.max(0, missing - covered);
				double rate = collectionRate(catalog, requirement.key());
				double hours = extra * rate;

				if (hours > 0.0D) {
					ctx.requirementHours += hours;
					ctx.breakdown.add(new BreakdownLine("Extra " + formatXp(extra) + "x " + requirement.name() + " for " + requirement.display(), hours, 0, "requirement"));
				}

				if (extra <= 0) {
					checks.add(new RequirementCheck(requirement, "COVERED", "Collection " + formatXp(current) + "/" + formatXp(amount) + " · ingredient gathering covers the rest", 0.0D));
				} else {
					checks.add(new RequirementCheck(requirement, "UNMET", "Collection " + formatXp(current) + "/" + formatXp(amount) + " (+" + formatXp(covered) + " from ingredients)", hours));
				}
			} else if (requirement.type() == RequirementType.HOTM) {
				int target = requirement.level();

				if (!snapshot.apiLoaded()) {
					checks.add(new RequirementCheck(requirement, "UNKNOWN", "Add API key to check HotM progress", 0.0D));
					continue;
				}

				int current = snapshot.hotmTier();

				if (current >= target) {
					checks.add(new RequirementCheck(requirement, "MET", "HotM " + current + " / " + target, 0.0D));
					continue;
				}

				if (current < 0) {
					checks.add(new RequirementCheck(requirement, "UNKNOWN", "HotM data not exposed by the API", 0.0D));
					continue;
				}

				int targetXp = target < HOTM_XP.length ? HOTM_XP[target] : HOTM_XP[HOTM_XP.length - 1];
				int currentXp = current < HOTM_XP.length ? HOTM_XP[current] : HOTM_XP[HOTM_XP.length - 1];
				double hours = Math.max(0.0D, targetXp - currentXp) / HOTM_XP_PER_HOUR;
				ctx.requirementHours += hours;
				ctx.breakdown.add(new BreakdownLine("Level HotM " + current + " → " + target, hours, 0, "requirement"));
				checks.add(new RequirementCheck(requirement, "UNMET", "HotM " + current + " / " + target, hours));
			} else {
				checks.add(new RequirementCheck(requirement, "INFO", requirement.display(), 0.0D));
			}
		}

		return checks;
	}

	private static List<IngredientCheck> buildIngredientChecks(ItemDef item, MuseumSnapshot snapshot) {
		if (item.recipe == null) {
			return List.of();
		}

		List<IngredientCheck> checks = new ArrayList<>();

		for (Ingredient ingredient : item.recipe.ingredients()) {
			checks.add(new IngredientCheck(ingredient.id(), ingredient.count(), snapshot.owned(ingredient.id())));
		}

		return checks;
	}

	private static String buildReason(IronmanMuseumCatalog catalog, ItemDef item, EstimateStatus status, double total, List<RequirementCheck> requirementChecks, List<IngredientCheck> ingredientChecks, EvalContext ctx) {
		if (status == EstimateStatus.READY) {
			return item.recipe != null && item.recipe.kind() == RecipeKind.TRADE ? "Buy now" : "Craft now";
		}

		for (RequirementCheck check : requirementChecks) {
			if ("UNMET".equals(check.status())) {
				return check.requirement().display();
			}
		}

		if (item.recipe != null && item.recipe.kind() == RecipeKind.FORGE && item.recipe.forgeSeconds() > 0) {
			return "Forge " + formatDuration(item.recipe.forgeSeconds() / 3600.0D);
		}

		for (IngredientCheck check : ingredientChecks) {
			if (!check.enough()) {
				ItemDef ingredient = catalog.item(check.id());
				String name = ingredient == null ? check.id() : ingredient.name;
				return "Need " + formatXp(check.needed() - check.owned()) + "x " + name;
			}
		}

		if (item.recipe == null) {
			return item.obtainment.isBlank() ? "Obtain through activity / drop" : item.obtainment;
		}

		if (item.recipe.kind() == RecipeKind.TRADE && item.recipe.coinCost() > 0) {
			return "Earn coins for NPC shop";
		}

		return total > 0.0D ? "Gather materials" : "Ready";
	}

	public static int slayerLevel(int xp, String boss) {
		int[] table = SLAYER_XP.get(boss == null ? "" : boss.toLowerCase(Locale.ROOT));

		if (table == null) {
			return 0;
		}

		int level = 0;

		for (int i = 1; i < table.length; i++) {
			if (xp >= table[i]) {
				level = i;
			} else {
				break;
			}
		}

		return level;
	}

	private static int slayerXpForLevel(String boss, int level) {
		int[] table = SLAYER_XP.get(boss == null ? "" : boss.toLowerCase(Locale.ROOT));

		if (table == null || table.length == 0) {
			return 0;
		}

		return table[Math.max(0, Math.min(table.length - 1, level))];
	}

	private static double slayerXpPerHour(String boss, int targetLevel) {
		double base;

		switch (boss == null ? "" : boss.toLowerCase(Locale.ROOT)) {
			case "enderman" -> base = 6000.0D;
			case "blaze" -> base = 5000.0D;
			case "vampire" -> base = 2500.0D;
			default -> base = 8000.0D;
		}

		if (targetLevel <= 3) {
			return base * 0.125D;
		}

		if (targetLevel <= 5) {
			return base * 0.5D;
		}

		return base;
	}

	private static double collectionRate(IronmanMuseumCatalog catalog, String key) {
		ItemDef def = catalog.item(key);

		if (def != null && def.baseHours > 0.0D) {
			return def.baseHours;
		}

		if (def != null && def.recipe != null) {
			return Math.max(0.00001D, unitHours(catalog, key, new HashSet<>()));
		}

		if (key != null && key.toUpperCase(Locale.ROOT).contains("GEMSTONE")) {
			return 0.001D;
		}

		if (key != null && key.toUpperCase(Locale.ROOT).contains("RAW_FISH")) {
			return 0.0008D;
		}

		return 0.001D;
	}

	private static double unitHours(IronmanMuseumCatalog catalog, String id, Set<String> active) {
		ItemDef def = catalog.item(id);

		if (def == null) {
			return 0.02D;
		}

		if (def.recipe == null) {
			if (def.otherHours > 0.0D) {
				return Math.max(0.00001D, def.otherHours);
			}

			return Math.max(0.00001D, def.baseHours > 0.0D ? def.baseHours : 0.02D);
		}

		if (!active.add(id)) {
			return 0.02D;
		}

		RecipeDef recipe = def.recipe;
		double total = 0.0D;

		for (Ingredient ingredient : recipe.ingredients()) {
			total += ingredient.count() * unitHours(catalog, ingredient.id(), active);
		}

		int outputCount = Math.max(1, recipe.outputCount());
		total /= outputCount;

		if (recipe.coinCost() > 0L) {
			total += recipe.coinCost() / COINS_PER_HOUR / outputCount;
		}

		if (recipe.kind() == RecipeKind.FORGE && recipe.forgeSeconds() > 0) {
			total += recipe.forgeSeconds() / 3600.0D / outputCount;
		}

		active.remove(id);
		return total;
	}

	private static String methodLabel(ItemDef item) {
		if (item.recipe == null) {
			return "Drop / Other";
		}

		return switch (item.recipe.kind()) {
			case CRAFT -> "Craft";
			case FORGE -> "Forge";
			case TRADE -> item.recipe.coinCost() > 0 ? "NPC Shop" : "Trade";
		};
	}

	private static String recipeKindLabel(ItemDef item) {
		return item.recipe == null ? "OTHER" : item.recipe.kind().name();
	}

	public static String formatDuration(double hours) {
		if (hours <= 0.0D) {
			return "now";
		}

		if (hours < 1.0D / 60.0D) {
			return "moments";
		}

		if (hours < 1.0D) {
			return Math.max(1, (int) Math.round(hours * 60.0D)) + "min";
		}

		if (hours < 24.0D) {
			if (hours < 10.0D) {
				return String.format(Locale.US, "%.1fh", hours);
			}

			return Math.round(hours) + "h";
		}

		double days = hours / 24.0D;
		return String.format(Locale.US, "%.1fd", days);
	}

	private static String formatXp(int value) {
		return String.format(Locale.US, "%,d", value);
	}

	public enum EstimateStatus {
		OWNED,
		READY,
		CRAFTABLE,
		OTHER,
		LIMITED
	}

	public record RequirementCheck(Requirement requirement, String status, String detail, double hours) {
	}

	public record BreakdownLine(String text, double hours, int depth, String kind) {
	}

	public record IngredientCheck(String id, int needed, int owned) {
		public boolean enough() {
			return this.owned >= this.needed;
		}
	}

	public static final class Estimate {
		public final ItemDef item;
		public final double hours;
		public final EstimateStatus status;
		public final String methodLabel;
		public final String shortReason;
		public final List<RequirementCheck> requirements;
		public final List<IngredientCheck> ingredients;
		public final List<BreakdownLine> breakdown;
		public final boolean approximate;

		private Estimate(ItemDef item, double hours, EstimateStatus status, String methodLabel, String shortReason, List<RequirementCheck> requirements, List<IngredientCheck> ingredients, List<BreakdownLine> breakdown, boolean approximate) {
			this.item = item;
			this.hours = hours;
			this.status = status;
			this.methodLabel = methodLabel;
			this.shortReason = shortReason;
			this.requirements = requirements;
			this.ingredients = ingredients;
			this.breakdown = breakdown;
			this.approximate = approximate;
		}

		public String id() {
			return this.item.id;
		}

		public String name() {
			return this.item.name;
		}

		public boolean readyNow() {
			return this.status == EstimateStatus.READY;
		}
	}

	private static final class EvalContext {
		private final MuseumSnapshot snapshot;
		private final IronmanMuseumCatalog catalog;
		private final Map<String, Integer> ownedLeft;
		private final Map<String, Integer> gatheredRaw = new HashMap<>();
		private final List<BreakdownLine> breakdown = new ArrayList<>();
		private final Set<String> active = new HashSet<>();
		private double ingredientHours;
		private double requirementHours;
		private final boolean coinsKnown;
		private double coinsLeft;

		private EvalContext(MuseumSnapshot snapshot, IronmanMuseumCatalog catalog) {
			this.snapshot = snapshot;
			this.catalog = catalog;
			this.ownedLeft = new HashMap<>(snapshot.ownedCounts());
			this.coinsKnown = snapshot.coinsKnown();
			this.coinsLeft = snapshot.coins();
		}

		private void costFor(String id, int qty, Set<String> freeSlayers, int depth) {
			int available = this.ownedLeft.getOrDefault(id, 0);
			int used = Math.min(available, qty);

			if (used > 0) {
				this.ownedLeft.put(id, available - used);
				qty -= used;
				ItemDef usedDef = this.catalog.item(id);
				String usedName = usedDef == null ? prettify(id) : usedDef.name;
				this.breakdown.add(new BreakdownLine("Use owned " + formatXp(used) + "x " + usedName, 0.0D, depth, "owned"));
			}

			if (qty <= 0) {
				return;
			}

			ItemDef def = this.catalog.item(id);

			if (def != null && def.recipe == null) {
				String coveredBy = coveredSlayer(id, freeSlayers);

				if (coveredBy != null) {
					this.breakdown.add(new BreakdownLine(qty + "x " + def.name + " (covered while leveling " + slayerDisplay(coveredBy) + ")", 0.0D, depth, "covered"));
					return;
				}
			}

			if (def != null && def.recipe != null && this.active.add(id)) {
				RecipeDef recipe = def.recipe;
				int batches = Math.max(1, (int) Math.ceil(qty / (double) Math.max(1, recipe.outputCount())));

				if (depth > 0) {
					this.breakdown.add(new BreakdownLine((recipe.kind() == RecipeKind.CRAFT ? "Craft " : recipe.kind() == RecipeKind.FORGE ? "Forge " : "Trade ") + qty + "x " + def.name, 0.0D, depth, "craft"));
				}

				this.gatheredRaw.merge(normalizeBase(id), qty, Integer::sum);

				for (Ingredient ingredient : recipe.ingredients()) {
					this.costFor(ingredient.id(), ingredient.count() * batches, freeSlayers, depth + 1);
				}

				if (recipe.coinCost() > 0L) {
					long needed = recipe.coinCost() * batches;

					if (this.coinsKnown) {
						if (this.coinsLeft >= needed) {
							this.coinsLeft -= needed;
							this.breakdown.add(new BreakdownLine("Buy from NPC for " + formatXp((int) Math.min(Integer.MAX_VALUE, needed)) + " coins", 0.0D, depth + 1, "trade"));
						} else {
							long deficit = needed - (long) Math.floor(this.coinsLeft);
							this.coinsLeft = 0.0D;
							double hours = deficit / COINS_PER_HOUR;
							this.ingredientHours += hours;
							this.breakdown.add(new BreakdownLine("Earn " + formatXp((int) Math.min(Integer.MAX_VALUE, deficit)) + " coins for NPC purchase", hours, depth + 1, "trade"));
						}
					} else {
						this.breakdown.add(new BreakdownLine("Buy from NPC for " + formatXp((int) Math.min(Integer.MAX_VALUE, needed)) + " coins", 0.0D, depth + 1, "trade"));
					}
				}

				if (recipe.kind() == RecipeKind.FORGE && recipe.forgeSeconds() > 0) {
					double hours = recipe.forgeSeconds() / 3600.0D * batches;
					this.ingredientHours += hours;
					this.breakdown.add(new BreakdownLine("Forge time: " + formatDuration(hours) + (batches > 1 ? " (" + batches + " batches)" : ""), hours, depth + 1, "forge"));
				}

				this.active.remove(id);
				return;
			}

			double rate;
			boolean accessoryEstimate = def != null && def.recipe == null && def.otherHours > 0.0D;

			if (def == null) {
				rate = 0.02D;
			} else if (accessoryEstimate) {
				rate = Math.max(0.00001D, def.otherHours);
			} else {
				rate = Math.max(0.00001D, def.baseHours > 0.0D ? def.baseHours : 0.02D);
			}

			double hours = rate * qty;
			this.ingredientHours += hours;
			String name = def == null ? prettify(id) : def.name;
			this.breakdown.add(new BreakdownLine((accessoryEstimate ? "Obtain " : "Gather ") + formatXp(qty) + "x " + name, hours, depth, "base"));
			this.gatheredRaw.merge(normalizeBase(id), qty, Integer::sum);
		}

		private int gatheredForCollection(String collectionKey) {
			String target = normalizeBase(collectionKey);
			int total = 0;

			for (Map.Entry<String, Integer> entry : this.gatheredRaw.entrySet()) {
				String key = entry.getKey();

				if (key.equals(target)) {
					total += entry.getValue();
				} else if ((target.contains("GEMSTONE") || collectionKey.toUpperCase(Locale.ROOT).contains("GEMSTONE")) && key.contains("GEM")) {
					total += entry.getValue();
				}
			}

			return total;
		}
	}

	private static String coveredSlayer(String id, Set<String> freeSlayers) {
		if (freeSlayers.isEmpty()) {
			return null;
		}

		for (String boss : freeSlayers) {
			if (isSlayerDrop(id, boss)) {
				return boss;
			}
		}

		return null;
	}

	private static boolean isSlayerDrop(String id, String boss) {
		String key = id.toUpperCase(Locale.ROOT);

		return switch (boss) {
			case "zombie" -> key.startsWith("REVENANT_") || key.equals("UNDEAD_CATALYST") || key.equals("FOUL_FLESH") || key.equals("SHY_WYRM") || key.startsWith("SCYTHE_");
			case "spider" -> key.startsWith("TARANTULA_") || key.equals("SOUL_STRING") || key.equals("DIGESTED_MOSQUITO") || key.equals("SPIDER_TALISMAN") || key.equals("ARACHNE_FANG") || key.equals("TOXIC_ARROW_POISON");
			case "wolf" -> key.startsWith("WOLF_") || key.equals("WEAK_WOLF_CATALYST") || key.equals("STRONG_WOLF_CATALYST") || key.equals("HAMSTER_WHEEL") || key.equals("CRITICAL_VIAL") || key.equals("FURBALL");
			case "enderman" -> key.startsWith("NULL_") || key.equals("SORROW") || key.equals("SUMMONING_EYE") || key.equals("TRANSMISSION_TUNER") || key.equals("MANA_DISINTEGRATOR") || key.startsWith("EXCEEDINGLY_RARE_ENDER_");
			case "blaze" -> key.equals("DERELICT_ASHE") || key.equals("MAGMA_CORE") || key.equals("MILLENIA_OLD_BLAZE_ASHES") || key.equals("SCORCHED_POWER_CRYSTAL") || key.equals("WITHER_CATALYST");
			case "vampire" -> key.equals("BACTE_FRAGMENT") || key.equals("LEECH_SUCKER") || key.equals("LEECH_SUPREME_FRAGMENT") || key.equals("SOGGY_SKULL") || key.equals("UNFANGED_VAMPIRE_PART") || key.equals("BLOOD_SOAKED_COIN") || key.equals("COVEN_SEAL");
			default -> false;
		};
	}

	private static String slayerDisplay(String boss) {
		return SLAYER_NAMES.getOrDefault(boss.toLowerCase(Locale.ROOT), Character.toUpperCase(boss.charAt(0)) + boss.substring(1)) + " Slayer";
	}

	private static String normalizeBase(String id) {
		if (id == null) {
			return "";
		}

		String value = id.toUpperCase(Locale.ROOT);
		value = value.replaceFirst("-\\d+$", "");
		value = value.replaceFirst(":\\d+$", "");
		return value;
	}

	private static String prettify(String id) {
		String[] parts = id.toLowerCase(Locale.ROOT).replace('-', '_').split("_");
		StringBuilder builder = new StringBuilder();

		for (String part : parts) {
			if (part.isEmpty()) {
				continue;
			}

			if (!builder.isEmpty()) {
				builder.append(' ');
			}

			builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
		}

		return builder.toString();
	}
}
