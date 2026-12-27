package dev.copperworks.quarry;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Hito de la cantera. Con tres en tres esquinas, clic derecho en uno une el rectángulo que marcan.
 */
public class QuarryMarkerBlock extends BaseEntityBlock {
	public static final MapCodec<QuarryMarkerBlock> CODEC = simpleCodec(QuarryMarkerBlock::new);
	public static final BooleanProperty LIT = BooleanProperty.create("lit");
	private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 13, 11);

	public QuarryMarkerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	@Override
	protected MapCodec<? extends QuarryMarkerBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return Block.canSupportCenter(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
				: super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new QuarryMarkerBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.use_linker"));
		}
		return InteractionResult.SUCCESS;
	}

	/** Une la zona de los hitos alineados con este (se pide desde el emparejador). */
	public static void join(Level level, BlockPos pos, Player player) {
		List<BlockPos> group = group(level, pos);
		QuarryZone zone = zoneOf(group);
		if (zone == null) {
			player.sendOverlayMessage(Component.translatable("message.copperworks.marker.invalid"));
			return;
		}
		for (BlockPos at : group) {
			if (level.getBlockEntity(at) instanceof QuarryMarkerBlockEntity marker) {
				marker.link(zone, at.equals(pos));
			}
		}
		level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5f, 1.8f);
		player.sendOverlayMessage(Component.translatable("message.copperworks.marker.linked", zone.width(), zone.depth()));
	}

	/** Este hito y los que están en línea recta con él (o con los que va encontrando), a la misma altura. */
	private static List<BlockPos> group(Level level, BlockPos start) {
		List<BlockPos> found = new ArrayList<>();
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		found.add(start);
		open.add(start);
		while (!open.isEmpty() && found.size() < 8) {
			BlockPos from = open.poll();
			for (Direction side : Direction.Plane.HORIZONTAL) {
				for (int step = 1; step < QuarryZone.MAX_SIZE; step++) {
					BlockPos at = from.relative(side, step);
					if (level.isLoaded(at) && level.getBlockState(at).getBlock() instanceof QuarryMarkerBlock) {
						if (!found.contains(at)) {
							found.add(at);
							open.add(at);
						}
						break;
					}
				}
			}
		}
		return found;
	}

	/** El rectángulo que marcan, si son al menos tres esquinas y tiene un tamaño válido. */
	private static QuarryZone zoneOf(List<BlockPos> group) {
		if (group.size() < 3) {
			return null;
		}
		int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
		for (BlockPos at : group) {
			x0 = Math.min(x0, at.getX());
			z0 = Math.min(z0, at.getZ());
			x1 = Math.max(x1, at.getX());
			z1 = Math.max(z1, at.getZ());
		}
		QuarryZone zone = new QuarryZone(x0, z0, x1, z1);
		return zone.width() >= QuarryZone.MIN_SIZE && zone.depth() >= QuarryZone.MIN_SIZE
				&& zone.width() <= QuarryZone.MAX_SIZE && zone.depth() <= QuarryZone.MAX_SIZE ? zone : null;
	}
}
