package dev.copperworks.client.paint;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import dev.copperworks.block.RotorBlock;
import dev.copperworks.paint.Paint;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

/** Las piezas móviles que dibujan los bloques aparte: se pintan igual que el resto, también lo que gira. */
public final class PaintedParts {
	/** Agujas, luces y chorros de agua: no son carcasa y conservan su color. */
	private static final Pattern KEEPS = Pattern.compile("needle|stream|glow|clock");

	private PaintedParts() {
	}

	/** Prepara una pieza para dibujarla, con la pintura que tenga el bloque de esa posición. */
	public static void fill(BlockModelResolver resolver, BlockPos pos, BlockModelRenderState target, RotorBlock.Part part) {
		fill(resolver, PaintClient.color(pos), target, part);
	}

	/** Lo mismo cuando el color no viene de un bloque: las piezas que lleva una entidad. */
	public static void fill(BlockModelResolver resolver, DyeColor color, BlockModelRenderState target, RotorBlock.Part part) {
		BlockState state = RotorBlock.of(ModBlocks.ROTOR, part);
		if (color == null || KEEPS.matcher(part.getSerializedName()).find()) {
			resolver.update(target, state, BlockDisplayContext.create());
			return;
		}
		target.clear();
		List<BlockStateModelPart> models = new ArrayList<>();
		Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(42), models);
		List<BlockStateModelPart> parts = target.setupModel(new Matrix4f(), false);
		models.forEach(model -> parts.add(new Painted(model)));
		target.tintLayers().add(0xFF000000 | Paint.rgb(color));
	}

	private record Painted(BlockStateModelPart model) implements BlockStateModelPart {
		@Override
		public List<BakedQuad> getQuads(Direction side) {
			List<BakedQuad> quads = model.getQuads(side);
			List<BakedQuad> all = new ArrayList<>(quads);
			for (BakedQuad quad : quads) {
				BakedQuad.MaterialInfo info = quad.materialInfo();
				TextureAtlasSprite sprite = info.sprite();
				TextureAtlasSprite mask = PaintSprites.mask(sprite);
				if (mask == null) {
					continue;
				}
				all.add(new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
						move(quad.packedUV0(), sprite, mask), move(quad.packedUV1(), sprite, mask),
						move(quad.packedUV2(), sprite, mask), move(quad.packedUV3(), sprite, mask), quad.direction(),
						new BakedQuad.MaterialInfo(mask, ChunkSectionLayer.CUTOUT, info.itemRenderType(), 0, info.shade(), info.lightEmission())));
			}
			return all;
		}

		private static long move(long uv, TextureAtlasSprite from, TextureAtlasSprite to) {
			return UVPair.pack(PaintSprites.u(UVPair.unpackU(uv), from, to), PaintSprites.v(UVPair.unpackV(uv), from, to));
		}

		@Override
		public boolean useAmbientOcclusion() {
			return model.useAmbientOcclusion();
		}

		@Override
		public Material.Baked particleMaterial() {
			return model.particleMaterial();
		}

		@Override
		public int materialFlags() {
			return model.materialFlags();
		}
	}
}
