package dev.copperworks.item;

import java.util.Optional;

import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Brújula que, al usarla, se queda señalando las ruinas del Caballero más cercanas. */
public class RuinsCompassItem extends Item {
	private static final TagKey<Structure> RUINS = TagKey.create(Registries.STRUCTURE, CopperWorks.id("ruins"));

	public RuinsCompassItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer user)) {
			return InteractionResult.SUCCESS;
		}
		if (server.dimension() != Level.OVERWORLD) {
			user.sendOverlayMessage(Component.translatable("message.copperworks.ruins_compass.elsewhere"));
			return InteractionResult.SUCCESS;
		}
		// Buscar estructuras cuesta: entre una búsqueda y otra pasan unos segundos.
		user.getCooldowns().addCooldown(stack, 100);
		BlockPos found = server.findNearestMapStructure(RUINS, user.blockPosition(), 100, false);
		if (found == null) {
			user.sendOverlayMessage(Component.translatable("message.copperworks.ruins_compass.none"));
			return InteractionResult.SUCCESS;
		}
		stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(GlobalPos.of(Level.OVERWORLD, found)), false));
		int distance = (int) Math.hypot(found.getX() - user.getX(), found.getZ() - user.getZ());
		user.sendOverlayMessage(Component.translatable("message.copperworks.ruins_compass.found", distance));
		server.playSound(null, user.blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1f, 1f);
		return InteractionResult.SUCCESS;
	}
}
