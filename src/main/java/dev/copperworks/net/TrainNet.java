package dev.copperworks.net;

import java.util.List;

import dev.copperworks.block.TrainStationBlockEntity;
import dev.copperworks.entity.Locomotive;
import dev.copperworks.entity.TrainPart;
import dev.copperworks.item.RouteSheetItem;
import dev.copperworks.train.RouteSheet;
import dev.copperworks.train.TrainStations;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Los avisos de los trenes entre cliente y servidor. */
public final class TrainNet {
	private TrainNet() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(OpenRoutePayload.TYPE, OpenRoutePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenStationPayload.TYPE, OpenStationPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SaveRoutePayload.TYPE, SaveRoutePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RenameStationPayload.TYPE, RenameStationPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TrainModePayload.TYPE, TrainModePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SaveRoutePayload.TYPE, (payload, context) -> {
			ItemStack sheet = context.player().getItemInHand(payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
			if (sheet.getItem() instanceof RouteSheetItem) {
				RouteSheet.setStops(sheet, payload.stops());
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(RenameStationPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			String name = payload.name().strip();
			if (!name.isEmpty() && name.length() <= RenameStationPayload.MAX_NAME
					&& player.distanceToSqr(payload.pos().getCenter()) < 64 * 64 && player.level().isLoaded(payload.pos())
					&& player.level().getBlockEntity(payload.pos()) instanceof TrainStationBlockEntity station) {
				station.setName(name);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(TrainModePayload.TYPE, (payload, context) -> {
			if (context.player().getVehicle() instanceof TrainPart seat && seat.car() instanceof Locomotive loco) {
				loco.toggleManual(context.player());
			}
		});
	}

	public static void openRoute(ServerPlayer player, InteractionHand hand) {
		ItemStack sheet = player.getItemInHand(hand);
		List<String> stations = TrainStations.of(player.level()).list();
		ServerPlayNetworking.send(player, new OpenRoutePayload(hand == InteractionHand.MAIN_HAND, stations, RouteSheet.stops(sheet)));
	}

	public static void openStation(ServerPlayer player, TrainStationBlockEntity station) {
		ServerPlayNetworking.send(player,
				new OpenStationPayload(station.getBlockPos(), station.name(), Locomotive.arrival(player.level(), station.getBlockPos())));
	}
}
