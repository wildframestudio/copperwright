package dev.copperworks.client.guide;

import java.util.List;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.copperworks.client.GuideRigs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Dibuja en 3D la maqueta de una escena de la guía dentro de la ventana. */
public final class ScenePip<T extends ScenePip.View> extends PictureInPictureRenderer<T> {
	/** Algo ya colocado en coordenadas de la escena y cómo se dibuja. */
	public record Drawable(Matrix4f transform, GuideRigs.Painter painter) {
	}

	/**
	 * Lo que se dibuja en una ventanita 3D y desde dónde se mira. Cada ventanita que pueda salir a la vez en la misma
	 * pantalla necesita su propia clase: el juego guarda una textura por clase.
	 */
	public interface View extends PictureInPictureRenderState {
		List<Drawable> drawables();

		Quaternionf camera();

		Vector3f centre();
	}

	public record State(List<Drawable> drawables, Quaternionf camera, Vector3f centre, float scale, int x0, int y0, int x1, int y1,
			ScreenRectangle scissorArea, ScreenRectangle bounds) implements View {
	}

	private final Class<T> type;

	public ScenePip(MultiBufferSource.BufferSource buffers, Class<T> type) {
		super(buffers);
		this.type = type;
	}

	@Override
	public Class<T> getRenderStateClass() {
		return type;
	}

	@Override
	protected float getTranslateY(int height, int guiScale) {
		return height / 2f;
	}

	@Override
	protected String getTextureLabel() {
		return "copperworks " + type.getSimpleName();
	}

	@Override
	protected void renderToTexture(T state, PoseStack pose) {
		Minecraft client = Minecraft.getInstance();
		client.gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
		pose.mulPose(state.camera());
		pose.translate(-state.centre().x, -state.centre().y, -state.centre().z);
		FeatureRenderDispatcher features = client.gameRenderer.getFeatureRenderDispatcher();
		var collector = features.getSubmitNodeStorage();
		paint(state, pose, collector, false);
		features.renderAllFeatures();
		// Lo de dentro tiene que estar dibujado antes que el cristal que lo tapa.
		client.renderBuffers().bufferSource().endBatch();
		paint(state, pose, collector, true);
		features.renderAllFeatures();
	}

	private static void paint(View state, PoseStack pose, SubmitNodeCollector collector, boolean glass) {
		for (Drawable drawable : state.drawables()) {
			if (drawable.painter() instanceof GuideRigs.Glass == glass) {
				pose.pushPose();
				pose.mulPose(drawable.transform());
				drawable.painter().paint(pose, collector);
				pose.popPose();
			}
		}
	}
}
