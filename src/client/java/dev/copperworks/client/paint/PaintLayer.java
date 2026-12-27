package dev.copperworks.client.paint;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.copperworks.CopperWorks;
import dev.copperworks.paint.Paint;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;

/** La pintura de un robot: la misma figura otra vez, solo con el cobre y teñida. */
public class PaintLayer<S extends LivingEntityRenderState & PaintLayer.State, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
	/** Lo que necesita saber del robot. */
	public interface State {
		DyeColor paint();
	}

	private final Identifier mask;

	public PaintLayer(RenderLayerParent<S, M> parent, String robot) {
		super(parent);
		this.mask = CopperWorks.id("textures/entity/paint/" + robot + ".png");
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
		if (state.paint() != null && !state.isInvisible) {
			renderColoredCutoutModel(getParentModel(), mask, pose, collector, light, state, 0xFF000000 | Paint.rgb(state.paint()), 1);
		}
	}
}
