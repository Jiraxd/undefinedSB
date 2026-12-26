package dev.undefinedsb.client.dungeon;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class TerminalTracker {
	public static final TerminalTracker INSTANCE = new TerminalTracker();

	private static final String PHASE_START = "[BOSS] Storm: I should have known that I stood no chance.";
	private static final String CORE_ENTRANCE = "The Core entrance is opening!";
	private static final Pattern TERMINAL_PATTERN = Pattern.compile("^(\\w+) activated a terminal! \\(\\d+/\\d+\\)$");
	private static final Pattern DEVICE_PATTERN = Pattern.compile("^(\\w+) completed a device! \\(\\d+/\\d+\\)$");
	private static final Pattern LEVER_PATTERN = Pattern.compile("^(\\w+) activated a lever! \\(\\d+/\\d+\\)$");

	private final Map<String, PlayerCounts> counts = new LinkedHashMap<>();

	private TerminalTracker() {
	}

	public void register() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) {
				this.onChatMessage(message);
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!UndefinedSBConfig.DUNGEONS_TERMINAL_TRACKER.get() || !SkyBlockTracker.INSTANCE.isInSkyBlock()) {
				this.counts.clear();
			}
		});
	}

	private void onChatMessage(Component message) {
		if (!UndefinedSBConfig.DUNGEONS_TERMINAL_TRACKER.get() || !SkyBlockTracker.INSTANCE.isInSkyBlock()) {
			return;
		}

		String clean = ChatFormatting.stripFormatting(message.getString());

		if (clean == null) {
			return;
		}

		clean = clean.replaceAll("\\s+", " ").trim();

		if (clean.equals(PHASE_START)) {
			this.counts.clear();
			return;
		}

		if (clean.equals(CORE_ENTRANCE)) {
			this.printSummaryAndClear();
			return;
		}

		Matcher terminal = TERMINAL_PATTERN.matcher(clean);

		if (terminal.matches()) {
			this.counts.computeIfAbsent(terminal.group(1), name -> new PlayerCounts()).terminals++;
			return;
		}

		Matcher device = DEVICE_PATTERN.matcher(clean);

		if (device.matches()) {
			this.counts.computeIfAbsent(device.group(1), name -> new PlayerCounts()).devices++;
			return;
		}

		Matcher lever = LEVER_PATTERN.matcher(clean);

		if (lever.matches()) {
			this.counts.computeIfAbsent(lever.group(1), name -> new PlayerCounts()).levers++;
		}
	}

	private void printSummaryAndClear() {
		try {
			if (this.counts.isEmpty()) {
				return;
			}

			Minecraft client = Minecraft.getInstance();

			if (client.player == null) {
				return;
			}

			for (Map.Entry<String, PlayerCounts> entry : this.counts.entrySet()) {
				PlayerCounts player = entry.getValue();
				String line = entry.getKey() + " | " + player.levers + " levers | " + player.terminals + " terminals | " + player.devices + " devices";
				client.player.sendSystemMessage(Component.literal("[undefinedSB] ").withStyle(ChatFormatting.DARK_AQUA)
						.append(Component.literal(line).withStyle(ChatFormatting.GRAY)));
			}
		} finally {
			this.counts.clear();
		}
	}

	private static final class PlayerCounts {
		private int levers;
		private int terminals;
		private int devices;
	}
}
