package dev.undefinedsb.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.entity.LivingEntity;

@Mixin(LivingEntity.SwingState.class)
public interface SwingStateAccessor {
	@Accessor("currentSwing")
	void undefinedsb$setCurrentSwing(LivingEntity.SwingDescription swing);
}
