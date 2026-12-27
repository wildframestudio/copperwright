package dev.copperworks.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.copperworks.client.mixin.ItemStackRenderStateAccessor;
import dev.copperworks.client.mixin.LayerRenderStateAccessor;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Vector3f;

/**
 * La forma de un objeto, puesta de pie y ajustada a un cuadrado de lado 1 (centrada, con y de -0,5 a 0,5 como mucho),
 * para dibujarla a medias: lo de arriba ya hecho y lo de abajo como holograma del plano.
 */
final class BuildingPiece {
	/** Un vértice: posición y sitio en la textura. */
	private record Point(float x, float y, float z, float u, float v) {
		Point towards(Point other, float t) {
			return new Point(x + (other.x - x) * t, y + (other.y - y) * t, z + (other.z - z) * t, u + (other.u - u) * t, v + (other.v - v) * t);
		}
	}

	private record Face(Point[] points, Vector3f normal, RenderType solid, RenderType ghost) {
	}

	private final List<Face> faces = new ArrayList<>();
	/** Alto ya ajustado: la pieza va de -half a +half. */
	private float half = 0.5f;

	/** Copia las caras del objeto ya preparado. */
	void read(ItemStackRenderState item) {
		faces.clear();
		ItemStackRenderState.LayerRenderState[] layers = ((ItemStackRenderStateAccessor) item).copperworks$layers();
		int count = ((ItemStackRenderStateAccessor) item).copperworks$layerCount();
		Vector3f low = new Vector3f(Float.MAX_VALUE);
		Vector3f high = new Vector3f(-Float.MAX_VALUE);
		List<Vector3f[]> corners = new ArrayList<>();
		List<BakedQuad> quads = new ArrayList<>();
		List<Vector3f> normals = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			LayerRenderStateAccessor layer = (LayerRenderStateAccessor) layers[i];
			PoseStack local = new PoseStack();
			layer.copperworks$itemTransform().apply(false, local.last());
			local.last().mulPose(layer.copperworks$localTransform());
			for (BakedQuad quad : layer.copperworks$quads()) {
				Vector3f[] four = new Vector3f[4];
				for (int k = 0; k < 4; k++) {
					four[k] = local.last().pose().transformPosition(new Vector3f(quad.position(k)));
					low.min(four[k]);
					high.max(four[k]);
				}
				corners.add(four);
				quads.add(quad);
				normals.add(local.last().pose().transformDirection(new Vector3f(quad.direction().getUnitVec3f())).normalize());
			}
		}
		if (quads.isEmpty()) {
			return;
		}
		Vector3f centre = new Vector3f(low).add(high).mul(0.5f);
		float size = Math.max(0.001f, Math.max(high.x - low.x, Math.max(high.y - low.y, high.z - low.z)));
		half = (high.y - low.y) / size / 2f;
		for (int i = 0; i < quads.size(); i++) {
			BakedQuad quad = quads.get(i);
			Point[] points = new Point[4];
			for (int k = 0; k < 4; k++) {
				Vector3f at = corners.get(i)[k].sub(centre).div(size);
				long uv = quad.packedUV(k);
				points[k] = new Point(at.x, at.y, at.z, UVPair.unpackU(uv), UVPair.unpackV(uv));
			}
			faces.add(new Face(points, normals.get(i), quad.materialInfo().itemRenderType(),
					RenderTypes.entityTranslucent(quad.materialInfo().sprite().atlasLocation())));
		}
	}

	/** Altura (en la pieza ajustada) a la que va la construcción. */
	float line(float built) {
		return half - 2f * half * built;
	}

	float top() {
		return half;
	}

	/** Dibuja lo construido (de arriba hasta la línea) y el resto como holograma. */
	void submit(PoseStack pose, SubmitNodeCollector collector, int light, float built) {
		float line = line(built);
		if (built > 0f) {
			draw(pose, collector, light, line, true);
		}
		if (built < 1f) {
			draw(pose, collector, 15728880, line, false);
		}
	}

	private void draw(PoseStack pose, SubmitNodeCollector collector, int light, float line, boolean solid) {
		Map<RenderType, List<Face>> groups = new LinkedHashMap<>();
		for (Face face : faces) {
			groups.computeIfAbsent(solid ? face.solid : face.ghost, key -> new ArrayList<>()).add(face);
		}
		int color = solid ? 0xFFFFFFFF : 0x7060B0FF;
		groups.forEach((type, list) -> collector.submitCustomGeometry(pose, type, (at, buffer) -> {
			for (Face face : list) {
				List<Point> kept = clip(face.points, line, solid);
				// De tres a cinco puntas, en cuadriláteros.
				for (int i = 1; i + 1 < kept.size(); i += 2) {
					for (Point p : new Point[] { kept.get(0), kept.get(i), kept.get(i + 1), kept.get(Math.min(i + 2, kept.size() - 1)) }) {
						vertex(buffer, at, p, face.normal, color, light);
					}
				}
			}
		}));
	}

	private static void vertex(VertexConsumer buffer, PoseStack.Pose at, Point p, Vector3f normal, int color, int light) {
		buffer.addVertex(at, p.x, p.y, p.z).setColor(color).setUv(p.u, p.v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(at, normal.x, normal.y, normal.z);
	}

	/** Recorta la cara por la altura dada: se queda la parte de arriba o la de abajo. */
	private static List<Point> clip(Point[] points, float line, boolean above) {
		List<Point> out = new ArrayList<>(5);
		for (int i = 0; i < points.length; i++) {
			Point a = points[i];
			Point b = points[(i + 1) % points.length];
			boolean inA = above ? a.y >= line : a.y <= line;
			boolean inB = above ? b.y >= line : b.y <= line;
			if (inA) {
				out.add(a);
			}
			if (inA != inB && a.y != b.y) {
				out.add(a.towards(b, (line - a.y) / (b.y - a.y)));
			}
		}
		return out.size() < 3 ? List.of() : out;
	}
}
