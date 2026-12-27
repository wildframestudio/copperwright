package dev.copperworks.paint;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

import dev.copperworks.block.ConveyorBlock;
import dev.copperworks.block.Oxidation;
import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.item.PaintCanItem;
import dev.copperworks.net.BlockInfoServer;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Los clics de la pintura: brocha en una mano y bote en la otra, la cera de imprimación y el hacha que la quita. */
public final class PaintActions {
	/** Tope de piezas que se pintan de una vez con Mayús. */
	private static final int LINE_LIMIT = 256;

	private PaintActions() {
	}

	public static void init() {
		UseBlockCallback.EVENT.register(PaintActions::useBlock);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> useEntity(player, level, hand, entity));
	}

	/** La mano del bote si lleva brocha en una y bote en la otra, o null. */
	private static InteractionHand canHand(Player player) {
		ItemStack main = player.getMainHandItem();
		ItemStack off = player.getOffhandItem();
		if (main.is(ModItems.PAINT_BRUSH) && off.getItem() instanceof PaintCanItem) {
			return InteractionHand.OFF_HAND;
		}
		if (off.is(ModItems.PAINT_BRUSH) && main.getItem() instanceof PaintCanItem) {
			return InteractionHand.MAIN_HAND;
		}
		return null;
	}

	private static InteractionResult useBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (player.isSpectator()) {
			return InteractionResult.PASS;
		}
		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		InteractionHand can = canHand(player);
		if (can != null) {
			if (hand != InteractionHand.MAIN_HAND) {
				return InteractionResult.PASS;
			}
			if (!Paint.isPaintable(state)) {
				if (!BlockInfoServer.isModBlock(state)) {
					return InteractionResult.PASS;
				}
				if (!level.isClientSide()) {
					player.sendOverlayMessage(Component.translatable("message.copperworks.paint_not_here"));
				}
				return InteractionResult.SUCCESS;
			}
			if (!level.isClientSide()) {
				paint((ServerLevel) level, player, pos, can);
			}
			return InteractionResult.SUCCESS;
		}
		if (!Paint.isPaintable(state)) {
			return InteractionResult.PASS;
		}
		ItemStack stack = player.getItemInHand(hand);
		// La pieza que manda en la máquina: en el ascensor, el motor, se pinche donde se pinche.
		BlockPos main = Paint.parts(level, pos).getFirst();
		BlockState mainState = level.getBlockState(main);
		boolean waxable = mainState.hasProperty(Oxidation.WAXED);
		if (stack.is(Items.HONEYCOMB) && !state.hasProperty(Oxidation.WAXED)
				&& (waxable ? !mainState.getValue(Oxidation.WAXED) : Paint.raw(level, main) == Paint.NONE)) {
			// Máquinas sin óxido propio: la cera solo sirve de imprimación. En un raíl de ascensor se encera el motor.
			if (!level.isClientSide()) {
				if (waxable) {
					level.setBlock(main, mainState.setValue(Oxidation.WAXED, true), Block.UPDATE_ALL);
				} else {
					Paint.parts(level, pos).forEach(part -> Paint.set(level, part, Paint.PRIMED));
				}
				level.levelEvent(3003, pos, 0);
				sound(level, pos, SoundEvents.HONEYCOMB_WAX_ON);
				if (!player.hasInfiniteMaterials()) {
					stack.shrink(1);
				}
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.is(ItemTags.AXES)) {
			int value = Paint.raw(level, main);
			if (value == Paint.NONE) {
				return InteractionResult.PASS;
			}
			// El primer golpe quita la pintura y deja la cera; el segundo, la cera.
			if (value == Paint.PRIMED && waxable) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide()) {
				int left = value != Paint.PRIMED && !waxable ? Paint.PRIMED : Paint.NONE;
				Paint.parts(level, pos).forEach(part -> Paint.set(level, part, left));
				level.levelEvent(3004, pos, 0);
				sound(level, pos, value == Paint.PRIMED ? SoundEvents.AXE_WAX_OFF : SoundEvents.AXE_SCRAPE);
				stack.hurtAndBreak(1, player, hand);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	private static void sound(Level level, BlockPos pos, SoundEvent sound) {
		level.playSound(null, pos, sound, SoundSource.BLOCKS, 1f, 1f);
	}

	private static void paint(ServerLevel level, Player player, BlockPos clicked, InteractionHand canHand) {
		ItemStack can = player.getItemInHand(canHand);
		DyeColor color = ((PaintCanItem) can.getItem()).color();
		InteractionHand brushHand = canHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		ItemStack brush = player.getItemInHand(brushHand);
		List<BlockPos> pieces = player.isShiftKeyDown() ? line(level, clicked) : List.of(Paint.parts(level, clicked).getFirst());
		int painted = 0;
		int bare = 0;
		for (BlockPos piece : pieces) {
			if (can.isEmpty() || brush.isEmpty()) {
				break;
			}
			BlockState state = level.getBlockState(piece);
			if (!Paint.primed(level, piece, state)) {
				bare++;
				continue;
			}
			List<BlockPos> parts = Paint.parts(level, piece);
			if (parts.stream().allMatch(part -> Paint.raw(level, part) == color.getId())) {
				continue;
			}
			for (BlockPos part : parts) {
				Paint.set(level, part, color.getId());
				level.sendParticles(new DustParticleOptions(Paint.rgb(color), 1f), part.getX() + 0.5, part.getY() + 0.6, part.getZ() + 0.5,
						6, 0.35, 0.35, 0.35, 0);
			}
			painted++;
			can.hurtAndBreak(1, player, canHand);
			brush.hurtAndBreak(1, player, brushHand);
		}
		if (painted > 0) {
			dev.copperworks.guide.Guide.award(player, "paint");
			sound(level, clicked, SoundEvents.DYE_USE);
			player.swing(brushHand, true);
		}
		if (bare > 0) {
			player.sendOverlayMessage(painted == 0 && bare == 1 || pieces.size() == 1
					? Component.translatable("message.copperworks.paint_wax_first")
					: Component.translatable("message.copperworks.paint_wax_some", bare));
		}
	}

	/** Las piezas iguales conectadas a la que se pincha (una por máquina), empezando por ella. */
	private static List<BlockPos> line(Level level, BlockPos start) {
		Block block = level.getBlockState(start).getBlock();
		List<BlockPos> found = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		Queue<BlockPos> queue = new ArrayDeque<>();
		List<BlockPos> first = Paint.parts(level, start);
		seen.addAll(first);
		queue.add(first.getFirst());
		while (!queue.isEmpty() && found.size() < LINE_LIMIT) {
			BlockPos piece = queue.poll();
			found.add(piece);
			for (BlockPos part : Paint.parts(level, piece)) {
				for (BlockPos near : around(block, part)) {
					if (!seen.contains(near) && level.isLoaded(near) && level.getBlockState(near).is(block)) {
						List<BlockPos> other = Paint.parts(level, near);
						seen.addAll(other);
						queue.add(other.getFirst());
					}
				}
			}
		}
		return found;
	}

	private static List<BlockPos> around(Block block, BlockPos pos) {
		List<BlockPos> near = new ArrayList<>(14);
		for (Direction direction : Direction.values()) {
			near.add(pos.relative(direction));
		}
		if (block instanceof ConveyorBlock) {
			// Las cintas en cuesta se unen en diagonal.
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				near.add(pos.relative(direction).above());
				near.add(pos.relative(direction).below());
			}
		}
		return near;
	}

	private static InteractionResult useEntity(Player player, Level level, InteractionHand hand, Entity entity) {
		if (player.isSpectator() || !(entity instanceof CleanerRobot robot) || robot.isBroken()) {
			return InteractionResult.PASS;
		}
		InteractionHand can = canHand(player);
		if (can != null) {
			if (hand != InteractionHand.MAIN_HAND) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide()) {
				ItemStack stack = player.getItemInHand(can);
				DyeColor color = ((PaintCanItem) stack.getItem()).color();
				if (!robot.isWaxed()) {
					player.sendOverlayMessage(Component.translatable("message.copperworks.paint_wax_first"));
				} else if (robot.getPaint() != color) {
					InteractionHand brushHand = can == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
					robot.setPaint(color);
					dev.copperworks.guide.Guide.award(player, "paint");
					((ServerLevel) level).sendParticles(new DustParticleOptions(Paint.rgb(color), 1f), robot.getX(), robot.getY() + 0.7,
							robot.getZ(), 10, 0.35, 0.4, 0.35, 0);
					robot.playSound(SoundEvents.DYE_USE, 1f, 1f);
					stack.hurtAndBreak(1, player, can);
					player.getItemInHand(brushHand).hurtAndBreak(1, player, brushHand);
					player.swing(brushHand, true);
				}
			}
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = player.getItemInHand(hand);
		if (stack.is(ItemTags.AXES) && robot.getPaint() != null) {
			if (!level.isClientSide()) {
				robot.setPaint(null);
				robot.playSound(SoundEvents.AXE_SCRAPE, 1f, 1f);
				stack.hurtAndBreak(1, player, hand);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}
}
