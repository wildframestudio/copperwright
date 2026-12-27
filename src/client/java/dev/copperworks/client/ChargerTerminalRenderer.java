package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.copperworks.CopperWorks;
import net.minecraft.resources.Identifier;
import dev.copperworks.block.ChargerBlock;
import dev.copperworks.block.ChargerBlockEntity;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** El radar de la estación (gira si hay corriente) y la batería del robot en la pantalla de la terminal. */
public class ChargerTerminalRenderer implements BlockEntityRenderer<ChargerBlockEntity, ChargerTerminalRenderer.State> {
	private static final int FULL_BRIGHT = 0xF000F0;
	/** Unidades de dibujo: la pantalla mide 9 x 6,8 píxeles de modelo y aquí son 48 x 36. */
	private static final float UNIT = 9f / 48f / 16f;

	private static final Identifier ARROW = CopperWorks.id("textures/misc/range_arrow.png");

	private final Font font;
	private final BlockModelResolver resolver;

	public ChargerTerminalRenderer(BlockEntityRendererProvider.Context context) {
		this.font = context.font();
		this.resolver = context.blockModelResolver();
	}

	public static class State extends BlockEntityRenderState {
		boolean lit;
		int battery = -1;
		int capacity = CleanerRobot.MAX_BATTERY;
		float yaw;
		final BlockModelRenderState radar = new BlockModelRenderState();
		/** Grados de giro y de cabeceo del radar. */
		float spin;
		float sweep;
		/** Flecha que marca la estación mientras se ve su rango. */
		boolean showArrow;
		float arrowTime;
	}

	/** El robot de esa estación, visto desde el cliente. */
	static CleanerRobot robotOf(Level level, BlockPos hangar) {
		CleanerRobot found = null;
		for (CleanerRobot robot : level.getEntitiesOfClass(CleanerRobot.class, new AABB(hangar).inflate(CleanerRobot.MAX_RADIUS + 4))) {
			// El que está acoplado; si no hay ninguno, cualquiera de esta base.
			if (robot.syncedStation().equals(hangar) && (found == null || robot.getDock() != 0)) {
				found = robot;
			}
		}
		return found;
	}

	private static void arrowCorner(PoseStack.Pose matrix, VertexConsumer buffer, float x, float y, float u, float v) {
		buffer.addVertex(matrix, x, y, 0f).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(FULL_BRIGHT).setNormal(matrix, 0f, 1f, 0f);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ChargerBlockEntity station, State state, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(station, state, crumbling);
		state.showArrow = station.getLevel() != null && Highlights.isShown(station.getBlockPos());
		if (state.showArrow) {
			state.arrowTime = (station.getLevel().getGameTime() % 240L) + partialTick;
		}
		state.battery = -1;
		state.lit = station.getBlockState().getBlock() instanceof ChargerBlock && station.getBlockState().getValue(ChargerBlock.POWER) > 0;
		dev.copperworks.client.paint.PaintedParts.fill(resolver, station.getBlockPos(), state.radar, state.lit ? RotorBlock.Part.RADAR_ON : RotorBlock.Part.RADAR);
		// El mismo giro que el blockstate aplica al modelo (norte = sin girar).
		Direction facing = station.getBlockState().getValue(ChargerBlock.FACING);
		state.yaw = switch (facing) {
			case EAST -> 90f;
			case SOUTH -> 180f;
			case WEST -> 270f;
			default -> 0f;
		};
		state.spin = 0f;
		state.sweep = 0f;
		if (!state.lit || station.getLevel() == null) {
			return;
		}
		// Una vuelta cada 8 segundos (160 ticks), con un cabeceo suave de 6 grados.
		float time = (station.getLevel().getGameTime() % 160L) + partialTick;
		state.spin = time * 2.25f;
		state.sweep = 6f * (float) Math.sin(time / 160f * Math.PI * 2);
		CleanerRobot robot = robotOf(station.getLevel(), station.getBlockPos());
		if (robot != null) {
			state.battery = robot.getBattery();
			state.capacity = Math.max(1, robot.syncedCapacity());
		}
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.showArrow) {
			// Sobre el centro del tejado (1,5 píxeles descentrado respecto a su bloque), siempre de cara a la cámara.
			// Sube y baja 1 píxel; la punta queda unos 0,3 bloques por encima de la baliza.
			pose.pushPose();
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(-state.yaw));
			pose.translate(1.5f / 16f, 1.6f + (float) Math.sin(state.arrowTime / 30f * Math.PI * 2) / 16f, 0f);
			pose.mulPose(Axis.YP.rotationDegrees(state.yaw));
			pose.mulPose(camera.orientation);
			collector.submitCustomGeometry(pose, RenderTypes.entityCutout(ARROW), (matrix, buffer) -> {
				arrowCorner(matrix, buffer, -0.1f, 0.4f, 0f, 0f);
				arrowCorner(matrix, buffer, -0.1f, 0f, 0f, 1f);
				arrowCorner(matrix, buffer, 0.1f, 0f, 1f, 1f);
				arrowCorner(matrix, buffer, 0.1f, 0.4f, 1f, 0f);
			});
			pose.popPose();
		}
		pose.pushPose();
		pose.translate(0.5f, 0f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(-state.yaw));
		pose.translate(-0.5f, 0f, -0.5f);

		// El plato del radar gira sobre su mástil.
		pose.pushPose();
		pose.translate(27.6f / 16f, 16.8f / 16f, 12.4f / 16f);
		pose.mulPose(Axis.YP.rotationDegrees(-state.spin));
		pose.mulPose(Axis.XP.rotationDegrees(state.sweep));
		pose.translate(-27.6f / 16f, -16.8f / 16f, -12.4f / 16f);
		state.radar.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();

		if (!state.lit) {
			pose.popPose();
			return;
		}
		// La pantalla está tumbada sobre el pupitre, con su misma inclinación.
		pose.translate(25.5f / 16f, 8.6f / 16f, 6.5f / 16f);
		pose.mulPose(Axis.XP.rotationDegrees(-22.5f));
		pose.translate(-25.5f / 16f, -8.6f / 16f, -6.5f / 16f);
		// Esquina de arriba a la izquierda según se mira desde delante, un pelo por encima del cristal.
		pose.translate(30f / 16f, 10.65f / 16f, 9.3f / 16f);
		pose.mulPose(Axis.XP.rotationDegrees(90f));
		pose.mulPose(Axis.YP.rotationDegrees(180f));
		pose.scale(UNIT, -UNIT, UNIT);

		int battery = state.battery;
		int max = state.capacity;
		int color = battery * 4 <= max ? 0xFFF04A26 : battery * 2 <= max ? 0xFFFFC23C : 0xFF6BFF8A;
		int bars = battery <= 0 ? 0 : Math.min(10, (battery * 10 + max - 1) / max);
		collector.submitCustomGeometry(pose, RenderTypes.textBackground(), (matrix, buffer) -> {
			for (int i = 0; i < 10; i++) {
				float x = 4.5f + i * 4f;
				int c = i < bars ? color : 0xFF1C3A2A;
				buffer.addVertex(matrix, x, 6f, 0f).setColor(c).setLight(FULL_BRIGHT);
				buffer.addVertex(matrix, x, 19f, 0f).setColor(c).setLight(FULL_BRIGHT);
				buffer.addVertex(matrix, x + 3f, 19f, 0f).setColor(c).setLight(FULL_BRIGHT);
				buffer.addVertex(matrix, x + 3f, 6f, 0f).setColor(c).setLight(FULL_BRIGHT);
			}
		});
		Component text = Component.literal(battery < 0 ? "--" : battery + "/" + max);
		collector.submitText(pose, 24f - font.width(text) / 2f, 23f, text.getVisualOrderText(), false,
				Font.DisplayMode.NORMAL, FULL_BRIGHT, 0xFF7DFFA0, 0, 0);
		pose.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}
}
