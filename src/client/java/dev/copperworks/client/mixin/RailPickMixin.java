package dev.copperworks.client.mixin;

import dev.copperworks.block.CopperBrakeRailBlock;
import dev.copperworks.block.CopperRailBlock;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;
import java.util.Set;

/**
 * Las vías se ven de tres bloques de ancho, pero el juego solo busca la hitbox en la casilla por la que pasa la mirada.
 * Aquí se miran también las vías de las casillas vecinas, para poder apuntar a cualquier parte del raíl.
 */
@Mixin(LocalPlayer.class)
public class RailPickMixin {
	@Inject(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;", at = @At("RETURN"), cancellable = true)
	private static void copperworks$wholeRail(Entity camera, double blockRange, double entityRange, float partialTicks,
			CallbackInfoReturnable<HitResult> info) {
		Level level = camera.level();
		Vec3 from = camera.getEyePosition(partialTicks);
		Vec3 view = camera.getViewVector(partialTicks);
		Vec3 to = from.add(view.scale(blockRange));
		HitResult current = info.getReturnValue();
		double best = current.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : current.getLocation().distanceToSqr(from);
		BlockHitResult found = null;
		Set<BlockPos> seen = new HashSet<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (double d = 0; d <= blockRange + 0.5; d += 0.5) {
			BlockPos cell = BlockPos.containing(from.add(view.scale(Math.min(d, blockRange))));
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						pos.setWithOffset(cell, dx, dy, dz);
						BlockState state = level.getBlockState(pos);
						if (!(state.getBlock() instanceof CopperRailBlock || state.getBlock() instanceof CopperBrakeRailBlock
								|| state.getBlock() instanceof dev.copperworks.block.CopperDetectorRailBlock || state.getBlock() instanceof dev.copperworks.block.CopperSwitchRailBlock)
								|| !seen.add(pos.immutable())) {
							continue;
						}
						BlockHitResult hit = state.getShape(level, pos, CollisionContext.of(camera)).clip(from, to, pos.immutable());
						if (hit != null && hit.getLocation().distanceToSqr(from) < best - 1.0E-6) {
							best = hit.getLocation().distanceToSqr(from);
							found = hit;
						}
					}
				}
			}
		}
		if (found != null) {
			// El servidor solo acepta puntos cercanos a la casilla pulsada.
			BlockPos rail = found.getBlockPos();
			Vec3 at = found.getLocation();
			Vec3 near = new Vec3(Math.clamp(at.x, rail.getX() - 0.49, rail.getX() + 1.49), Math.clamp(at.y, rail.getY() - 0.49, rail.getY() + 1.49),
					Math.clamp(at.z, rail.getZ() - 0.49, rail.getZ() + 1.49));
			info.setReturnValue(new BlockHitResult(near, found.getDirection(), rail, false));
		}
	}
}
