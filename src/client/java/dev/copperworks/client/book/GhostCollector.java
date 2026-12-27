package dev.copperworks.client.book;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MeshView;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Recoge lo que dibujaría una maqueta y lo dibuja en transparente: así el holograma enseña las mismas piezas que la
 * guía (ejes, engranajes, ruedas y brazos incluidos).
 */
final class GhostCollector implements SubmitNodeCollector {
	private final SubmitNodeCollector real;
	private final int tint;

	/** {@code tint} es el color y la transparencia del holograma (ARGB). */
	GhostCollector(SubmitNodeCollector real, int tint) {
		this.real = real;
		this.tint = tint;
	}

	/** Una cara copiada: la malla de la que sale se vuelve a usar antes de que se dibuje. */
	private record Face(float[] xyz, float[] uv, int[] colours, Vector3f normal) {
	}

	/** Caras sueltas de un modelo, en transparente. */
	void quads(PoseStack pose, List<BakedQuad> quads, int[] tints) {
		Map<Identifier, List<Face>> byAtlas = new LinkedHashMap<>();
		for (BakedQuad quad : quads) {
			Face face = new Face(new float[12], new float[8], new int[4], new Vector3f(quad.direction().getUnitVec3f()));
			int colour = coloured(tints, quad.materialInfo().tintIndex());
			for (int k = 0; k < 4; k++) {
				var p = quad.position(k);
				long uv = quad.packedUV(k);
				face.xyz[k * 3] = p.x();
				face.xyz[k * 3 + 1] = p.y();
				face.xyz[k * 3 + 2] = p.z();
				face.uv[k * 2] = UVPair.unpackU(uv);
				face.uv[k * 2 + 1] = UVPair.unpackV(uv);
				face.colours[k] = colour;
			}
			byAtlas.computeIfAbsent(quad.materialInfo().sprite().atlasLocation(), atlas -> new ArrayList<>()).add(face);
		}
		emit(pose, byAtlas);
	}

	/** Lo mismo con las mallas de Fabric, que es como el juego entrega casi todos los modelos. */
	private void mesh(PoseStack pose, MeshView mesh, int[] tints) {
		if (mesh == null || mesh.size() == 0) {
			return;
		}
		Map<Identifier, List<Face>> byAtlas = new LinkedHashMap<>();
		mesh.forEach(quad -> {
			Face face = new Face(new float[12], new float[8], new int[4], new Vector3f(quad.faceNormal()));
			int colour = coloured(tints, quad.tintIndex());
			for (int k = 0; k < 4; k++) {
				face.xyz[k * 3] = quad.x(k);
				face.xyz[k * 3 + 1] = quad.y(k);
				face.xyz[k * 3 + 2] = quad.z(k);
				face.uv[k * 2] = quad.u(k);
				face.uv[k * 2 + 1] = quad.v(k);
				face.colours[k] = ARGB.multiply(colour, quad.color(k));
			}
			byAtlas.computeIfAbsent(quad.atlas().getTextureLocation(), atlas -> new ArrayList<>()).add(face);
		});
		emit(pose, byAtlas);
	}

	private int coloured(int[] tints, int index) {
		return tints != null && index >= 0 && index < tints.length ? ARGB.multiply(tint, 0xFF000000 | tints[index]) : tint;
	}

	private void emit(PoseStack pose, Map<Identifier, List<Face>> byAtlas) {
		// Con la luz a tope: el holograma se ve igual de claro de noche y con sombra, sin quemarse.
		byAtlas.forEach((atlas, faces) -> real.submitCustomGeometry(pose, RenderTypes.entityTranslucent(atlas), (at, out) -> {
			for (Face face : faces) {
				for (int k = 0; k < 4; k++) {
					out.addVertex(at, face.xyz[k * 3], face.xyz[k * 3 + 1], face.xyz[k * 3 + 2]).setColor(face.colours[k])
							.setUv(face.uv[k * 2], face.uv[k * 2 + 1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0)
							.setNormal(at, face.normal.x, face.normal.y, face.normal.z);
				}
			}
		}));
	}

	static List<BakedQuad> quadsOf(List<BlockStateModelPart> parts) {
		List<BakedQuad> quads = new ArrayList<>();
		for (BlockStateModelPart part : parts) {
			quads.addAll(part.getQuads(null));
			for (Direction side : Direction.values()) {
				quads.addAll(part.getQuads(side));
			}
		}
		return quads;
	}

	@Override
	public void submitBlockModel(PoseStack pose, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay,
			int outline) {
		quads(pose, quadsOf(parts), tints);
	}

	@Override
	public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints,
			List<BakedQuad> quads, net.minecraft.client.renderer.item.ItemStackRenderState.FoilType foil) {
		quads(pose, quads, tints);
	}

	@Override
	public void submitBlockModel(PoseStack pose, Function<ChunkSectionLayer, RenderType> types, boolean translucent,
			List<BlockStateModelPart> parts, Mesh mesh, int[] tints, int light, int overlay, int outline) {
		quads(pose, quadsOf(parts), tints);
		mesh(pose, mesh, tints);
	}

	@Override
	public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints,
			List<BakedQuad> quads, MeshView mesh, net.minecraft.client.renderer.item.ItemStackRenderState.FoilType foil) {
		quads(pose, quads, tints);
		mesh(pose, mesh, tints);
	}

	/** Lo que se dibuja vértice a vértice (el agua) pasa igual, solo que más transparente. */
	@Override
	public void submitCustomGeometry(PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer) {
		real.submitCustomGeometry(pose, type, (at, out) -> renderer.render(at, new Faded(out, ARGB.alpha(tint) / 255f)));
	}

	@Override
	public OrderedSubmitNodeCollector order(int order) {
		return this;
	}

	@Override
	public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int colour,
			TextureAtlasSprite sprite, int outline, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		real.submitModel(model, state, pose, type, light, overlay, colour, sprite, outline, crumbling);
	}

	@Override
	public void submitModelPart(ModelPart part, PoseStack pose, RenderType type, int light, int overlay, TextureAtlasSprite sprite,
			boolean sheeted, boolean foil, int colour, ModelFeatureRenderer.CrumblingOverlay crumbling, int outline) {
		real.submitModelPart(part, pose, type, light, overlay, sprite, sheeted, foil, colour, crumbling, outline);
	}

	// Un holograma no tiene sombra, letrero, fuego ni nada de esto.

	@Override
	public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) {
	}

	@Override
	public void submitNameTag(PoseStack pose, Vec3 offset, int y, Component name, boolean seeThrough, int light, double distance,
			CameraRenderState camera) {
	}

	@Override
	public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow,
			net.minecraft.client.gui.Font.DisplayMode mode, int light, int colour, int background, int outline) {
	}

	@Override
	public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf rotation) {
	}

	@Override
	public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) {
	}

	@Override
	public void submitMovingBlock(PoseStack pose, MovingBlockRenderState state) {
	}

	@Override
	public void submitBreakingBlockModel(PoseStack pose, BlockStateModel model, long seed, int progress) {
	}

	@Override
	public void submitParticleGroup(SubmitNodeCollector.ParticleGroupRenderer particles) {
	}

	/** Los mismos vértices con menos opacidad. */
	private record Faded(VertexConsumer out, float alpha) implements VertexConsumer {
		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			out.addVertex(x, y, z);
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			out.setColor(r, g, b, (int) (a * alpha));
			return this;
		}

		@Override
		public VertexConsumer setColor(int colour) {
			out.setColor(ARGB.color((int) (ARGB.alpha(colour) * alpha), colour & 0xFFFFFF));
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			out.setUv(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			out.setUv1(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			out.setUv2(u, v);
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			out.setNormal(x, y, z);
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			out.setLineWidth(width);
			return this;
		}
	}
}
