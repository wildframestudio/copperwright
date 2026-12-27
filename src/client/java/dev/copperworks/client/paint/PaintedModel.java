package dev.copperworks.client.paint;

import java.util.List;
import java.util.function.Predicate;

import dev.copperworks.paint.Paint;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * El modelo de una máquina. Si está pintada se dibuja dos veces: tal cual y, encima, solo el cobre con la máscara
 * en gris teñida del color (como el borde de hierba del césped de Minecraft).
 */
record PaintedModel(BlockStateModel model) implements BlockStateModel {
	@Override
	public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
		model.collectParts(random, parts);
	}

	@Override
	public Material.Baked particleMaterial() {
		return model.particleMaterial();
	}

	@Override
	public int materialFlags() {
		return model.materialFlags();
	}

	@Override
	public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
			Predicate<Direction> cullTest) {
		DyeColor color = PaintClient.color(pos);
		if (color == null) {
			model.emitQuads(emitter, level, pos, state, random, cullTest);
			return;
		}
		// Los dos pasos van en la misma capa para que la pintura quede siempre encima.
		emitter.pushTransform(quad -> {
			if (quad.chunkLayer() == ChunkSectionLayer.SOLID) {
				quad.chunkLayer(ChunkSectionLayer.CUTOUT);
			}
			return true;
		});
		model.emitQuads(emitter, level, pos, state, random, cullTest);
		emitter.popTransform();
		SpriteFinder finder = PaintSprites.finder();
		int argb = 0xFF000000 | Paint.rgb(color);
		emitter.pushTransform(quad -> {
			TextureAtlasSprite sprite = finder.find(quad);
			TextureAtlasSprite mask = PaintSprites.mask(sprite);
			if (mask == null) {
				return false;
			}
			for (int i = 0; i < 4; i++) {
				quad.uv(i, PaintSprites.u(quad.u(i), sprite, mask), PaintSprites.v(quad.v(i), sprite, mask));
				quad.color(i, argb);
			}
			quad.chunkLayer(ChunkSectionLayer.CUTOUT);
			return true;
		});
		model.emitQuads(emitter, level, pos, state, random, cullTest);
		emitter.popTransform();
	}

	@Override
	public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
		// El color depende de la posición: la geometría no se puede reutilizar.
		return null;
	}
}
