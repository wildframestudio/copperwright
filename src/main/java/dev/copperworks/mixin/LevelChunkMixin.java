package dev.copperworks.mixin;

import dev.copperworks.block.Oxidation;
import dev.copperworks.paint.Paint;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** La pintura se va con su bloque: al romperlo, cambiarlo por otro o quitarle la cera. */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void copperworks$paintGoes(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> info) {
		BlockState old = info.getReturnValue();
		LevelChunk chunk = (LevelChunk) (Object) this;
		Level level = chunk.getLevel();
		if (old == null || level.isClientSide() || chunk.getAttached(Paint.TYPE) == null) {
			return;
		}
		boolean unwaxed = old.hasProperty(Oxidation.WAXED) && state.hasProperty(Oxidation.WAXED)
				&& old.getValue(Oxidation.WAXED) && !state.getValue(Oxidation.WAXED);
		if (!old.is(state.getBlock()) || unwaxed) {
			Paint.set(level, pos, Paint.NONE);
		}
	}
}
