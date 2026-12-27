package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Plataforma del ascensor, dibujada en Blockbench (cubierta, carro y piñón). */
public class ElevatorPlatformModel extends EntityModel<ElevatorRenderers.PlatformState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(CopperWorks.id("elevator_platform"), "main");
	private final ModelPart gear;

	public ElevatorPlatformModel(ModelPart root) {
		super(root);
		this.gear = root.getChild("deck").getChild("carriage").getChild("gear");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition deck = partdefinition.addOrReplaceChild("deck", CubeListBuilder.create().texOffs(0, 0).addBox(-24.0F, -4.0F, -24.0F, 48.0F, 1.0F, 48.0F, new CubeDeformation(0.0F))
		.texOffs(130, 191).addBox(-24.0F, -3.0F, -24.0F, 48.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(0, 200).addBox(-24.0F, -3.0F, 22.0F, 48.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(0, 97).addBox(22.0F, -3.0F, -22.0F, 2.0F, 3.0F, 44.0F, new CubeDeformation(0.0F))
		.texOffs(92, 97).addBox(-24.0F, -3.0F, -22.0F, 2.0F, 3.0F, 44.0F, new CubeDeformation(0.0F))
		.texOffs(0, 144).addBox(11.0F, -3.0F, -22.0F, 2.0F, 3.0F, 44.0F, new CubeDeformation(0.0F))
		.texOffs(92, 144).addBox(-13.0F, -3.0F, -22.0F, 2.0F, 3.0F, 44.0F, new CubeDeformation(0.0F))
		.texOffs(126, 200).addBox(-22.0F, -2.5F, -9.0F, 44.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(0, 205).addBox(-22.0F, -2.5F, 7.0F, 44.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(200, 144).addBox(-5.0F, -3.0F, -5.0F, 10.0F, 2.5F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(0, 191).addBox(-4.0F, -0.5F, -4.0F, 8.0F, 0.5F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(68, 191).addBox(5.0F, -2.75F, -2.5F, 0.5F, 2.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(79, 191).addBox(-5.5F, -2.75F, -2.5F, 0.5F, 2.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(120, 205).addBox(-24.0F, -5.0F, -24.0F, 48.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(0, 49).addBox(23.0F, -5.0F, -23.0F, 1.0F, 1.0F, 47.0F, new CubeDeformation(0.0F))
		.texOffs(96, 49).addBox(-24.0F, -5.0F, -23.0F, 1.0F, 1.0F, 47.0F, new CubeDeformation(0.0F))
		.texOffs(218, 205).addBox(8.0F, -5.0F, 23.0F, 15.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(0, 209).addBox(-23.0F, -5.0F, 23.0F, 15.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition carriage = deck.addOrReplaceChild("carriage", CubeListBuilder.create().texOffs(184, 144).addBox(6.0F, -18.0F, -1.0F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(192, 144).addBox(-8.0F, -18.0F, -1.0F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(92, 205).addBox(-6.0F, -18.0F, -1.0F, 12.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(100, 200).addBox(-6.0F, -4.0F, -0.5F, 12.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(32, 209).addBox(-6.0F, -10.5F, -1.0F, 12.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(58, 209).addBox(-1.0F, -19.0F, -0.5F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(90, 191).addBox(6.0F, -5.0F, 1.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(100, 191).addBox(6.0F, -16.0F, 1.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(110, 191).addBox(-8.0F, -5.0F, 1.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(120, 191).addBox(-8.0F, -16.0F, 1.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -4.0F, 23.0F));

		PartDefinition gear = carriage.addOrReplaceChild("gear", CubeListBuilder.create().texOffs(32, 191).addBox(-1.5F, -2.0F, -2.0F, 3.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(58, 191).addBox(-1.0F, -2.5F, -1.5F, 2.0F, 5.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(46, 191).addBox(-0.5F, -1.5F, -2.5F, 1.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -10.0F, -0.5F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}

	@Override
	public void setupAnim(ElevatorRenderers.PlatformState state) {
		super.setupAnim(state);
		gear.xRot = state.gearAngle;
	}
}
