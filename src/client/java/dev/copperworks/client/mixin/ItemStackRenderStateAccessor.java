package dev.copperworks.client.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Para leer la forma de un objeto y dibujarlo a trozos (la ensambladora lo va formando por capas). */
@Mixin(ItemStackRenderState.class)
public interface ItemStackRenderStateAccessor {
	@Accessor("layers")
	ItemStackRenderState.LayerRenderState[] copperworks$layers();

	@Accessor("activeLayerCount")
	int copperworks$layerCount();
}
