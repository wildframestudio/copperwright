package dev.copperworks.client;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** El cuerpo del Caballero. Sale tal cual del proyecto de Blockbench: no editar a mano. */
final class KnightGeometry {
	private static final String[] BONES = {
			"body",
			"body/tabard",
			"body/waist",
			"body/waist/chest",
			"body/waist/chest/neck",
			"body/waist/chest/neck/head",
			"body/waist/chest/neck/head/plume_1",
			"body/waist/chest/neck/head/plume_1/plume_2",
			"body/waist/chest/neck/head/plume_1/plume_2/plume_3",
			"body/waist/chest/neck/head/plume_1/plume_2/plume_3/plume_4",
			"body/waist/chest/neck/head/plume_1/plume_2/plume_3/plume_4/plume_5",
			"body/waist/chest/neck/head/plume_1/plume_2/plume_3/plume_4/plume_5/plume_6",
			"body/waist/chest/neck/head/horn_l",
			"body/waist/chest/neck/head/horn_l/horn2_l",
			"body/waist/chest/neck/head/horn_r",
			"body/waist/chest/neck/head/horn_r/horn2_r",
			"body/waist/chest/neck/head/brow_r",
			"body/waist/chest/cape",
			"body/waist/chest/cape/cape_c0_1",
			"body/waist/chest/cape/cape_c0_1/cape_c0_2",
			"body/waist/chest/cape/cape_c0_1/cape_c0_2/cape_c0_3",
			"body/waist/chest/cape/cape_c0_1/cape_c0_2/cape_c0_3/cape_c0_4",
			"body/waist/chest/cape/cape_c1_1",
			"body/waist/chest/cape/cape_c1_1/cape_c1_2",
			"body/waist/chest/cape/cape_c1_1/cape_c1_2/cape_c1_3",
			"body/waist/chest/cape/cape_c1_1/cape_c1_2/cape_c1_3/cape_c1_4",
			"body/waist/chest/cape/cape_c2_1",
			"body/waist/chest/cape/cape_c2_1/cape_c2_2",
			"body/waist/chest/cape/cape_c2_1/cape_c2_2/cape_c2_3",
			"body/waist/chest/cape/cape_c2_1/cape_c2_2/cape_c2_3/cape_c2_4",
			"body/waist/chest/pauldron_l",
			"body/waist/chest/pauldron_l/lames1_l",
			"body/waist/chest/pauldron_l/lames1_l/lames2_l",
			"body/waist/chest/pauldron_l/lames1_l/lames2_l/lames3_l",
			"body/waist/chest/pauldron_l/pspike1_l",
			"body/waist/chest/pauldron_l/pspike2_l",
			"body/waist/chest/arm_l",
			"body/waist/chest/arm_l/forearm_l",
			"body/waist/chest/arm_l/forearm_l/hand_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/thumb_1_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/thumb_1_l/thumb_2_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/fing0_1_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/fing0_1_l/fing0_2_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/fing1_1_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/fing1_1_l/fing1_2_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/fing2_1_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/fing2_1_l/fing2_2_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/fing3_1_l",
			"body/waist/chest/arm_l/forearm_l/hand_l/fing3_1_l/fing3_2_l",
			"body/waist/chest/plate_l",
			"body/waist/chest/pauldron_r",
			"body/waist/chest/pauldron_r/lames1_r",
			"body/waist/chest/pauldron_r/lames1_r/lames2_r",
			"body/waist/chest/pauldron_r/lames1_r/lames2_r/lames3_r",
			"body/waist/chest/pauldron_r/pspike1_r",
			"body/waist/chest/pauldron_r/pspike2_r",
			"body/waist/chest/arm_r",
			"body/waist/chest/arm_r/forearm_r",
			"body/waist/chest/arm_r/forearm_r/hand_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/thumb_1_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/thumb_1_r/thumb_2_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/fing0_1_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/fing0_1_r/fing0_2_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/fing1_1_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/fing1_1_r/fing1_2_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/fing2_1_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/fing2_1_r/fing2_2_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/fing3_1_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/fing3_1_r/fing3_2_r",
			"body/waist/chest/arm_r/forearm_r/hand_r/sword",
			"body/waist/chest/plate_r",
			"body/leg_l",
			"body/leg_l/tasset_l",
			"body/leg_l/shin_l",
			"body/leg_l/shin_l/kspike_l",
			"body/leg_l/shin_l/foot_l",
			"body/leg_l/shin_l/foot_l/toe_l",
			"body/leg_r",
			"body/leg_r/tasset_r",
			"body/leg_r/shin_r",
			"body/leg_r/shin_r/kspike_r",
			"body/leg_r/shin_r/foot_r",
			"body/leg_r/shin_r/foot_r/toe_r",
			"body/fauld" };

	private KnightGeometry() {
	}

	/** Los huesos por nombre. */
	static Map<String, ModelPart> bones(ModelPart root) {
		Map<String, ModelPart> parts = new HashMap<>();
		for (String path : BONES) {
			ModelPart part = root;
			String last = "";
			for (String step : path.split("/")) {
				part = part.getChild(step);
				last = step;
			}
			parts.put(last, part);
		}
		return parts;
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(314, 33).addBox(-3.5F, -1.0F, -2.5F, 7.0F, 3.5F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(366, 33).addBox(-4.0F, -1.5F, -3.0F, 8.0F, 1.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(494, 52).addBox(-1.0F, -2.0F, -3.5F, 2.0F, 2.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -8.0F, 0.0F));

		PartDefinition tabard = body.addOrReplaceChild("tabard", CubeListBuilder.create().texOffs(284, 0).addBox(-2.0F, 0.5F, -0.25F, 4.0F, 13.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(499, 52).addBox(-1.0F, 14.0F, -0.25F, 2.0F, 2.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -2.75F));

		PartDefinition waist = body.addOrReplaceChild("waist", CubeListBuilder.create().texOffs(121, 44).addBox(-1.5F, -4.0F, -1.5F, 3.0F, 4.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(504, 52).addBox(-1.0F, -3.0F, -2.0F, 2.0F, 2.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(356, 52).addBox(-0.5F, -4.0F, 1.5F, 1.0F, 4.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -1.0F, 0.0F));

		PartDefinition chest = waist.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(0, 33).addBox(-4.0F, -4.0F, -3.0F, 8.0F, 4.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(132, 58).addBox(-3.5F, -1.5F, -3.5F, 7.0F, 1.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(308, 0).addBox(-6.0F, -10.0F, -3.5F, 12.0F, 6.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(313, 52).addBox(-1.5F, -8.5F, -4.0F, 3.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(438, 44).addBox(-1.5F, -9.5F, -5.5F, 3.0F, 5.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(22, 52).addBox(-5.0F, -9.5F, 3.5F, 10.0F, 5.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(434, 52).addBox(-0.5F, -8.0F, 4.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(394, 33).addBox(-3.5F, -11.0F, -3.0F, 7.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(243, 52).addBox(-4.0F, -13.0F, 3.0F, 8.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -4.0F, 0.0F, 0.1745F, 0.0F, 0.0F));

		PartDefinition neck = chest.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(261, 52).addBox(-1.5F, -1.5F, -1.5F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -9.0F, 0.0F));

		PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(346, 0).addBox(-2.5F, -5.5F, -3.0F, 5.0F, 6.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(295, 52).addBox(-2.0F, -4.0F, -3.5F, 4.0F, 4.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(100, 58).addBox(-0.5F, 0.0F, -4.5F, 1.0F, 1.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(299, 58).addBox(-0.5F, 1.5F, -5.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(420, 33).addBox(-3.0F, -5.0F, -3.5F, 6.0F, 1.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(130, 52).addBox(-0.5F, -8.0F, -3.0F, 1.0F, 2.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(377, 52).addBox(-2.5F, -2.5F, 3.0F, 5.0F, 3.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(168, 44).addBox(2.5F, -2.5F, -3.5F, 0.5F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(116, 58).addBox(2.5F, 1.5F, -3.5F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(177, 44).addBox(-3.0F, -2.5F, -3.5F, 0.5F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(128, 58).addBox(-3.0F, 1.5F, -3.5F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, -0.2094F, 0.0F, 0.0F));

		PartDefinition plume_1 = head.addOrReplaceChild("plume_1", CubeListBuilder.create().texOffs(107, 52).addBox(-1.5F, -3.0F, -1.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.5F, 1.5F, -0.7854F, 0.0F, 0.0F));

		PartDefinition plume_2 = plume_1.addOrReplaceChild("plume_2", CubeListBuilder.create().texOffs(34, 44).addBox(-2.0F, -4.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -3.0F, 0.0F, -1.0472F, 0.0F, 0.0F));

		PartDefinition plume_3 = plume_2.addOrReplaceChild("plume_3", CubeListBuilder.create().texOffs(338, 33).addBox(-2.5F, -6.0F, -1.5F, 5.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -4.0F, 0.0F, -1.2566F, 0.0F, 0.0F));

		PartDefinition plume_4 = plume_3.addOrReplaceChild("plume_4", CubeListBuilder.create().texOffs(244, 0).addBox(-2.0F, -10.0F, -2.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -6.0F, 0.0F, 0.2094F, 0.0F, 0.0F));

		PartDefinition plume_5 = plume_4.addOrReplaceChild("plume_5", CubeListBuilder.create().texOffs(174, 0).addBox(-1.5F, -12.0F, -1.5F, 3.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -10.0F, 0.0F, 0.0698F, 0.0F, 0.0F));

		PartDefinition plume_6 = plume_5.addOrReplaceChild("plume_6", CubeListBuilder.create().texOffs(293, 0).addBox(-1.0F, -12.0F, -1.0F, 2.0F, 12.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -12.0F, 0.0F, 0.0698F, 0.0F, 0.0F));

		PartDefinition horn_l = head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(186, 52).addBox(-0.5F, -4.0F, -0.5F, 1.5F, 4.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, -3.0F, 0.0F, -0.6109F, 0.0F, 0.2618F));

		PartDefinition horn2_l = horn_l.addOrReplaceChild("horn2_l", CubeListBuilder.create().texOffs(359, 52).addBox(0.0F, -3.5F, -0.5F, 0.5F, 3.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(456, 52).addBox(0.0F, -6.5F, -0.5F, 0.5F, 3.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -4.0F, 0.5F, -0.5236F, 0.0F, 0.0F));

		PartDefinition horn_r = head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(198, 52).addBox(-1.0F, -4.0F, -0.5F, 1.5F, 4.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, -3.0F, 0.0F, -0.6109F, 0.0F, -0.2618F));

		PartDefinition horn2_r = horn_r.addOrReplaceChild("horn2_r", CubeListBuilder.create().texOffs(362, 52).addBox(-0.5F, -3.5F, -0.5F, 0.5F, 3.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(460, 52).addBox(-0.5F, -6.5F, -0.5F, 0.5F, 3.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -4.0F, 0.5F, -0.5236F, 0.0F, 0.0F));

		PartDefinition brow_r = head.addOrReplaceChild("brow_r", CubeListBuilder.create(), PartPose.offsetAndRotation(-0.5F, -3.0F, -4.0F, 0.0F, 0.0F, 0.3491F));

		PartDefinition cape = chest.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(208, 52).addBox(-8.0F, -1.0F, -0.75F, 16.0F, 3.5F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -10.0F, 5.25F, -0.0349F, 0.0F, 0.0F));

		PartDefinition cape_c0_1 = cape.addOrReplaceChild("cape_c0_1", CubeListBuilder.create().texOffs(107, 33).addBox(0.0F, 0.0F, 0.0F, 6.5F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.5F, 0.0F, 0.25F, 0.0F, 0.0698F, 0.0F));

		PartDefinition cape_c0_2 = cape_c0_1.addOrReplaceChild("cape_c0_2", CubeListBuilder.create().texOffs(121, 33).addBox(0.0F, 0.0F, 0.0F, 6.5F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0524F, 0.0F, 0.0F));

		PartDefinition cape_c0_3 = cape_c0_2.addOrReplaceChild("cape_c0_3", CubeListBuilder.create().texOffs(135, 33).addBox(0.0F, 0.0F, 0.0F, 6.5F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0349F, 0.0F, 0.0F));

		PartDefinition cape_c0_4 = cape_c0_3.addOrReplaceChild("cape_c0_4", CubeListBuilder.create().texOffs(205, 33).addBox(4.5F, 0.0F, 0.0F, 2.0F, 10.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(186, 44).addBox(2.0F, 0.0F, 0.0F, 2.5F, 7.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(304, 33).addBox(0.0F, 0.0F, 0.0F, 2.0F, 9.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 10.0F, 0.0F));

		PartDefinition cape_c1_1 = cape.addOrReplaceChild("cape_c1_1", CubeListBuilder.create().texOffs(62, 33).addBox(-3.5F, 0.0F, -0.25F, 7.0F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition cape_c1_2 = cape_c1_1.addOrReplaceChild("cape_c1_2", CubeListBuilder.create().texOffs(77, 33).addBox(-3.5F, 0.0F, -0.25F, 7.0F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0524F, 0.0F, 0.0F));

		PartDefinition cape_c1_3 = cape_c1_2.addOrReplaceChild("cape_c1_3", CubeListBuilder.create().texOffs(92, 33).addBox(-3.5F, 0.0F, -0.25F, 7.0F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0349F, 0.0F, 0.0F));

		PartDefinition cape_c1_4 = cape_c1_3.addOrReplaceChild("cape_c1_4", CubeListBuilder.create().texOffs(354, 33).addBox(1.0F, 0.0F, -0.25F, 2.5F, 8.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(210, 33).addBox(-1.0F, 0.0F, -0.25F, 2.0F, 10.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(470, 44).addBox(-3.5F, 0.0F, -0.25F, 2.5F, 6.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 10.0F, 0.0F));

		PartDefinition cape_c2_1 = cape.addOrReplaceChild("cape_c2_1", CubeListBuilder.create().texOffs(149, 33).addBox(-6.5F, 0.0F, 0.0F, 6.5F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.5F, 0.0F, 0.25F, 0.0F, -0.0698F, 0.0F));

		PartDefinition cape_c2_2 = cape_c2_1.addOrReplaceChild("cape_c2_2", CubeListBuilder.create().texOffs(163, 33).addBox(-6.5F, 0.0F, 0.0F, 6.5F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0524F, 0.0F, 0.0F));

		PartDefinition cape_c2_3 = cape_c2_2.addOrReplaceChild("cape_c2_3", CubeListBuilder.create().texOffs(177, 33).addBox(-6.5F, 0.0F, 0.0F, 6.5F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0349F, 0.0F, 0.0F));

		PartDefinition cape_c2_4 = cape_c2_3.addOrReplaceChild("cape_c2_4", CubeListBuilder.create().texOffs(309, 33).addBox(-2.0F, 0.0F, 0.0F, 2.0F, 9.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(192, 44).addBox(-4.5F, 0.0F, 0.0F, 2.5F, 7.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(215, 33).addBox(-6.5F, 0.0F, 0.0F, 2.0F, 10.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 10.0F, 0.0F));

		PartDefinition pauldron_l = chest.addOrReplaceChild("pauldron_l", CubeListBuilder.create().texOffs(220, 33).addBox(-2.0F, -2.0F, -4.0F, 6.0F, 2.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(147, 58).addBox(-1.0F, -3.0F, -0.5F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.0F, -8.0F, 0.0F, 0.0F, 0.0F, 0.2618F));

		PartDefinition lames1_l = pauldron_l.addOrReplaceChild("lames1_l", CubeListBuilder.create().texOffs(446, 33).addBox(0.0F, 0.0F, -3.5F, 6.0F, 1.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(476, 52).addBox(6.0F, 0.0F, -1.0F, 1.5F, 1.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 0.0F, 0.0F, 0.0F, 0.0F, 0.1571F));

		PartDefinition lames2_l = lames1_l.addOrReplaceChild("lames2_l", CubeListBuilder.create().texOffs(208, 44).addBox(0.0F, 0.0F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(277, 58).addBox(6.0F, 0.0F, -0.5F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 1.0F, 0.0F, 0.0F, 0.0F, 0.1571F));

		PartDefinition lames3_l = lames2_l.addOrReplaceChild("lames3_l", CubeListBuilder.create().texOffs(476, 44).addBox(0.0F, 0.0F, -2.5F, 6.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(249, 58).addBox(6.0F, 0.0F, -0.5F, 1.5F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 1.0F, 0.0F, 0.0F, 0.0F, 0.1571F));

		PartDefinition pspike1_l = pauldron_l.addOrReplaceChild("pspike1_l", CubeListBuilder.create().texOffs(348, 52).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(454, 52).addBox(0.0F, -7.0F, 0.0F, 0.5F, 3.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, -2.0F, -0.5F, 0.0F, 0.0F, 0.4363F));

		PartDefinition pspike2_l = pauldron_l.addOrReplaceChild("pspike2_l", CubeListBuilder.create().texOffs(438, 52).addBox(-0.5F, -2.5F, -0.5F, 1.0F, 2.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -2.0F, 1.0F, 0.2094F, 0.0F, 0.1745F));

		PartDefinition arm_l = chest.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(65, 44).addBox(-1.5F, -1.0F, -2.0F, 3.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(138, 52).addBox(1.5F, -0.5F, -1.5F, 0.5F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(400, 44).addBox(-1.0F, 3.0F, -1.5F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(376, 44).addBox(0.0F, 3.5F, -2.0F, 2.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.5F, -7.0F, 0.0F, 0.0F, 0.0F, -0.0698F));

		PartDefinition forearm_l = arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create().texOffs(79, 52).addBox(-1.5F, -0.5F, -2.0F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(406, 52).addBox(-0.5F, -0.5F, 2.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(289, 58).addBox(-0.5F, 0.0F, 3.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(145, 52).addBox(2.0F, -1.0F, -1.5F, 0.5F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(276, 33).addBox(-1.5F, 1.5F, -2.0F, 3.0F, 5.5F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(43, 52).addBox(-2.0F, 2.0F, -2.5F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(328, 52).addBox(1.5F, 3.0F, -0.5F, 1.5F, 3.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(298, 44).addBox(-2.5F, 7.0F, -2.5F, 5.0F, 1.5F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 7.0F, 0.0F, -0.1745F, 0.0F, 0.0F));

		PartDefinition hand_l = forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create().texOffs(79, 44).addBox(-1.5F, 1.0F, -2.0F, 3.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(420, 44).addBox(1.5F, 1.5F, -2.0F, 0.5F, 3.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(119, 52).addBox(-1.5F, 5.0F, -2.0F, 1.5F, 1.5F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 7.5F, 0.0F));

		PartDefinition thumb_1_l = hand_l.addOrReplaceChild("thumb_1_l", CubeListBuilder.create().texOffs(442, 52).addBox(-0.25F, 0.0F, -0.75F, 0.5F, 2.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(-1.75F, 3.0F, -1.25F));

		PartDefinition thumb_2_l = thumb_1_l.addOrReplaceChild("thumb_2_l", CubeListBuilder.create().texOffs(108, 58).addBox(-0.25F, 0.0F, -0.75F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 2.0F, 0.0F));

		PartDefinition fing0_1_l = hand_l.addOrReplaceChild("fing0_1_l", CubeListBuilder.create().texOffs(0, 58).addBox(-0.75F, 0.0F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.75F, 5.0F, -1.5F));

		PartDefinition fing0_2_l = fing0_1_l.addOrReplaceChild("fing0_2_l", CubeListBuilder.create().texOffs(185, 58).addBox(-2.25F, 0.0F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.5F, 0.0F));

		PartDefinition fing1_1_l = hand_l.addOrReplaceChild("fing1_1_l", CubeListBuilder.create().texOffs(5, 58).addBox(-0.75F, 0.0F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.75F, 5.0F, -0.5F));

		PartDefinition fing1_2_l = fing1_1_l.addOrReplaceChild("fing1_2_l", CubeListBuilder.create().texOffs(193, 58).addBox(-2.25F, 0.0F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.5F, 0.0F));

		PartDefinition fing2_1_l = hand_l.addOrReplaceChild("fing2_1_l", CubeListBuilder.create().texOffs(10, 58).addBox(-0.75F, 0.0F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.75F, 5.0F, 0.5F));

		PartDefinition fing2_2_l = fing2_1_l.addOrReplaceChild("fing2_2_l", CubeListBuilder.create().texOffs(201, 58).addBox(-2.25F, 0.0F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.5F, 0.0F));

		PartDefinition fing3_1_l = hand_l.addOrReplaceChild("fing3_1_l", CubeListBuilder.create().texOffs(15, 58).addBox(-0.75F, 0.0F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.75F, 5.0F, 1.5F));

		PartDefinition fing3_2_l = fing3_1_l.addOrReplaceChild("fing3_2_l", CubeListBuilder.create().texOffs(209, 58).addBox(-2.25F, 0.0F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.5F, 0.0F));

		PartDefinition plate_l = chest.addOrReplaceChild("plate_l", CubeListBuilder.create().texOffs(133, 44).addBox(0.0F, -0.5F, -0.5F, 5.0F, 7.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(167, 58).addBox(0.0F, 6.5F, 0.0F, 4.0F, 1.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -10.0F, -4.0F, 0.0F, -0.2618F, 0.0F));

		PartDefinition pauldron_r = chest.addOrReplaceChild("pauldron_r", CubeListBuilder.create().texOffs(248, 33).addBox(-4.0F, -2.0F, -4.0F, 6.0F, 2.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(157, 58).addBox(-3.0F, -3.0F, -0.5F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.0F, -8.0F, 0.0F, 0.0F, 0.0F, -0.2618F));

		PartDefinition lames1_r = pauldron_r.addOrReplaceChild("lames1_r", CubeListBuilder.create().texOffs(472, 33).addBox(-6.0F, 0.0F, -3.5F, 6.0F, 1.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(482, 52).addBox(-7.5F, 0.0F, -1.0F, 1.5F, 1.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.1571F));

		PartDefinition lames2_r = lames1_r.addOrReplaceChild("lames2_r", CubeListBuilder.create().texOffs(232, 44).addBox(-6.0F, 0.0F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(283, 58).addBox(-8.0F, 0.0F, -0.5F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 1.0F, 0.0F, 0.0F, 0.0F, -0.1571F));

		PartDefinition lames3_r = lames2_r.addOrReplaceChild("lames3_r", CubeListBuilder.create().texOffs(0, 52).addBox(-6.0F, 0.0F, -2.5F, 6.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(263, 58).addBox(-7.0F, 0.0F, -0.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 1.0F, 0.0F, 0.0F, 0.0F, -0.1571F));

		PartDefinition pspike1_r = pauldron_r.addOrReplaceChild("pspike1_r", CubeListBuilder.create().texOffs(352, 52).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(458, 52).addBox(-0.5F, -7.0F, 0.0F, 0.5F, 3.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, -2.0F, -0.5F, 0.0F, 0.0F, -0.4363F));

		PartDefinition pspike2_r = pauldron_r.addOrReplaceChild("pspike2_r", CubeListBuilder.create().texOffs(446, 52).addBox(-0.5F, -2.5F, -0.5F, 1.0F, 2.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -2.0F, 1.0F, 0.2094F, 0.0F, -0.1745F));

		PartDefinition arm_r = chest.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(93, 44).addBox(-1.5F, -1.0F, -2.0F, 3.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(159, 52).addBox(-2.0F, -0.5F, -1.5F, 0.5F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(410, 44).addBox(-1.0F, 3.0F, -1.5F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(388, 44).addBox(-2.0F, 3.5F, -2.0F, 2.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.5F, -7.0F, 0.0F, 0.0F, 0.0F, 0.0698F));

		PartDefinition forearm_r = arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create().texOffs(93, 52).addBox(-1.5F, -0.5F, -2.0F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(420, 52).addBox(-0.5F, -0.5F, 2.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(294, 58).addBox(-0.5F, 0.0F, 3.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(166, 52).addBox(-2.5F, -1.0F, -1.5F, 0.5F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(290, 33).addBox(-1.5F, 1.5F, -2.0F, 3.0F, 5.5F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(61, 52).addBox(-2.0F, 2.0F, -2.5F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(338, 52).addBox(-3.0F, 3.0F, -0.5F, 1.5F, 3.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(318, 44).addBox(-2.5F, 7.0F, -2.5F, 5.0F, 1.5F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 7.0F, 0.0F, -0.2618F, 0.0F, 0.0F));

		PartDefinition hand_r = forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create().texOffs(107, 44).addBox(-1.5F, 1.0F, -2.0F, 3.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(429, 44).addBox(-2.0F, 1.5F, -2.0F, 0.5F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 7.5F, 0.0F));

		PartDefinition thumb_1_r = hand_r.addOrReplaceChild("thumb_1_r", CubeListBuilder.create().texOffs(450, 52).addBox(-0.25F, 0.0F, -0.75F, 0.5F, 2.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(1.75F, 3.0F, -1.25F));

		PartDefinition thumb_2_r = thumb_1_r.addOrReplaceChild("thumb_2_r", CubeListBuilder.create().texOffs(120, 58).addBox(-0.25F, 0.0F, -0.75F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 2.0F, 0.0F));

		PartDefinition fing0_1_r = hand_r.addOrReplaceChild("fing0_1_r", CubeListBuilder.create().texOffs(25, 58).addBox(-0.75F, 0.0F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-0.75F, 5.0F, -1.5F));

		PartDefinition fing0_2_r = fing0_1_r.addOrReplaceChild("fing0_2_r", CubeListBuilder.create().texOffs(217, 58).addBox(-0.75F, 0.0F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.5F, 0.0F));

		PartDefinition fing1_1_r = hand_r.addOrReplaceChild("fing1_1_r", CubeListBuilder.create().texOffs(30, 58).addBox(-0.75F, 0.0F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-0.75F, 5.0F, -0.5F));

		PartDefinition fing1_2_r = fing1_1_r.addOrReplaceChild("fing1_2_r", CubeListBuilder.create().texOffs(225, 58).addBox(-0.75F, 0.0F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.5F, 0.0F));

		PartDefinition fing2_1_r = hand_r.addOrReplaceChild("fing2_1_r", CubeListBuilder.create().texOffs(35, 58).addBox(-0.75F, 0.0F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-0.75F, 5.0F, 0.5F));

		PartDefinition fing2_2_r = fing2_1_r.addOrReplaceChild("fing2_2_r", CubeListBuilder.create().texOffs(233, 58).addBox(-0.75F, 0.0F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.5F, 0.0F));

		PartDefinition fing3_1_r = hand_r.addOrReplaceChild("fing3_1_r", CubeListBuilder.create().texOffs(40, 58).addBox(-0.75F, 0.0F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-0.75F, 5.0F, 1.5F));

		PartDefinition fing3_2_r = fing3_1_r.addOrReplaceChild("fing3_2_r", CubeListBuilder.create().texOffs(241, 58).addBox(-0.75F, 0.0F, -0.5F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 1.5F, 0.0F));

		PartDefinition sword = hand_r.addOrReplaceChild("sword", CubeListBuilder.create().texOffs(468, 0).addBox(-0.75F, -0.75F, -6.0F, 1.5F, 1.5F, 8.5F, new CubeDeformation(0.0F))
		.texOffs(304, 52).addBox(-1.25F, -1.25F, 2.5F, 2.5F, 2.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(488, 52).addBox(-0.25F, -0.25F, 4.0F, 0.5F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(301, 0).addBox(-1.25F, -6.25F, -7.0F, 2.5F, 12.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(388, 52).addBox(-1.25F, -6.75F, -9.0F, 2.5F, 1.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(397, 52).addBox(-1.25F, 5.25F, -9.0F, 2.5F, 1.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(157, 44).addBox(-1.75F, -2.75F, -7.5F, 3.5F, 5.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(365, 52).addBox(-2.25F, -1.25F, -8.0F, 4.5F, 2.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(97, 0).addBox(-0.75F, -3.25F, -20.0F, 1.0F, 6.5F, 12.5F, new CubeDeformation(0.0F))
		.texOffs(67, 0).addBox(-0.75F, -2.75F, -34.0F, 1.0F, 5.5F, 14.0F, new CubeDeformation(0.0F))
		.texOffs(124, 0).addBox(-0.75F, -2.25F, -46.0F, 1.0F, 4.5F, 12.0F, new CubeDeformation(0.0F))
		.texOffs(368, 0).addBox(-0.75F, -3.75F, -19.5F, 1.0F, 0.5F, 11.5F, new CubeDeformation(0.0F))
		.texOffs(186, 0).addBox(-0.75F, -3.25F, -33.5F, 1.0F, 0.5F, 13.5F, new CubeDeformation(0.0F))
		.texOffs(393, 0).addBox(-0.75F, -2.75F, -45.5F, 1.0F, 0.5F, 11.5F, new CubeDeformation(0.0F))
		.texOffs(418, 0).addBox(-0.75F, 3.25F, -19.5F, 1.0F, 0.5F, 11.5F, new CubeDeformation(0.0F))
		.texOffs(215, 0).addBox(-0.75F, 2.75F, -33.5F, 1.0F, 0.5F, 13.5F, new CubeDeformation(0.0F))
		.texOffs(443, 0).addBox(-0.75F, 2.25F, -45.5F, 1.0F, 0.5F, 11.5F, new CubeDeformation(0.0F))
		.texOffs(0, 0).addBox(-1.25F, -0.75F, -40.0F, 2.0F, 1.5F, 31.5F, new CubeDeformation(0.0F))
		.texOffs(462, 44).addBox(-0.75F, -1.75F, -49.0F, 1.0F, 3.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(321, 52).addBox(-0.75F, -1.25F, -51.5F, 1.0F, 2.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(50, 58).addBox(-0.75F, -0.75F, -53.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(55, 58).addBox(-0.75F, -5.25F, -18.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(303, 58).addBox(-0.75F, -4.25F, -16.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(60, 58).addBox(-0.75F, -5.25F, -13.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(307, 58).addBox(-0.75F, -4.25F, -11.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(65, 58).addBox(-0.75F, -4.75F, -32.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(311, 58).addBox(-0.75F, -3.75F, -30.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(70, 58).addBox(-0.75F, -4.75F, -27.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(315, 58).addBox(-0.75F, -3.75F, -25.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(75, 58).addBox(-0.75F, -4.75F, -22.5F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(319, 58).addBox(-0.75F, -3.75F, -21.0F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(80, 58).addBox(-0.75F, 3.75F, -16.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(323, 58).addBox(-0.75F, 3.75F, -14.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(85, 58).addBox(-0.75F, 3.75F, -11.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(327, 58).addBox(-0.75F, 3.75F, -9.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(90, 58).addBox(-0.75F, 3.25F, -30.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(331, 58).addBox(-0.75F, 3.25F, -28.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(95, 58).addBox(-0.75F, 3.25F, -25.0F, 1.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(335, 58).addBox(-0.75F, 3.25F, -23.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.75F, 5.75F, 0.0F, 0.5236F, 0.0F, 0.0F));

		PartDefinition plate_r = chest.addOrReplaceChild("plate_r", CubeListBuilder.create().texOffs(145, 44).addBox(-5.0F, -0.5F, -0.5F, 5.0F, 7.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(176, 58).addBox(-4.0F, 6.5F, 0.0F, 4.0F, 1.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -10.0F, -4.0F, 0.0F, 0.2618F, 0.0F));

		PartDefinition leg_l = body.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(260, 0).addBox(-1.5F, -0.5F, -1.5F, 3.0F, 11.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(333, 52).addBox(2.0F, 2.5F, -1.0F, 0.5F, 2.5F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(2.5F, 1.0F, 0.0F));

		PartDefinition tasset_l = leg_l.addOrReplaceChild("tasset_l", CubeListBuilder.create().texOffs(446, 44).addBox(-1.5F, 0.0F, 0.0F, 3.5F, 6.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(413, 52).addBox(-1.5F, 5.5F, -0.5F, 3.0F, 3.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(191, 33).addBox(1.5F, 0.0F, 0.5F, 0.5F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -2.0F, 0.1396F, 0.0F, 0.1047F));

		PartDefinition shin_l = leg_l.addOrReplaceChild("shin_l", CubeListBuilder.create().texOffs(0, 44).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 3.0F, 4.5F, new CubeDeformation(0.0F))
		.texOffs(152, 52).addBox(2.0F, -0.5F, -1.5F, 0.5F, 2.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(150, 0).addBox(-1.5F, 1.5F, -1.5F, 3.0F, 13.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(492, 0).addBox(-1.5F, 2.5F, -2.0F, 3.0F, 11.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(198, 44).addBox(-1.0F, 4.5F, 1.5F, 2.0F, 7.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(360, 33).addBox(1.5F, 4.5F, -0.5F, 0.5F, 8.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 10.5F, 0.0F));

		PartDefinition kspike_l = shin_l.addOrReplaceChild("kspike_l", CubeListBuilder.create().texOffs(180, 52).addBox(-0.5F, -2.5F, -2.0F, 1.0F, 3.5F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.5F, -2.5F, 0.3491F, 0.0F, 0.0F));

		PartDefinition foot_l = shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(28, 33).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 6.0F, 4.5F, new CubeDeformation(0.0F))
		.texOffs(256, 44).addBox(-2.5F, -1.5F, -3.0F, 5.0F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(338, 44).addBox(-2.0F, 5.0F, -3.0F, 4.0F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(112, 58).addBox(-0.5F, 4.0F, 2.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 14.5F, 0.0F));

		PartDefinition toe_l = foot_l.addOrReplaceChild("toe_l", CubeListBuilder.create().texOffs(273, 52).addBox(-1.5F, -1.0F, -2.5F, 3.0F, 2.0F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(462, 52).addBox(-1.0F, -0.5F, -4.0F, 2.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(20, 58).addBox(-0.5F, 0.0F, -5.5F, 1.0F, 1.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 5.0F, -3.0F));

		PartDefinition leg_r = body.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(272, 0).addBox(-1.5F, -0.5F, -1.5F, 3.0F, 11.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(343, 52).addBox(-2.5F, 2.5F, -1.0F, 0.5F, 2.5F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-2.5F, 1.0F, 0.0F));

		PartDefinition tasset_r = leg_r.addOrReplaceChild("tasset_r", CubeListBuilder.create().texOffs(454, 44).addBox(-2.0F, 0.0F, 0.0F, 3.5F, 6.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(427, 52).addBox(-1.5F, 5.5F, -0.5F, 3.0F, 3.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(198, 33).addBox(-2.0F, 0.0F, 0.5F, 0.5F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -2.0F, 0.1396F, 0.0F, -0.1047F));

		PartDefinition shin_r = leg_r.addOrReplaceChild("shin_r", CubeListBuilder.create().texOffs(17, 44).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 3.0F, 4.5F, new CubeDeformation(0.0F))
		.texOffs(173, 52).addBox(-2.5F, -0.5F, -1.5F, 0.5F, 2.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(162, 0).addBox(-1.5F, 1.5F, -1.5F, 3.0F, 13.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(499, 0).addBox(-1.5F, 2.5F, -2.0F, 3.0F, 11.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(203, 44).addBox(-1.0F, 4.5F, 1.5F, 2.0F, 7.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(363, 33).addBox(-2.0F, 4.5F, -0.5F, 0.5F, 8.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 10.5F, 0.0F));

		PartDefinition kspike_r = shin_r.addOrReplaceChild("kspike_r", CubeListBuilder.create().texOffs(192, 52).addBox(-0.5F, -2.5F, -2.0F, 1.0F, 3.5F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.5F, -2.5F, 0.3491F, 0.0F, 0.0F));

		PartDefinition foot_r = shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(45, 33).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 6.0F, 4.5F, new CubeDeformation(0.0F))
		.texOffs(277, 44).addBox(-2.5F, -1.5F, -3.0F, 5.0F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(357, 44).addBox(-2.0F, 5.0F, -3.0F, 4.0F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(124, 58).addBox(-0.5F, 4.0F, 2.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 14.5F, 0.0F));

		PartDefinition toe_r = foot_r.addOrReplaceChild("toe_r", CubeListBuilder.create().texOffs(284, 52).addBox(-1.5F, -1.0F, -2.5F, 3.0F, 2.0F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(469, 52).addBox(-1.0F, -0.5F, -4.0F, 2.0F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(45, 58).addBox(-0.5F, 0.0F, -5.5F, 1.0F, 1.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 5.0F, -3.0F));

		PartDefinition fauld = body.addOrReplaceChild("fauld", CubeListBuilder.create().texOffs(50, 44).addBox(-3.5F, 0.0F, -0.25F, 7.0F, 7.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 2.75F));

		return LayerDefinition.create(meshdefinition, 512, 512);
	}
}
