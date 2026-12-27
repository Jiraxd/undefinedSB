package dev.undefinedsb.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int undefinedsb$leftPos();

	@Accessor("topPos")
	int undefinedsb$topPos();

	@Accessor("imageWidth")
	int undefinedsb$imageWidth();

	@Accessor("imageHeight")
	int undefinedsb$imageHeight();
}
