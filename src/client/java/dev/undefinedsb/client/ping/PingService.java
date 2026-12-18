package dev.undefinedsb.client.ping;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

public final class PingService {
	public static final PingService INSTANCE = new PingService();

	private static final Pattern PARTY_MESSAGE = Pattern.compile("^Party\\s*>\\s*([^:]+):\\s*(.*)$");
	private static final Pattern USERNAME_TOKEN = Pattern.compile("[A-Za-z0-9_]+");
	private static final long REPLY_COOLDOWN_NANOS = 3_000_000_000L;
	private static final long PING_INTERVAL_NANOS = 1_000_000_000L;

	private long lastReplyNanos;
	private long lastPingSentNanos;
	private ClientPacketListener lastConnection;
	private volatile int measuredPingMs = -1;

	private PingService() {
	}

	public void register() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) {
				this.onChatMessage(message);
			}
		});
		ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, timestamp) -> this.onChatMessage(message));
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft client) {
		ClientPacketListener connection = client.getConnection();

		if (connection != this.lastConnection) {
			this.lastConnection = connection;
			this.measuredPingMs = -1;
			this.lastPingSentNanos = 0L;
		}

		if (connection == null || client.player == null) {
			return;
		}

		long now = System.nanoTime();

		if (now - this.lastPingSentNanos >= PING_INTERVAL_NANOS) {
			this.lastPingSentNanos = now;
			connection.send(new ServerboundPingRequestPacket(Util.getMillis()));
		}
	}

	public void onPong(long sentTimeMillis) {
		long elapsed = Util.getMillis() - sentTimeMillis;

		if (elapsed < 0L || elapsed > 30_000L) {
			return;
		}

		this.measuredPingMs = (int) Math.min(60_000L, elapsed);
	}

	public static int currentPing() {
		Minecraft client = Minecraft.getInstance();

		if (client.player == null || client.player.connection == null) {
			return 0;
		}

		int measured = INSTANCE.measuredPingMs;

		if (measured >= 0) {
			return measured;
		}

		PlayerInfo info = client.player.connection.getPlayerInfo(client.player.getUUID());
		return info != null ? Math.max(0, info.getLatency()) : 0;
	}

	public static String formattedPing() {
		return "Current ping: " + currentPing() + "ms";
	}

	private void onChatMessage(Component message) {
		Minecraft client = Minecraft.getInstance();

		if (client.player == null || !UndefinedSBConfig.CHAT_AUTO_PING_REPLY.get() || !SkyBlockTracker.INSTANCE.isOnHypixel()) {
			return;
		}

		String clean = ChatFormatting.stripFormatting(message.getString());

		if (clean == null) {
			return;
		}

		clean = clean.replaceAll("\\s+", " ").trim();
		Matcher matcher = PARTY_MESSAGE.matcher(clean);

		if (!matcher.matches()) {
			return;
		}

		if (!matcher.group(2).trim().equalsIgnoreCase("!ping")) {
			return;
		}

		if (containsUsername(matcher.group(1), client.getUser().getName())) {
			return;
		}

		long now = System.nanoTime();

		if (this.lastReplyNanos != 0L && now - this.lastReplyNanos < REPLY_COOLDOWN_NANOS) {
			return;
		}

		this.lastReplyNanos = now;
		client.player.connection.sendCommand("pc " + formattedPing());
	}

	private static boolean containsUsername(String author, String username) {
		Matcher matcher = USERNAME_TOKEN.matcher(author);

		while (matcher.find()) {
			if (matcher.group().equalsIgnoreCase(username)) {
				return true;
			}
		}

		return false;
	}
}
