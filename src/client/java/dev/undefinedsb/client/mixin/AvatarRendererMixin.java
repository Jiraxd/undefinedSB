package dev.undefinedsb.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.undefinedsb.client.visual.SwingController;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(method = "renderHand", at = @At("HEAD"))
	private void undefinedsb$scaleHand(
			PoseStack poseStack,
			SubmitNodeCollector submitNodeCollector,
			int lightCoords,
			Identifier skinTexture,
			ModelPart arm,
			boolean hasSleeve,
			CallbackInfo ci
	) {
		float scale = SwingController.handScale();

		if (scale != 1.0F) {
			poseStack.scale(scale, scale, scale);
		}
	}
}
