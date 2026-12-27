package dev.copperworks.book;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Lo que cada jugador lleva del manual: lo leído, los marcapáginas, dónde se quedó y si quiere la apertura animada. */
public record ManualProgress(List<String> read, List<String> marks, String last, boolean animated) {
	/** Cuántas cintas marcapáginas caben. */
	public static final int MAX_MARKS = 6;
	private static final int MAX_READ = 512, MAX_ID = 64;

	public static final ManualProgress EMPTY = new ManualProgress(List.of(), List.of(), "", true);

	static final Codec<ManualProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.listOf().optionalFieldOf("read", List.of()).forGetter(ManualProgress::read),
			Codec.STRING.listOf().optionalFieldOf("marks", List.of()).forGetter(ManualProgress::marks),
			Codec.STRING.optionalFieldOf("last", "").forGetter(ManualProgress::last),
			Codec.BOOL.optionalFieldOf("animated", true).forGetter(ManualProgress::animated)).apply(i, ManualProgress::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, ManualProgress> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(MAX_ID).apply(ByteBufCodecs.list(MAX_READ)), ManualProgress::read,
			ByteBufCodecs.stringUtf8(MAX_ID).apply(ByteBufCodecs.list(MAX_MARKS)), ManualProgress::marks,
			ByteBufCodecs.stringUtf8(MAX_ID), ManualProgress::last,
			ByteBufCodecs.BOOL, ManualProgress::animated,
			ManualProgress::new);

	public ManualProgress reading(String entry) {
		if (read.contains(entry) || read.size() >= MAX_READ) {
			return new ManualProgress(read, marks, entry, animated);
		}
		List<String> now = new ArrayList<>(read);
		now.add(entry);
		return new ManualProgress(now, marks, entry, animated);
	}

	/** Pone o quita el marcapáginas de esa entrada. */
	public ManualProgress toggle(String entry) {
		List<String> now = new ArrayList<>(marks);
		if (!now.remove(entry) && now.size() < MAX_MARKS) {
			now.add(entry);
		}
		return new ManualProgress(read, now, last, animated);
	}

	/** Apunta dónde se ha cerrado, para volver a abrir por ahí. */
	public ManualProgress at(String place) {
		return new ManualProgress(read, marks, place.length() > MAX_ID ? "" : place, animated);
	}

	public ManualProgress animation(boolean on) {
		return new ManualProgress(read, marks, last, on);
	}
}
