package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.entity.PhantomSword;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;

/** Las espadas que caen: la misma espada en 3D, punta abajo, girando mientras apunta y con su halo. */
public class PhantomSwordRenderer extends EntityRenderer<PhantomSword, PhantomSwordRenderer.State> {
	/** Cuánto se agranda el modelo del objeto para que mida como la suya, y cuánto se gira para que apunte abajo. */
	private static final float SCALE = 4f / 3f, TILT = 180f;

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float age;
		boolean purple;
	}

	private final ItemModelResolver items;

	public PhantomSwordRenderer(EntityRendererProvider.Context context) {
		super(context);
		items = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(PhantomSword entity, State state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.age = entity.tickCount + partialTick;
		state.purple = entity.purple();
		items.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.NONE, entity);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		// Aparece creciendo y gira mientras apunta; al caer ya va quieta y recta.
		float grow = Mth.clamp(state.age / 6f, 0f, 1f);
		float spin = state.age < PhantomSword.HOVER ? state.age * 22f : PhantomSword.HOVER * 22f;
		pose.pushPose();
		pose.translate(0f, 1.8f, 0f);
		pose.mulPose(Axis.YP.rotationDegrees(spin));
		pose.mulPose(Axis.ZP.rotationDegrees(TILT));
		pose.scale(SCALE * grow, SCALE * grow, SCALE * grow);
		state.item.submit(pose, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
		// El halo: una columna fina de energía por encima y un brillo en la punta.
		float pulse = 0.6f + 0.4f * Mth.sin(state.age * 0.9f);
		float[] color = KnightEffects.energy(state.purple ? 2 : 0);
		collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> {
			for (int i = 0; i < 4; i++) {
				float a = state.age * 0.3f + Mth.HALF_PI * i;
				float x = Mth.cos(a), z = Mth.sin(a);
				KnightEffects.quad(at, out, new Vector3f(x * 0.55f, 0.2f, z * 0.55f), new Vector3f(x * 0.62f, 0.2f, z * 0.62f),
						new Vector3f(x * 0.05f, 4.2f, z * 0.05f), new Vector3f(x * 0.02f, 4.2f, z * 0.02f), color, 0.5f * pulse * grow, color, 0f);
			}
			KnightEffects.band(at, out, 0.35f, 0.5f, 0.1f, 0.1f, KnightEffects.WHITE, 0.7f * grow, color, 0f);
		});
		super.submit(state, pose, collector, camera);
	}
}
