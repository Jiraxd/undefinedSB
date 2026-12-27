package dev.undefinedsb.client.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;

import dev.undefinedsb.client.config.GuiPositionsScreen;
import dev.undefinedsb.client.config.UndefinedConfigScreen;
import dev.undefinedsb.client.imuseum.IronmanFeatures;
import dev.undefinedsb.client.imuseum.IronmanMuseumScreen;
import dev.undefinedsb.client.party.PartyFinderScreen;
import dev.undefinedsb.client.ping.PingService;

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
						.executes(UndefinedSBCommand::openConfig)
						.then(ClientCommands.literal("gui").executes(UndefinedSBCommand::openGui))
						.then(ClientCommands.literal("party").executes(UndefinedSBCommand::openParty))
						.then(ClientCommands.literal("imuseum").executes(UndefinedSBCommand::openIronmanMuseum))
						.then(ClientCommands.literal("iaccessories").executes(UndefinedSBCommand::openIronmanAccessories))
						.then(ClientCommands.literal("ping").executes(UndefinedSBCommand::ping))
		));
	}

	private static int openConfig(CommandContext<FabricClientCommandSource> context) {
		FabricClientCommandSource source = context.getSource();
		source.getClient().execute(() -> source.getClient().setScreenAndShow(new UndefinedConfigScreen()));
		return Command.SINGLE_SUCCESS;
	}

	private static int openGui(CommandContext<FabricClientCommandSource> context) {
		FabricClientCommandSource source = context.getSource();
		source.getClient().execute(() -> source.getClient().setScreenAndShow(new GuiPositionsScreen(false)));
		return Command.SINGLE_SUCCESS;
	}

	private static int openParty(CommandContext<FabricClientCommandSource> context) {
		FabricClientCommandSource source = context.getSource();
		source.getClient().execute(() -> source.getClient().setScreenAndShow(new PartyFinderScreen()));
		return Command.SINGLE_SUCCESS;
	}

	private static int openIronmanMuseum(CommandContext<FabricClientCommandSource> context) {
		FabricClientCommandSource source = context.getSource();
		source.getClient().execute(() -> source.getClient().setScreenAndShow(new IronmanMuseumScreen(IronmanFeatures.MUSEUM)));
		return Command.SINGLE_SUCCESS;
	}

	private static int openIronmanAccessories(CommandContext<FabricClientCommandSource> context) {
		FabricClientCommandSource source = context.getSource();
		source.getClient().execute(() -> source.getClient().setScreenAndShow(new IronmanMuseumScreen(IronmanFeatures.ACCESSORIES)));
		return Command.SINGLE_SUCCESS;
	}

	private static int ping(CommandContext<FabricClientCommandSource> context) {
		context.getSource().sendFeedback(Component.literal(PingService.formattedPing()).withStyle(ChatFormatting.GREEN));
		return Command.SINGLE_SUCCESS;
	}
}
