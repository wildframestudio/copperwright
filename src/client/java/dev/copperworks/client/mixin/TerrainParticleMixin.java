package dev.copperworks.client.mixin;

import dev.copperworks.client.CopperPieces;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Los trozos que saltan al romper, correr o caer sobre un bloque de cobre del mod son de cobre liso. */
@Mixin(TerrainParticle.class)
abstract class TerrainParticleMixin extends SingleQuadParticle {
	private TerrainParticleMixin(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
	}

	@Inject(method = "<init>(Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDDLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V",
			at = @At("TAIL"))
	private void copperworks$copperPieces(ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed,
			BlockState state, BlockPos pos, CallbackInfo info) {
		TextureAtlasSprite copper = CopperPieces.sprite(level, state, pos);
		if (copper != null) {
			setSprite(copper);
		}
	}
}
