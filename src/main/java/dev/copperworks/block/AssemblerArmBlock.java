package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Brazo de la ensambladora: va al lado de la cinta del medio, mirándola. */
public class AssemblerArmBlock extends OxidizingBlock implements KineticBlock, net.minecraft.world.level.block.EntityBlock {
	public static final MapCodec<AssemblerArmBlock> CODEC = simpleCodec(AssemblerArmBlock::new);
	/** Hacia la cinta; el eje entra por el lado contrario. */
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);

	public AssemblerArmBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(FACING, Direction.NORTH).setValue(POWER, 0));
	}

	/** La base llega a tres cuartos de bloque; el brazo, que se mueve, no estorba. */
	private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = Block.box(0, 0, 0, 16, 12, 16);

	@Override
	public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AssemblerArmBlockEntity(pos, state);
	}

	@Override
	protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
			net.minecraft.world.phys.shapes.CollisionContext context) {
		return SHAPE;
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

	/** Si se pone mirando a una cinta de al lado, se orienta solo hacia ella. */
	@Override
	public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockState next = context.getLevel().getBlockState(context.getClickedPos().relative(side));
			if (next.getBlock() instanceof ConveyorBlock && next.getValue(ConveyorBlock.FACING).getAxis() != side.getAxis()) {
				facing = side;
				break;
			}
		}
		return defaultBlockState().setValue(FACING, facing);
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
	public boolean connectsTo(BlockState state, Direction side) {
		return side == state.getValue(FACING).getOpposite();
	}

	/** Montada la máquina, todas sus piezas comparten el giro. */
	@Override
	public java.util.List<BlockPos> extraLinks(Level level, BlockPos pos, BlockState state) {
		AssemblerStructure machine = AssemblerStructure.around(level, pos);
		return machine == null ? java.util.List.of() : java.util.List.of(machine.panel());
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide() && !oldState.is(this)) {
			KineticNetwork.sync(level, pos);
		}
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 2f;
	}
}
