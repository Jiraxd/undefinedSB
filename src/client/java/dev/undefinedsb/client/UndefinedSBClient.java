package dev.undefinedsb.client;

import dev.undefinedsb.client.animation.DropAnimationManager;
import dev.undefinedsb.client.command.UndefinedSBCommand;
import dev.undefinedsb.client.compat.OneConfigCompat;
import dev.undefinedsb.client.drops.DropDetector;
import dev.undefinedsb.client.drops.DropValueManager;
import dev.undefinedsb.client.drops.SackTracker;
import dev.undefinedsb.client.dungeon.TerminalTracker;
import dev.undefinedsb.client.imuseum.IronmanMuseumManager;
import dev.undefinedsb.client.imuseum.IronmanMuseumService;
import dev.undefinedsb.client.notes.NotesOverlay;
import dev.undefinedsb.client.party.PartyManager;
import dev.undefinedsb.client.party.PartyProfileService;
import dev.undefinedsb.client.ping.PingService;
import dev.undefinedsb.config.UndefinedConfig;
import dev.undefinedsb.config.UndefinedSBConfig;
import dev.undefinedsb.drops.DropRegistry;
import dev.undefinedsb.notes.NotesManager;
import dev.undefinedsb.skyblock.SkyBlockTracker;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class UndefinedSBClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		UndefinedSBConfig.registerAll();
		UndefinedConfig.INSTANCE.load();
		NotesManager.INSTANCE.load();
		DropRegistry.INSTANCE.loadBundled();
		SackTracker.INSTANCE.load();
		DropValueManager.INSTANCE.loadCache();
		PartyProfileService.INSTANCE.loadCache();
		OneConfigCompat.init();
		DropRegistry.INSTANCE.addChangeListener(OneConfigCompat::syncDrops);
		UndefinedConfig.INSTANCE.addExternalListener(id -> {
			if ("prices.useNpc".equals(id)) {
				DropValueManager.INSTANCE.applyPriceSource();
			} else if ("party.apiKey".equals(id)) {
				PartyProfileService.INSTANCE.refreshAll(true);
				IronmanMuseumService.INSTANCE.refresh(true);
			}
		});

		DropDetector.INSTANCE.register();
		TerminalTracker.INSTANCE.register();
		DropAnimationManager.INSTANCE.register();
		DropValueManager.INSTANCE.refreshIfEnabled();
		PingService.INSTANCE.register();
		NotesOverlay.register();
		IronmanMuseumService.INSTANCE.init();

		ClientTickEvents.END_CLIENT_TICK.register(client -> SkyBlockTracker.INSTANCE.update(client));
		PartyManager.INSTANCE.register();
		IronmanMuseumManager.INSTANCE.register();

		UndefinedSBCommand.register();
	}
}
