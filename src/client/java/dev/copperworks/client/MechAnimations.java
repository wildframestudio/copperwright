package dev.copperworks.client;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Las animaciones de la armadura tal como se diseñaron en Blockbench (assets/copperworks/animations). */
public final class MechAnimations {
	public record Spin(char axis, float degreesPerSecond) {
	}

	public record Key(float time, float x, float y, float z, boolean linear) {
	}

	public record Animation(float length, boolean loop, Map<String, Spin> spins, Map<String, List<Key>> rotations, Map<String, List<Key>> positions,
			Map<String, List<Key>> scales) {
		/** Valor en el instante dado, con curva suave (catmull-rom) entre fotogramas. */
		public float[] sample(Map<String, List<Key>> channel, String bone, float time) {
			List<Key> keys = channel.get(bone);
			if (keys == null) {
				return new float[3];
			}
			if (keys.size() == 1) {
				// Una postura fija.
				return new float[] { keys.get(0).x(), keys.get(0).y(), keys.get(0).z() };
			}
			float t = loop ? time % length : Math.min(time, length);
			int i = 0;
			while (i < keys.size() - 2 && keys.get(i + 1).time() <= t) {
				i++;
			}
			Key a = keys.get(i);
			Key b = keys.get(i + 1);
			float u = Math.clamp((t - a.time()) / (b.time() - a.time()), 0f, 1f);
			if (a.linear()) {
				return new float[] { a.x() + (b.x() - a.x()) * u, a.y() + (b.y() - a.y()) * u, a.z() + (b.z() - a.z()) * u };
			}
			// En un bucle, antes del primero va el penúltimo y después del último, el segundo.
			Key before = keys.get(i > 0 ? i - 1 : loop ? keys.size() - 2 : 0);
			Key after = keys.get(i + 2 < keys.size() ? i + 2 : loop ? 1 : keys.size() - 1);
			return new float[] { curve(before.x(), a.x(), b.x(), after.x(), u), curve(before.y(), a.y(), b.y(), after.y(), u),
					curve(before.z(), a.z(), b.z(), after.z(), u) };
		}

		private static float curve(float p0, float p1, float p2, float p3, float u) {
			return 0.5f * (2 * p1 + (p2 - p0) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u * u + (3 * p1 - p0 - 3 * p2 + p3) * u * u * u);
		}
	}

	private static final Map<String, Animation> ANIMATIONS = load("armadura");
	private static final Map<String, Animation> STATION = load("estacion");
	/** El cosechador se revisó en Blockbench con interpolación lineal: aquí igual. */
	private static final Map<String, Animation> HARVESTER = load("harvester");

	private static final Map<String, Animation> GUARDIAN = load("guardian");

	private static final Map<String, Animation> MECHANIC = load("mechanic");

	private static final Map<String, Animation> ASSEMBLER = load("assembler");
	private static final Map<String, Animation> TABLE = load("blueprint_table");
	private static final Map<String, Animation> KNIGHT = load("copper_knight");
	private static final Map<String, Animation> PLAYER = load("player");
	private static final Map<String, Animation> BOOK = load("libro");

	private MechAnimations() {
	}

	/** Las del libro del manual: abrir, cerrar y pasar hoja. */
	public static Animation book(String name) {
		return BOOK.get(name);
	}

	static Animation get(String name) {
		return ANIMATIONS.get(name);
	}

	static Animation station(String name) {
		return STATION.get(name);
	}

	static Animation table(String name) {
		return TABLE.get(name);
	}

	static Animation assembler(String name) {
		return ASSEMBLER.get(name);
	}

	static Animation harvester(String name) {
		return HARVESTER.get(name);
	}

	static Animation knight(String name) {
		return KNIGHT.get(name);
	}

	/** Las del jugador con la espada del Caballero. */
	static Animation player(String name) {
		return PLAYER.get(name);
	}

	static Animation guardian(String name) {
		return GUARDIAN.get(name);
	}

	static Animation mechanic(String name) {
		return MECHANIC.get(name);
	}

	static Map<String, Spin> spins(String name) {
		return ANIMATIONS.get(name).spins();
	}

	private static Map<String, Animation> load(String file) {
		String path = "/assets/copperworks/animations/" + file + ".animation.json";
		boolean linear = file.equals("harvester");
		try (InputStream in = MechAnimations.class.getResourceAsStream(path)) {
			if (in == null) {
				return new HashMap<>();
			}
			JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			Map<String, Animation> result = new HashMap<>();
			for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("animations").entrySet()) {
				JsonObject animation = entry.getValue().getAsJsonObject();
				Map<String, Spin> spins = new HashMap<>();
				if (animation.has("gear_spins")) {
					animation.getAsJsonObject("gear_spins").entrySet().forEach(spin -> {
						JsonObject value = spin.getValue().getAsJsonObject();
						spins.put(spin.getKey(), new Spin(value.get("axis").getAsString().charAt(0), value.get("deg_per_s").getAsFloat()));
					});
				}
				// Huesos que van sin suavizar. En el guardián, además, el engranaje y la altura del cuerpo (los pies
				// están calculados fotograma a fotograma).
				List<String> straight = new ArrayList<>();
				if (animation.has("linear_bones")) {
					animation.getAsJsonArray("linear_bones").forEach(bone -> straight.add(bone.getAsString()));
				}
				// El Caballero los nombra por hueso y canal: "body.position".
				if (animation.has("linear_channels")) {
					animation.getAsJsonArray("linear_channels").forEach(channel -> straight.add(channel.getAsString()));
				}
				boolean guardian = file.equals("guardian");
				// En el mecánico van rectas las escalas y la altura del cuerpo (calculada para que pise el suelo).
				boolean mechanic = file.equals("mechanic");
				Map<String, List<Key>> rotations = new HashMap<>();
				Map<String, List<Key>> positions = new HashMap<>();
				Map<String, List<Key>> scales = new HashMap<>();
				animation.getAsJsonObject("bones").entrySet().forEach(bone -> {
					JsonObject channels = bone.getValue().getAsJsonObject();
					boolean plain = linear || straight.contains(bone.getKey()) || guardian && bone.getKey().equals("gear");
					read(channels, "rotation", bone.getKey(), rotations, plain || straight.contains(bone.getKey() + ".rotation"));
					read(channels, "position", bone.getKey(), positions,
							plain || (guardian || mechanic) && bone.getKey().equals("body") || straight.contains(bone.getKey() + ".position"));
					read(channels, "scale", bone.getKey(), scales, plain || mechanic || straight.contains(bone.getKey() + ".scale"));
					unwrap(rotations.get(bone.getKey()));
				});
				result.put(entry.getKey(), new Animation(animation.get("length").getAsFloat(), animation.get("loop").getAsBoolean(), spins, rotations, positions,
						scales));
			}
			return result;
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	/**
	 * Un giro que acaba en 1080° y "vuelve a 0" de un fotograma al siguiente está en el mismo sitio: se sigue contando
	 * desde 1080 para que no se vea deshacer las vueltas en medio.
	 */
	private static void unwrap(List<Key> keys) {
		if (keys == null) {
			return;
		}
		for (int i = 1; i < keys.size(); i++) {
			Key a = keys.get(i - 1), b = keys.get(i);
			if (b.time() - a.time() < 0.02f) {
				float x = turns(a.x() - b.x()), y = turns(a.y() - b.y()), z = turns(a.z() - b.z());
				for (int j = i; j < keys.size() && (x != 0 || y != 0 || z != 0); j++) {
					Key k = keys.get(j);
					keys.set(j, new Key(k.time(), k.x() + x, k.y() + y, k.z() + z, k.linear()));
				}
			}
		}
	}

	private static float turns(float degrees) {
		return Math.round(degrees / 360f) * 360f;
	}

	private static void read(JsonObject channels, String channel, String bone, Map<String, List<Key>> into, boolean linear) {
		if (!channels.has(channel)) {
			return;
		}
		List<Key> keys = new ArrayList<>();
		for (JsonElement element : channels.getAsJsonArray(channel)) {
			// Cada fotograma es {time, value, interpolation} o, más corto, [time, value, interpolation].
			JsonArray brief = element.isJsonArray() ? element.getAsJsonArray() : null;
			JsonObject key = brief == null ? element.getAsJsonObject() : null;
			float time = brief == null ? key.get("time").getAsFloat() : brief.get(0).getAsFloat();
			JsonArray value = brief == null ? key.getAsJsonArray("value") : brief.get(1).getAsJsonArray();
			String mode = brief == null ? key.has("interpolation") ? key.get("interpolation").getAsString() : ""
					: brief.size() > 2 ? brief.get(2).getAsString() : "";
			keys.add(new Key(time, value.get(0).getAsFloat(), value.get(1).getAsFloat(), value.get(2).getAsFloat(), linear || mode.equals("linear")));
		}
		into.put(bone, keys);
	}
}
