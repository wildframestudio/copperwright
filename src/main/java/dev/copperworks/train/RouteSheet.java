package dev.copperworks.train;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Las paradas apuntadas en una hoja de ruta. */
public final class RouteSheet {
	public static final int MAX_STOPS = 7;

	public enum Action {
		LOAD, UNLOAD, PASS;

		public Action next() {
			return values()[(ordinal() + 1) % values().length];
		}

		public static Action of(int id) {
			return values()[Math.floorMod(id, values().length)];
		}
	}

	/** Cuándo sale el tren de una parada. */
	public enum When {
		/** Cuando no queda nada más que mover. */
		DONE, FULL, EMPTY, TIME, REDSTONE;

		public static When of(int id) {
			return values()[Math.floorMod(id, values().length)];
		}
	}

	public static final int FILTER_SIZE = 9;
	/** Segundos que se puede esperar con la salida por tiempo. */
	public static final int[] TIMES = { 10, 30, 60, 120 };

	/** Una parada. El filtro son ids de objetos; vacío, vale todo. */
	public record Stop(String station, int action, int when, int seconds, List<String> filter) {
		public static final Codec<Stop> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("station").forGetter(Stop::station),
				Codec.INT.fieldOf("action").forGetter(Stop::action),
				Codec.INT.optionalFieldOf("when", 0).forGetter(Stop::when),
				Codec.INT.optionalFieldOf("seconds", 30).forGetter(Stop::seconds),
				Codec.STRING.listOf().optionalFieldOf("filter", List.of()).forGetter(Stop::filter)).apply(i, Stop::new));
		public static final StreamCodec<ByteBuf, Stop> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Stop::station, ByteBufCodecs.VAR_INT, Stop::action,
				ByteBufCodecs.VAR_INT, Stop::when, ByteBufCodecs.VAR_INT, Stop::seconds,
				ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(FILTER_SIZE)), Stop::filter, Stop::new);

		public Stop(String station, int action) {
			this(station, action, 0, 30, List.of());
		}

		public Action what() {
			return Action.of(action);
		}

		public When leaves() {
			return When.of(when);
		}

		/** ¿Pasa ese objeto el filtro de la parada? */
		public boolean wants(ItemStack stack) {
			return filter.isEmpty() || filter.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		}

		public Stop withStation(String value) {
			return new Stop(value, action, when, seconds, filter);
		}

		public Stop withAction(int value) {
			return new Stop(station, value, when, seconds, filter);
		}

		public Stop withWhen(int value, int time) {
			return new Stop(station, action, value, time, filter);
		}

		public Stop withFilter(List<String> value) {
			return new Stop(station, action, when, seconds, List.copyOf(value));
		}
	}

	private RouteSheet() {
	}

	public static List<Stop> stops(ItemStack sheet) {
		CustomData data = sheet.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return List.of();
		}
		return data.copyTag().read("Stops", Stop.CODEC.listOf()).orElse(List.of());
	}

	public static void setStops(ItemStack sheet, List<Stop> stops) {
		List<Stop> clean = new ArrayList<>();
		for (Stop stop : stops) {
			if (!stop.station().isBlank() && clean.size() < MAX_STOPS) {
				clean.add(stop);
			}
		}
		CustomData.update(DataComponents.CUSTOM_DATA, sheet, tag -> tag.store("Stops", Stop.CODEC.listOf(), clean));
	}
}
