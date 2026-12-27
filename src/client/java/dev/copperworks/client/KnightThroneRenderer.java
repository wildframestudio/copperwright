package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.CopperWorks;
import dev.copperworks.block.KnightThroneBlockEntity;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

/** El trono de Blockbench, mirando a la puerta de la sala. */
public class KnightThroneRenderer implements BlockEntityRenderer<KnightThroneBlockEntity, BlockEntityRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(CopperWorks.id("knight_throne"), "main");
	private static final Identifier TEXTURE = CopperWorks.id("textures/entity/knight_throne.png");
	private static final Identifier GLOW = CopperWorks.id("textures/entity/knight_throne_glow.png");

	private final Model.Simple model;

	public KnightThroneRenderer(BlockEntityRendererProvider.Context context) {
		this.model = new Model.Simple(context.bakeLayer(LAYER), RenderTypes::entityCutout);
	}

	@Override
	public BlockEntityRenderState createRenderState() {
		return new BlockEntityRenderState();
	}

	@Override
	public void submit(BlockEntityRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5f, 0f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(180f));
		// Como las entidades: el modelo está hecho boca abajo y con el suelo en 24 píxeles.
		pose.scale(-1f, -1f, 1f);
		pose.translate(0f, -1.501f, 0f);
		collector.submitModel(model, Unit.INSTANCE, pose, RenderTypes.entityCutout(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, 0, null);
		collector.submitModel(model, Unit.INSTANCE, pose, RenderTypes.entityTranslucentEmissive(GLOW), state.lightCoords, OverlayTexture.NO_OVERLAY, 0, null);
		pose.popPose();
	}

	/** Es mucho más alto y ancho que su bloque. */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}
}
