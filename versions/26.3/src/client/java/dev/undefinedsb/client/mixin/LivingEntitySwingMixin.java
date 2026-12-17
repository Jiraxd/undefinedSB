package dev.undefinedsb.client.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.undefinedsb.client.visual.SwingController;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;

@Mixin(LivingEntity.class)
public abstract class LivingEntitySwingMixin {
	@Shadow
	@Final
	private LivingEntity.SwingState swingState;

	@Inject(method = "getModifiedSwingDuration(Lnet/minecraft/world/item/component/SwingAnimation;)I", at = @At("RETURN"), cancellable = true)
	private void undefinedsb$slowSwingDuration(SwingAnimation animation, CallbackInfoReturnable<Integer> cir) {
		if ((Object) this instanceof LocalPlayer && SwingController.isSlowSwingEnabled()) {
			cir.setReturnValue(SwingController.swingDuration(cir.getReturnValue()));
		}
	}

	@Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z", at = @At("HEAD"), cancellable = true)
	private void undefinedsb$handleSwing(
			InteractionHand hand,
			SwingAnimation animation,
			boolean sendToSwingingEntity,
			CallbackInfoReturnable<Boolean> cir
	) {
		if (!((Object) this instanceof LocalPlayer player) || !SwingController.isSlowSwingEnabled()) {
			return;
		}

		if (SwingController.isHeldMiningSwing()) {
			if (player.getCurrentSwing() != null) {
				cir.setReturnValue(false);
			}

			return;
		}

		((SwingStateAccessor) (Object) this.swingState).undefinedsb$setCurrentSwing(null);
	}
}
