package dev.undefinedsb.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.undefinedsb.client.visual.SwingController;

import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

@Mixin(ItemInHandRenderer.class)
public abstract class ViewmodelMixin {
	@Inject(method = "renderItem", at = @At("HEAD"))
	private void undefinedsb$scaleHeldItem(
			LivingEntity mob,
			ItemStack itemStack,
			ItemDisplayContext type,
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			CallbackInfo ci
	) {
		if (type != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND && type != ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
			return;
		}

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

	@Inject(method = "renderMap", at = @At("HEAD"))
	private void undefinedsb$scaleMap(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			ItemStack itemStack,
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
