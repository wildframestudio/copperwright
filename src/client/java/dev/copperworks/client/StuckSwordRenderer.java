package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.arena.Invocation;
import dev.copperworks.entity.StuckSword;
import dev.copperworks.registry.ModItems;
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
import net.minecraft.world.item.ItemStack;

/** La espada rota clavada: igual que acaba en el ritual, con un latido de luz a los pies mientras espera. */
public class StuckSwordRenderer extends EntityRenderer<StuckSword, StuckSwordRenderer.State> {
	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float age;
	}

	private final ItemModelResolver items;

	public StuckSwordRenderer(EntityRendererProvider.Context context) {
		super(context);
		items = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(StuckSword entity, State state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.age = entity.tickCount + partialTick;
		items.updateForNonLiving(state.item, new ItemStack(ModItems.BROKEN_SWORD), ItemDisplayContext.NONE, entity);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		// El origen ya está en la ranura.
		pose.translate(0f, InvokeEffect.REST - Invocation.SLOT_Y, 0f);
		pose.mulPose(Axis.ZP.rotationDegrees(InvokeEffect.TILT));
		state.item.submit(pose, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
		float pulse = 0.5f + 0.5f * Mth.sin(state.age * 0.12f);
		float[] color = KnightEffects.energy(0);
		collector.submitCustomGeometry(pose, RenderTypes.lightning(),
				(at, out) -> KnightEffects.band(at, out, 0.14f, 0.42f + 0.1f * pulse, 0.02f, 0.02f, color, 0.35f + 0.45f * pulse, color, 0f));
		super.submit(state, pose, collector, camera);
	}
}
