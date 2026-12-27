package dev.copperworks.block;

import java.util.Map;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.Direction;

/** Raíl con botón: marca un piso (un bloque por encima del suelo) y llama a la plataforma. */
public class ElevatorCallBlock extends ElevatorGuideBlock {
	public static final MapCodec<ElevatorCallBlock> CALL_CODEC = simpleCodec(ElevatorCallBlock::new);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public ElevatorCallBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(LIT, false));
	}

	@Override
	protected MapCodec<? extends ElevatorGuideBlock> codec() {
		return CALL_CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LIT);
	}

	/** Las cajas de los botones asoman por los lados del raíl. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(
			Shapes.or(Block.box(1, 0, 0, 15, 16, 4), Block.box(4, 0, 4, 12, 16, 16)));

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			ElevatorMotorBlockEntity motor = ElevatorMotorBlockEntity.motorOf(level, pos);
			if (motor == null) {
				player.sendOverlayMessage(Component.translatable("message.copperworks.elevator_no_motor"));
			} else if (!motor.call(pos)) {
				player.sendOverlayMessage(Component.translatable("message.copperworks.elevator_" + (motor.hasPlatform() ? "no_power" : "no_room")));
			} else {
				dev.copperworks.guide.Guide.award(player, "elevator");
			}
			level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.8f, 1.2f);
		}
		return InteractionResult.SUCCESS;
	}
}
