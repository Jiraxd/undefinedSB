package dev.undefinedsb.client.drops;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.undefinedsb.client.animation.DropAnimationManager;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.drops.DropDefinition;
import dev.undefinedsb.drops.DropFormat;
import dev.undefinedsb.drops.DropRegistry;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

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
	private static final Pattern SACK_LINE_PATTERN = Pattern.compile("^([+-])([\\d,]+)\\s+(.+)\\s+\\(([^()]+)\\)$");
	private static final Pattern SACK_MOVED_PATTERN = Pattern.compile("^Moved\\s+([\\d,]+)\\s+(.+?)\\s+from your Sacks to your inventory\\.?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern SACK_STORED_PATTERN = Pattern.compile("(?i)Stored:\\s*([\\d,.]+[kKmMbB]?)");
	private static final Pattern SACK_SCREEN_TITLE = Pattern.compile("(?i)^(?!(?:sacks|sack of sacks)$)(?:.*\\s)?sacks?$");
	private static final Pattern EXPERIMENT_SCREEN_TITLE = Pattern.compile("(?i)(?:superpairs|chronomatron|ultrasequencer|experiment(?:ation table| over)?|superpairs rewards)");
	private static final Pattern LOOT_SCREEN_TITLE = Pattern.compile(
			"(?i)(?:\\b(?:wood|gold|diamond|emerald|obsidian|bedrock|free|paid)\\s+chest(?:\\s+chest)?\\b"
					+ "|\\brewards?\\b|\\bloot\\b|\\bcroesus\\b|\\bvesuvius\\b|catacombs\\s*-\\s*floor|kuudra\\s*-|\\bkuudra\\b"
					+ "|\\btreasure\\s+stash\\b|\\btreasure\\s+chest\\b)"
	);

	private final Map<Integer, SeenStack> seenSlots = new HashMap<>();
	private final Set<String> triggeredInScreen = new HashSet<>();
	private Screen lastScreen;
	private long lastExperimentScreenNanos;
	private long lastSackScanNanos;
	private boolean crystalNucleusLootActive;
	private boolean crystalNucleusLootRewards;
	private long lastCrystalNucleusLootNanos;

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

		Matcher moved = SACK_MOVED_PATTERN.matcher(clean);

		if (moved.matches()) {
			this.handleGfsMoved(moved.group(2).trim(), parseAmount(moved.group(1)));
			return;
		}

		if (clean.toUpperCase(Locale.ROOT).contains("CRYSTAL NUCLEUS LOOT BUNDLE")) {
			this.crystalNucleusLootActive = true;
			this.crystalNucleusLootRewards = false;
			this.lastCrystalNucleusLootNanos = System.nanoTime();
			return;
		}

		if (this.crystalNucleusLootActive) {
			this.handleCrystalNucleusLootLine(rawChatText(message), clean);
			return;
		}

		ParsedDrop experimentDrop = parseExperimentChatDrop(clean);

		if (experimentDrop != null) {
			this.trigger(experimentDrop.name(), experimentDrop.amount());
			return;
		}

		ParsedDrop parsed = parseChatDrop(clean);

		if (parsed != null) {
			this.trigger(parsed.name(), parsed.amount());
		}
	}

	private void handleGfsMoved(String item, int amount) {
		Integer remaining = SackTracker.INSTANCE.remove(item, amount);
		SackTracker.INSTANCE.save();
		String displayName = SackTracker.INSTANCE.displayName(item);

		if (remaining != null) {
			sendClientMessage(displayName + " left in Sacks: " + String.format(Locale.US, "%,d", remaining));
		} else {
			sendClientMessage(displayName + " left in Sacks: unknown (open a Sack once to sync)");
		}
	}

	private static ParsedDrop parseExperimentChatDrop(String clean) {
		String trimmed = clean.trim();

		if (!trimmed.startsWith("+")) {
			return null;
		}

		String reward = trimmed.substring(1).trim();
		reward = reward.replaceFirst("^\\[Lvl\\s+\\d+]\\s*", "");
		reward = reward.replaceFirst("\\s*\\((?:Stakes|Pairs)\\)\\s*$", "");

		if (reward.isEmpty() || reward.endsWith("Enchanting Exp") || reward.endsWith("Superpairs clicks")) {
			return null;
		}

		return DropRegistry.INSTANCE.find(reward) != null ? new ParsedDrop(reward, 1) : null;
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

	private static String rawChatText(Component text) {
		if (text == null) {
			return "";
		}

		String stripped = ChatFormatting.stripFormatting(text.getString());
		return stripped == null ? "" : stripped;
	}

	private void handleCrystalNucleusLootLine(String raw, String clean) {
		this.lastCrystalNucleusLootNanos = System.nanoTime();

		if (isSeparatorLine(clean)) {
			this.crystalNucleusLootActive = false;
			this.crystalNucleusLootRewards = false;
			return;
		}

		if (clean.equalsIgnoreCase("REWARDS")) {
			this.crystalNucleusLootRewards = true;
			return;
		}

		if (!this.crystalNucleusLootRewards || leadingSpaces(raw) < 4) {
			return;
		}

		String line = clean;

		while (line.startsWith("+")) {
			line = line.substring(1).trim();
		}

		if (line.isEmpty()) {
			return;
		}

		ParsedDrop parsed = parseCountedName(line);

		if (parsed != null) {
			this.trigger(parsed.name(), parsed.amount());
		}
	}

	private static int leadingSpaces(String text) {
		int count = 0;

		while (count < text.length() && text.charAt(count) == ' ') {
			count++;
		}

		return count;
	}

	private static boolean isSeparatorLine(String clean) {
		if (clean.length() < 8) {
			return false;
		}

		for (int i = 0; i < clean.length(); i++) {
			if (clean.charAt(i) != '\u25AC') {
				return false;
			}
		}

		return true;
	}

	private void handleSackMessage(Component message, String clean) {
		Set<SackChange> changes = new LinkedHashSet<>();
		List<Component> hoverComponents = new ArrayList<>();
		collectHoverComponents(message, hoverComponents);

		for (Component hover : hoverComponents) {
			collectSackChangesFromHover(hover, changes);
		}

		if (changes.isEmpty()) {
			Map<String, Integer> additions = new LinkedHashMap<>();

			for (Component hover : hoverComponents) {
				if (cleanText(hover.getString()).startsWith("Added items:")) {
					parseStructuredHover(hover, additions);
				}
			}

			for (Map.Entry<String, Integer> entry : additions.entrySet()) {
				addSackChange(changes, "+", Integer.toString(entry.getValue()), entry.getKey(), "");
			}
		}

		if (changes.isEmpty()) {
			String visible = clean.substring("[Sacks]".length()).trim();
			Matcher matcher = SACK_LINE_PATTERN.matcher(visible);

			if (matcher.matches()) {
				addSackChange(changes, matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
			} else {
				Matcher compact = SACK_COMPACT_PATTERN.matcher(visible);

				while (compact.find()) {
					addSackChange(changes, compact.group(1), compact.group(2), compact.group(3), compact.group(4));
				}
			}

			if (changes.isEmpty()) {
				for (String part : visible.split("\\s*[,;]\\s*")) {
					Matcher combined = SACK_LINE_COMBINED_PATTERN.matcher(part.trim());

					if (combined.matches()) {
						addSackChange(changes, combined.group(1), combined.group(2), combined.group(3), "");
					}
				}
			}
		}

		if (changes.isEmpty()) {
			return;
		}

		long addedValue = 0L;

		for (SackChange change : changes) {
			SackTracker.INSTANCE.applyChange(change.item(), change.delta());

			if (change.delta() > 0) {
				this.trigger(change.item(), change.delta());
				long unitPrice = DropValueManager.INSTANCE.priceForItemName(change.item());
				addedValue += unitPrice * change.delta();
			}
		}

		SackTracker.INSTANCE.save();

		if (addedValue > 0 && UndefinedSBConfig.CHAT_SACK_VALUE.get()) {
			sendClientMessage("Added to Sacks: +" + DropFormat.compactCoins(addedValue) + " coins (" + DropValueManager.INSTANCE.priceSourceLabel() + ")");
		}
	}

	private static void collectSackChangesFromHover(Component hover, Set<SackChange> changes) {
		String raw = hover.getString();

		if (raw == null) {
			return;
		}

		int before = changes.size();

		for (String line : raw.split("\\R")) {
			String text = cleanText(line);

			if (text.isEmpty()) {
				continue;
			}

			Matcher lineMatcher = SACK_LINE_PATTERN.matcher(text);

			if (lineMatcher.matches()) {
				addSackChange(changes, lineMatcher.group(1), lineMatcher.group(2), lineMatcher.group(3), lineMatcher.group(4));
				continue;
			}

			Matcher compact = SACK_COMPACT_PATTERN.matcher(text);

			while (compact.find()) {
				addSackChange(changes, compact.group(1), compact.group(2), compact.group(3), compact.group(4));
			}
		}

		if (changes.size() == before) {
			Matcher compact = SACK_COMPACT_PATTERN.matcher(cleanText(raw));

			while (compact.find()) {
				addSackChange(changes, compact.group(1), compact.group(2), compact.group(3), compact.group(4));
			}
		}
	}

	private static void addSackChange(Set<SackChange> changes, String sign, String countText, String name, String sacks) {
		String itemName = name.trim();
		int amount = parseAmount(countText);

		if (itemName.isEmpty() || amount <= 0) {
			return;
		}

		int delta = "-".equals(sign) ? -amount : amount;
		changes.add(new SackChange(delta, itemName, sacks == null ? "" : sacks.trim()));
	}

	private static void addSackEntry(Map<String, Integer> additions, String name, String countText) {
		String itemName = name.trim();
		int amount = parseAmount(countText);
		additions.merge(itemName, amount, Math::max);
	}

	private static void sendClientMessage(String text) {
		Minecraft client = Minecraft.getInstance();

		if (client.player != null) {
			client.player.sendSystemMessage(Component.literal("[undefinedSB] ").withStyle(ChatFormatting.DARK_AQUA)
					.append(Component.literal(text).withStyle(ChatFormatting.GRAY)));
		}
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
		if (this.crystalNucleusLootActive && System.nanoTime() - this.lastCrystalNucleusLootNanos > 5_000_000_000L) {
			this.crystalNucleusLootActive = false;
			this.crystalNucleusLootRewards = false;
		}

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

		if (SACK_SCREEN_TITLE.matcher(title).matches()) {
			this.scanSackScreen(containerScreen, client);
			return;
		}

		if (EXPERIMENT_SCREEN_TITLE.matcher(title).find()) {
			this.lastExperimentScreenNanos = System.nanoTime();
			this.scanExperimentScreen(containerScreen, client);
			return;
		}

		if (isIgnoredScreenTitle(title) || !LOOT_SCREEN_TITLE.matcher(title).find()) {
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

	private static boolean isIgnoredScreenTitle(String title) {
		String normalized = DropRegistry.normalize(title);
		return normalized.contains("rngmeter")
				|| normalized.contains("crystalnucleus")
				|| normalized.contains("crystalloot");
	}

	private void scanSackScreen(AbstractContainerScreen<?> screen, Minecraft client) {
		long now = System.nanoTime();

		if (now - this.lastSackScanNanos < 500_000_000L) {
			return;
		}

		this.lastSackScanNanos = now;
		boolean changed = false;

		for (Slot slot : screen.getMenu().slots) {
			if (slot.container == client.player.getInventory()) {
				continue;
			}

			ItemStack stack = slot.getItem();

			if (stack.isEmpty()) {
				continue;
			}

			ItemLore lore = stack.get(DataComponents.LORE);

			if (lore == null) {
				continue;
			}

			for (Component line : lore.lines()) {
				String text = cleanText(line.getString());
				Matcher matcher = SACK_STORED_PATTERN.matcher(text);

				if (matcher.find()) {
					int amount = (int) Math.min(Integer.MAX_VALUE, parseCompactAmount(matcher.group(1)));
					String name = cleanText(stack.getHoverName().getString());
					SackTracker.INSTANCE.setAmount(name, amount);
					changed = true;
					break;
				}
			}
		}

		if (changed) {
			SackTracker.INSTANCE.save();
		}
	}

	private void scanExperimentScreen(AbstractContainerScreen<?> screen, Minecraft client) {
		for (Slot slot : screen.getMenu().slots) {
			if (slot.container == client.player.getInventory()) {
				continue;
			}

			ItemStack stack = slot.getItem();

			if (stack.isEmpty()) {
				continue;
			}

			ItemLore lore = stack.get(DataComponents.LORE);

			if (lore == null) {
				continue;
			}

			List<Component> lines = lore.lines();
			boolean ultraRare = !lines.isEmpty() && cleanText(lines.get(0).getString()).toUpperCase(Locale.ROOT).contains("ULTRA-RARE");

			for (int i = 0; i < lines.size(); i++) {
				String text = cleanText(lines.get(i).getString());
				String reward = null;

				if (text.startsWith("+")) {
					reward = text.substring(1).trim();
					reward = reward.replaceFirst("^\\[Lvl\\s+\\d+]\\s*", "");
					reward = reward.replaceFirst("\\s*\\((?:Stakes|Pairs)\\)\\s*$", "");
				} else if (ultraRare && i > 0) {
					reward = text;
				}

				if (reward == null || reward.isEmpty() || reward.endsWith("Enchanting Exp") || reward.endsWith("Superpairs clicks")) {
					continue;
				}

				DropDefinition drop = DropRegistry.INSTANCE.find(reward);

				if (drop != null && this.triggeredInScreen.add("exp:" + drop.id())) {
					DropAnimationManager.INSTANCE.trigger(drop, 1);
				}
			}
		}
	}

	private static double parseCompactAmount(String raw) {
		String text = raw.replace(",", "").trim().toLowerCase(Locale.ROOT);

		if (text.isEmpty()) {
			return 0.0;
		}

		double multiplier = 1.0;
		char suffix = text.charAt(text.length() - 1);

		if (suffix == 'k' || suffix == 'm' || suffix == 'b') {
			multiplier = suffix == 'k' ? 1_000.0 : (suffix == 'm' ? 1_000_000.0 : 1_000_000_000.0);
			text = text.substring(0, text.length() - 1);
		}

		try {
			return Double.parseDouble(text) * multiplier;
		} catch (NumberFormatException e) {
			return 0.0;
		}
	}

	record ParsedDrop(String name, int amount) {
	}

	private record SackChange(int delta, String item, String sacks) {
	}

	private record SeenStack(String name, int count) {
	}
}
