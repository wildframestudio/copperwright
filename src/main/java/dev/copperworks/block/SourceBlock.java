package dev.copperworks.block;

import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Base de las fuentes de giro que guardan lo que dan en su entidad de bloque: la velocidad y la fuerza las calcula el
 * servidor y los clientes las reciben, así las gafas enseñan lo mismo.
 */
public abstract class SourceBlock extends OxidizingBlock implements KineticBlock, EntityBlock {
	protected SourceBlock(Properties properties) {
		super(properties);
	}

	@Override
	public int sourceRpm(Level level, BlockPos pos, BlockState state) {
		return level.getBlockEntity(pos) instanceof SourceBlockEntity source ? source.speed() : 0;
	}

	@Override
	public int sourceCapacity(Level level, BlockPos pos, BlockState state) {
		return level.getBlockEntity(pos) instanceof SourceBlockEntity source ? source.force() : 0;
	}

	/** Hacia dónde mira una fuente con la salida detrás: hacia ti, o dando la espalda al eje que la esté esperando. */
	static Direction shaftFacing(BlockPlaceContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			BlockState neighbor = level.getBlockState(pos.relative(dir));
			if (neighbor.getBlock() instanceof KineticBlock kinetic && kinetic.connectsTo(neighbor, dir.getOpposite())) {
				return dir.getOpposite();
			}
		}
		return context.getHorizontalDirection().getOpposite();
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide()) {
			return null;
		}
		return (tickLevel, pos, tickState, entity) -> {
			if (entity instanceof SourceBlockEntity source) {
				SourceBlockEntity.serverTick((ServerLevel) tickLevel, pos, tickState, source);
			}
		};
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide() && !oldState.is(this) && !level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.scheduleTick(pos, this, 2);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		KineticNetwork.sync(level, pos);
	}
}
