package dev.copperworks.client.paint;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import dev.copperworks.paint.Paint;
import dev.copperworks.paint.PaintMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Los colores que ve este jugador. El dibujo de los bloques va en hilos aparte y no puede preguntar al chunk,
 * así que aquí se copian los de los chunks cargados y, cuando cambian, se vuelve a dibujar ese bloque.
 */
public final class PaintClient {
	private static final class Seen {
		final LevelChunk chunk;
		PaintMap map;

		Seen(LevelChunk chunk) {
			this.chunk = chunk;
		}
	}

	private static final Map<ChunkPos, Seen> CHUNKS = new HashMap<>();
	private static final Map<BlockPos, DyeColor> COLORS = new ConcurrentHashMap<>();

	private PaintClient() {
	}

	/** El color de la pintura en esa posición, o null. */
	public static DyeColor color(BlockPos pos) {
		return COLORS.get(pos);
	}

	public static void register() {
		ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake()
				.register((model, context) -> Paint.isPaintable(context.state()) ? new PaintedModel(model) : model));
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> forget(CHUNKS.put(chunk.getPos(), new Seen(chunk))));
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> forget(CHUNKS.remove(chunk.getPos())));
		ClientTickEvents.END_CLIENT_TICK.register(PaintClient::tick);
	}

	private static void forget(Seen old) {
		if (old != null && old.map != null) {
			old.map.values().keySet().forEach(COLORS::remove);
		}
	}

	private static void tick(Minecraft minecraft) {
		if (minecraft.level == null) {
			CHUNKS.clear();
			COLORS.clear();
			return;
		}
		for (var iterator = CHUNKS.values().iterator(); iterator.hasNext();) {
			Seen seen = iterator.next();
			if (seen.chunk.getLevel() != minecraft.level) {
				forget(seen);
				iterator.remove();
				continue;
			}
			PaintMap map = seen.chunk.getAttached(Paint.TYPE);
			if (map == seen.map) {
				continue;
			}
			Map<BlockPos, Integer> before = seen.map == null ? Map.of() : seen.map.values();
			Map<BlockPos, Integer> after = map == null ? Map.of() : map.values();
			seen.map = map;
			before.keySet().forEach(pos -> {
				if (!after.containsKey(pos)) {
					update(minecraft, pos, Paint.NONE);
				}
			});
			after.forEach((pos, value) -> {
				if (!value.equals(before.get(pos))) {
					update(minecraft, pos, value);
				}
			});
		}
	}

	private static void update(Minecraft minecraft, BlockPos pos, int value) {
		if (value >= 0 && value < Paint.PRIMED) {
			COLORS.put(pos, DyeColor.byId(value));
		} else {
			COLORS.remove(pos);
		}
		minecraft.levelRenderer.setBlocksDirty(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
	}
}
