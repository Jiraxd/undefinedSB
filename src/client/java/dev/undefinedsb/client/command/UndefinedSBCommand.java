package dev.undefinedsb.client.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.client.UndefinedSBClient;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public final class UndefinedSBCommand {
	private UndefinedSBCommand() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
				ClientCommands.literal("undefinedsb")
						.executes(UndefinedSBCommand::showStatus)
						.then(ClientCommands.literal("status").executes(UndefinedSBCommand::showStatus))
						.then(ClientCommands.literal("toggle").executes(UndefinedSBCommand::toggleHud))
		));
	}

	private static int showStatus(CommandContext<FabricClientCommandSource> context) {
		SkyBlockTracker tracker = SkyBlockTracker.INSTANCE;
		UndefinedSBConfig config = UndefinedSBConfig.INSTANCE;
		String location = tracker.getLocation();

		String status = "HUD: " + onOff(config.hudEnabled)
				+ " | Hypixel: " + onOff(tracker.isOnHypixel())
				+ " | SkyBlock: " + onOff(tracker.isInSkyBlock())
				+ " | Location: " + (location != null ? location : "n/a");

		context.getSource().sendFeedback(
				Component.literal("[" + UndefinedSB.MOD_NAME + "] ").withStyle(ChatFormatting.AQUA)
						.append(Component.literal(status).withStyle(ChatFormatting.GRAY))
		);
		return Command.SINGLE_SUCCESS;
	}

	private static int toggleHud(CommandContext<FabricClientCommandSource> context) {
		boolean enabled = UndefinedSBClient.toggleHud();
		context.getSource().sendFeedback(
				Component.literal("[" + UndefinedSB.MOD_NAME + "] HUD " + (enabled ? "enabled" : "disabled"))
						.withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED)
		);
		return Command.SINGLE_SUCCESS;
	}

	private static String onOff(boolean value) {
		return value ? "yes" : "no";
	}
}
