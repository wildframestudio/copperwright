package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.block.TrackSignalBlock;
import dev.copperworks.block.TrackSignalBlockEntity;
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
import net.minecraft.world.phys.Vec3;

/** El brazo de la señal de vía: horizontal manda parar; levantado, paso libre. */
public class TrackSignalRenderer implements BlockEntityRenderer<TrackSignalBlockEntity, TrackSignalRenderer.State> {
	/** El eje del brazo, en píxeles del modelo (que sale hacia el este, hacia la vía), y lo que sube. */
	private static final float PIVOT_X = 8f / 16;
	private static final float PIVOT_Y = 26f / 16;
	private static final float RAISE = 45f;

	public static class State extends BlockEntityRenderState {
		final BlockModelRenderState arm = new BlockModelRenderState();
		float yaw;
		float raised;
	}

	private final BlockModelResolver resolver;

	public TrackSignalRenderer(BlockEntityRendererProvider.Context context) {
		this.resolver = context.blockModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TrackSignalBlockEntity signal, State state, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(signal, state, crumbling);
		resolver.update(state.arm, RotorBlock.of(ModBlocks.ROTOR, RotorBlock.Part.SIGNAL_ARM), BlockDisplayContext.create());
		state.yaw = signal.getBlockState().getValue(TrackSignalBlock.FACING).toYRot();
		state.raised = signal.raised(partialTick);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5f, 0f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(-90f - state.yaw));
		pose.translate(-0.5f, 0f, -0.5f);
		pose.translate(PIVOT_X, PIVOT_Y, 0f);
		pose.mulPose(Axis.ZP.rotationDegrees(RAISE * state.raised));
		pose.translate(-PIVOT_X, -PIVOT_Y, 0f);
		state.arm.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}
}
