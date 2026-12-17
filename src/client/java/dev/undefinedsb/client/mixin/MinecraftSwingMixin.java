package dev.undefinedsb.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.undefinedsb.client.visual.SwingController;

import net.minecraft.client.Minecraft;

@Mixin(Minecraft.class)
public abstract class MinecraftSwingMixin {
	@Inject(method = "continueAttack(Z)V", at = @At("HEAD"))
	private void undefinedsb$beforeContinueAttack(boolean down, CallbackInfo ci) {
		SwingController.setHeldMiningSwing(down);
	}

	@Inject(method = "continueAttack(Z)V", at = @At("RETURN"))
	private void undefinedsb$afterContinueAttack(boolean down, CallbackInfo ci) {
		SwingController.setHeldMiningSwing(false);
	}
}
