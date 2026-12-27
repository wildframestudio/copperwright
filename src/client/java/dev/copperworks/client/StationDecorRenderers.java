package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.block.station.StationClockBlock;
import dev.copperworks.block.station.StationClockBlockEntity;
import dev.copperworks.block.station.StationDecorBlock;
import dev.copperworks.block.station.StationPlanterBlockEntity;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.Vec3;

/** Las agujas del reloj de la estación y la flor de la jardinera. */
public final class StationDecorRenderers {
	/** El centro de las esferas, sobre el suelo del bloque. */
	private static final float CLOCK_HEIGHT = 4f / 16;
	/** Lo que asoma cada aguja del centro del bloque. */
	private static final float CLOCK_FACE = 2.1f / 16;
	/** La altura de la tierra de la jardinera. */
	private static final float SOIL = 5.5F / 16;

	private StationDecorRenderers() {
	}

	public static class ClockState extends BlockEntityRenderState {
		final BlockModelRenderState hour = new BlockModelRenderState();
		final BlockModelRenderState minute = new BlockModelRenderState();
		float yaw;
		float hourAngle;
		float minuteAngle;
	}

	public static class Clock implements BlockEntityRenderer<StationClockBlockEntity, ClockState> {
		private final BlockModelResolver resolver;

		public Clock(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public ClockState createRenderState() {
			return new ClockState();
		}

		@Override
		public void extractRenderState(StationClockBlockEntity clock, ClockState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(clock, state, crumbling);
			resolver.update(state.hour, RotorBlock.of(ModBlocks.ROTOR, RotorBlock.Part.CLOCK_HOUR), BlockDisplayContext.create());
			resolver.update(state.minute, RotorBlock.of(ModBlocks.ROTOR, RotorBlock.Part.CLOCK_MINUTE), BlockDisplayContext.create());
			state.yaw = clock.getBlockState().getValue(StationDecorBlock.FACING).toYRot();
			int[] time = StationClockBlock.time(clock.getLevel());
			state.hourAngle = (time[0] % 12 + time[1] / 60f) * 30f;
			state.minuteAngle = time[1] * 6f;
		}

		@Override
		public void submit(ClockState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			for (int side = 0; side < 2; side++) {
				pose.pushPose();
				pose.translate(0.5f, CLOCK_HEIGHT, 0.5f);
				// El frente del modelo mira a -z, como con el norte.
				pose.mulPose(Axis.YP.rotationDegrees(180f - state.yaw + side * 180));
				pose.translate(0f, 0f, -CLOCK_FACE);
				hand(pose, collector, state, state.hour, state.hourAngle, 0f);
				hand(pose, collector, state, state.minute, state.minuteAngle, -0.002f);
				pose.popPose();
			}
		}

		/** Gira como en un reloj visto de frente: desde -z, las agujas van en este sentido. */
		private static void hand(PoseStack pose, SubmitNodeCollector collector, ClockState state, BlockModelRenderState part, float angle,
				float depth) {
			pose.pushPose();
			pose.translate(0f, 0f, depth);
			pose.mulPose(Axis.ZP.rotationDegrees(angle));
			pose.translate(-0.5f, -0.5f, -0.5f);
			part.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	public static class PlanterState extends BlockEntityRenderState {
		final BlockModelRenderState flower = new BlockModelRenderState();
		boolean planted;
	}

	public static class Planter implements BlockEntityRenderer<StationPlanterBlockEntity, PlanterState> {
		private final BlockModelResolver resolver;

		public Planter(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public PlanterState createRenderState() {
			return new PlanterState();
		}

		@Override
		public void extractRenderState(StationPlanterBlockEntity planter, PlanterState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(planter, state, crumbling);
			state.planted = planter.flower().getItem() instanceof BlockItem;
			if (planter.flower().getItem() instanceof BlockItem item) {
				resolver.update(state.flower, item.getBlock().defaultBlockState(), BlockDisplayContext.create());
			}
		}

		@Override
		public void submit(PlanterState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			if (!state.planted) {
				return;
			}
			pose.pushPose();
			pose.translate(0.5f, SOIL, 0.5f);
			pose.scale(0.8f, 0.8f, 0.8f);
			pose.translate(-0.5f, 0f, -0.5f);
			state.flower.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}
}
