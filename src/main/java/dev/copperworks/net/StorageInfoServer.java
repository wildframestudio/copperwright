package dev.copperworks.net;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.copperworks.block.ArmBlockEntity;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Envía a quien lleva las gafas puestas el contenido del bloque que mira (unas dos veces por segundo). */
public final class StorageInfoServer {
	private static final int MAX_TYPES = 5;

	private StorageInfoServer() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(StorageInfoPayload.TYPE, StorageInfoPayload.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.COPPER_GOGGLES)) {
					continue;
				}
				if (!(player.pick(player.blockInteractionRange() + 1.0, 0f, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
					continue;
				}
				StorageInfoPayload info = collect((ServerLevel) player.level(), hit.getBlockPos());
				if (info != null) {
					ServerPlayNetworking.send(player, info);
				}
			}
		});
	}

	private static StorageInfoPayload collect(ServerLevel level, BlockPos pos) {
		BlockPos real = dev.copperworks.block.PressBlock.lowerOf(level, pos);
		BlockEntity be = level.getBlockEntity(real);
		List<ItemStack> stacks = new ArrayList<>();
		int slots;
		if (be instanceof ArmBlockEntity arm) {
			stacks.add(arm.getHeld());
			slots = 1;
		} else {
			// Cofres de botín sin abrir: no se miran, para no generar su contenido.
			if (be instanceof RandomizableContainerBlockEntity loot && loot.getLootTable() != null) {
				return null;
			}
			Container container = ArmBlockEntity.containerAt(level, real);
			if (container == null) {
				return null;
			}
			slots = container.getContainerSize();
			for (int i = 0; i < slots; i++) {
				stacks.add(container.getItem(i));
			}
		}
		Map<net.minecraft.world.item.Item, Integer> byType = new LinkedHashMap<>();
		int total = 0;
		int used = 0;
		for (ItemStack stack : stacks) {
			if (!stack.isEmpty()) {
				used++;
				total += stack.getCount();
				byType.merge(stack.getItem(), stack.getCount(), Integer::sum);
			}
		}
		List<Map.Entry<net.minecraft.world.item.Item, Integer>> sorted = new ArrayList<>(byType.entrySet());
		sorted.sort((a, b) -> b.getValue() - a.getValue());
		List<ItemStack> types = new ArrayList<>();
		List<Integer> counts = new ArrayList<>();
		for (int i = 0; i < Math.min(MAX_TYPES, sorted.size()); i++) {
			types.add(new ItemStack(sorted.get(i).getKey()));
			counts.add(sorted.get(i).getValue());
		}
		return new StorageInfoPayload(pos, total, used, slots, types, counts, Math.max(0, sorted.size() - MAX_TYPES));
	}
}
