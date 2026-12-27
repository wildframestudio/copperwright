package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * El cofre de la ensambladora. No se fabrica ni se coloca: aparece solo junto a la máquina montada y se va con ella. Lo
 * que se ve dentro es el almacén de la terminal, así que no guarda nada por sí mismo.
 */
public class AssemblerChestBlock extends Block {
	public static final MapCodec<AssemblerChestBlock> CODEC = simpleCodec(AssemblerChestBlock::new);
	/** Hacia la cinta. */
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 11, 16);

	public AssemblerChestBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false)
				.setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(Oxidation.STAGE, Oxidation.WAXED, FACING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	/** Al pulsarlo se abre la terminal de su máquina. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) {
			AssemblerPanelBlockEntity panel = owner(level, pos);
			if (panel != null) {
				serverPlayer.openMenu(panel);
			} else {
				// Un cofre suelto, sin máquina: se quita.
				level.removeBlock(pos, false);
			}
		}
		return InteractionResult.SUCCESS;
	}

	private static AssemblerPanelBlockEntity owner(Level level, BlockPos pos) {
		for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, 0, -3), pos.offset(3, 0, 3))) {
			if (level.getBlockEntity(at) instanceof AssemblerPanelBlockEntity panel && pos.equals(panel.chest())) {
				return panel;
			}
		}
		return null;
	}
}
