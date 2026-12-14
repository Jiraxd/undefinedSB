package dev.undefinedsb.skyblock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Tracks whether the player is on Hypixel and, if so, whether they are currently in SkyBlock.
 * The state is refreshed once per client tick by {@code UndefinedSBClient}.
 */
public final class SkyBlockTracker {
	public static final SkyBlockTracker INSTANCE = new SkyBlockTracker();

	private static final char LOCATION_MARKER = '\u23E3'; // ⏣
	private static final int MAX_SIDEBAR_ENTRIES = 15;
	private static final Comparator<PlayerScoreEntry> SIDEBAR_ORDER = Comparator
			.comparingInt(PlayerScoreEntry::value)
			.reversed()
			.thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

	private boolean onHypixel;
	private boolean inSkyBlock;
	private @Nullable String location;

	private SkyBlockTracker() {
	}

	public void update(Minecraft client) {
		this.onHypixel = isHypixelAddress(client.getCurrentServer());
		this.inSkyBlock = false;
		this.location = null;

		if (!this.onHypixel || client.level == null) {
			return;
		}

		Scoreboard scoreboard = client.level.getScoreboard();
		Objective sidebar = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);

		if (sidebar == null) {
			return;
		}

		String title = clean(sidebar.getDisplayName().getString());

		if (!title.toUpperCase(Locale.ROOT).contains("SKYBLOCK")) {
			return;
		}

		this.inSkyBlock = true;
		this.location = findLocation(scoreboard, sidebar);
	}

	public boolean isOnHypixel() {
		return this.onHypixel;
	}

	public boolean isInSkyBlock() {
		return this.inSkyBlock;
	}

	/**
	 * @return the current SkyBlock area name (for example {@code Hub}), or {@code null} if it was not found.
	 */
	public @Nullable String getLocation() {
		return this.location;
	}

	private static @Nullable String findLocation(Scoreboard scoreboard, Objective sidebar) {
		List<PlayerScoreEntry> entries = new ArrayList<>(scoreboard.listPlayerScores(sidebar));
		entries.removeIf(PlayerScoreEntry::isHidden);
		entries.sort(SIDEBAR_ORDER);

		int limit = Math.min(entries.size(), MAX_SIDEBAR_ENTRIES);

		for (int i = 0; i < limit; i++) {
			PlayerScoreEntry entry = entries.get(i);
			PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
			Component lineComponent = PlayerTeam.formatNameForTeam(team, entry.ownerName());
			String line = clean(lineComponent.getString()).trim();
			int markerIndex = line.indexOf(LOCATION_MARKER);

			if (markerIndex < 0) {
				continue;
			}

			String area = line.substring(markerIndex + 1).trim();

			if (!area.isEmpty()) {
				return area;
			}
		}

		return null;
	}

	public static boolean isHypixelAddress(@Nullable ServerData server) {
		return server != null && isHypixelHost(server.ip);
	}

	public static boolean isHypixelHost(@Nullable String address) {
		if (address == null) {
			return false;
		}

		String host = address.trim().toLowerCase(Locale.ROOT);

		if (host.isEmpty() || host.startsWith("[")) {
			return false;
		}

		int portSeparator = host.indexOf(':');

		if (portSeparator >= 0) {
			host = host.substring(0, portSeparator);
		}

		while (host.endsWith(".")) {
			host = host.substring(0, host.length() - 1);
		}

		return host.equals("hypixel.net") || host.endsWith(".hypixel.net")
				|| host.equals("hypixel.io") || host.endsWith(".hypixel.io");
	}

	private static String clean(@Nullable String text) {
		if (text == null) {
			return "";
		}

		String stripped = ChatFormatting.stripFormatting(text);
		return stripped == null ? "" : stripped;
	}
}
