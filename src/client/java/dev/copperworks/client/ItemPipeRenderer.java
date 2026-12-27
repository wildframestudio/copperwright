package dev.copperworks.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.pipe.ItemPipeBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Los objetos que se ven pasar por dentro de las tuberías de cristal. */
public class ItemPipeRenderer implements BlockEntityRenderer<ItemPipeBlockEntity, ItemPipeRenderer.State> {
	/** Un objeto y dónde está dentro del bloque. */
	private record Shown(ItemStackRenderState item, float x, float y, float z, float spin) {
	}

	public static class State extends BlockEntityRenderState {
		final List<Shown> items = new ArrayList<>();
	}

	private final ItemModelResolver resolver;

	public ItemPipeRenderer(BlockEntityRendererProvider.Context context) {
		this.resolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ItemPipeBlockEntity pipe, State state, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(pipe, state, crumbling);
		state.items.clear();
		float time = pipe.getLevel().getGameTime() + partialTick;
		int index = 0;
		for (ItemPipeBlockEntity.Parcel parcel : pipe.parcels()) {
			float at = parcel.previous + (parcel.progress - parcel.previous) * partialTick;
			// La mitad de entrada va de la cara al centro, y la de salida del centro a la otra cara.
			Direction side = at < 0.5f ? parcel.from : parcel.to;
			float out = side == null ? 0f : Math.abs(at - 0.5f);
			float x = 0.5f + (side == null ? 0f : side.getStepX() * out);
			float y = 0.5f + (side == null ? 0f : side.getStepY() * out);
			float z = 0.5f + (side == null ? 0f : side.getStepZ() * out);
			ItemStackRenderState item = new ItemStackRenderState();
			resolver.updateForTopItem(item, parcel.stack, ItemDisplayContext.GROUND, pipe.getLevel(), null, index);
			state.items.add(new Shown(item, x, y, z, time * 4f + index * 90f));
			index++;
		}
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		for (Shown shown : state.items) {
			pose.pushPose();
			// Llena casi el hueco de 6x6 de la tubería. El modelo "en el suelo" viene subido (3 píxeles los bloques y 2
			// los objetos), así que se baja otro tanto.
			boolean block = shown.item().usesBlockLight();
			float scale = block ? 1.15f : 0.7f;
			pose.translate(shown.x(), shown.y(), shown.z());
			// Los bloques giran; los objetos planos miran siempre a quien los ve, para que no desaparezcan de canto.
			if (block) {
				pose.mulPose(Axis.YP.rotationDegrees(shown.spin()));
			} else {
				pose.mulPose(camera.orientation);
			}
			pose.translate(0f, -(block ? 3f : 2f) / 16f * scale, 0f);
			pose.scale(scale, scale, scale);
			shown.item().submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}
}
