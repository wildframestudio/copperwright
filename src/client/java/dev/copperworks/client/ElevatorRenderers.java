package dev.copperworks.client;

import dev.copperworks.kinetic.Kinetics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.CopperWorks;
import dev.copperworks.block.ElevatorMotorBlock;
import dev.copperworks.block.ElevatorMotorBlockEntity;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.client.paint.PaintedParts;
import dev.copperworks.entity.ElevatorPanel;
import dev.copperworks.entity.ElevatorPlatform;
import dev.copperworks.paint.Paint;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** El tambor y la polea del motor del ascensor, y la plataforma con su panel y su cadena. */
public final class ElevatorRenderers {
	/** Grados por bloque que recorre la plataforma, según el radio de cada rueda. */
	private static final float DRUM_DEGREES = 305.6f;
	private static final float SHEAVE_DEGREES = 366.7f;
	private static final float PINION_DEGREES = 366.7f;
	/** Centro de la polea dentro del bloque del motor, con el motor mirando al norte. */
	private static final float SHEAVE_Y = 5 / 16f;
	private static final float SHEAVE_Z = -1 / 16f;
	/** Enganche de la cadena en el carro, respecto al centro de la base de la plataforma. */
	private static final float CHAIN_BOTTOM = 22 / 16f;
	private static final float CHAIN_OFFSET = 23 / 16f;
	private static final Identifier PAINT_MASK = CopperWorks.id("textures/entity/paint/elevator_platform.png");

	private ElevatorRenderers() {
	}

	/** Gira un modelo hecho mirando al norte para que mire hacia {@code facing}, alrededor del eje vertical. */
	private static void turn(PoseStack pose, Direction facing) {
		pose.mulPose(Axis.YP.rotationDegrees(180f - facing.toYRot()));
	}

	public static class MotorState extends BlockEntityRenderState {
		final BlockModelRenderState drum = new BlockModelRenderState();
		final BlockModelRenderState sheave = new BlockModelRenderState();
		float drumAngle;
		float sheaveAngle;
		Direction facing = Direction.NORTH;
	}

	public static class Motor implements BlockEntityRenderer<ElevatorMotorBlockEntity, MotorState> {
		private final BlockModelResolver resolver;

		public Motor(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public MotorState createRenderState() {
			return new MotorState();
		}

		@Override
		public void extractRenderState(ElevatorMotorBlockEntity motor, MotorState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(motor, state, crumbling);
			var block = motor.getBlockState();
			int stage = block.getValue(Oxidation.STAGE);
			PaintedParts.fill(resolver, motor.getBlockPos(), state.drum, RotorBlock.oxidized(RotorBlock.Part.ELEVATOR_DRUM, stage));
			PaintedParts.fill(resolver, motor.getBlockPos(), state.sheave, RotorBlock.oxidized(RotorBlock.Part.ELEVATOR_SHEAVE, stage));
			state.facing = block.getValue(ElevatorMotorBlock.FACING);
			// El recorrido se acumula para que las ruedas se queden donde pararon, en vez de saltar a cero.
			double now = motor.getLevel().getGameTime() + (double) partialTick;
			int move = block.getValue(ElevatorMotorBlock.MOVE);
			if (move != 0) {
				double elapsed = Math.clamp(now - motor.travelTime, 0, 5);
				float speed = dev.copperworks.block.ElevatorMotorBlockEntity.SPEED * Kinetics.pace(motor);
				motor.travel += (move == 1 ? 1 : -1) * elapsed * speed;
			}
			motor.travelTime = now;
			state.drumAngle = (float) ((-motor.travel * DRUM_DEGREES) % 360);
			state.sheaveAngle = (float) ((-motor.travel * SHEAVE_DEGREES) % 360);
		}

		@Override
		public void submit(MotorState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			turn(pose, state.facing);
			pose.translate(-0.5f, -0.5f, -0.5f);
			spin(pose, collector, state, state.drum, 0.5f, 0.5f, state.drumAngle);
			spin(pose, collector, state, state.sheave, SHEAVE_Y, SHEAVE_Z, state.sheaveAngle);
			pose.popPose();
		}

		/** Dibuja una pieza girando sobre un eje X que pasa por (·, y, z). */
		private static void spin(PoseStack pose, SubmitNodeCollector collector, MotorState state, BlockModelRenderState part, float y, float z, float angle) {
			pose.pushPose();
			pose.translate(0f, y, z);
			pose.mulPose(Axis.XP.rotationDegrees(angle));
			pose.translate(0f, -y, -z);
			part.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	public static class PlatformState extends EntityRenderState {
		final BlockModelRenderState panel = new BlockModelRenderState();
		final BlockModelRenderState chain = new BlockModelRenderState();
		Direction facing = Direction.NORTH;
		int oxidation;
		/** Color de la pintura, o null. */
		DyeColor paint;
		float chainLength;
		/** Giro del piñón en radianes, ya en los ejes del modelo de entidad. */
		float gearAngle;
	}

	public static class Platform extends EntityRenderer<ElevatorPlatform, PlatformState> {
		private final BlockModelResolver resolver;
		private final ElevatorPlatformModel model;

		public Platform(EntityRendererProvider.Context context) {
			super(context);
			this.resolver = context.getBlockModelResolver();
			this.model = new ElevatorPlatformModel(context.bakeLayer(ElevatorPlatformModel.LAYER));
		}

		@Override
		public PlatformState createRenderState() {
			return new PlatformState();
		}

		@Override
		public void extractRenderState(ElevatorPlatform platform, PlatformState state, float partialTick) {
			super.extractRenderState(platform, state, partialTick);
			state.paint = platform.paint();
			PaintedParts.fill(resolver, state.paint, state.panel, switch (platform.move()) {
				case 1 -> RotorBlock.Part.ELEVATOR_PANEL_UP;
				case 2 -> RotorBlock.Part.ELEVATOR_PANEL_DOWN;
				default -> RotorBlock.Part.ELEVATOR_PANEL;
			});
			PaintedParts.fill(resolver, state.paint, state.chain, RotorBlock.Part.ELEVATOR_CHAIN);
			state.facing = platform.facing();
			state.oxidation = platform.oxidation();
			// La cadena llega hasta el centro de la polea.
			state.chainLength = (float) Math.max(0, platform.motorY() + SHEAVE_Y - (state.y + CHAIN_BOTTOM));
			// El modelo de entidad va girado media vuelta sobre Z, así que el giro sobre X cambia de signo.
			state.gearAngle = (float) -Math.toRadians((state.y * PINION_DEGREES) % 360);
		}

		@Override
		protected AABB getBoundingBoxForCulling(ElevatorPlatform platform) {
			AABB box = super.getBoundingBoxForCulling(platform);
			return new AABB(box.minX - 0.3, box.minY - 0.1, box.minZ - 0.3, box.maxX + 0.3, Math.max(box.maxY + 1.5, platform.motorY() + 1), box.maxZ + 0.3);
		}

		@Override
		public void submit(PlatformState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			turn(pose, state.facing);

			// Modelo de entidad: el suelo está en y = 24 y va boca abajo.
			pose.pushPose();
			pose.scale(-1f, -1f, 1f);
			pose.translate(0f, -1.5f, 0f);
			Identifier texture = CopperWorks.id("textures/entity/elevator_platform" + (state.oxidation == 0 ? "" : "_ox" + state.oxidation) + ".png");
			collector.submitModel(model, state, pose, RenderTypes.entityCutout(texture), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
			if (state.paint != null) {
				// Otra pasada con solo el cobre, teñida.
				collector.order(1).submitModel(model, state, pose, RenderTypes.entityCutout(PAINT_MASK), state.lightCoords, OverlayTexture.NO_OVERLAY,
						0xFF000000 | Paint.rgb(state.paint), null, state.outlineColor, null);
			}
			pose.popPose();

			// El panel está dibujado con los pies del poste en el centro de su bloque, sobre la cubierta.
			pose.pushPose();
			pose.translate((float) ElevatorPanel.OFFSET.x - 0.5f, ElevatorPlatform.THICKNESS, (float) ElevatorPanel.OFFSET.z - 0.5f);
			state.panel.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();

			// Eslabones de un bloque; el de arriba se acorta para acabar justo en la polea.
			for (float done = 0; done < state.chainLength - 0.001f; done += 1f) {
				pose.pushPose();
				pose.translate(-0.5f, CHAIN_BOTTOM + done, CHAIN_OFFSET - 0.5f);
				pose.scale(1f, Math.min(1f, state.chainLength - done), 1f);
				state.chain.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
			pose.popPose();
			super.submit(state, pose, collector, camera);
		}
	}
}
