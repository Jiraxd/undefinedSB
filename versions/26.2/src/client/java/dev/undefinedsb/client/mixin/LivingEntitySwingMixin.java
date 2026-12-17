package dev.undefinedsb.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.undefinedsb.client.visual.SwingController;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;

@Mixin(LivingEntity.class)
public abstract class LivingEntitySwingMixin {
	@Shadow
	public boolean swinging;

	@Shadow
	public int swingTime;

	@Shadow
	public InteractionHand swingingArm;

	@Shadow
	public float attackAnim;

	@Shadow
	public float oAttackAnim;

	@Inject(method = "getCurrentSwingDuration()I", at = @At("RETURN"), cancellable = true)
	private void undefinedsb$slowSwingDuration(CallbackInfoReturnable<Integer> cir) {
		if ((Object) this instanceof LocalPlayer && SwingController.isSlowSwingEnabled()) {
			cir.setReturnValue(SwingController.swingDuration(cir.getReturnValue()));
		}
	}

	@Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("HEAD"), cancellable = true)
	private void undefinedsb$handleSwing(InteractionHand hand, boolean sendToSwingingEntity, CallbackInfo ci) {
		if (!((Object) this instanceof LocalPlayer) || !SwingController.isSlowSwingEnabled()) {
			return;
		}

		if (SwingController.isHeldMiningSwing()) {
			if (this.swinging) {
				ci.cancel();
			}

			return;
		}

		this.swingTime = -1;
		this.swinging = true;
		this.swingingArm = hand;
		this.attackAnim = 0.0F;
		this.oAttackAnim = 0.0F;
		ci.cancel();
	}
}
