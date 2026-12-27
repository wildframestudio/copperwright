package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** La mesa de planos: tres bloques en fila. El del medio manda; los otros dos van y vienen con él. */
public class BlueprintTableBlock extends OxidizingBlock implements EntityBlock {
	/** El sitio de cada trozo, visto desde quien está delante. */
	public enum Part implements StringRepresentable {
		LEFT("left"), CENTER("center"), RIGHT("right");

		private final String name;

		Part(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	public static final MapCodec<BlueprintTableBlock> CODEC = simpleCodec(BlueprintTableBlock::new);
	/** Hacia el lado donde se pone el jugador. */
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 13, 16);

	public BlueprintTableBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(FACING, Direction.SOUTH).setValue(PART, Part.CENTER));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, PART);
	}

	/** Dónde cae un trozo, dado el del medio. */
	public static BlockPos partPos(BlockPos center, Direction facing, Part part) {
		return switch (part) {
			case LEFT -> center.relative(facing.getClockWise());
			case RIGHT -> center.relative(facing.getCounterClockWise());
			default -> center;
		};
	}

	public static BlockPos centerOf(BlockState state, BlockPos pos) {
		Direction facing = state.getValue(FACING);
		return switch (state.getValue(PART)) {
			case LEFT -> pos.relative(facing.getCounterClockWise());
			case RIGHT -> pos.relative(facing.getClockWise());
			default -> pos;
		};
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection().getOpposite();
		for (Part part : new Part[] { Part.LEFT, Part.RIGHT }) {
			if (!context.getLevel().getBlockState(partPos(context.getClickedPos(), facing, part)).canBeReplaced(context)) {
				return null;
			}
		}
		return defaultBlockState().setValue(FACING, facing);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer,
			net.minecraft.world.item.ItemStack stack) {
		for (Part part : new Part[] { Part.LEFT, Part.RIGHT }) {
			level.setBlock(partPos(pos, state.getValue(FACING), part), state.setValue(PART, part), Block.UPDATE_ALL);
		}
	}

	/** Si falta un trozo, se van todos; y el óxido y la cera son los mismos en los tres. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighbor, RandomSource random) {
		BlockPos center = centerOf(state, pos);
		for (Part part : Part.values()) {
			if (part == state.getValue(PART) || !partPos(center, state.getValue(FACING), part).equals(neighborPos)) {
				continue;
			}
			if (!(neighbor.is(this) && neighbor.getValue(PART) == part && neighbor.getValue(FACING) == state.getValue(FACING))) {
				return Blocks.AIR.defaultBlockState();
			}
			return state.setValue(Oxidation.STAGE, neighbor.getValue(Oxidation.STAGE)).setValue(Oxidation.WAXED, neighbor.getValue(Oxidation.WAXED));
		}
		return state;
	}

	/** Romper cualquier trozo da la mesa una sola vez (la suelta el del medio). */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && state.getValue(PART) != Part.CENTER) {
			BlockPos center = centerOf(state, pos);
			if (level.getBlockState(center).is(this)) {
				level.destroyBlock(center, !player.hasInfiniteMaterials(), player);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(centerOf(state, pos)) instanceof BlueprintTableBlockEntity table) {
			serverPlayer.openMenu(table);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == Part.CENTER ? new BlueprintTableBlockEntity(pos, state) : null;
	}
}
