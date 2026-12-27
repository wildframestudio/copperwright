package dev.copperworks.block;

import dev.copperworks.arena.Invocation;
import dev.copperworks.arena.KnightArena;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * El pedestal de las ruinas. Con una espada rota de cobre empieza el ritual, y la espada se queda clavada; al pulsarla
 * otra vez sale el aviso del reto. El de vuelta, que aparece al vencer, se usa con la mano.
 */
public class KnightPortalBlock extends Block {
	public static final BooleanProperty RETURN = BooleanProperty.create("return");

	/** Encendido mientras dura el ritual. */
	public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
	/** La silueta del pedestal: tres escalones, el altar y las cuatro garras. Sobresale un bloque por cada lado. */
	private static final VoxelShape SHAPE = Shapes.or(Block.box(-16, 0, -16, 32, 6, 32), Block.box(-11, 6, -11, 27, 9, 27),
			Block.box(-6, 9, -6, 22, 12, 22), Block.box(0, 12, 0, 16, 25, 16), Block.box(-14, 6, -14, -7, 26, -7),
			Block.box(23, 6, -14, 30, 26, -7), Block.box(-14, 6, 23, -7, 26, 30), Block.box(23, 6, 23, 30, 26, 30));

	/**
	 * Lo que se puede pulsar: la misma silueta recortada a un bloque desde el centro. El servidor descarta los clics que
	 * caen más lejos, así que sin esto pulsar el borde de los escalones no hacía nada.
	 */
	private static final VoxelShape AIM = Shapes.join(SHAPE, Block.box(-7.9, 0, -7.9, 23.9, 23.9, 23.9), BooleanOp.AND);

	public KnightPortalBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(RETURN, false).setValue(ACTIVE, false));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return AIM;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(RETURN, ACTIVE);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (state.getValue(RETURN) || state.getValue(ACTIVE) || !stack.is(ModItems.BROKEN_SWORD)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (player instanceof ServerPlayer serverPlayer && !level.dimension().equals(KnightArena.DIMENSION)
				&& Invocation.start(serverPlayer, pos, !player.isCreative()) && !player.isCreative()) {
			stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) {
			if (state.getValue(RETURN)) {
				KnightArena.leave(serverPlayer);
			} else if (state.getValue(ACTIVE)) {
				Invocation.use(serverPlayer, pos);
			} else {
				serverPlayer.sendOverlayMessage(Component.translatable("message.copperworks.knight.portal"));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		for (int i = 0; i < (state.getValue(RETURN) ? 4 : 1); i++) {
			level.addParticle(state.getValue(RETURN) ? ParticleTypes.PORTAL : ParticleTypes.ELECTRIC_SPARK, pos.getX() + random.nextDouble(),
					pos.getY() + 1.8 + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0, 0);
		}
	}
}
