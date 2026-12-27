package dev.copperworks.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import org.joml.Quaternionf;

/**
 * Lo que la guía dibuja con los mismos renderizadores que el mundo (brazos, pórtico, cantera, entidades y agua), para
 * que en la maqueta se vea igual que jugando.
 */
public final class GuideRigs {
	/** Algo ya preparado que se dibuja en el espacio de su bloque. */
	@FunctionalInterface
	public interface Painter {
		void paint(PoseStack pose, SubmitNodeCollector collector);
	}

	/** Algo con cristal: la maqueta lo dibuja al final, para que se vea lo que tiene dentro. */
	@FunctionalInterface
	public interface Glass extends Painter {
	}

	/** Luz plena: la maqueta no depende de dónde esté el jugador. */
	public static final int LIGHT = 0xF000F0;

	private GuideRigs() {
	}

	private static BlockModelResolver resolver() {
		return new BlockModelResolver(Minecraft.getInstance().getModelManager());
	}

	static void fill(BlockModelResolver resolver, BlockModelRenderState target, RotorBlock.Part part) {
		resolver.update(target, RotorBlock.of(ModBlocks.ROTOR, part), BlockDisplayContext.create());
	}

	private static void item(net.minecraft.client.renderer.item.ItemStackRenderState target, ItemStack stack, ItemDisplayContext context) {
		Minecraft client = Minecraft.getInstance();
		client.getItemModelResolver().updateForTopItem(target, stack, context, client.level, null, 0);
	}

	/** El brazo de las cintas cogiendo de {@code from} y dejando en {@code to}: {dx, dy, dz, altura de apoyo en píxeles}. */
	public static Painter conveyorArm(float[] from, float[] to, float progress, ItemStack held) {
		SpinningRenderers.ArmState state = new SpinningRenderers.ArmState();
		SpinningRenderers.ArmRenderer.demo(state, resolver(), from, to, progress);
		state.hasItem = !held.isEmpty();
		if (state.hasItem) {
			item(state.item, held, ItemDisplayContext.FIXED);
		}
		state.lightCoords = LIGHT;
		return (pose, collector) -> SpinningRenderers.ArmRenderer.paint(state, pose, collector);
	}

	/** Un brazo de la ensambladora en un instante de la animación {@code name}. */
	public static Painter assemblerArm(Direction facing, boolean welder, String name, float seconds, ItemStack held) {
		AssemblerRenderers.ArmState state = new AssemblerRenderers.ArmState();
		AssemblerRenderers.Arm.demo(state, resolver(), facing, welder, name, seconds);
		state.holding &= !held.isEmpty();
		if (state.holding) {
			item(state.item, held, ItemDisplayContext.FIXED);
		}
		state.lightCoords = LIGHT;
		return (pose, collector) -> AssemblerRenderers.Arm.paint(state, pose, collector);
	}

	/**
	 * El pórtico sobre la cinta del medio. Con {@code piece}, la pieza colgando del imán y hecha hasta {@code built};
	 * {@code towards} son los grados hacia los que mira la cámara.
	 */
	public static Painter gantry(Direction facing, float formed, boolean working, ItemStack piece, float built, float towards) {
		AssemblerRenderers.PanelState state = new AssemblerRenderers.PanelState();
		AssemblerRenderers.Panel.demo(state, resolver(), facing, formed, working);
		state.middleLight = LIGHT;
		state.piece = !piece.isEmpty();
		if (state.piece) {
			item(state.item, piece, ItemDisplayContext.FIXED);
			state.shape.read(state.item);
			state.built = built;
			state.towardsCamera = towards;
		}
		return (pose, collector) -> AssemblerRenderers.Panel.paint(state, pose, collector);
	}

	/** Los brazos de la estación de armadura y, si se dan, las piezas colocadas (casco, pechera, grebas y botas). */
	public static Painter armorStation(Direction facing, String name, float seconds, ItemStack... armor) {
		ArmorStationRenderer.State state = new ArmorStationRenderer.State();
		ArmorStationRenderer.demo(state, resolver(), facing, name, seconds, armor);
		state.lightCoords = LIGHT;
		return (pose, collector) -> ArmorStationRenderer.paint(state, pose, collector);
	}

	/** El tablero de la mesa de planos (en el bloque del medio), {@code since} segundos después de abrirlo. */
	public static Painter blueprintTable(Direction facing, boolean open, float since) {
		BlueprintTableRenderer.State state = new BlueprintTableRenderer.State();
		BlueprintTableRenderer.demo(state, resolver(), facing, open, since);
		state.lightCoords = LIGHT;
		return (pose, collector) -> BlueprintTableRenderer.paint(state, pose, collector);
	}

	/** La cantera trabajando: ver {@code QuarryRenderer.demo}. Se dibuja en el espacio del bloque de la cantera. */
	public static Painter quarry(int x0, int z0, int x1, int z1, float hx, float hy, float hz, float spin, float kick,
			List<ItemStack> shots, float[] done, Direction back, Quaternionf facingCamera) {
		var state = QuarryRenderers.QuarryRenderer.demo(resolver(), Minecraft.getInstance().getItemModelResolver(), x0, z0, x1, z1, hx,
				hy, hz, spin, kick, shots, done, back, Minecraft.getInstance().level);
		return (pose, collector) -> QuarryRenderers.QuarryRenderer.paint(state, pose, collector, facingCamera);
	}

	/** Una entidad tal como se ve en el mundo, en su sitio dentro de la maqueta. */
	public static Painter entity(Entity entity) {
		EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		EntityRenderState state = dispatcher.extractEntity(entity, 1f);
		state.lightCoords = LIGHT;
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.nameTag = null;
		CameraRenderState camera = new CameraRenderState();
		return (pose, collector) -> dispatcher.submit(state, camera, state.x, state.y, state.z, pose, collector);
	}

	/**
	 * Agua como la del juego: la textura animada de Minecraft con el color del agua donde está el jugador. {@code west}
	 * y {@code east} son las alturas en esos dos bordes; corriente, hacia el este. Los lados solo se dibujan donde no
	 * los tapa nada.
	 */
	public static Painter water(float west, float east, boolean flowing, boolean northSide, boolean southSide, boolean westSide,
			boolean eastSide) {
		Minecraft client = Minecraft.getInstance();
		FluidModel fluid = client.getModelManager().getFluidStateModelSet().get(Fluids.WATER.defaultFluidState());
		TextureAtlasSprite still = fluid.stillMaterial().sprite(), flow = fluid.flowingMaterial().sprite();
		int tint = 0xFF000000 | (client.level != null && client.player != null
				? BiomeColors.getAverageWaterColor(client.level, client.player.blockPosition()) : 0x3F76E4);
		TextureAtlasSprite top = flowing ? flow : still;
		return (pose, collector) -> collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(top.atlasLocation()), (at, out) -> {
			if (flowing) {
				// Como el juego con la corriente hacia +X: media textura, girada un cuarto de vuelta.
				vertex(out, at, 0, west, 0, top.getU(0.75f), top.getV(0.25f), tint, 0, 1, 0);
				vertex(out, at, 0, west, 1, top.getU(0.25f), top.getV(0.25f), tint, 0, 1, 0);
				vertex(out, at, 1, east, 1, top.getU(0.25f), top.getV(0.75f), tint, 0, 1, 0);
				vertex(out, at, 1, east, 0, top.getU(0.75f), top.getV(0.75f), tint, 0, 1, 0);
			} else {
				vertex(out, at, 0, west, 0, top.getU(0f), top.getV(0f), tint, 0, 1, 0);
				vertex(out, at, 0, west, 1, top.getU(0f), top.getV(1f), tint, 0, 1, 0);
				vertex(out, at, 1, east, 1, top.getU(1f), top.getV(1f), tint, 0, 1, 0);
				vertex(out, at, 1, east, 0, top.getU(1f), top.getV(0f), tint, 0, 1, 0);
			}
			if (southSide) {
				side(out, at, flow, tint, 0, 1, west, 1, 1, east, 0, 0, 1);
			}
			if (northSide) {
				side(out, at, flow, tint, 1, 0, east, 0, 0, west, 0, 0, -1);
			}
			if (westSide) {
				side(out, at, flow, tint, 0, 0, west, 0, 1, west, -1, 0, 0);
			}
			if (eastSide) {
				side(out, at, flow, tint, 1, 1, east, 1, 0, east, 1, 0, 0);
			}
		});
	}

	/** Un costado, de izquierda a derecha visto desde fuera. */
	private static void side(VertexConsumer out, PoseStack.Pose at, TextureAtlasSprite sprite, int tint, float ax, float az, float ah,
			float bx, float bz, float bh, float nx, float ny, float nz) {
		vertex(out, at, ax, ah, az, sprite.getU(0f), sprite.getV((1f - ah) * 0.5f), tint, nx, ny, nz);
		vertex(out, at, ax, 0f, az, sprite.getU(0f), sprite.getV(0.5f), tint, nx, ny, nz);
		vertex(out, at, bx, 0f, bz, sprite.getU(0.5f), sprite.getV(0.5f), tint, nx, ny, nz);
		vertex(out, at, bx, bh, bz, sprite.getU(0.5f), sprite.getV((1f - bh) * 0.5f), tint, nx, ny, nz);
	}

	private static void vertex(VertexConsumer out, PoseStack.Pose at, float x, float y, float z, float u, float v, int color, float nx,
			float ny, float nz) {
		out.addVertex(at, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT)
				.setNormal(at, nx, ny, nz);
	}
}
