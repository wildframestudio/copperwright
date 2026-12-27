package dev.copperworks.train;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.copperworks.CopperWorks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Las estaciones de cada dimensión con su nombre, para poder elegirlas aunque estén lejos. */
public final class TrainStations extends SavedData {
	private record Entry(BlockPos pos, String name) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
				Codec.STRING.fieldOf("name").forGetter(Entry::name)).apply(i, Entry::new));
	}

	private static final Codec<TrainStations> CODEC = Entry.CODEC.listOf().xmap(TrainStations::new, TrainStations::entries);
	private static final SavedDataType<TrainStations> TYPE = new SavedDataType<>(CopperWorks.id("station_list"), TrainStations::new, CODEC,
			DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<BlockPos, String> names = new HashMap<>();

	public TrainStations() {
	}

	private TrainStations(List<Entry> entries) {
		entries.forEach(e -> names.put(e.pos(), e.name()));
	}

	private List<Entry> entries() {
		List<Entry> list = new ArrayList<>();
		names.forEach((pos, name) -> list.add(new Entry(pos, name)));
		return list;
	}

	public static TrainStations of(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	public void put(BlockPos pos, String name) {
		if (!name.equals(names.put(pos.immutable(), name))) {
			setDirty();
		}
	}

	public void remove(BlockPos pos) {
		if (names.remove(pos) != null) {
			setDirty();
		}
	}

	public List<String> list() {
		return List.copyOf(new TreeSet<>(names.values()));
	}

	/** "Estación 3": el primer número libre. */
	public String freeName(String word) {
		int number = 1;
		while (names.containsValue(word + " " + number)) {
			number++;
		}
		return word + " " + number;
	}
}
