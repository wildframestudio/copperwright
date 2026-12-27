package dev.copperworks.block.station;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** El semáforo: mira a quien lo pone y se pone en verde cuando hay un tren parado en su estación. */
public class StationSignalBlock extends StationPostBlock {
	public static final MapCodec<StationSignalBlock> CODEC = simpleCodec(StationSignalBlock::new);
	public static final BooleanProperty OCCUPIED = BooleanProperty.create("occupied");
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

	private static final VoxelShape HEAD = Block.box(4, 0, 3, 12, 16, 11);
	private static final VoxelShape LOW = Block.box(4, 0, 4, 12, 16, 12);
	private static final VoxelShape MID = Block.box(6.5, 0, 7, 9.5, 16, 10.5);

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return StationShapes.facing(switch (state.getValue(PART)) {
			case LOW -> LOW;
			case MID -> MID;
			default -> HEAD;
		}, state.getValue(FACING));
	}

	public StationSignalBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(OCCUPIED, false).setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<StationSignalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(OCCUPIED, FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return super.getStateForPlacement(context).setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	/** El poste entero gira con el último tramo que se pone. */
	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		for (BlockPos at = pos.below(); level.getBlockState(at).is(this); at = at.below()) {
			level.setBlock(at, level.getBlockState(at).setValue(FACING, state.getValue(FACING)), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}
}
