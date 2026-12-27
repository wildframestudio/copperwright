package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.water.WaterConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Bomba: sobre agua y con giro, empuja cubos a los tanques y abastece los grifos. */
public class WaterPumpBlock extends OxidizingBlock implements EntityBlock, KineticBlock, WaterConnectable {
	public static final MapCodec<WaterPumpBlock> CODEC = simpleCodec(WaterPumpBlock::new);
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);

	public WaterPumpBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(FACING, Direction.NORTH).setValue(POWER, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, POWER);
	}

	/** El manómetro mira al jugador; si ya hay un eje al lado, se gira sola para engancharlo. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection().getOpposite();
		if (!hasShaft(context, facing.getClockWise()) && !hasShaft(context, facing.getCounterClockWise())
				&& (hasShaft(context, facing) || hasShaft(context, facing.getOpposite()))) {
			facing = facing.getClockWise();
		}
		return defaultBlockState().setValue(FACING, facing);
	}

	private static boolean hasShaft(BlockPlaceContext context, Direction side) {
		BlockState other = context.getLevel().getBlockState(context.getClickedPos().relative(side));
		return other.getBlock() instanceof KineticBlock kinetic && kinetic.connectsTo(other, side.getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	/** El eje entra por los dos laterales; delante está el manómetro. */
	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		return side.getAxis().isHorizontal() && side.getAxis() != state.getValue(FACING).getAxis();
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		return Oxidation.loss(state);
	}

	/** El agua sale por arriba (por abajo la coge de la fuente y por los lados entra el eje). */
	@Override
	public boolean acceptsPipe(BlockState state, Direction side) {
		return side == Direction.UP;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new WaterPumpBlockEntity(pos, state);
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (type != ModBlockEntities.WATER_PUMP) {
			return null;
		}
		if (level.isClientSide()) {
			return (BlockEntityTicker<T>) (BlockEntityTicker<WaterPumpBlockEntity>) WaterPumpBlockEntity::clientTick;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<WaterPumpBlockEntity>) WaterPumpBlockEntity::serverTick;
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 2f;
	}
}
