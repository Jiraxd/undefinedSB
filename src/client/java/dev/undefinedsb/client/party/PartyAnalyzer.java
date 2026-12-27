package dev.undefinedsb.client.party;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import dev.undefinedsb.config.UndefinedSBConfig;

public final class PartyAnalyzer {
	private static final Set<String> CLEAR_BOWS = tokens("TERMINATOR", "JUJU_SHORTBOW");
	private static final Set<String> MAGE_WEAPONS = tokens("HYPERION", "SCYLLA", "ASTRAEA", "VALKYRIE", "MIDAS_STAFF", "YETI_SWORD", "SPIRIT_SCEPTRE", "AURORA_STAFF", "GLACIAL_SCYTHE");
	private static final Set<String> ARCHER_WEAPONS = tokens("TERMINATOR", "JUJU_SHORTBOW", "LAST_BREATH");
	private static final Set<String> BERSERKER_WEAPONS = tokens("GIANT_SWORD", "FELTHORN_REAPER", "BOUQUET_OF_LIES", "SHADOW_FURY", "VALKYRIE", "NECRON_BLADE", "HYPERION", "DARK_CLAYMORE");
	private static final Set<String> HEALER_ITEMS = tokens("WAND_OF_ATONEMENT", "WAND_OF_RESTORATION", "WAND_OF_MENDING", "HOLLOW_WAND", "RADIANT_POWER_ORB", "MANA_FLUX_POWER_ORB", "OVERFLUX_POWER_ORB", "PLASMAFLUX_POWER_ORB", "FLORID_ZOMBIE_SWORD", "ORNATE_ZOMBIE_SWORD");
	private static final Set<String> TANK_WANDS = tokens("WAND_OF_ATONEMENT", "WAND_OF_RESTORATION", "WAND_OF_MENDING", "HOLLOW_WAND");
	private static final Comparator<Finding> FINDING_ORDER = Comparator.comparingInt(finding -> severityRank(finding.severity()));

	private PartyAnalyzer() {
	}

	public static Analysis analyze(List<PartyMember> members, PartyProfileService service) {
		List<Finding> teamFindings = new ArrayList<>();
		Map<String, List<Finding>> memberFindings = new LinkedHashMap<>();
		Map<String, String> displayNames = new LinkedHashMap<>();

		for (PartyMember member : members) {
			memberFindings.put(key(member.name()), new ArrayList<>());
			displayNames.put(key(member.name()), member.name());
		}

		List<PartyMemberProfile> readyProfiles = new ArrayList<>();
		List<String> notScanned = new ArrayList<>();
		int loading = 0;

		for (PartyMember member : members) {
			PartyMemberProfile profile = service.profile(member.name());

			if (profile == null || profile.status() == PartyMemberProfile.Status.LOADING) {
				loading++;
				continue;
			}

			if (!profile.isReady()) {
				notScanned.add(member.name());
				continue;
			}

			readyProfiles.add(profile);
		}

		int minMp = UndefinedSBConfig.PARTY_MIN_MAGICAL_POWER.get();
		boolean classChecks = UndefinedSBConfig.PARTY_CLASS_CHECKS.get();
		boolean requireTankSwap = UndefinedSBConfig.PARTY_REQUIRE_TANK_SWAP.get();
		boolean requirePet = UndefinedSBConfig.PARTY_REQUIRE_ACTIVE_PET.get();

		for (PartyMemberProfile profile : readyProfiles) {
			List<Finding> findings = memberFindings.computeIfAbsent(key(profile.name()), ignored -> new ArrayList<>());
			String roleKey = classKey(profile.selectedClass());
			boolean inventoryAvailable = profile.inventoryAvailable();

			if (minMp > 0 && profile.magicalPower() >= 0 && profile.magicalPower() < minMp) {
				findings.add(new Finding(Severity.RED, "Low Magical Power", "MP " + formatNumber(profile.magicalPower()) + " is below the " + formatNumber(minMp) + " minimum."));
			}

			if (requirePet && !profile.hasActivePet()) {
				findings.add(new Finding(Severity.AMBER, "No active pet", "No active pet was found in this player's profile. Equip a pet before starting the run."));
			}

			if (profile.selectedClass() == null) {
				findings.add(new Finding(Severity.INFO, "No dungeon class selected", "Select a dungeon class on this profile so role-specific gear checks can run."));
			}

			if (!inventoryAvailable) {
				findings.add(new Finding(Severity.AMBER, "Inventory API hidden", "Enable Inventory API in Hypixel SkyBlock settings so gear checks can scan this player."));
				continue;
			}

			boolean anyArmor = false;

			for (PartyItem item : profile.armor()) {
				if (!item.isEmpty()) {
					anyArmor = true;
					break;
				}
			}

			if (!anyArmor) {
				findings.add(new Finding(Severity.AMBER, "No armor equipped", "No active helmet, chestplate, leggings or boots were found in the API profile."));
			}

			if (classChecks) {
				switch (roleKey) {
					case "mage" -> {
						if (!profile.hasAnyToken(MAGE_WEAPONS)) {
							findings.add(new Finding(Severity.RED, "No Mage weapon", "Expected a Hyperion, Midas' Staff, Yeti Sword, Spirit Sceptre or similar mage weapon."));
						}
					}
					case "archer" -> {
						if (!profile.hasAnyToken(ARCHER_WEAPONS)) {
							findings.add(new Finding(Severity.RED, "No Archer bow", "Expected a Terminator, Juju Shortbow or Last Breath in gear, inventory, wardrobe or ender chest."));
						}
					}
					case "berserker" -> {
						if (!profile.hasAnyToken(BERSERKER_WEAPONS)) {
							findings.add(new Finding(Severity.RED, "No Berserker weapon", "Expected a Giant's Sword, Felthorn Reaper, Bouquet of Lies, Shadow Fury, Valkyrie or similar melee weapon."));
						}
					}
					case "healer" -> {
						if (!profile.hasAnyToken(HEALER_ITEMS)) {
							findings.add(new Finding(Severity.RED, "No Healer support item", "Expected a healing wand, Power Orb or Florid Zombie Sword."));
						}
					}
					case "tank" -> {
						if (!profile.hasAnyToken(TANK_WANDS)) {
							findings.add(new Finding(Severity.RED, "Tank has no healing wand", "No Wand of Atonement, Wand of Restoration, Wand of Mending or Hollow Wand found. The Tank cannot self-sustain without one."));
						}
					}
					default -> {
					}
				}
			}

			if (requireTankSwap && "tank".equals(roleKey) && !profile.hasArmorSwap()) {
				findings.add(new Finding(Severity.AMBER, "Tank has no armor swap", "No complete alternate armor set was found in the wardrobe. Store a second set for swapping during the run."));
			}
		}

		if (UndefinedSBConfig.PARTY_FLAG_DUPLICATE_CLASSES.get()) {
			Map<String, List<String>> byClass = new LinkedHashMap<>();

			for (PartyMemberProfile profile : readyProfiles) {
				String roleKey = classKey(profile.selectedClass());

				if (!roleKey.isEmpty()) {
					byClass.computeIfAbsent(roleKey, ignored -> new ArrayList<>()).add(profile.name());
				}
			}

			for (Map.Entry<String, List<String>> entry : byClass.entrySet()) {
				if (entry.getValue().size() > 1) {
					String className = classDisplay(entry.getKey());
					teamFindings.add(new Finding(
							Severity.RED,
							entry.getValue().size() + " players on " + className,
							"Duplicate class: " + String.join(", ", entry.getValue()) + ". Ask someone to swap classes before warping."
					));
				}
			}
		}

		if (UndefinedSBConfig.PARTY_REQUIRE_CLEAR_BOW.get() && !readyProfiles.isEmpty()) {
			boolean anyClearBow = false;

			for (PartyMemberProfile profile : readyProfiles) {
				if (profile.hasAnyToken(CLEAR_BOWS)) {
					anyClearBow = true;
					break;
				}
			}

			if (!anyClearBow) {
				teamFindings.add(new Finding(
						Severity.RED,
						"No Terminator / Juju for clear",
						"Nobody in the scanned party has a Terminator or Juju Shortbow in their gear, inventory, wardrobe or ender chest."
				));
			}
		}

		for (String rawRequirement : UndefinedSBConfig.PARTY_CUSTOM_ITEMS.get()) {
			Requirement requirement = parseRequirement(rawRequirement);

			if (requirement == null || readyProfiles.isEmpty()) {
				continue;
			}

			if (requirement.scope() == RequirementScope.TEAM) {
				boolean found = false;

				for (PartyMemberProfile profile : readyProfiles) {
					if (profile.hasAnyItemMatching(requirement.query())) {
						found = true;
						break;
					}
				}

				if (!found) {
					teamFindings.add(new Finding(
							Severity.RED,
							"No " + requirement.query() + " in party",
							"Custom requirement: at least one party member should carry " + requirement.query() + "."
					));
				}
			} else if (requirement.scope() == RequirementScope.ALL) {
				for (PartyMemberProfile profile : readyProfiles) {
					if (!profile.hasAnyItemMatching(requirement.query())) {
						memberFindings.computeIfAbsent(key(profile.name()), ignored -> new ArrayList<>())
								.add(new Finding(Severity.RED, "Missing " + requirement.query(), "Custom requirement: every party member should carry " + requirement.query() + "."));
					}
				}
			} else if (requirement.scope() == RequirementScope.ROLE) {
				List<PartyMemberProfile> targets = new ArrayList<>();

				for (PartyMemberProfile profile : readyProfiles) {
					if (classKey(profile.selectedClass()).equals(classKey(requirement.role()))) {
						targets.add(profile);
					}
				}

				for (PartyMemberProfile profile : targets) {
					if (!profile.hasAnyItemMatching(requirement.query())) {
						memberFindings.computeIfAbsent(key(profile.name()), ignored -> new ArrayList<>())
								.add(new Finding(Severity.RED, "Missing " + requirement.query(), "Custom requirement for " + requirement.role() + "."));
					}
				}
			}
		}

		boolean apiKeyConfigured = !UndefinedSBConfig.PARTY_API_KEY.get().trim().isEmpty();

		if (!members.isEmpty()) {
			if (!apiKeyConfigured) {
				teamFindings.add(new Finding(
						Severity.INFO,
						"No Hypixel API key set",
						"Add your Hypixel API key in Party Checker config to scan gear, pets, Magical Power and inventories."
				));
			} else if (!notScanned.isEmpty()) {
				String title = notScanned.size() == 1 ? "1 member not scanned" : notScanned.size() + " members not scanned";
				teamFindings.add(new Finding(
						Severity.AMBER,
						title,
						"Unavailable: " + String.join(", ", notScanned) + ". Use Refresh to retry."
				));
			}

			if (loading > 0) {
				String title = loading == 1 ? "Scanning 1 party member..." : "Scanning " + loading + " party members...";
				teamFindings.add(new Finding(Severity.INFO, title, "Profiles are loading from Hypixel API."));
			}
		}

		teamFindings.sort(FINDING_ORDER);

		for (List<Finding> findings : memberFindings.values()) {
			findings.sort(FINDING_ORDER);
		}

		int score = 100;

		for (Finding finding : teamFindings) {
			if (finding.severity() == Severity.RED) {
				score -= 20;
			} else if (finding.severity() == Severity.AMBER) {
				score -= 6;
			}
		}

		for (List<Finding> findings : memberFindings.values()) {
			for (Finding finding : findings) {
				if (finding.severity() == Severity.RED) {
					score -= 10;
				} else if (finding.severity() == Severity.AMBER) {
					score -= 4;
				}
			}
		}

		score = Math.max(0, Math.min(100, score));
		return new Analysis(score, teamFindings, memberFindings, displayNames, readyProfiles.size(), members.size(), loading);
	}

	private static Set<String> tokens(String... values) {
		Set<String> result = new HashSet<>();

		for (String value : values) {
			String normalized = PartyItem.normalize(value);

			if (!normalized.isEmpty()) {
				result.add(normalized);
			}
		}

		return Set.copyOf(result);
	}

	private static Requirement parseRequirement(String raw) {
		if (raw == null) {
			return null;
		}

		String text = raw.trim();

		if (text.isEmpty()) {
			return null;
		}

		int colon = text.indexOf(':');

		if (colon > 0) {
			String prefix = text.substring(0, colon).trim().toLowerCase(Locale.ROOT);
			String rest = text.substring(colon + 1).trim();

			if (!rest.isEmpty()) {
				switch (prefix) {
					case "tank" -> {
						return new Requirement(RequirementScope.ROLE, "Tank", rest);
					}
					case "mage" -> {
						return new Requirement(RequirementScope.ROLE, "Mage", rest);
					}
					case "archer" -> {
						return new Requirement(RequirementScope.ROLE, "Archer", rest);
					}
					case "berserk", "berserker" -> {
						return new Requirement(RequirementScope.ROLE, "Berserker", rest);
					}
					case "healer" -> {
						return new Requirement(RequirementScope.ROLE, "Healer", rest);
					}
					case "all", "everyone", "everybody", "party" -> {
						return new Requirement(RequirementScope.ALL, null, rest);
					}
					case "team", "any", "group" -> {
						return new Requirement(RequirementScope.TEAM, null, rest);
					}
					default -> {
					}
				}
			}
		}

		return new Requirement(RequirementScope.TEAM, null, text);
	}

	private static String classKey(String raw) {
		if (raw == null) {
			return "";
		}

		String lower = raw.trim().toLowerCase(Locale.ROOT);

		if (lower.equals("berserk") || lower.equals("berserker")) {
			return "berserker";
		}

		return lower;
	}

	private static String classDisplay(String key) {
		return switch (key) {
			case "mage" -> "Mage";
			case "archer" -> "Archer";
			case "berserker" -> "Berserker";
			case "healer" -> "Healer";
			case "tank" -> "Tank";
			default -> key.isEmpty() ? "Unknown" : Character.toUpperCase(key.charAt(0)) + key.substring(1);
		};
	}

	private static String formatNumber(int value) {
		return String.format(Locale.US, "%,d", value);
	}

	public static String key(String name) {
		return name == null ? "" : name.toLowerCase(Locale.ROOT);
	}

	private static int severityRank(Severity severity) {
		return switch (severity) {
			case RED -> 0;
			case AMBER -> 1;
			case INFO -> 2;
			case GREEN -> 3;
		};
	}

	public enum Severity {
		RED,
		AMBER,
		INFO,
		GREEN
	}

	public record Finding(Severity severity, String title, String detail) {
	}

	private enum RequirementScope {
		TEAM,
		ALL,
		ROLE
	}

	private record Requirement(RequirementScope scope, String role, String query) {
	}

	public static final class Analysis {
		private final int score;
		private final List<Finding> teamFindings;
		private final List<Finding> alertFindings;
		private final Map<String, List<Finding>> memberFindings;
		private final int readyCount;
		private final int totalCount;
		private final int loadingCount;

		private Analysis(int score, List<Finding> teamFindings, Map<String, List<Finding>> memberFindings, Map<String, String> displayNames, int readyCount, int totalCount, int loadingCount) {
			this.score = score;
			this.teamFindings = List.copyOf(teamFindings);
			Map<String, List<Finding>> copy = new HashMap<>();

			for (Map.Entry<String, List<Finding>> entry : memberFindings.entrySet()) {
				copy.put(entry.getKey(), List.copyOf(entry.getValue()));
			}

			this.memberFindings = Map.copyOf(copy);
			List<Finding> combined = new ArrayList<>(teamFindings);

			for (Map.Entry<String, List<Finding>> entry : memberFindings.entrySet()) {
				String displayName = displayNames.getOrDefault(entry.getKey(), entry.getKey());

				for (Finding finding : entry.getValue()) {
					if (finding.severity() != Severity.INFO) {
						combined.add(new Finding(finding.severity(), displayName + ": " + finding.title(), finding.detail()));
					}
				}
			}

			combined.sort(FINDING_ORDER);
			this.alertFindings = List.copyOf(combined);
			this.readyCount = readyCount;
			this.totalCount = totalCount;
			this.loadingCount = loadingCount;
		}

		public int score() {
			return this.score;
		}

		public List<Finding> teamFindings() {
			return this.teamFindings;
		}

		public List<Finding> alertFindings() {
			return this.alertFindings;
		}

		public List<Finding> memberFindings(String name) {
			return this.memberFindings.getOrDefault(key(name), List.of());
		}

		public int readyCount() {
			return this.readyCount;
		}

		public int totalCount() {
			return this.totalCount;
		}

		public int loadingCount() {
			return this.loadingCount;
		}

		public int count(Severity severity) {
			int count = 0;

			for (Finding finding : this.teamFindings) {
				if (finding.severity() == severity) {
					count++;
				}
			}

			for (List<Finding> findings : this.memberFindings.values()) {
				for (Finding finding : findings) {
					if (finding.severity() == severity) {
						count++;
					}
				}
			}

			return count;
		}

		public Finding topTeamFinding() {
			return this.alertFindings.isEmpty() ? null : this.alertFindings.get(0);
		}
	}
}
