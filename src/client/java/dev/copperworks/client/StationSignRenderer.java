package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.station.StationDecorBlock;
import dev.copperworks.block.station.StationSignBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** El nombre de la estación en su cartel, por las dos caras. */
public class StationSignRenderer implements BlockEntityRenderer<StationSignBlockEntity, StationSignRenderer.State> {
	/** Lo que asoma el cartel del centro de su celda, en bloques. */
	private static final float FACE = 1.1f / 16;
	private final Font font;

	public StationSignRenderer(BlockEntityRendererProvider.Context context) {
		this.font = context.font();
	}

	public static class State extends BlockEntityRenderState {
		String name = "";
		float yaw;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(StationSignBlockEntity station, State state, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(station, state, crumbling);
		state.name = station.shownName();
		state.yaw = station.getBlockState().hasProperty(StationDecorBlock.FACING)
				? station.getBlockState().getValue(StationDecorBlock.FACING).toYRot()
				: 0;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.name.isEmpty()) {
			return;
		}
		Component text = Component.literal(state.name);
		int width = font.width(text);
		// Cabe en un bloque de ancho y medio de alto; los nombres largos se encogen.
		float scale = Math.min(1f / 90f, 0.9f / Math.max(1, width));
		for (int side = 0; side < 2; side++) {
			pose.pushPose();
			// El panel cuelga con su centro en la base del bloque.
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(-state.yaw + side * 180));
			pose.translate(0f, 0f, FACE);
			pose.scale(scale, -scale, scale);
			collector.submitText(pose, -width / 2f, -4f, text.getVisualOrderText(), false, Font.DisplayMode.NORMAL, 0xF000F0, 0xFFFFE9C8, 0, 0);
			pose.popPose();
		}
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}
}
