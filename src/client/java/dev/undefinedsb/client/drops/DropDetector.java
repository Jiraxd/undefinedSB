package dev.undefinedsb.client.drops;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.undefinedsb.client.animation.DropAnimationManager;
import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropRegistry;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class DropDetector {
	public static final DropDetector INSTANCE = new DropDetector();

	private static final Pattern CATCH_PATTERN = Pattern.compile("(?:GOOD|GREAT|OUTSTANDING) CATCH!\\s*(.*)$");
	private static final Pattern RARE_CROP_PATTERN = Pattern.compile("^(?:VERY )?RARE CROP!\\s+(.+)$");
	private static final Pattern PET_DROP_PATTERN = Pattern.compile("^PET DROP!\\s+(.+)$");
	private static final Pattern RARE_DROP_PATTERN = Pattern.compile("^(RARE|VERY RARE|CRAZY RARE|INSANE) DROP!\\s*(.*)$");
	private static final Pattern WOW_DUG_PATTERN = Pattern.compile("^Wow!\\s+You dug out\\s+(?:a |an )?(.+)$");
	private static final Pattern TRAILING_BONUS_PATTERN = Pattern.compile("\\s*\\(\\+[^)]*\\)\\s*$");
	private static final Pattern LEADING_COUNT_PATTERN = Pattern.compile("^(\\d+)x\\s+(.+)$");
	private static final Pattern TRAILING_COUNT_PATTERN = Pattern.compile("^(.+?)\\s+x(\\d+)$");
	private static final Pattern PET_LEVEL_PATTERN = Pattern.compile("^\\[Lvl \\d+\\]\\s*");
	private static final Pattern SACK_COMPACT_PATTERN = Pattern.compile("([+-])([\\d,]+)\\s+(.+?)\\s+\\((.+?)\\)");
	private static final Pattern SACK_LINE_COUNT_PATTERN = Pattern.compile("^[+-][\\d,]+$");
	private static final Pattern SACK_LINE_COMBINED_PATTERN = Pattern.compile("^([+-])\\s*([\\d,]+)x?\\s+(.+)$");
	private static final Pattern LOOT_SCREEN_TITLE = Pattern.compile(
			"(?i)(?:\\b(?:wood|gold|diamond|emerald|obsidian|bedrock|free|paid)\\s+chest(?:\\s+chest)?\\b"
					+ "|\\brewards?\\b|\\bloot\\b|\\bcroesus\\b|\\bvesuvius\\b|catacombs\\s*-\\s*floor|kuudra\\s*-"
					+ "|\\bcrystal\\s+nucleus\\b|\\bcrystal\\s+loot\\b|\\btreasure\\s+stash\\b|\\btreasure\\s+chest\\b)"
	);

	private final Map<Integer, SeenStack> seenSlots = new HashMap<>();
	private final Set<String> triggeredInScreen = new HashSet<>();
	private Screen lastScreen;

	private DropDetector() {
	}

	public void register() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) {
				this.onChatMessage(message);
			} else if (cleanText(message.getString()).startsWith("[Sacks]")) {
				this.onChatMessage(message);
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onChatMessage(Component message) {
		if (!SkyBlockTracker.INSTANCE.isInSkyBlock()) {
			return;
		}

		String clean = cleanText(message.getString());

		if (clean.startsWith("[Sacks]")) {
			this.handleSackMessage(message, clean);
			return;
		}

		if (clean.toUpperCase(Locale.ROOT).contains("CRYSTAL NUCLEUS LOOT BUNDLE")) {
			this.handleCrystalNucleusSummary(clean);
		}

		ParsedDrop parsed = parseChatDrop(clean);

		if (parsed != null) {
			this.trigger(parsed.name(), parsed.amount());
		}
	}

	private void trigger(String itemName, int amount) {
		DropDefinition drop = DropRegistry.INSTANCE.find(itemName);

		if (drop != null) {
			DropAnimationManager.INSTANCE.trigger(drop, Math.max(1, amount));
		}
	}

	static ParsedDrop parseChatDrop(String clean) {
		Matcher catchMatcher = CATCH_PATTERN.matcher(clean);

		if (catchMatcher.find()) {
			return parseCatch(catchMatcher.group(1).trim());
		}

		Matcher cropMatcher = RARE_CROP_PATTERN.matcher(clean);

		if (cropMatcher.matches()) {
			String rest = cropMatcher.group(1).trim();
			int bonus = rest.indexOf(" (+");

			if (bonus >= 0) {
				rest = rest.substring(0, bonus).trim();
			}

			int donated = rest.indexOf(" (automatically");

			if (donated >= 0) {
				rest = rest.substring(0, donated).trim();
			}

			return rest.isEmpty() ? null : new ParsedDrop(rest, 1);
		}

		Matcher petMatcher = PET_DROP_PATTERN.matcher(clean);

		if (petMatcher.matches()) {
			return parseCountedName(stripTrailingBonuses(petMatcher.group(1)));
		}

		Matcher rareMatcher = RARE_DROP_PATTERN.matcher(clean);

		if (rareMatcher.matches()) {
			String rest = rareMatcher.group(2).trim();

			if (rest.regionMatches(true, 0, "You dug out ", 0, "You dug out ".length())) {
				String item = stripLeadingArticle(rest.substring("You dug out ".length()).trim());
				item = stripTrailingPunctuation(item);
				return item.isEmpty() ? null : new ParsedDrop(item, 1);
			}

			if (rest.regionMatches(true, 0, "You dropped ", 0, "You dropped ".length())) {
				String counted = stripTrailingPunctuation(rest.substring("You dropped ".length()).trim());
				return parseCountedName(counted);
			}

			rest = stripTrailingBonuses(rest);

			if (rest.length() >= 2 && rest.startsWith("(") && rest.endsWith(")")) {
				rest = rest.substring(1, rest.length() - 1).trim();
			}

			return parseCountedName(rest);
		}

		Matcher wowMatcher = WOW_DUG_PATTERN.matcher(clean);

		if (wowMatcher.matches()) {
			String item = stripLeadingArticle(stripTrailingPunctuation(wowMatcher.group(1).trim()));
			return item.isEmpty() ? null : new ParsedDrop(item, 1);
		}

		return null;
	}

	private static ParsedDrop parseCatch(String tail) {
		String rest;

		if (tail.regionMatches(true, 0, "You caught ", 0, "You caught ".length())) {
			rest = tail.substring("You caught ".length()).trim();

			if (rest.matches("^[\\d,]+ Coins!?$")) {
				return null;
			}
		} else if (tail.regionMatches(true, 0, "You found ", 0, "You found ".length())) {
			rest = tail.substring("You found ".length()).trim();
		} else {
			return null;
		}

		rest = stripTrailingPunctuation(rest);
		rest = stripLeadingArticle(rest);
		rest = PET_LEVEL_PATTERN.matcher(rest).replaceFirst("");
		rest = stripLeadingArticle(rest);
		return parseCountedName(rest);
	}

	private static ParsedDrop parseCountedName(String raw) {
		String text = raw.trim();
		int amount = 1;
		Matcher leading = LEADING_COUNT_PATTERN.matcher(text);

		if (leading.matches()) {
			amount = parseAmount(leading.group(1));
			text = leading.group(2).trim();
		} else {
			Matcher trailing = TRAILING_COUNT_PATTERN.matcher(text);

			if (trailing.matches()) {
				text = trailing.group(1).trim();
				amount = parseAmount(trailing.group(2));
			}
		}

		text = stripTrailingPunctuation(text);

		if (text.isEmpty()) {
			return null;
		}

		return new ParsedDrop(text, amount);
	}

	private static int parseAmount(String raw) {
		try {
			long value = Long.parseLong(raw.replace(",", ""));
			return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, value));
		} catch (NumberFormatException e) {
			return 1;
		}
	}

	private static String stripTrailingBonuses(String text) {
		String result = text.trim();
		Matcher matcher = TRAILING_BONUS_PATTERN.matcher(result);

		while (matcher.find()) {
			result = result.substring(0, matcher.start()).trim();
			matcher = TRAILING_BONUS_PATTERN.matcher(result);
		}

		return result;
	}

	private static String stripLeadingArticle(String text) {
		String result = text.trim();

		while (true) {
			if (result.regionMatches(true, 0, "an ", 0, 3)) {
				result = result.substring(3).trim();
			} else if (result.regionMatches(true, 0, "a ", 0, 2)) {
				result = result.substring(2).trim();
			} else {
				return result;
			}
		}
	}

	private static String stripTrailingPunctuation(String text) {
		String result = text.trim();

		while (result.endsWith("!") || result.endsWith(".")) {
			result = result.substring(0, result.length() - 1).trim();
		}

		return result;
	}

	private static String cleanText(String text) {
		if (text == null) {
			return "";
		}

		String stripped = ChatFormatting.stripFormatting(text);
		return (stripped == null ? "" : stripped).replaceAll("\\s+", " ").trim();
	}

	private void handleCrystalNucleusSummary(String clean) {
		String upper = clean.toUpperCase(Locale.ROOT);
		int rewardsIndex = upper.indexOf("REWARDS");

		if (rewardsIndex < 0) {
			return;
		}

		String tail = clean.substring(rewardsIndex + "REWARDS".length());
		String normalized = DropRegistry.normalize(tail);

		if (normalized.isEmpty()) {
			return;
		}

		List<AliasMatch> aliases = new ArrayList<>();

		for (DropDefinition drop : DropRegistry.INSTANCE.drops()) {
			addAlias(aliases, drop, drop.id());
			addAlias(aliases, drop, drop.name());

			for (String alias : drop.aliases()) {
				addAlias(aliases, drop, alias);
			}
		}

		aliases.sort(Comparator.comparingInt((AliasMatch match) -> match.alias().length()).reversed());
		Set<String> matched = new HashSet<>();

		for (AliasMatch match : aliases) {
			if (match.alias().length() < 4 || matched.contains(match.drop().id())) {
				continue;
			}

			if (normalized.contains(match.alias())) {
				matched.add(match.drop().id());
				DropAnimationManager.INSTANCE.trigger(match.drop(), 1);
				normalized = normalized.replace(match.alias(), " ".repeat(match.alias().length()));
			}
		}
	}

	private static void addAlias(List<AliasMatch> aliases, DropDefinition drop, String rawAlias) {
		String alias = DropRegistry.normalize(rawAlias);

		if (!alias.isEmpty()) {
			aliases.add(new AliasMatch(alias, drop));
		}
	}

	private void handleSackMessage(Component message, String clean) {
		Map<String, Integer> additions = new LinkedHashMap<>();
		List<Component> hoverComponents = new ArrayList<>();
		collectHoverComponents(message, hoverComponents);

		for (Component hover : hoverComponents) {
			String hoverText = cleanText(hover.getString());

			if (hoverText.startsWith("Added items:")) {
				parseStructuredHover(hover, additions);
			}

			Matcher matcher = SACK_COMPACT_PATTERN.matcher(hoverText);

			while (matcher.find()) {
				if ("+".equals(matcher.group(1))) {
					addSackEntry(additions, matcher.group(3), matcher.group(2));
				}
			}
		}

		if (additions.isEmpty()) {
			String visible = clean.substring("[Sacks]".length()).trim();
			Matcher matcher = SACK_COMPACT_PATTERN.matcher(visible);

			while (matcher.find()) {
				if ("+".equals(matcher.group(1))) {
					addSackEntry(additions, matcher.group(3), matcher.group(2));
				}
			}

			if (additions.isEmpty()) {
				for (String part : visible.split("\\s*[,;]\\s*")) {
					Matcher combined = SACK_LINE_COMBINED_PATTERN.matcher(part.trim());

					if (combined.matches() && "+".equals(combined.group(1))) {
						addSackEntry(additions, combined.group(3), combined.group(2));
					}
				}
			}
		}

		for (Map.Entry<String, Integer> entry : additions.entrySet()) {
			this.trigger(entry.getKey(), entry.getValue());
		}
	}

	private static void addSackEntry(Map<String, Integer> additions, String name, String countText) {
		String itemName = name.trim();
		int amount = parseAmount(countText);
		additions.merge(itemName, amount, Math::max);
	}

	private static void collectHoverComponents(Component component, List<Component> output) {
		if (component.getStyle().getHoverEvent() instanceof HoverEvent.ShowText showText) {
			output.add(showText.value());
		}

		for (Component sibling : component.getSiblings()) {
			collectHoverComponents(sibling, output);
		}
	}

	private static void parseStructuredHover(Component hover, Map<String, Integer> additions) {
		List<String> trimmed = new ArrayList<>();

		for (String part : hover.getString().split("\\R")) {
			String clean = cleanText(part);

			if (!clean.isEmpty()) {
				trimmed.add(clean);
			}
		}

		if (trimmed.size() <= 1) {
			List<String> leaves = new ArrayList<>();
			collectLeafTexts(hover, leaves);

			for (String leaf : leaves) {
				for (String part : leaf.split("\\R")) {
					String clean = cleanText(part);

					if (!clean.isEmpty()) {
						trimmed.add(clean);
					}
				}
			}
		}

		int index = 0;

		while (index < trimmed.size() && !trimmed.get(index).startsWith("Added items:")) {
			index++;
		}

		index++;

		while (index < trimmed.size()) {
			String line = trimmed.get(index);

			if (SACK_LINE_COUNT_PATTERN.matcher(line).matches()) {
				String sign = line.substring(0, 1);
				String count = line.substring(1);
				int itemIndex = index + 1;

				while (itemIndex < trimmed.size() && SACK_LINE_COUNT_PATTERN.matcher(trimmed.get(itemIndex)).matches()) {
					itemIndex++;
				}

				if (itemIndex >= trimmed.size()) {
					break;
				}

				if ("+".equals(sign)) {
					addSackEntry(additions, trimmed.get(itemIndex), count);
				}

				index = itemIndex + 1;
				continue;
			}

			Matcher combined = SACK_LINE_COMBINED_PATTERN.matcher(line);

			if (combined.matches() && "+".equals(combined.group(1))) {
				addSackEntry(additions, combined.group(3), combined.group(2));
			}

			index++;
		}
	}

	private static void collectLeafTexts(Component component, List<String> output) {
		if (component.getContents() instanceof PlainTextContents.LiteralContents literal) {
			output.add(literal.text());
		}

		for (Component sibling : component.getSiblings()) {
			collectLeafTexts(sibling, output);
		}
	}

	private void onTick(Minecraft client) {
		Screen screen = client.gui.screen();

		if (screen != this.lastScreen) {
			this.lastScreen = screen;
			this.seenSlots.clear();
			this.triggeredInScreen.clear();
		}

		if (!(screen instanceof AbstractContainerScreen<?> containerScreen) || client.player == null) {
			return;
		}

		if (!SkyBlockTracker.INSTANCE.isInSkyBlock()) {
			return;
		}

		String title = cleanText(containerScreen.getTitle().getString());

		if (!LOOT_SCREEN_TITLE.matcher(title).find()) {
			return;
		}

		List<Slot> slots = containerScreen.getMenu().slots;

		for (int i = 0; i < slots.size(); i++) {
			Slot slot = slots.get(i);

			if (slot.container == client.player.getInventory()) {
				continue;
			}

			ItemStack stack = slot.getItem();

			if (stack.isEmpty()) {
				this.seenSlots.remove(i);
				continue;
			}

			String name = cleanText(stack.getHoverName().getString());
			int count = stack.getCount();
			SeenStack previous = this.seenSlots.get(i);

			if (previous != null && previous.name().equals(name) && count <= previous.count()) {
				continue;
			}

			this.seenSlots.put(i, new SeenStack(name, count));
			DropDefinition drop = DropRegistry.INSTANCE.find(name);

			if (drop != null && this.triggeredInScreen.add(drop.id())) {
				DropAnimationManager.INSTANCE.trigger(drop, count);
			}
		}
	}

	record ParsedDrop(String name, int amount) {
	}

	private record AliasMatch(String alias, DropDefinition drop) {
	}

	private record SeenStack(String name, int count) {
	}
}
