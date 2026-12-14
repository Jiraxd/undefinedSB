package dev.undefinedsb.client;

import com.mojang.blaze3d.platform.InputConstants;

import dev.undefinedsb.UndefinedSB;
import dev.undefinedsb.client.command.UndefinedSBCommand;
import dev.undefinedsb.client.hud.HudRenderer;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class UndefinedSBClient implements ClientModInitializer {
	private static KeyMapping toggleHudKey;

	@Override
	public void onInitializeClient() {
		UndefinedSBConfig.INSTANCE.preload();

		KeyMapping.Category category = KeyMapping.Category.register(UndefinedSB.id("main"));
		// The three-argument constructor uses the default keyboard key type on every supported version.
		toggleHudKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.undefinedsb.toggle_hud",
				InputConstants.KEY_K,
				category
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			SkyBlockTracker.INSTANCE.update(client);

			while (toggleHudKey.consumeClick()) {
				boolean enabled = toggleHud();
				sendHudState(client, enabled);
			}
		});

		HudRenderer.register();
		UndefinedSBCommand.register();
	}

	public static boolean toggleHud() {
		UndefinedSBConfig config = UndefinedSBConfig.INSTANCE;
		config.hudEnabled = !config.hudEnabled;
		config.save();
		return config.hudEnabled;
	}

	public static void sendHudState(Minecraft client, boolean enabled) {
		Component suffix = Component.literal(enabled ? "enabled" : "disabled")
				.withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED);
		client.gui.hud.setOverlayMessage(
				Component.literal(UndefinedSB.MOD_NAME + " HUD ").withStyle(ChatFormatting.GRAY).append(suffix),
				false
		);
	}
}
