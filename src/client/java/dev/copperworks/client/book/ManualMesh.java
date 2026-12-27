package dev.copperworks.client.book;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.CopperWorks;
import dev.copperworks.client.MechAnimations;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * El libro en 3D: las piezas del modelo de Blockbench, cómo cuelgan unas de otras y cómo se mueven. Se dibujan los
 * modelos directamente, para poder cambiarles la textura según el óxido.
 */
final class ManualMesh {
	private static final String[] OXIDATION = { "", "_ox1", "_ox2", "_ox3" };

	/** Una cara: cuatro puntas en píxeles, sus coordenadas de textura y hacia dónde mira. */
	private record Quad(float[] x, float[] y, float[] z, float[] u, float[] v, Vector3f normal) {
	}

	private final Map<String, Map<Identifier, List<Quad>>> parts = new LinkedHashMap<>();
	private final Map<String, String> parents = new HashMap<>();
	private final Map<String, float[]> pivots = new HashMap<>();
	private final Map<Identifier, Identifier[]> oxidized = new HashMap<>();

	private static ManualMesh instance;

	static ManualMesh get() {
		if (instance == null) {
			instance = new ManualMesh();
		}
		return instance;
	}

	static void reload() {
		instance = null;
	}

	private ManualMesh() {
		JsonObject root = read("/assets/copperworks/animations/libro.animation.json");
		if (root == null) {
			return;
		}
		JsonObject hierarchy = root.getAsJsonObject("hierarchy");
		root.getAsJsonObject("models").entrySet().forEach(model -> {
			Map<Identifier, List<Quad>> quads = model(Identifier.parse(model.getValue().getAsString()));
			parts.put(model.getKey(), quads);
		});
		if (hierarchy != null) {
			hierarchy.entrySet().forEach(e -> parents.put(e.getKey(), e.getValue().getAsString()));
		}
		root.getAsJsonObject("pivots").entrySet().forEach(e -> {
			JsonArray p = e.getValue().getAsJsonArray();
			pivots.put(e.getKey(), new float[] { p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat() });
		});
	}

	private static JsonObject read(String path) {
		try (InputStream in = ManualMesh.class.getResourceAsStream(path)) {
			return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private Map<Identifier, List<Quad>> model(Identifier id) {
		Map<Identifier, List<Quad>> out = new LinkedHashMap<>();
		JsonObject model = read("/assets/" + id.getNamespace() + "/models/" + id.getPath() + ".json");
		if (model == null || !model.has("elements")) {
			CopperWorks.LOGGER.warn("Falta el modelo del manual {}", id);
			return out;
		}
		JsonObject textures = model.getAsJsonObject("textures");
		for (JsonElement entry : model.getAsJsonArray("elements")) {
			JsonObject element = entry.getAsJsonObject();
			float[] from = triple(element.getAsJsonArray("from")), to = triple(element.getAsJsonArray("to"));
			Matrix4f turn = turn(element);
			for (Map.Entry<String, JsonElement> face : element.getAsJsonObject("faces").entrySet()) {
				JsonObject data = face.getValue().getAsJsonObject();
				String key = data.get("texture").getAsString();
				while (key.startsWith("#")) {
					key = textures.get(key.substring(1)).getAsString();
				}
				Identifier name = Identifier.parse(key);
				Identifier texture = Identifier.fromNamespaceAndPath(name.getNamespace(), "textures/" + name.getPath() + ".png");
				out.computeIfAbsent(texture, t -> new ArrayList<>()).add(quad(face.getKey(), from, to, data, turn));
			}
		}
		return out;
	}

	private static float[] triple(JsonArray a) {
		return new float[] { a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat() };
	}

	/** El giro propio de un cubo del modelo (alrededor de su origen), o ninguno. */
	private static Matrix4f turn(JsonObject element) {
		Matrix4f m = new Matrix4f();
		if (!element.has("rotation")) {
			return m;
		}
		JsonObject rotation = element.getAsJsonObject("rotation");
		float[] o = triple(rotation.getAsJsonArray("origin"));
		m.translate(o[0], o[1], o[2]);
		if (rotation.has("axis")) {
			float angle = (float) Math.toRadians(rotation.get("angle").getAsFloat());
			switch (rotation.get("axis").getAsString()) {
				case "x" -> m.rotateX(angle);
				case "y" -> m.rotateY(angle);
				default -> m.rotateZ(angle);
			}
		} else {
			m.rotateZ((float) Math.toRadians(rotation.has("z") ? rotation.get("z").getAsFloat() : 0f));
			m.rotateY((float) Math.toRadians(rotation.has("y") ? rotation.get("y").getAsFloat() : 0f));
			m.rotateX((float) Math.toRadians(rotation.has("x") ? rotation.get("x").getAsFloat() : 0f));
		}
		return m.translate(-o[0], -o[1], -o[2]);
	}

	/** Las puntas de una cara en el orden del juego, con su trozo de textura (y el giro que pida). */
	private static Quad quad(String side, float[] a, float[] b, JsonObject data, Matrix4f turn) {
		float x0 = a[0], y0 = a[1], z0 = a[2], x1 = b[0], y1 = b[1], z1 = b[2];
		float[][] corners;
		float[] uv;
		Vector3f normal;
		switch (side) {
			case "down" -> {
				corners = new float[][] { { x0, y0, z1 }, { x0, y0, z0 }, { x1, y0, z0 }, { x1, y0, z1 } };
				uv = new float[] { x0, 16 - z1, x1, 16 - z0 };
				normal = new Vector3f(0, -1, 0);
			}
			case "up" -> {
				corners = new float[][] { { x0, y1, z0 }, { x0, y1, z1 }, { x1, y1, z1 }, { x1, y1, z0 } };
				uv = new float[] { x0, z0, x1, z1 };
				normal = new Vector3f(0, 1, 0);
			}
			case "north" -> {
				corners = new float[][] { { x1, y1, z0 }, { x1, y0, z0 }, { x0, y0, z0 }, { x0, y1, z0 } };
				uv = new float[] { 16 - x1, 16 - y1, 16 - x0, 16 - y0 };
				normal = new Vector3f(0, 0, -1);
			}
			case "south" -> {
				corners = new float[][] { { x0, y1, z1 }, { x0, y0, z1 }, { x1, y0, z1 }, { x1, y1, z1 } };
				uv = new float[] { x0, 16 - y1, x1, 16 - y0 };
				normal = new Vector3f(0, 0, 1);
			}
			case "west" -> {
				corners = new float[][] { { x0, y1, z0 }, { x0, y0, z0 }, { x0, y0, z1 }, { x0, y1, z1 } };
				uv = new float[] { z0, 16 - y1, z1, 16 - y0 };
				normal = new Vector3f(-1, 0, 0);
			}
			default -> {
				corners = new float[][] { { x1, y1, z1 }, { x1, y0, z1 }, { x1, y0, z0 }, { x1, y1, z0 } };
				uv = new float[] { 16 - z1, 16 - y1, 16 - z0, 16 - y0 };
				normal = new Vector3f(1, 0, 0);
			}
		}
		if (data.has("uv")) {
			JsonArray given = data.getAsJsonArray("uv");
			uv = new float[] { given.get(0).getAsFloat(), given.get(1).getAsFloat(), given.get(2).getAsFloat(), given.get(3).getAsFloat() };
		}
		int shift = data.has("rotation") ? data.get("rotation").getAsInt() / 90 : 0;
		float[] x = new float[4], y = new float[4], z = new float[4], u = new float[4], v = new float[4];
		for (int i = 0; i < 4; i++) {
			Vector3f p = turn.transformPosition(new Vector3f(corners[i][0], corners[i][1], corners[i][2]));
			x[i] = p.x;
			y[i] = p.y;
			z[i] = p.z;
			int k = (i + shift) % 4;
			u[i] = (k < 2 ? uv[0] : uv[2]) / 16f;
			v[i] = (k == 0 || k == 3 ? uv[1] : uv[3]) / 16f;
		}
		return new Quad(x, y, z, u, v, turn.transformDirection(normal));
	}

	boolean isEmpty() {
		return parts.isEmpty();
	}

	/** Cuánto ha girado una pieza en ese instante (en grados, sumando los tres ejes): para saber lo abierto que va. */
	float turned(MechAnimations.Animation animation, String bone, float time) {
		if (animation == null || !animation.rotations().containsKey(bone)) {
			return 0f;
		}
		float[] r = animation.sample(animation.rotations(), bone, time);
		return Math.abs(r[0]) + Math.abs(r[1]) + Math.abs(r[2]);
	}

	/** La postura de una pieza: dónde queda con todo lo que cuelga de por medio. */
	private Matrix4f pose(String bone, MechAnimations.Animation animation, float time) {
		String parent = parents.get(bone);
		// La raíz (el libro entero) no tiene modelo, pero sí pivote y movimiento.
		Matrix4f m = parent != null && (parts.containsKey(parent) || pivots.containsKey(parent)) ? pose(parent, animation, time)
				: new Matrix4f();
		if (animation == null) {
			return m;
		}
		float[] pivot = pivots.getOrDefault(bone, new float[3]);
		float[] at = animation.sample(animation.positions(), bone, time);
		float[] turn = animation.sample(animation.rotations(), bone, time);
		m.translate((pivot[0] + at[0]) / 16f, (pivot[1] + at[1]) / 16f, (pivot[2] + at[2]) / 16f);
		m.rotate(Axis.XP.rotationDegrees(turn[0]));
		m.rotate(Axis.YP.rotationDegrees(turn[1]));
		m.rotate(Axis.ZP.rotationDegrees(turn[2]));
		if (animation.scales().containsKey(bone)) {
			float[] size = animation.sample(animation.scales(), bone, time);
			m.scale(size[0], size[1], size[2]);
		}
		return m.translate(-pivot[0] / 16f, -pivot[1] / 16f, -pivot[2] / 16f);
	}

	/** Lo que ocupan (en bloques) las piezas que cumplan {@code show} en ese instante: {mínimo, máximo}. */
	Vector3f[] bounds(MechAnimations.Animation animation, float time, Predicate<String> show) {
		Vector3f min = new Vector3f(1e9f), max = new Vector3f(-1e9f);
		parts.forEach((bone, textures) -> {
			if (!show.test(bone)) {
				return;
			}
			Matrix4f m = pose(bone, animation, time);
			textures.values().forEach(quads -> quads.forEach(quad -> {
				for (int i = 0; i < 4; i++) {
					Vector3f p = m.transformPosition(new Vector3f(quad.x[i], quad.y[i], quad.z[i]).div(16f));
					min.min(p);
					max.max(p);
				}
			}));
		});
		if (min.x > max.x) {
			return new Vector3f[] { new Vector3f(), new Vector3f(1f) };
		}
		return new Vector3f[] { min, max };
	}

	private Identifier texture(Identifier base, int oxidation) {
		if (oxidation <= 0 || base.getPath().endsWith("_metal.png")) {
			return base;
		}
		return oxidized.computeIfAbsent(base, key -> {
			Identifier[] stages = new Identifier[OXIDATION.length];
			for (int i = 0; i < stages.length; i++) {
				Identifier stage = Identifier.fromNamespaceAndPath(key.getNamespace(), key.getPath().replace(".png", OXIDATION[i] + ".png"));
				boolean found = ManualMesh.class.getResource("/assets/" + stage.getNamespace() + "/" + stage.getPath()) != null;
				stages[i] = found ? stage : key;
			}
			return stages;
		})[Math.min(oxidation, OXIDATION.length - 1)];
	}

	/** Dibuja las piezas que cumplan {@code show} en ese instante de la animación. */
	void draw(PoseStack pose, SubmitNodeCollector collector, MechAnimations.Animation animation, float time, int oxidation, int light,
			Predicate<String> show) {
		parts.forEach((bone, textures) -> {
			if (!show.test(bone)) {
				return;
			}
			pose.pushPose();
			pose.mulPose(pose(bone, animation, time));
			textures.forEach((texture, quads) -> collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture(texture, oxidation)),
					(at, out) -> {
						for (Quad quad : quads) {
							for (int i = 0; i < 4; i++) {
								out.addVertex(at, quad.x[i] / 16f, quad.y[i] / 16f, quad.z[i] / 16f).setColor(-1).setUv(quad.u[i], quad.v[i])
										.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, quad.normal.x, quad.normal.y, quad.normal.z);
							}
						}
					}));
			pose.popPose();
		});
	}
}
