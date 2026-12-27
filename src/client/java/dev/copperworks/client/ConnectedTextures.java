package dev.copperworks.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import dev.copperworks.CopperWorks;
import dev.copperworks.deco.DecoBlocks;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Textura conectada: los bloques iguales pegados comparten marco, que solo se dibuja en el contorno del conjunto.
 * Para cada cara se mira qué vecinos hay (arriba, derecha, abajo, izquierda y las esquinas) y se cambia la textura
 * por la variante que toca, sin mover nada de la geometría.
 */
public final class ConnectedTextures {
	private static final int UP = 1, RIGHT = 2, DOWN = 4, LEFT = 8;

	private ConnectedTextures() {
	}

	/** Qué bloques se unen entre sí y con qué textura. */
	private record Group(String texture, List<String> blocks) {
	}

	private static final List<Group> GROUPS = List.of(
			new Group("plated_concrete", List.of("plated_concrete", "plated_concrete_slab", "plated_concrete_stairs", "plated_concrete_wall")));

	/** Clave de variante: los cuatro lados unidos, más (desde el bit 4) las esquinas interiores que faltan. */
	private static int key(int sides, int corners) {
		return sides | corners << 4;
	}

	public static void register() {
		ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register((model, context) -> {
			Block block = context.state().getBlock();
			for (Group group : GROUPS) {
				if (group.blocks().stream().noneMatch(name -> DecoBlocks.block(name) == block)) {
					continue;
				}
				var materials = context.baker().materials();
				TextureAtlasSprite base = materials.get(new Material(CopperWorks.id("block/deco/" + group.texture())), () -> "ctm").sprite();
				Map<Integer, TextureAtlasSprite> variants = new HashMap<>();
				for (int sides = 0; sides < 16; sides++) {
					// Solo hay esquina interior donde los dos lados que la forman están unidos.
					int possible = 0;
					for (int corner = 0; corner < 4; corner++) {
						int both = 1 << corner | 1 << (corner + 1) % 4;
						if ((sides & both) == both) {
							possible |= 1 << corner;
						}
					}
					for (int corners = 0; corners < 16; corners++) {
						if ((corners & ~possible) != 0) {
							continue;
						}
						String name = "block/deco/ctm/" + group.texture() + "_" + sides + (corners == 0 ? "" : "_" + corners);
						variants.put(key(sides, corners), materials.get(new Material(CopperWorks.id(name)), () -> "ctm").sprite());
					}
				}
				return new Connected(model, group, base, variants);
			}
			return model;
		}));
	}

	private record Connected(BlockStateModel model, Group group, TextureAtlasSprite base,
			Map<Integer, TextureAtlasSprite> variants) implements BlockStateModel {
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
			emitter.pushTransform(quad -> {
				retexture(quad, level, pos);
				return true;
			});
			model.emitQuads(emitter, level, pos, state, random, cullTest);
			emitter.popTransform();
		}

		@Override
		public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
			// Depende de los vecinos: no se puede reutilizar.
			return null;
		}

		private boolean joins(BlockAndTintGetter level, BlockPos pos) {
			Block block = level.getBlockState(pos).getBlock();
			for (String name : group.blocks()) {
				if (DecoBlocks.block(name) == block) {
					return true;
				}
			}
			return false;
		}

		private void retexture(MutableQuadView quad, BlockAndTintGetter level, BlockPos pos) {
			float du = base.getU1() - base.getU0(), dv = base.getV1() - base.getV0();
			for (int i = 0; i < 4; i++) {
				if (quad.u(i) < base.getU0() - du * 0.01f || quad.u(i) > base.getU1() + du * 0.01f
						|| quad.v(i) < base.getV0() - dv * 0.01f || quad.v(i) > base.getV1() + dv * 0.01f) {
					return;
				}
			}
			// Hacia dónde crece la textura en el mundo (así da igual que la cara esté girada o en espejo).
			Direction right = axis(quad, true);
			Direction down = axis(quad, false);
			if (right == null || down == null) {
				return;
			}
			Direction[] around = { down.getOpposite(), right, down, right.getOpposite() };
			int sides = 0;
			for (int i = 0; i < 4; i++) {
				if (joins(level, pos.relative(around[i]))) {
					sides |= 1 << i;
				}
			}
			int corners = 0;
			for (int i = 0; i < 4; i++) {
				int both = 1 << i | 1 << (i + 1) % 4;
				if ((sides & both) == both && !joins(level, pos.relative(around[i]).relative(around[(i + 1) % 4]))) {
					corners |= 1 << i;
				}
			}
			TextureAtlasSprite sprite = variants.get(key(sides, corners));
			for (int i = 0; i < 4; i++) {
				float u = (quad.u(i) - base.getU0()) / du, v = (quad.v(i) - base.getV0()) / dv;
				quad.uv(i, sprite.getU0() + u * (sprite.getU1() - sprite.getU0()), sprite.getV0() + v * (sprite.getV1() - sprite.getV0()));
			}
		}

		/** La dirección en la que crece la U (o la V) del cuadro. */
		private static Direction axis(MutableQuadView quad, boolean u) {
			for (int i : new int[] { 1, 3 }) {
				float along = u ? quad.u(i) - quad.u(0) : quad.v(i) - quad.v(0);
				float across = u ? quad.v(i) - quad.v(0) : quad.u(i) - quad.u(0);
				if (Math.abs(along) > Math.abs(across)) {
					float sign = Math.signum(along);
					return Direction.getApproximateNearest(sign * (quad.x(i) - quad.x(0)), sign * (quad.y(i) - quad.y(0)),
							sign * (quad.z(i) - quad.z(0)));
				}
			}
			return null;
		}
	}
}
