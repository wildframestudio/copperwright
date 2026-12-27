package dev.copperworks.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Generado por tools/jetpack_assets.py a partir del modelo de Blockbench. No editar a mano. */
final class MechArmorMesh {
	static LayerDefinition create() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -9.0F, -5.0F, 10.0F, 9.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(31, 81).addBox(-4.0F, -5.0F, -6.0F, 8.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(86, 74).addBox(-4.0F, -2.5F, -6.0F, 8.0F, 2.0F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(73, 19).addBox(-1.0F, -12.0F, -5.5F, 2.0F, 3.5F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(81, 74).addBox(-6.0F, -11.0F, 2.5F, 1.5F, 5.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(81, 74).mirror().addBox(4.5F, -11.0F, 2.5F, 1.5F, 5.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(0, 74).addBox(-3.0F, -7.0F, 4.5F, 2.0F, 5.0F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(0, 74).mirror().addBox(1.0F, -7.0F, 4.5F, 2.0F, 5.0F, 1.5F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition gear_brow = head.addOrReplaceChild("gear_brow", CubeListBuilder.create().texOffs(12, 81).addBox(-1.5F, -1.5F, -1.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -6.75F, -5.0F));

		PartDefinition gear_ear_r = head.addOrReplaceChild("gear_ear_r", CubeListBuilder.create().texOffs(0, 66).addBox(-0.75F, -2.0F, -2.0F, 1.5F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-5.25F, -4.5F, 0.0F));

		PartDefinition gear_ear_l = head.addOrReplaceChild("gear_ear_l", CubeListBuilder.create().texOffs(0, 66).mirror().addBox(-0.75F, -2.0F, -2.0F, 1.5F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(5.25F, -4.5F, 0.0F));

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(57, 0).addBox(-5.0F, 0.5F, -3.0F, 10.0F, 10.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(24, 57).addBox(-4.0F, 1.0F, -4.0F, 8.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(51, 81).addBox(-4.0F, 8.5F, -4.0F, 8.0F, 1.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(58, 35).addBox(-4.0F, 1.0F, 2.0F, 8.0F, 9.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(103, 47).addBox(-5.5F, 1.0F, -4.0F, 1.0F, 7.0F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(103, 47).mirror().addBox(4.5F, 1.0F, -4.0F, 1.0F, 7.0F, 2.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(89, 0).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.3F)), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition gear_chest = body.addOrReplaceChild("gear_chest", CubeListBuilder.create().texOffs(43, 74).addBox(-2.0F, -2.0F, -0.75F, 4.0F, 4.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.5F, -4.25F));

		PartDefinition waist = body.addOrReplaceChild("waist", CubeListBuilder.create().texOffs(0, 47).addBox(-5.5F, -1.5F, -3.5F, 11.0F, 3.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(30, 74).addBox(-2.0F, -1.0F, -5.0F, 4.0F, 3.0F, 2.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 12.0F, 0.0F));

		PartDefinition flap_front_r = waist.addOrReplaceChild("flap_front_r", CubeListBuilder.create().texOffs(14, 86).addBox(-1.5F, 0.0F, -0.5F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-2.5F, 1.5F, -4.0F));

		PartDefinition flap_front_l = waist.addOrReplaceChild("flap_front_l", CubeListBuilder.create().texOffs(14, 86).mirror().addBox(-1.5F, 0.0F, -0.5F, 3.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(2.5F, 1.5F, -4.0F));

		PartDefinition flap_back = waist.addOrReplaceChild("flap_back", CubeListBuilder.create().texOffs(0, 86).addBox(-3.0F, 0.0F, -0.5F, 6.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.5F, 4.0F));

		PartDefinition flap_side_r = waist.addOrReplaceChild("flap_side_r", CubeListBuilder.create().texOffs(54, 74).addBox(-0.5F, 0.0F, -2.0F, 1.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-6.0F, 1.5F, 0.0F));

		PartDefinition flap_side_l = waist.addOrReplaceChild("flap_side_l", CubeListBuilder.create().texOffs(54, 74).mirror().addBox(-0.5F, 0.0F, -2.0F, 1.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(6.0F, 1.5F, 0.0F));

		PartDefinition jetpack = body.addOrReplaceChild("jetpack", CubeListBuilder.create().texOffs(97, 19).addBox(-5.0F, 0.5F, 3.5F, 10.0F, 10.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(40, 0).addBox(-7.0F, 0.0F, 5.0F, 4.0F, 13.0F, 4.5F, new CubeDeformation(0.0F))
		.texOffs(40, 0).mirror().addBox(3.0F, 0.0F, 5.0F, 4.0F, 13.0F, 4.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(107, 74).addBox(-6.75F, -1.0F, 5.5F, 3.0F, 1.5F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(107, 74).mirror().addBox(3.75F, -1.0F, 5.5F, 3.0F, 1.5F, 3.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(28, 86).addBox(-5.75F, -2.5F, 7.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(28, 86).mirror().addBox(4.75F, -2.5F, 7.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(48, 66).addBox(-7.5F, 8.0F, 4.5F, 5.0F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(48, 66).mirror().addBox(2.5F, 8.0F, 4.5F, 5.0F, 1.0F, 5.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(69, 66).addBox(-7.5F, 3.0F, 4.5F, 5.0F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(69, 66).mirror().addBox(2.5F, 3.0F, 4.5F, 5.0F, 1.0F, 5.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(22, 66).addBox(-3.5F, 10.0F, 4.5F, 7.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(44, 57).addBox(-3.5F, -0.5F, 4.5F, 7.0F, 2.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(22, 86).addBox(-0.75F, 1.0F, 7.25F, 1.5F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(110, 47).addBox(-5.0F, 4.5F, 9.0F, 1.0F, 8.0F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(110, 47).mirror().addBox(4.0F, 4.5F, 9.0F, 1.0F, 8.0F, 1.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(92, 81).addBox(-6.75F, 0.5F, 9.0F, 3.0F, 2.0F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(92, 81).mirror().addBox(3.75F, 0.5F, 9.0F, 3.0F, 2.0F, 1.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(73, 74).addBox(-9.0F, 10.0F, 6.5F, 3.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(73, 74).mirror().addBox(6.0F, 10.0F, 6.5F, 3.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition gear_jet_r = jetpack.addOrReplaceChild("gear_jet_r", CubeListBuilder.create().texOffs(90, 47).addBox(-0.75F, -2.5F, -2.5F, 1.5F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(-7.25F, 6.0F, 8.5F));

		PartDefinition gear_jet_l = jetpack.addOrReplaceChild("gear_jet_l", CubeListBuilder.create().texOffs(90, 47).mirror().addBox(-0.75F, -2.5F, -2.5F, 1.5F, 5.0F, 5.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(7.25F, 6.0F, 8.5F));

		PartDefinition thruster_r = jetpack.addOrReplaceChild("thruster_r", CubeListBuilder.create().texOffs(111, 66).addBox(-1.5F, -0.5F, -1.5F, 3.0F, 3.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(14, 74).addBox(-2.0F, 2.5F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-5.0F, 13.0F, 7.5F));

		PartDefinition thruster_l = jetpack.addOrReplaceChild("thruster_l", CubeListBuilder.create().texOffs(111, 66).mirror().addBox(-1.5F, -0.5F, -1.5F, 3.0F, 3.5F, 3.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(14, 74).mirror().addBox(-2.0F, 2.5F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(5.0F, 13.0F, 7.5F));

		PartDefinition gauge_needle_r = jetpack.addOrReplaceChild("gauge_needle_r", CubeListBuilder.create().texOffs(40, 86).addBox(-0.25F, -0.5F, -0.25F, 0.5F, 1.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(-5.25F, 1.5F, 10.5F));

		PartDefinition gauge_needle_l = jetpack.addOrReplaceChild("gauge_needle_l", CubeListBuilder.create().texOffs(40, 86).mirror().addBox(-0.25F, -0.5F, -0.25F, 0.5F, 1.0F, 0.5F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(5.25F, 1.5F, 10.5F));

		PartDefinition gear_valve = jetpack.addOrReplaceChild("gear_valve", CubeListBuilder.create().texOffs(71, 81).addBox(-1.5F, -0.5F, -1.5F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(36, 86).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -0.5F, 7.5F));

		PartDefinition jetpack_tank = jetpack.addOrReplaceChild("jetpack_tank", CubeListBuilder.create().texOffs(78, 35).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 6.5F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(90, 66).addBox(-2.5F, -0.5F, -3.0F, 5.0F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(0, 81).addBox(-1.5F, -4.0F, -1.5F, 3.0F, 1.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(32, 86).addBox(-0.5F, -5.0F, -0.5F, 1.0F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 7.0F, 8.0F));

		PartDefinition right_arm = partdefinition.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(16, 19).addBox(-5.0F, -4.5F, -4.25F, 7.0F, 5.5F, 8.5F, new CubeDeformation(0.0F))
		.texOffs(0, 57).addBox(-4.0F, -5.5F, -3.5F, 5.0F, 1.5F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(65, 47).addBox(-5.5F, 0.5F, -4.0F, 4.5F, 2.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(93, 57).addBox(-3.0F, 0.5F, -2.0F, 4.0F, 3.5F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(22, 35).addBox(-3.5F, 3.5F, -2.5F, 5.0F, 6.5F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(7, 74).addBox(-4.5F, 4.0F, -1.0F, 1.5F, 5.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(69, 57).addBox(-4.0F, 9.5F, -3.0F, 6.0F, 1.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(0, 19).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.3F)), PartPose.offset(-5.0F, 2.0F, 0.0F));

		PartDefinition gear_shoulder_r = right_arm.addOrReplaceChild("gear_shoulder_r", CubeListBuilder.create().texOffs(11, 66).addBox(-0.75F, -2.0F, -2.0F, 1.5F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-5.25F, -2.0F, 0.0F));

		PartDefinition left_arm = partdefinition.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(16, 19).mirror().addBox(-2.0F, -4.5F, -4.25F, 7.0F, 5.5F, 8.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(0, 57).mirror().addBox(-1.0F, -5.5F, -3.5F, 5.0F, 1.5F, 7.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(65, 47).mirror().addBox(1.0F, 0.5F, -4.0F, 4.5F, 2.0F, 8.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(93, 57).mirror().addBox(-1.0F, 0.5F, -2.0F, 4.0F, 3.5F, 4.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(22, 35).mirror().addBox(-1.5F, 3.5F, -2.5F, 5.0F, 6.5F, 5.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(7, 74).mirror().addBox(3.0F, 4.0F, -1.0F, 1.5F, 5.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(69, 57).mirror().addBox(-2.0F, 9.5F, -3.0F, 6.0F, 1.5F, 6.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(0, 19).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.3F)).mirror(false), PartPose.offset(5.0F, 2.0F, 0.0F));

		PartDefinition gear_shoulder_l = left_arm.addOrReplaceChild("gear_shoulder_l", CubeListBuilder.create().texOffs(11, 66).mirror().addBox(-0.75F, -2.0F, -2.0F, 1.5F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(5.25F, -2.0F, 0.0F));

		PartDefinition right_leg = partdefinition.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 35).addBox(-3.1F, 1.0F, -3.0F, 5.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(109, 81).addBox(-4.1F, 4.0F, -1.0F, 1.5F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(42, 35).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.3F)), PartPose.offset(-1.9F, 12.0F, 0.0F));

		PartDefinition gear_knee_r = right_leg.addOrReplaceChild("gear_knee_r", CubeListBuilder.create().texOffs(22, 81).addBox(-1.5F, -1.5F, -0.75F, 3.0F, 3.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(-1.1F, 4.5F, -3.25F));

		PartDefinition right_boot = right_leg.addOrReplaceChild("right_boot", CubeListBuilder.create().texOffs(47, 19).addBox(-3.6F, -0.5F, -4.0F, 5.5F, 6.0F, 7.5F, new CubeDeformation(0.0F))
		.texOffs(83, 81).addBox(-2.6F, 2.5F, -5.0F, 3.0F, 2.0F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(36, 47).addBox(-4.1F, 0.5F, -4.5F, 6.0F, 1.5F, 8.5F, new CubeDeformation(0.0F))
		.texOffs(101, 81).addBox(-2.6F, 2.5F, 2.5F, 2.5F, 2.0F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(109, 57).addBox(-2.0F, 1.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.35F)), PartPose.offset(0.0F, 7.0F, 0.0F));

		PartDefinition gear_ankle_r = right_boot.addOrReplaceChild("gear_ankle_r", CubeListBuilder.create().texOffs(64, 74).addBox(-0.75F, -1.5F, -1.5F, 1.5F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-3.85F, 2.5F, 0.0F));

		PartDefinition left_leg = partdefinition.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 35).mirror().addBox(-1.9F, 1.0F, -3.0F, 5.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(109, 81).mirror().addBox(2.6F, 4.0F, -1.0F, 1.5F, 2.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(42, 35).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.32F)).mirror(false), PartPose.offset(1.9F, 12.0F, 0.0F));

		PartDefinition gear_knee_l = left_leg.addOrReplaceChild("gear_knee_l", CubeListBuilder.create().texOffs(22, 81).mirror().addBox(-1.5F, -1.5F, -0.75F, 3.0F, 3.0F, 1.5F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(1.1F, 4.5F, -3.25F));

		PartDefinition left_boot = left_leg.addOrReplaceChild("left_boot", CubeListBuilder.create().texOffs(47, 19).mirror().addBox(-1.9F, -0.5F, -4.0F, 5.5F, 6.0F, 7.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(83, 81).mirror().addBox(-0.4F, 2.5F, -5.0F, 3.0F, 2.0F, 1.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(36, 47).mirror().addBox(-1.9F, 0.5F, -4.5F, 6.0F, 1.5F, 8.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(101, 81).mirror().addBox(0.1F, 2.5F, 2.5F, 2.5F, 2.0F, 1.5F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(109, 57).mirror().addBox(-2.0F, 1.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.37F)).mirror(false), PartPose.offset(0.0F, 7.0F, 0.0F));

		PartDefinition gear_ankle_l = left_boot.addOrReplaceChild("gear_ankle_l", CubeListBuilder.create().texOffs(64, 74).mirror().addBox(-0.75F, -1.5F, -1.5F, 1.5F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(3.85F, 2.5F, 0.0F));
		return LayerDefinition.create(meshdefinition, 128, 128);
	}
}
