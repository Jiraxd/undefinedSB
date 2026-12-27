package dev.undefinedsb.client.party;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

public final class PartyManager {
	public static final PartyManager INSTANCE = new PartyManager();

	private static final int DEFAULT_MAX_PARTY_SIZE = 5;
	private static final int LIST_CAPTURE_TIMEOUT_MS = 5000;
	private static final Pattern LIST_HEADER = Pattern.compile("^Party Members \\((\\d+)\\):?$");
	private static final Pattern LIST_KIND_LINE = Pattern.compile("^Party (Leader|Moderators|Members):\\s*(.+)$");
	private static final Pattern JOIN_PATTERN = Pattern.compile("^(?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16})\\s+(?:has\\s+)?joined the party[.!]?(?:\\s*\\((\\d+)/(\\d+)\\))?$");
	private static final Pattern PARTY_FINDER_JOIN_PATTERN = Pattern.compile("^(?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16})\\s+(?:has\\s+)?joined the (?:dungeon )?group[!.]?.*$");
	private static final Pattern PARTY_FINDER_LEAVE_PATTERN = Pattern.compile("^(?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16})\\s+(?:has\\s+)?left the (?:dungeon )?group[!.]?.*$");
	private static final Pattern LEAVE_PATTERN = Pattern.compile("^(?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16})\\s+(?:has\\s+)?(?:left the party|been removed from the party|been kicked from the party|was removed from the party|was kicked from the party|is no longer in the party)[.!]?(?:\\s*\\((\\d+)/(\\d+)\\))?$");
	private static final Pattern OFFLINE_KICK_PATTERN = Pattern.compile("^Kicked (?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16}) because they were offline[.!]?$");
	private static final Pattern DISCONNECTED_PATTERN = Pattern.compile("^(?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16})\\s+was removed from your party because they disconnected[.!]?$");
	private static final Pattern TRANSFER_ON_LEAVE_PATTERN = Pattern.compile("^The party was transferred to (?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16}) because (?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16}) left[.!]?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern TRANSFER_PATTERN = Pattern.compile("^The party was transferred to (?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16}) by (?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16})[.!]?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern DISBANDED_BY_MEMBER_PATTERN = Pattern.compile("^(?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16})\\s+has disbanded the party[!.]?$");
	private static final Pattern PARTY_CHAT_AUTHOR_PATTERN = Pattern.compile("^Party > (?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16}):.*$");
	private static final Pattern SELF_JOIN_PATTERN = Pattern.compile("^You\\s+(?:have\\s+)?joined\\s+(?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{1,16})'s party[.!]?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern SELF_JOIN_UNKNOWN_LEADER = Pattern.compile("^You\\s+(?:have\\s+)?joined\\s+(?:the\\s+)?party[.!]?$", Pattern.CASE_INSENSITIVE);
	private static final Pattern SELF_LEAVE_PATTERN = Pattern.compile(
			"^(?:You\\s+(?:have\\s+)?(?:left|been removed from|been kicked from|are no longer in) the party.*|You are not (?:currently )?in a party[.!]?|(?:The|Your) party (?:was|has been) disbanded.*)$",
			Pattern.CASE_INSENSITIVE
	);

	private final Map<String, String> members = new LinkedHashMap<>();
	private final Map<String, String> listCapture = new LinkedHashMap<>();
	private String leaderKey;
	private String listLeaderKey;
	private boolean inParty;
	private boolean listCaptureActive;
	private int listExpected;
	private int listReceived;
	private int listMisses;
	private long listCaptureExpiresAt;
	private int maxPartySize = DEFAULT_MAX_PARTY_SIZE;
	private boolean fullPromptShown;
	private long lastListRequestMillis;
	private int syncDelayTicks = -1;
	private ClientPacketListener lastConnection;
	private int version;

	private PartyManager() {
	}

	public void register() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) {
				this.onChatMessage(message);
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	public List<PartyMember> snapshot() {
		List<PartyMember> result = new ArrayList<>(this.members.size());
		String leader = this.leaderKey;
		this.members.forEach((key, name) -> {
			if (key.equals(leader)) {
				result.add(new PartyMember(name, true));
			}
		});
		this.members.forEach((key, name) -> {
			if (!key.equals(leader)) {
				result.add(new PartyMember(name, false));
			}
		});
		return List.copyOf(result);
	}

	public boolean isInParty() {
		return this.inParty || !this.members.isEmpty();
	}

	public int size() {
		return this.members.size();
	}

	public int maxPartySize() {
		return this.maxPartySize;
	}

	public int version() {
		return this.version;
	}

	public boolean isLeader(String name) {
		return name != null && key(name).equals(this.leaderKey);
	}

	public void requestRosterSync() {
		Minecraft client = Minecraft.getInstance();

		if (client.player == null || client.getConnection() == null || !SkyBlockTracker.INSTANCE.isOnHypixel()) {
			return;
		}

		long now = System.currentTimeMillis();

		if (now - this.lastListRequestMillis < 3000L) {
			return;
		}

		this.lastListRequestMillis = now;

		try {
			client.getConnection().sendCommand("p list");
		} catch (RuntimeException ignored) {
		}
	}

	private void tick(Minecraft client) {
		if (!UndefinedSBConfig.PARTY_ENABLED.get()) {
			if (this.isInParty()) {
				this.clearState(true);
			}

			this.lastConnection = client.getConnection();
			return;
		}

		ClientPacketListener connection = client.getConnection();

		if (connection != this.lastConnection) {
			this.lastConnection = connection;
			this.clearState(true);
		}

		if (connection == null || !SkyBlockTracker.INSTANCE.isOnHypixel()) {
			if (this.isInParty()) {
				this.clearState(true);
			}

			return;
		}

		if (this.listCaptureActive && System.currentTimeMillis() > this.listCaptureExpiresAt) {
			this.listCaptureActive = false;
			this.listCapture.clear();
		}

		if (this.syncDelayTicks > 0) {
			this.syncDelayTicks--;

			if (this.syncDelayTicks == 0) {
				this.syncDelayTicks = -1;
				this.requestRosterSync();
			}
		}
	}

	private void onChatMessage(Component message) {
		if (!UndefinedSBConfig.PARTY_ENABLED.get() || !SkyBlockTracker.INSTANCE.isInSkyBlock()) {
			return;
		}

		String clean = ChatFormatting.stripFormatting(message.getString());

		if (clean == null) {
			return;
		}

		clean = clean.replaceAll("\\s+", " ").trim();

		if (clean.isEmpty()) {
			return;
		}

		if (this.listCaptureActive) {
			if (System.currentTimeMillis() > this.listCaptureExpiresAt) {
				this.listCaptureActive = false;
				this.listCapture.clear();
			} else if (this.handleListLine(clean)) {
				return;
			}
		}

		Matcher header = LIST_HEADER.matcher(clean);

		if (header.matches()) {
			this.startListCapture(Integer.parseInt(header.group(1)));
			return;
		}

		Matcher chatAuthor = PARTY_CHAT_AUTHOR_PATTERN.matcher(clean);

		if (chatAuthor.matches()) {
			this.onPartyChatAuthor(chatAuthor.group(1));
			return;
		}

		boolean partyFinderArrow = false;

		if (clean.startsWith("Party Finder:") || clean.startsWith("[Party Finder]")) {
			int prefixLength = clean.startsWith("Party Finder:") ? "Party Finder:".length() : "[Party Finder]".length();
			clean = clean.substring(prefixLength).trim();
		} else if (clean.startsWith("Party Finder >")) {
			clean = clean.substring("Party Finder >".length()).trim();
			partyFinderArrow = true;
		} else if (clean.startsWith("Party Finder>")) {
			clean = clean.substring("Party Finder>".length()).trim();
			partyFinderArrow = true;
		}

		if (clean.isEmpty()) {
			return;
		}

		if (partyFinderArrow) {
			Matcher finderJoin = PARTY_FINDER_JOIN_PATTERN.matcher(clean);

			if (finderJoin.matches()) {
				String lower = clean.toLowerCase(Locale.ROOT);
				Integer capacity = lower.contains("dungeon group") ? 5 : (lower.contains("joined the group") ? 4 : null);
				this.onMemberJoined(finderJoin.group(1), null, capacity);
				return;
			}

			Matcher finderLeave = PARTY_FINDER_LEAVE_PATTERN.matcher(clean);

			if (finderLeave.matches()) {
				this.onMemberLeft(finderLeave.group(1));
				return;
			}
		}

		Matcher selfJoin = SELF_JOIN_PATTERN.matcher(clean);

		if (selfJoin.matches()) {
			this.onSelfJoined(selfJoin.group(1));
			return;
		}

		if (SELF_JOIN_UNKNOWN_LEADER.matcher(clean).matches()) {
			this.onSelfJoined(null);
			return;
		}

		if (SELF_LEAVE_PATTERN.matcher(clean).matches()) {
			this.clearParty();
			return;
		}

		Matcher transferOnLeave = TRANSFER_ON_LEAVE_PATTERN.matcher(clean);

		if (transferOnLeave.matches()) {
			this.transferLeader(transferOnLeave.group(1), transferOnLeave.group(2));
			return;
		}

		Matcher transfer = TRANSFER_PATTERN.matcher(clean);

		if (transfer.matches()) {
			this.transferLeader(transfer.group(1), null);
			return;
		}

		Matcher disbandedByMember = DISBANDED_BY_MEMBER_PATTERN.matcher(clean);

		if (disbandedByMember.matches()) {
			this.clearParty();
			return;
		}

		Matcher offlineKick = OFFLINE_KICK_PATTERN.matcher(clean);

		if (offlineKick.matches()) {
			this.onMemberLeft(offlineKick.group(1));
			return;
		}

		Matcher disconnected = DISCONNECTED_PATTERN.matcher(clean);

		if (disconnected.matches()) {
			this.onMemberLeft(disconnected.group(1));
			return;
		}

		Matcher join = JOIN_PATTERN.matcher(clean);

		if (join.matches()) {
			String name = join.group(1);
			Integer count = join.group(2) == null ? null : parseInt(join.group(2));
			Integer capacity = join.group(3) == null ? null : parseInt(join.group(3));
			this.onMemberJoined(name, count, capacity);
			return;
		}

		Matcher leave = LEAVE_PATTERN.matcher(clean);

		if (leave.matches()) {
			this.onMemberLeft(leave.group(1));
		}
	}

	private static int parseInt(String raw) {
		try {
			return Integer.parseInt(raw);
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private void startListCapture(int expected) {
		this.listCaptureActive = true;
		this.listExpected = Math.max(0, expected);
		this.listReceived = 0;
		this.listMisses = 0;
		this.listCapture.clear();
		this.listLeaderKey = null;
		this.listCaptureExpiresAt = System.currentTimeMillis() + LIST_CAPTURE_TIMEOUT_MS;

		if (this.listExpected == 0) {
			this.finishListCapture();
		}
	}

	private boolean handleListLine(String clean) {
		if (clean.matches("^[-_=]{3,}$")) {
			return true;
		}

		boolean leaderLine = false;
		String namesPart = clean;
		Matcher kind = LIST_KIND_LINE.matcher(clean);

		if (kind.matches()) {
			leaderLine = "Leader".equalsIgnoreCase(kind.group(1));
			namesPart = kind.group(2).trim();
		}

		List<String> names = parseListNames(namesPart);

		if (!names.isEmpty()) {
			for (String name : names) {
				String nameKey = key(name);
				boolean added = !this.listCapture.containsKey(nameKey);
				this.listCapture.putIfAbsent(nameKey, name);

				if (leaderLine && this.listLeaderKey == null) {
					this.listLeaderKey = nameKey;
				}

				if (added) {
					this.listReceived++;
				}
			}

			this.listMisses = 0;

			if (this.listReceived >= this.listExpected) {
				this.finishListCapture();
			}

			return true;
		}

		this.listMisses++;

		if (this.listMisses > 5 || (this.listReceived == 0 && this.listMisses > 2)) {
			this.listCaptureActive = false;
			this.listCapture.clear();
		}

		return false;
	}

	private static List<String> parseListNames(String raw) {
		List<String> names = new ArrayList<>();

		if (raw == null || raw.isBlank()) {
			return names;
		}

		for (String part : raw.split("\\s*(?:●|•)\\s*")) {
			String text = part.replaceFirst("^(?:\\[[^\\]]+\\]\\s*)+", "").replaceFirst("\\s+(?:\\[[^\\]]+\\])+$", "").trim();

			if (text.matches("[A-Za-z0-9_]{1,16}")) {
				names.add(text);
			}
		}

		return names;
	}

	private void finishListCapture() {
		this.listCaptureActive = false;

		if (this.listCapture.isEmpty()) {
			this.listCapture.clear();
			return;
		}

		this.members.clear();
		this.members.putAll(this.listCapture);
		this.listCapture.clear();
		this.leaderKey = this.listLeaderKey != null ? this.listLeaderKey : this.members.keySet().iterator().next();
		this.inParty = !this.members.isEmpty();
		this.maxPartySize = Math.max(this.maxPartySize, this.members.size());
		this.version++;
		this.afterRosterChanged();
	}

	private void onSelfJoined(String leaderName) {
		boolean wasInParty = this.isInParty();
		this.inParty = true;
		this.maxPartySize = DEFAULT_MAX_PARTY_SIZE;

		if (!wasInParty) {
			this.members.clear();
			this.leaderKey = leaderName == null ? null : key(leaderName);
			this.fullPromptShown = false;
			this.syncDelayTicks = 12;
		}

		if (leaderName != null) {
			this.addMemberInternal(leaderName);
		}

		this.ensureSelfMember();
		this.version++;
		this.afterRosterChanged();
	}

	private void onMemberJoined(String name, Integer count, Integer capacity) {
		this.inParty = true;

		if (capacity != null && capacity >= 2 && capacity <= 16) {
			this.maxPartySize = capacity;
		}

		boolean changed = this.addMemberInternal(name);
		changed |= this.ensureSelfMember();

		if (changed) {
			this.version++;
			this.afterRosterChanged();
		}

		if (count != null && capacity != null && capacity >= 2 && count >= capacity) {
			this.promptFullNow(count, capacity);
		}
	}

	private void onPartyChatAuthor(String name) {
		this.inParty = true;
		boolean changed = this.addMemberInternal(name);
		changed |= this.ensureSelfMember();

		if (changed) {
			this.version++;
			this.afterRosterChanged();
		}
	}

	private void transferLeader(String newLeader, String leavingMember) {
		if (leavingMember != null) {
			this.members.remove(key(leavingMember));
		}

		if (newLeader != null && newLeader.matches("[A-Za-z0-9_]{1,16}")) {
			this.addMemberInternal(newLeader);
			this.leaderKey = key(newLeader);
		}

		this.version++;
		this.afterRosterChanged();
	}

	private boolean ensureSelfMember() {
		Minecraft client = Minecraft.getInstance();
		String selfName = client.getUser() != null ? client.getUser().getName() : null;

		if (selfName == null || !selfName.matches("[A-Za-z0-9_]{1,16}")) {
			return false;
		}

		return this.addMemberInternal(selfName);
	}

	private boolean addMemberInternal(String name) {
		if (name == null || name.isBlank()) {
			return false;
		}

		String key = key(name);
		String existing = this.members.get(key);

		if (existing != null) {
			if (!existing.equals(name)) {
				this.members.put(key, name);
				return true;
			}

			return false;
		}

		this.members.put(key, name);
		return true;
	}

	private void onMemberLeft(String name) {
		Minecraft client = Minecraft.getInstance();
		String selfName = client.getUser() != null ? client.getUser().getName() : null;

		if (selfName != null && key(selfName).equals(key(name))) {
			this.clearParty();
			return;
		}

		if (this.members.remove(key(name)) != null) {
			if (key(name).equals(this.leaderKey)) {
				this.leaderKey = null;
			}

			this.version++;
			this.afterRosterChanged();
		}
	}

	private void afterRosterChanged() {
		if (this.members.size() < this.maxPartySize) {
			this.fullPromptShown = false;
		}

		this.maybePromptFull();
		PartyProfileService.INSTANCE.onRosterChanged(this.snapshot());
	}

	private void maybePromptFull() {
		if (this.members.size() >= this.maxPartySize) {
			this.promptFullNow(null, null);
		}
	}

	private void promptFullNow(Integer reportedCount, Integer reportedCapacity) {
		if (this.fullPromptShown || !UndefinedSBConfig.PARTY_ENABLED.get() || !UndefinedSBConfig.PARTY_FULL_PROMPT.get()) {
			return;
		}

		if (!this.isInParty() || this.members.size() < 2 || !SkyBlockTracker.INSTANCE.isInSkyBlock() || this.inDungeonOrKuudra()) {
			return;
		}

		Minecraft client = Minecraft.getInstance();

		if (client.player == null) {
			return;
		}

		this.fullPromptShown = true;
		int shownCount = reportedCount != null ? reportedCount : this.members.size();
		int shownCapacity = reportedCapacity != null ? reportedCapacity : Math.max(this.maxPartySize, shownCount);
		String sizeText = shownCount + "/" + shownCapacity;
		Component clickable = Component.literal("[Open Party Check]")
				.withStyle(ChatFormatting.GREEN)
				.withStyle(ChatFormatting.UNDERLINE)
				.withStyle(style -> style
						.withClickEvent(new ClickEvent.RunCommand("/undefinedsb party"))
						.withHoverEvent(new HoverEvent.ShowText(Component.literal("Scan gear, pets, MP and missing items before warping."))));
		Component message = Component.literal("[undefinedSB] ").withStyle(ChatFormatting.DARK_AQUA)
				.append(Component.literal("Party is full (" + sizeText + ") - ").withStyle(ChatFormatting.GRAY))
				.append(clickable)
				.append(Component.literal(" or run /undefinedsb party").withStyle(ChatFormatting.DARK_GRAY));
		client.player.sendSystemMessage(message);
	}

	private boolean inDungeonOrKuudra() {
		String location = SkyBlockTracker.INSTANCE.getLocation();

		if (location == null) {
			return false;
		}

		String lower = location.toLowerCase(Locale.ROOT);
		return lower.contains("kuudra")
				|| lower.contains("catacombs")
				|| lower.contains("dungeon floor")
				|| lower.contains("master mode")
				|| lower.contains("the rift");
	}

	public void clearParty() {
		this.clearState(true);
	}

	private void clearState(boolean notifyService) {
		boolean hadState = this.isInParty() || this.listCaptureActive;
		this.members.clear();
		this.listCapture.clear();
		this.listCaptureActive = false;
		this.leaderKey = null;
		this.listLeaderKey = null;
		this.inParty = false;
		this.maxPartySize = DEFAULT_MAX_PARTY_SIZE;
		this.fullPromptShown = false;
		this.syncDelayTicks = -1;
		this.lastListRequestMillis = 0L;

		if (hadState) {
			this.version++;

			if (notifyService) {
				PartyProfileService.INSTANCE.onRosterChanged(List.of());
			}
		}
	}

	private static String key(String name) {
		return name == null ? "" : name.toLowerCase(Locale.ROOT);
	}
}
