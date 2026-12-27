package dev.copperworks.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Puerta corredera: funciona como una puerta, pero la hoja se desliza hacia el lado de la bisagra. */
public class SlidingDoorBlock extends DoorBlock implements EntityBlock {
	public SlidingDoorBlock(Properties properties) {
		super(BlockSetType.COPPER, properties);
	}

	/** La otra hoja de una puerta doble: la corredera de al lado mirando hacia el mismo sitio. */
	private BlockPos partner(BlockGetter level, BlockPos pos, BlockState state) {
		Direction facing = state.getValue(FACING);
		// La bisagra izquierda busca a su derecha y al revés; si no, vale la del otro lado (puertas ya puestas).
		Direction first = state.getValue(HINGE) == DoorHingeSide.LEFT ? facing.getClockWise() : facing.getCounterClockWise();
		for (Direction side : new Direction[] { first, first.getOpposite() }) {
			BlockState other = level.getBlockState(pos.relative(side));
			if (other.is(this) && other.getValue(FACING) == facing && other.getValue(HALF) == state.getValue(HALF)) {
				return pos.relative(side);
			}
		}
		return null;
	}

	/** Abre o cierra la compañera y, de paso, deja las bisagras hacia fuera para que no se crucen. */
	private void follow(Level level, BlockPos pos, boolean open) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(this)) {
			return;
		}
		BlockPos other = partner(level, pos, state);
		if (other == null) {
			return;
		}
		boolean onRight = other.equals(pos.relative(state.getValue(FACING).getClockWise()));
		hinge(level, pos, onRight ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT, open);
		hinge(level, other, onRight ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT, open);
	}

	private void hinge(Level level, BlockPos pos, DoorHingeSide hinge, boolean open) {
		BlockState state = level.getBlockState(pos);
		BlockState next = state.setValue(HINGE, hinge).setValue(OPEN, open);
		if (next != state) {
			level.setBlock(pos, next, Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
		}
		BlockPos half = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
		BlockState second = level.getBlockState(half);
		if (second.is(this)) {
			level.setBlock(half, second.setValue(HINGE, hinge).setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
		}
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (!level.isClientSide()) {
			follow(level, pos, level.getBlockState(pos).getValue(OPEN));
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		InteractionResult result = super.useWithoutItem(state, level, pos, player, hit);
		BlockState now = level.getBlockState(pos);
		if (now.is(this)) {
			follow(level, pos, now.getValue(OPEN));
		}
		return result;
	}

	@Override
	public void setOpen(Entity entity, Level level, BlockState state, BlockPos pos, boolean open) {
		super.setOpen(entity, level, state, pos, open);
		follow(level, pos, open);
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean movedByPiston) {
		boolean before = state.getValue(OPEN);
		super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
		BlockState now = level.getBlockState(pos);
		if (!level.isClientSide() && now.is(this) && now.getValue(OPEN) != before) {
			follow(level, pos, now.getValue(OPEN));
		}
	}

	/** +1 si la hoja se va hacia la derecha del modelo (mirando al norte), -1 si hacia la izquierda. */
	public static int direction(BlockState state) {
		return state.getValue(HINGE) == DoorHingeSide.LEFT ? -1 : 1;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		Direction facing = state.getValue(FACING);
		if (!state.getValue(OPEN)) {
			return DecoShapes.facing(facing, 0, 0, 13, 16, 16, 16);
		}
		return direction(state) > 0 ? DecoShapes.facing(facing, 14, 0, 13, 16, 16, 16) : DecoShapes.facing(facing, 0, 0, 13, 2, 16, 16);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		// La hoja la dibuja el renderizador para poder deslizarla.
		return RenderShape.INVISIBLE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SlidingDoorBlockEntity(pos, state);
	}

	@SuppressWarnings("unchecked")
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (!level.isClientSide() || type != DecoBlocks.SLIDING_DOOR_ENTITY) {
			return null;
		}
		BlockEntityTicker<SlidingDoorBlockEntity> ticker = SlidingDoorBlockEntity::clientTick;
		return (BlockEntityTicker<T>) (BlockEntityTicker<?>) ticker;
	}
}
