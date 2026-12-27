package dev.copperworks.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Generado por tools/knight_armor_assets.py a partir del modelo de Blockbench. No editar a mano. */
final class KnightArmorMesh {
	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5F, -8.5F, -4.5F, 9.0F, 8.75F, 9.0F, new CubeDeformation(0.02F, 0.02F, 0.02F))
		.texOffs(0, 57).addBox(-3.5F, -5.25F, -4.85F, 7.0F, 4.25F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(43, 65).addBox(-3.75F, -1.05F, -4.8F, 7.5F, 0.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(61, 62).addBox(-4.25F, -6.2F, -5.05F, 8.5F, 1.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(0, 18).addBox(-0.25F, -9.7F, -4.25F, 0.5F, 1.25F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(40, 28).addBox(-0.375F, -10.05F, -4.0F, 0.75F, 0.25F, 7.25F, new CubeDeformation(0.0F))
		.texOffs(91, 57).addBox(-4.25F, -1.5F, 4.55F, 8.5F, 2.25F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(108, 62).addBox(-0.75F, -9.3F, 3.7F, 1.5F, 0.75F, 0.75F, new CubeDeformation(0.0F))
		.texOffs(20, 37).addBox(-4.8F, -3.25F, -4.25F, 0.25F, 3.25F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(27, 65).addBox(-4.5F, -3.5F, -5.05F, 0.75F, 0.75F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(55, 18).addBox(-4.8F, -7.75F, -3.75F, 0.25F, 1.5F, 7.5F, new CubeDeformation(0.0F))
		.texOffs(28, 37).addBox(4.55F, -3.25F, -4.25F, 0.25F, 3.25F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(30, 65).addBox(3.75F, -3.5F, -5.05F, 0.75F, 0.75F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(71, 18).addBox(4.55F, -7.75F, -3.75F, 0.25F, 1.5F, 7.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition gear_brow = head.addOrReplaceChild("gear_brow", CubeListBuilder.create().texOffs(24, 62).addBox(-1.0F, -1.0F, -0.175F, 2.0F, 2.0F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -7.5F, -4.625F));

		PartDefinition gear_ear_r = head.addOrReplaceChild("gear_ear_r", CubeListBuilder.create().texOffs(62, 51).addBox(-0.125F, -1.25F, -1.25F, 0.25F, 2.5F, 2.5F, new CubeDeformation(0.0F)), PartPose.offset(-4.875F, -4.75F, 1.75F));

		PartDefinition gear_ear_l = head.addOrReplaceChild("gear_ear_l", CubeListBuilder.create().texOffs(68, 51).addBox(-0.125F, -1.25F, -1.25F, 0.25F, 2.5F, 2.5F, new CubeDeformation(0.0F)), PartPose.offset(4.875F, -4.75F, 1.75F));

		PartDefinition horn_r = head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(39, 62).addBox(-1.25F, -0.5F, -0.5F, 1.25F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.5F, -7.0F, 1.0F, 0.0F, 0.0F, -0.3491F));

		PartDefinition horn2_r = horn_r.addOrReplaceChild("horn2_r", CubeListBuilder.create().texOffs(85, 57).addBox(-0.375F, -2.25F, -0.375F, 0.75F, 2.25F, 0.75F, new CubeDeformation(0.0F))
		.texOffs(118, 62).addBox(-0.25F, -3.25F, -0.25F, 0.5F, 1.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, -0.5F, 0.0F, 0.0F, 0.0F, -0.3927F));

		PartDefinition horn_l = head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(44, 62).addBox(0.0F, -0.5F, -0.5F, 1.25F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.5F, -7.0F, 1.0F, 0.0F, 0.0F, 0.3491F));

		PartDefinition horn2_l = horn_l.addOrReplaceChild("horn2_l", CubeListBuilder.create().texOffs(88, 57).addBox(-0.375F, -2.25F, -0.375F, 0.75F, 2.25F, 0.75F, new CubeDeformation(0.0F))
		.texOffs(120, 62).addBox(-0.25F, -3.25F, -0.25F, 0.5F, 1.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -0.5F, 0.0F, 0.0F, 0.0F, 0.3927F));

		PartDefinition plume_1 = head.addOrReplaceChild("plume_1", CubeListBuilder.create().texOffs(52, 51).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -9.0F, 4.5F, -0.5236F, 0.0F, 0.0F));

		PartDefinition plume_2 = plume_1.addOrReplaceChild("plume_2", CubeListBuilder.create().texOffs(15, 57).addBox(-0.375F, -0.375F, 0.0F, 0.75F, 0.75F, 3.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 4.0F, -0.5236F, 0.0F, 0.0F));

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(72, 0).addBox(-4.25F, -0.25F, -2.25F, 8.5F, 12.0F, 4.5F, new CubeDeformation(0.015F, 0.015F, 0.015F))
		.texOffs(56, 28).addBox(-3.75F, 0.5F, -2.6F, 7.5F, 7.25F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(0, 65).addBox(-3.25F, 0.75F, -2.8F, 6.5F, 1.0F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(57, 62).addBox(-0.75F, 4.0F, -3.3F, 1.5F, 1.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(61, 65).addBox(2.75F, 6.75F, -2.8F, 0.5F, 0.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(63, 65).addBox(-3.25F, 6.75F, -2.8F, 0.5F, 0.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(65, 65).addBox(2.75F, 2.25F, -2.8F, 0.5F, 0.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(67, 65).addBox(-3.25F, 2.25F, -2.8F, 0.5F, 0.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(79, 62).addBox(-3.5F, 8.0F, -2.55F, 7.0F, 1.25F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(94, 62).addBox(-3.25F, 9.3F, -2.75F, 6.5F, 1.25F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(14, 65).addBox(-3.0F, 10.5F, -2.55F, 6.0F, 1.0F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(98, 0).addBox(-3.75F, 0.5F, 2.35F, 7.5F, 9.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(123, 18).addBox(-0.5F, 1.0F, 2.55F, 1.0F, 8.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(33, 65).addBox(-3.5F, -0.25F, 2.55F, 1.0F, 1.0F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(36, 65).addBox(2.5F, -0.25F, 2.55F, 1.0F, 1.0F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition gear_chest = body.addOrReplaceChild("gear_chest", CubeListBuilder.create().texOffs(49, 57).addBox(-1.75F, -1.75F, -0.125F, 3.5F, 3.5F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.75F, -2.875F));

		PartDefinition waist = body.addOrReplaceChild("waist", CubeListBuilder.create().texOffs(72, 28).addBox(-4.5F, -0.2F, -2.625F, 9.0F, 1.75F, 5.25F, new CubeDeformation(0.0F))
		.texOffs(113, 62).addBox(-1.0F, 0.0F, -2.75F, 2.0F, 1.25F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(59, 65).addBox(-0.375F, 0.375F, -3.05F, 0.75F, 0.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(39, 65).addBox(-3.25F, 0.25F, -2.75F, 0.5F, 0.75F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(41, 65).addBox(2.75F, 0.25F, -2.75F, 0.5F, 0.75F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 12.0F, 0.0F));

		PartDefinition flap_front_r = waist.addOrReplaceChild("flap_front_r", CubeListBuilder.create().texOffs(69, 57).addBox(-1.75F, 0.05F, -0.25F, 3.5F, 3.25F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(-2.0F, 1.25F, -2.75F));

		PartDefinition flap_front_l = waist.addOrReplaceChild("flap_front_l", CubeListBuilder.create().texOffs(77, 57).addBox(-1.75F, 0.05F, -0.25F, 3.5F, 3.25F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(2.0F, 1.25F, -2.75F));

		PartDefinition flap_back = waist.addOrReplaceChild("flap_back", CubeListBuilder.create().texOffs(34, 57).addBox(-3.625F, 0.0F, 0.0F, 7.25F, 3.5F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.25F, 2.75F));

		PartDefinition flap_side_r = waist.addOrReplaceChild("flap_side_r", CubeListBuilder.create().texOffs(72, 37).addBox(-0.125F, 0.0F, -1.75F, 0.25F, 3.0F, 3.5F, new CubeDeformation(0.0F)), PartPose.offset(-4.75F, 1.25F, 0.0F));

		PartDefinition flap_side_l = waist.addOrReplaceChild("flap_side_l", CubeListBuilder.create().texOffs(80, 37).addBox(-0.125F, 0.0F, -1.75F, 0.25F, 3.0F, 3.5F, new CubeDeformation(0.0F)), PartPose.offset(4.75F, 1.25F, 0.0F));

		PartDefinition cape_1 = body.addOrReplaceChild("cape_1", CubeListBuilder.create().texOffs(36, 51).addBox(-3.75F, 0.0F, -0.25F, 7.5F, 5.5F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 3.0F));

		PartDefinition cape_2 = cape_1.addOrReplaceChild("cape_2", CubeListBuilder.create().texOffs(19, 51).addBox(-4.0F, 0.0F, -0.25F, 8.0F, 5.5F, 0.25F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, 0.0F, 0.0524F, 0.0F, 0.0F));

		PartDefinition cape_3 = cape_2.addOrReplaceChild("cape_3", CubeListBuilder.create().texOffs(0, 51).addBox(-4.5F, 0.0F, -0.25F, 9.0F, 5.5F, 0.25F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, 0.0F, 0.0524F, 0.0F, 0.0F));

		PartDefinition cape_4 = cape_3.addOrReplaceChild("cape_4", CubeListBuilder.create().texOffs(104, 44).addBox(-4.875F, 0.0F, -0.25F, 9.75F, 5.5F, 0.25F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, 0.0F, 0.0698F, 0.0F, 0.0F));

		PartDefinition right_arm = partdefinition.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(36, 0).addBox(-3.0F, -2.25F, -2.375F, 4.0F, 12.0F, 4.75F, new CubeDeformation(0.28F, 0.03F, 0.03F))
		.texOffs(101, 28).addBox(-4.0F, -2.75F, -2.875F, 4.25F, 1.0F, 5.75F, new CubeDeformation(0.0F))
		.texOffs(0, 44).addBox(-3.75F, -1.65F, -2.55F, 3.25F, 1.25F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(34, 44).addBox(-3.5F, -0.45F, -2.5F, 1.75F, 1.25F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(86, 51).addBox(-3.75F, -3.05F, -2.25F, 4.0F, 0.25F, 4.5F, new CubeDeformation(0.0F))
		.texOffs(0, 62).addBox(-2.75F, 3.5F, 2.475F, 3.0F, 2.25F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(0, 28).addBox(-3.45F, 6.75F, -2.5F, 4.75F, 3.5F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(62, 44).addBox(-3.7F, 6.2F, -2.75F, 5.0F, 0.5F, 5.5F, new CubeDeformation(0.0F)), PartPose.offset(-5.0F, 2.0F, 0.0F));

		PartDefinition gear_shoulder_r = right_arm.addOrReplaceChild("gear_shoulder_r", CubeListBuilder.create().texOffs(74, 51).addBox(-0.175F, -1.25F, -1.25F, 0.25F, 2.5F, 2.5F, new CubeDeformation(0.0F)), PartPose.offset(-4.125F, -1.0F, 0.0F));

		PartDefinition gear_elbow_r = right_arm.addOrReplaceChild("gear_elbow_r", CubeListBuilder.create().texOffs(49, 62).addBox(-0.875F, -0.875F, -0.075F, 1.75F, 1.75F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(-1.25F, 4.625F, 2.75F));

		PartDefinition left_arm = partdefinition.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(54, 0).addBox(-1.0F, -2.25F, -2.375F, 4.0F, 12.0F, 4.75F, new CubeDeformation(0.28F, 0.03F, 0.03F))
		.texOffs(0, 37).addBox(-0.25F, -2.75F, -2.875F, 4.25F, 1.0F, 5.75F, new CubeDeformation(0.0F))
		.texOffs(17, 44).addBox(0.5F, -1.65F, -2.55F, 3.25F, 1.25F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(48, 44).addBox(1.75F, -0.45F, -2.5F, 1.75F, 1.25F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(103, 51).addBox(-0.25F, -3.05F, -2.25F, 4.0F, 0.25F, 4.5F, new CubeDeformation(0.0F))
		.texOffs(7, 62).addBox(-0.25F, 3.5F, 2.475F, 3.0F, 2.25F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(20, 28).addBox(-1.3F, 6.75F, -2.5F, 4.75F, 3.5F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(83, 44).addBox(-1.3F, 6.2F, -2.75F, 5.0F, 0.5F, 5.5F, new CubeDeformation(0.0F)), PartPose.offset(5.0F, 2.0F, 0.0F));

		PartDefinition gear_shoulder_l = left_arm.addOrReplaceChild("gear_shoulder_l", CubeListBuilder.create().texOffs(80, 51).addBox(-0.075F, -1.25F, -1.25F, 0.25F, 2.5F, 2.5F, new CubeDeformation(0.0F)), PartPose.offset(4.125F, -1.0F, 0.0F));

		PartDefinition gear_elbow_l = left_arm.addOrReplaceChild("gear_elbow_l", CubeListBuilder.create().texOffs(53, 62).addBox(-0.875F, -0.875F, -0.075F, 1.75F, 1.75F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(1.25F, 4.625F, 2.75F));

		PartDefinition right_leg = partdefinition.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(87, 18).addBox(-2.25F, 1.4F, -2.25F, 4.25F, 4.25F, 4.5F, new CubeDeformation(0.26F, 0.02F, 0.02F))
		.texOffs(57, 57).addBox(-1.6F, 3.75F, -2.6F, 2.75F, 3.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(36, 37).addBox(-2.25F, 5.7F, -2.3F, 4.25F, 2.0F, 4.5F, new CubeDeformation(0.275F, 0.035F, 0.085F))
		.texOffs(14, 62).addBox(-1.35F, 7.2F, -2.8F, 2.25F, 2.0F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(-1.9F, 12.0F, 0.0F));

		PartDefinition gear_knee_r = right_leg.addOrReplaceChild("gear_knee_r", CubeListBuilder.create().texOffs(29, 62).addBox(-1.0F, -1.0F, -0.175F, 2.0F, 2.0F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(-0.225F, 5.5F, -2.625F));

		PartDefinition right_boot = right_leg.addOrReplaceChild("right_boot", CubeListBuilder.create().texOffs(17, 18).addBox(-2.25F, 7.75F, -2.5F, 4.25F, 4.0F, 5.0F, new CubeDeformation(0.26F, 0.0F, 0.01F))
		.texOffs(109, 57).addBox(-1.85F, 10.05F, -3.3F, 3.25F, 1.75F, 0.75F, new CubeDeformation(0.0F))
		.texOffs(88, 37).addBox(-2.35F, 11.85F, -3.25F, 4.25F, 0.5F, 5.75F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition gear_ankle_r = right_boot.addOrReplaceChild("gear_ankle_r", CubeListBuilder.create().texOffs(24, 57).addBox(-0.175F, -1.0F, -1.0F, 0.25F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-2.475F, 9.75F, 0.0F));

		PartDefinition left_leg = partdefinition.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(105, 18).addBox(-2.0F, 1.4F, -2.25F, 4.25F, 4.25F, 4.5F, new CubeDeformation(0.26F, 0.025F, 0.045F))
		.texOffs(63, 57).addBox(-1.15F, 3.75F, -2.6F, 2.75F, 3.5F, 0.25F, new CubeDeformation(0.0F))
		.texOffs(54, 37).addBox(-2.0F, 5.7F, -2.3F, 4.25F, 2.0F, 4.5F, new CubeDeformation(0.275F, 0.04F, 0.11F))
		.texOffs(19, 62).addBox(-0.9F, 7.2F, -2.8F, 2.25F, 2.0F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(1.9F, 12.0F, 0.0F));

		PartDefinition gear_knee_l = left_leg.addOrReplaceChild("gear_knee_l", CubeListBuilder.create().texOffs(34, 62).addBox(-1.0F, -1.0F, -0.175F, 2.0F, 2.0F, 0.25F, new CubeDeformation(0.0F)), PartPose.offset(0.225F, 5.5F, -2.625F));

		PartDefinition left_boot = left_leg.addOrReplaceChild("left_boot", CubeListBuilder.create().texOffs(36, 18).addBox(-2.0F, 7.75F, -2.5F, 4.25F, 4.0F, 5.0F, new CubeDeformation(0.26F, 0.005F, 0.035F))
		.texOffs(117, 57).addBox(-1.4F, 10.05F, -3.3F, 3.25F, 1.75F, 0.75F, new CubeDeformation(0.0F))
		.texOffs(108, 37).addBox(-1.9F, 11.85F, -3.25F, 4.25F, 0.5F, 5.75F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition gear_ankle_l = left_boot.addOrReplaceChild("gear_ankle_l", CubeListBuilder.create().texOffs(29, 57).addBox(-0.075F, -1.0F, -1.0F, 0.25F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(2.475F, 9.75F, 0.0F));

		return LayerDefinition.create(meshdefinition, 128, 128);
	}
}
