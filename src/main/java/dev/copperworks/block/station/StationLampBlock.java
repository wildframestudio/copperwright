package dev.copperworks.block.station;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** La farola: clic derecho la apaga o la enciende, entera. */
public class StationLampBlock extends StationPostBlock {
	public static final MapCodec<StationLampBlock> CODEC = simpleCodec(StationLampBlock::new);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	private static final VoxelShape HEAD = StationShapes.of(new double[] { 6, 0, 6, 10, 6, 10 }, new double[] { 4, 6, 4, 12, 16, 12 });
	private static final VoxelShape LOW = Block.box(5, 0, 5, 11, 16, 11);
	private static final VoxelShape MID = Block.box(6.5, 0, 6.5, 9.5, 16, 9.5);

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(PART)) {
			case LOW -> LOW;
			case MID -> MID;
			default -> HEAD;
		};
	}

	public StationLampBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(LIT, true));
	}

	@Override
	protected MapCodec<StationLampBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LIT);
	}

	/** Solo alumbra la cabeza. */
	public static int light(BlockState state) {
		StationStack part = state.getValue(PART);
		return state.getValue(LIT) && (part == StationStack.HIGH || part == StationStack.SINGLE) ? 15 : 0;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState below = context.getLevel().getBlockState(context.getClickedPos().below());
		return super.getStateForPlacement(context).setValue(LIT, !below.is(this) || below.getValue(LIT));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			boolean lit = !state.getValue(LIT);
			BlockPos bottom = pos;
			while (level.getBlockState(bottom.below()).is(this)) {
				bottom = bottom.below();
			}
			for (BlockPos at = bottom; level.getBlockState(at).is(this); at = at.above()) {
				level.setBlock(at, level.getBlockState(at).setValue(LIT, lit), Block.UPDATE_ALL);
			}
			level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, lit ? 0.6f : 0.5f);
		}
		return InteractionResult.SUCCESS;
	}
}
