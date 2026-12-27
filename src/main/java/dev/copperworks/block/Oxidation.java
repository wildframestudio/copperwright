package dev.copperworks.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Oxidación del cobre: con el tiempo las piezas pasan de 0 a 3 y pierden potencia. Cera la detiene; el hacha la limpia. */
public final class Oxidation {
	public static final IntegerProperty STAGE = IntegerProperty.create("oxidation", 0, 3);
	public static final BooleanProperty WAXED = BooleanProperty.create("waxed");

	private Oxidation() {
	}

	public static boolean canAdvance(BlockState state) {
		return !state.getValue(WAXED) && state.getValue(STAGE) < 3;
	}

	/** Devuelve el nuevo estado si ha oxidado un paso, o null. */
	public static BlockState randomTick(BlockState state, RandomSource random) {
		if (canAdvance(state) && random.nextInt(4) == 0) {
			return state.setValue(STAGE, state.getValue(STAGE) + 1);
		}
		return null;
	}

	/** Potencia que pierde esta pieza por la oxidación. */
	public static float loss(BlockState state) {
		return state.getValue(STAGE) * 0.1f;
	}

	/** Cera con panal, o quita cera / óxido con un hacha. */
	public static InteractionResult use(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
		BlockState result = null;
		if (stack.is(Items.HONEYCOMB) && !state.getValue(WAXED)) {
			result = state.setValue(WAXED, true);
			level.playSound(null, pos, SoundEvents.HONEYCOMB_WAX_ON, SoundSource.BLOCKS, 1f, 1f);
			level.levelEvent(player, 3003, pos, 0);
			if (!level.isClientSide() && !player.hasInfiniteMaterials()) {
				stack.shrink(1);
			}
		} else if (stack.is(ItemTags.AXES)) {
			if (state.getValue(WAXED)) {
				result = state.setValue(WAXED, false);
				level.playSound(null, pos, SoundEvents.AXE_WAX_OFF, SoundSource.BLOCKS, 1f, 1f);
				level.levelEvent(player, 3004, pos, 0);
			} else if (state.getValue(STAGE) > 0) {
				result = state.setValue(STAGE, state.getValue(STAGE) - 1);
				level.playSound(null, pos, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 1f, 1f);
				level.levelEvent(player, 3005, pos, 0);
			}
			if (result != null && !level.isClientSide()) {
				stack.hurtAndBreak(1, player, hand);
			}
		}
		if (result == null) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (!level.isClientSide()) {
			// La guía: encerar y quitar óxido (quitar la cera no cuenta).
			if (stack.is(Items.HONEYCOMB)) {
				dev.copperworks.guide.Guide.award(player, "wax");
			} else if (result.getValue(STAGE) < state.getValue(STAGE)) {
				dev.copperworks.guide.Guide.award(player, "scrape");
			}
			level.setBlock(pos, result, 3);
		}
		return InteractionResult.SUCCESS;
	}

	public static void applyRandomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		BlockState next = randomTick(state, random);
		if (next != null) {
			level.setBlock(pos, next, 3);
		}
	}
}
