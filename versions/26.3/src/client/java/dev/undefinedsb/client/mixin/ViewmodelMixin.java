package dev.undefinedsb.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.undefinedsb.client.visual.SwingController;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.world.item.ItemStack;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ViewmodelMixin {
	@Redirect(
			method = "submitArmWithItem",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V",
					ordinal = 0
			)
	)
	private void undefinedsb$scaleHeldItemFirst(
			ItemStackRenderState renderState,
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			int overlayCoords,
			int outlineColor
	) {
		this.undefinedsb$submitScaled(renderState, poseStack, collector, lightCoords, overlayCoords, outlineColor);
	}

	@Redirect(
			method = "submitArmWithItem",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V",
					ordinal = 1
			)
	)
	private void undefinedsb$scaleHeldItemSecond(
			ItemStackRenderState renderState,
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			int overlayCoords,
			int outlineColor
	) {
		this.undefinedsb$submitScaled(renderState, poseStack, collector, lightCoords, overlayCoords, outlineColor);
	}

	private void undefinedsb$submitScaled(
			ItemStackRenderState renderState,
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			int overlayCoords,
			int outlineColor
	) {
		float scale = SwingController.itemScale();
		float offsetX = SwingController.itemOffsetX();
		float offsetY = SwingController.itemOffsetY();

		if (offsetX != 0.0F || offsetY != 0.0F) {
			poseStack.translate(offsetX, offsetY, 0.0F);
		}

		if (scale != 1.0F) {
			poseStack.scale(scale, scale, scale);
		}

		renderState.submit(poseStack, collector, lightCoords, overlayCoords, outlineColor);
	}

	@Inject(method = "renderMap", at = @At("HEAD"))
	private void undefinedsb$scaleMap(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			ItemStack itemStack,
			boolean mainHand,
			FirstPersonHandsAndItemsRenderState state,
			CallbackInfo ci
	) {
		float scale = SwingController.itemScale();
		float offsetX = SwingController.itemOffsetX();
		float offsetY = SwingController.itemOffsetY();

		if (offsetX != 0.0F || offsetY != 0.0F) {
			poseStack.translate(offsetX, offsetY, 0.0F);
		}

		if (scale != 1.0F) {
			poseStack.scale(scale, scale, scale);
		}
	}
}
