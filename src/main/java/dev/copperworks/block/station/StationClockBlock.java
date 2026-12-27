package dev.copperworks.block.station;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** El reloj colgante: sus agujas marcan la hora del mundo, y con clic derecho la dice. */
public class StationClockBlock extends StationDecorBlock implements EntityBlock {
	public StationClockBlock(Properties properties) {
		super(StationShapes.of(new double[] { 2, 0, 5.5, 14, 10, 10.5 }, new double[] { 6.5, 10, 6.5, 9.5, 16, 9.5 }), true, properties);
	}

	/** Horas y minutos del reloj: el tiempo 0 del juego son las 6 de la mañana. */
	public static int[] time(Level level) {
		long day = Math.floorMod(level.getOverworldClockTime(), 24000L);
		return new int[] { (int) ((day / 1000 + 6) % 24), (int) (day % 1000 * 60 / 1000) };
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StationClockBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer user) {
			int[] time = time(level);
			user.sendOverlayMessage(Component.translatable("message.copperworks.station.time",
					String.format(java.util.Locale.ROOT, "%02d:%02d", time[0], time[1])));
		}
		return InteractionResult.SUCCESS;
	}
}
