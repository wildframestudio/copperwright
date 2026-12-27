package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.block.station.StationShapes;
import dev.copperworks.entity.Locomotive;
import dev.copperworks.train.Track;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** La vía detectora: da señal de redstone mientras tiene un tren (o una vagoneta) encima. */
public class CopperDetectorRailBlock extends BaseRailBlock {
	public static final MapCodec<CopperDetectorRailBlock> CODEC = simpleCodec(CopperDetectorRailBlock::new);
	public static final EnumProperty<RailShape> SHAPE = BlockStateProperties.RAIL_SHAPE_STRAIGHT;
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	/** Cada cuántos ticks mira si ya se ha ido. */
	private static final int HOLD = 10;

	public CopperDetectorRailBlock(Properties properties) {
		super(true, properties);
		registerDefaultState(stateDefinition.any().setValue(SHAPE, RailShape.NORTH_SOUTH).setValue(POWERED, false).setValue(WATERLOGGED, false)
				.setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false));
	}

	@Override
	protected MapCodec<CopperDetectorRailBlock> codec() {
		return CODEC;
	}

	@Override
	public Property<RailShape> getShapeProperty() {
		return SHAPE;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SHAPE, POWERED, WATERLOGGED, Oxidation.STAGE, Oxidation.WAXED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		RailShape shape = state.getValue(SHAPE);
		Direction up = Track.up(shape);
		if (up != null) {
			return StationShapes.facing(RailShapes.SLOPE_BRAKE, up);
		}
		return shape == RailShape.EAST_WEST ? StationShapes.facing(RailShapes.BRAKE, Direction.EAST) : RailShapes.BRAKE;
	}

	/** Algo pasa por encima: se enciende y se queda así mientras siga habiendo un tren. */
	public void press(ServerLevel level, BlockPos pos, BlockState state) {
		if (!state.getValue(POWERED)) {
			update(level, pos, state.setValue(POWERED, true));
			level.playSound(null, pos, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS, 0.4f, 1.2f);
		}
		if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.scheduleTick(pos, this, HOLD);
		}
	}

	private void update(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_ALL);
		level.updateNeighborsAt(pos, this);
		level.updateNeighborsAt(pos.below(), this);
	}

	private static boolean cart(Level level, BlockPos pos) {
		return !level.getEntitiesOfClass(AbstractMinecart.class, new AABB(pos)).isEmpty();
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (level instanceof ServerLevel server && entity instanceof AbstractMinecart) {
			press(server, pos, state);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.getValue(POWERED)) {
			return;
		}
		if (Locomotive.on(level, pos) != null || cart(level, pos)) {
			level.scheduleTick(pos, this, HOLD);
		} else {
			update(level, pos, state.setValue(POWERED, false));
			level.playSound(null, pos, SoundEvents.STONE_PRESSURE_PLATE_CLICK_OFF, SoundSource.BLOCKS, 0.4f, 1.2f);
		}
	}

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return state.getValue(POWERED) ? 15 : 0;
	}

	@Override
	protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
		return state.getValue(POWERED) && side == Direction.UP ? 15 : 0;
	}

	// El cobre de la vía se oxida como el resto: la cera lo detiene y el hacha lo limpia.

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return Oxidation.canAdvance(state);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Oxidation.applyRandomTick(state, level, pos, random);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(SHAPE, rotate(state.getValue(SHAPE), rotation));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(SHAPE, mirror(state.getValue(SHAPE), mirror));
	}
}
