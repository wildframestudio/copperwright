package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.block.station.StationFloorBlock;
import dev.copperworks.train.TrainStations;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * El primer trozo de una estación: un suelo con una placa de latón, que guarda su nombre. Todo lo que se le pegue (más
 * suelo, columnas, techo, adornos) es la estación.
 */
public class TrainStationBlock extends StationFloorBlock implements EntityBlock {
	public static final MapCodec<TrainStationBlock> CODEC = simpleCodec(TrainStationBlock::new);

	public TrainStationBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<TrainStationBlock> codec() {
		return CODEC;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof TrainStationBlockEntity station
				&& station.shownName().isEmpty()) {
			boolean spanish = !(placer instanceof ServerPlayer player) || player.clientInformation().language().startsWith("es");
			station.setName(TrainStations.of(server).freeName(spanish ? "Estación" : "Station"));
		}
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TrainStationBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof TrainStationBlockEntity station) {
			dev.copperworks.net.TrainNet.openStation(user, station);
		}
		return InteractionResult.SUCCESS;
	}
}
