package dev.copperworks.block.station;

import dev.copperworks.block.TrainStationBlockEntity;
import dev.copperworks.train.StationNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** El cartel colgante, con el nombre de la estación a la que está pegado. */
public class StationSignBlock extends StationDecorBlock implements EntityBlock {
	public StationSignBlock(Properties properties) {
		// El panel y sus dos tirantes.
		super(StationShapes.of(new double[] { 0, 0, 7, 16, 4, 9 }, new double[] { 1, 4, 6.5, 4, 16, 9.5 },
				new double[] { 12, 4, 6.5, 15, 16, 9.5 }), true, properties);
	}

	/** Abre el menú de la estación a la que está pegado, para cambiarle el nombre. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer user) {
			BlockPos core = StationNetwork.core(level, pos);
			if (core != null && level.getBlockEntity(core) instanceof TrainStationBlockEntity station) {
				dev.copperworks.net.TrainNet.openStation(user, station);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StationSignBlockEntity(pos, state);
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide()) {
			return null;
		}
		return (world, pos, at, entity) -> StationSignBlockEntity.tick(world, pos, (StationSignBlockEntity) entity);
	}
}
