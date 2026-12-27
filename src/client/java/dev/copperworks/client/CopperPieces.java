package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.FlywheelBlock;
import dev.copperworks.block.Oxidation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * La textura de los trozos de un bloque de cobre del mod: la del bloque de cobre del juego, con el mismo óxido. Sin esto
 * salen recortes de la textura desplegada de cada máquina.
 */
public final class CopperPieces {
	private CopperPieces() {
	}

	/** La textura, o {@code null} si el bloque no es de cobre del mod y se queda con la suya. */
	public static TextureAtlasSprite sprite(ClientLevel level, BlockState state, BlockPos pos) {
		Block block = state.getBlock();
		if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(CopperWorks.MOD_ID)
				|| block.defaultMapColor() != MapColor.COLOR_ORANGE && !state.hasProperty(Oxidation.STAGE)) {
			return null;
		}
		// El óxido del volante lo lleva su centro.
		if (block instanceof FlywheelBlock) {
			BlockState center = level.getBlockState(FlywheelBlock.centerOf(state, pos));
			if (center.is(block)) {
				state = center;
			}
		}
		Block copper = switch (state.hasProperty(Oxidation.STAGE) ? state.getValue(Oxidation.STAGE) : 0) {
			case 1 -> Blocks.EXPOSED_COPPER;
			case 2 -> Blocks.WEATHERED_COPPER;
			case 3 -> Blocks.OXIDIZED_COPPER;
			default -> Blocks.COPPER_BLOCK;
		};
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(copper.defaultBlockState()).sprite();
	}
}
