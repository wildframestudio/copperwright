package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.water.WaterConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Tanque de agua: 16 cubos por bloque. Los apilados funcionan como uno solo que se llena desde abajo. */
public class WaterTankBlock extends OxidizingBlock implements EntityBlock, WaterConnectable {
	public static final MapCodec<WaterTankBlock> CODEC = simpleCodec(WaterTankBlock::new);
	/** Altura del agua que se ve, de 0 a 8 (2 cubos por escalón). */
	public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 8);
	public static final BooleanProperty UP = BlockStateProperties.UP;
	public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

	/** Dónde hay un tubo (o un grifo) enchufado: ahí se dibuja la toma. */
	public static final BooleanProperty PORT_NORTH = BooleanProperty.create("port_north");
	public static final BooleanProperty PORT_SOUTH = BooleanProperty.create("port_south");
	public static final BooleanProperty PORT_EAST = BooleanProperty.create("port_east");
	public static final BooleanProperty PORT_WEST = BooleanProperty.create("port_west");

	private static BooleanProperty port(Direction side) {
		return switch (side) {
			case NORTH -> PORT_NORTH;
			case SOUTH -> PORT_SOUTH;
			case EAST -> PORT_EAST;
			case WEST -> PORT_WEST;
			default -> null;
		};
	}

	private boolean plugged(BlockState neighbor, Direction side) {
		return !neighbor.is(this) && neighbor.getBlock() instanceof WaterConnectable other && other.acceptsPipe(neighbor, side.getOpposite());
	}

	public WaterTankBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(LEVEL, 0).setValue(UP, false).setValue(DOWN, false)
				.setValue(PORT_NORTH, false).setValue(PORT_SOUTH, false).setValue(PORT_EAST, false).setValue(PORT_WEST, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LEVEL, UP, DOWN, PORT_NORTH, PORT_SOUTH, PORT_EAST, PORT_WEST);
	}

	@Override
	public boolean acceptsPipe(BlockState state, Direction side) {
		return side != Direction.DOWN;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new WaterTankBlockEntity(pos, state);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		BlockState state = defaultBlockState().setValue(UP, context.getLevel().getBlockState(pos.above()).is(this))
				.setValue(DOWN, context.getLevel().getBlockState(pos.below()).is(this));
		for (Direction side : Direction.values()) {
			if (port(side) != null) {
				state = state.setValue(port(side), plugged(context.getLevel().getBlockState(pos.relative(side)), side));
			}
		}
		return state;
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		if (direction == Direction.UP) {
			return state.setValue(UP, neighborState.is(this));
		}
		if (direction == Direction.DOWN) {
			return state.setValue(DOWN, neighborState.is(this));
		}
		return state.setValue(port(direction), plugged(neighborState, direction));
	}

	/** Cubo lleno para meter un cubo de agua, cubo vacío para sacarlo. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean fill = stack.is(Items.WATER_BUCKET);
		if (!fill && !stack.is(Items.BUCKET)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (fill ? WaterTankBlockEntity.insert(level, pos) : WaterTankBlockEntity.extract(level, pos)) {
			player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(fill ? Items.BUCKET : Items.WATER_BUCKET)));
			level.playSound(null, pos, fill ? SoundEvents.BUCKET_EMPTY : SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1f, 1f);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		int[] total = WaterTankBlockEntity.total(level, pos);
		return total[0] == 0 ? 0 : 1 + total[0] * 14 / total[1];
	}
}
