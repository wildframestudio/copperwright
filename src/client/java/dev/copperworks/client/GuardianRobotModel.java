package dev.copperworks.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.copperworks.CopperWorks;
import dev.copperworks.entity.GuardianRobot;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Robot guardián. La geometría es la exportada de Blockbench y las animaciones se leen tal cual de
 * assets/copperworks/animations/guardian.animation.json.
 */
public class GuardianRobotModel extends EntityModel<GuardianRobotModel.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(CopperWorks.id("guardian_robot"), "main");

	public static class State extends LivingEntityRenderState implements dev.copperworks.client.paint.PaintLayer.State {
		net.minecraft.world.item.DyeColor paint;

		@Override
		public net.minecraft.world.item.DyeColor paint() {
			return paint;
		}

		public int stage;
		public boolean fighting;
		public boolean covering;
		/** Fase de la base (0 fuera) y segundos que lleva en ella. */
		public int dock;
		public float dockTime;
		public float attackTime = -1f;
		public float dischargeTime = -1f;
		public float waveTime = -1f;
		public float pokeTime = -1f;
		public float angryTime = -1f;
		public float brokenTime = -1f;
		public float reviveTime = -1f;
	}

	private static final float STOOPED_SIZE = 0.68f;
	private static final float SEATED_SIZE = 0.85f;
	private static final String[][] BONES = {
			{ "body" }, { "body", "gear" }, { "body", "coil" }, { "body", "head" }, { "body", "head", "visor" }, { "body", "pauldron_l" }, { "body", "arm_l" }, { "body", "arm_l", "forearm_l" }, { "body", "arm_l", "forearm_l", "hand_l" }, { "body", "arm_l", "forearm_l", "hand_l", "shield" }, { "body", "leg_l" }, { "body", "leg_l", "shin_l" }, { "body", "leg_l", "shin_l", "foot_l" }, { "body", "pauldron_r" }, { "body", "arm_r" }, { "body", "arm_r", "forearm_r" }, { "body", "arm_r", "forearm_r", "hand_r" }, { "body", "arm_r", "forearm_r", "hand_r", "hammer" }, { "body", "leg_r" }, { "body", "leg_r", "shin_r" }, { "body", "leg_r", "shin_r", "foot_r" } };
	/** El brazo del escudo: se queda en alto aunque vaya andando a cubrir a alguien. */
	private static final List<String> SHIELD_ARM = List.of("arm_l", "forearm_l", "hand_l", "shield", "pauldron_l");

	private final Map<String, ModelPart> parts = new HashMap<>();

	public GuardianRobotModel(ModelPart root) {
		super(root);
		for (String[] path : BONES) {
			ModelPart part = root;
			for (String name : path) {
				part = part.getChild(name);
			}
			parts.put(path[path.length - 1], part);
		}
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 29).addBox(-3.5F, -1.0F, -2.0F, 7.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(26, 49).addBox(-1.5F, 0.0F, -2.5F, 3.0F, 2.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(98, 45).addBox(-3.5F, 0.0F, 2.5F, 7.0F, 2.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(34, 35).addBox(-1.5F, -2.5F, -1.5F, 3.0F, 1.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(53, 52).addBox(-1.5F, -2.5F, -2.0F, 3.0F, 1.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(19, 13).addBox(-4.5F, -4.5F, -2.75F, 9.0F, 2.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(94, 13).addBox(-4.75F, -3.5F, -3.0F, 9.5F, 0.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(15, 0).addBox(-6.0F, -9.5F, -3.5F, 12.0F, 5.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(45, 40).addBox(-5.0F, -9.0F, -4.0F, 10.0F, 3.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(110, 49).addBox(-4.0F, -4.5F, -3.25F, 8.0F, 1.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(83, 49).addBox(-1.0F, -8.0F, -4.5F, 2.0F, 2.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(22, 29).addBox(-2.5F, -10.0F, -2.5F, 5.0F, 0.5F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(92, 52).addBox(3.5F, -9.0F, -4.5F, 1.0F, 1.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(95, 52).addBox(-4.5F, -9.0F, -4.5F, 1.0F, 1.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(0, 35).addBox(-5.0F, -9.0F, 3.5F, 10.0F, 4.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 14.5F, 0.0F));

		PartDefinition gear = body.addOrReplaceChild("gear", CubeListBuilder.create().texOffs(44, 45).addBox(-1.5F, -1.5F, -0.25F, 3.0F, 3.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(98, 52).addBox(-0.5F, -0.5F, -0.75F, 1.0F, 1.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -1.5F, 2.75F));

		PartDefinition coil = body.addOrReplaceChild("coil", CubeListBuilder.create().texOffs(21, 35).addBox(-3.0F, -2.0F, -2.0F, 6.0F, 4.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(100, 22).addBox(-1.25F, -3.5F, -0.5F, 2.5F, 5.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(66, 40).addBox(-2.0F, 1.0F, -1.25F, 4.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(80, 40).addBox(-2.0F, -0.5F, -1.25F, 4.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(94, 40).addBox(-2.0F, -2.0F, -1.25F, 4.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(108, 40).addBox(-1.75F, -4.5F, -1.0F, 3.5F, 1.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(12, 45).addBox(-1.0F, -6.0F, -0.5F, 2.0F, 1.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(51, 45).addBox(2.5F, 1.5F, -1.5F, 1.0F, 1.0F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(58, 45).addBox(-3.5F, 1.5F, -1.5F, 1.0F, 1.0F, 2.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -6.5F, 6.0F));

		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 45).addBox(-1.5F, -1.0F, -1.5F, 3.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(53, 0).addBox(-3.0F, -4.5F, -3.0F, 6.0F, 4.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(74, 29).addBox(-0.5F, -5.0F, -3.0F, 1.0F, 0.5F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(0, 52).addBox(-2.5F, -1.5F, -3.5F, 5.0F, 1.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(109, 22).addBox(3.0F, -3.5F, -2.5F, 0.5F, 3.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(118, 22).addBox(-3.5F, -3.5F, -2.5F, 0.5F, 3.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(11, 52).addBox(-2.5F, -2.0F, 3.0F, 5.0F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(105, 52).addBox(-3.25F, -3.5F, -3.75F, 6.5F, 0.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -10.0F, 0.0F));

		PartDefinition visor = head.addOrReplaceChild("visor", CubeListBuilder.create().texOffs(22, 52).addBox(-2.5F, -0.75F, -0.25F, 5.0F, 1.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -2.25F, -3.25F));

		PartDefinition pauldron_l = body.addOrReplaceChild("pauldron_l", CubeListBuilder.create().texOffs(97, 0).addBox(-1.5F, -3.0F, -3.0F, 3.5F, 2.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(38, 22).addBox(-1.25F, -0.5F, -2.75F, 3.5F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(42, 29).addBox(-0.5F, 0.5F, -2.5F, 3.0F, 0.5F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(7.5F, -7.5F, 0.0F));

		PartDefinition arm_l = body.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(87, 29).addBox(-1.0F, -1.0F, -1.5F, 2.0F, 2.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(112, 35).addBox(-1.0F, 1.5F, -1.25F, 2.0F, 2.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(84, 52).addBox(-0.75F, 1.5F, -1.75F, 1.5F, 1.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(7.5F, -7.5F, 0.0F));

		PartDefinition forearm_l = arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create().texOffs(46, 35).addBox(-1.25F, -1.0F, -1.5F, 2.5F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(0, 40).addBox(-1.0F, 1.25F, -1.25F, 2.0F, 2.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(47, 49).addBox(-1.25F, 1.25F, -1.75F, 2.5F, 2.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(86, 45).addBox(1.0F, 1.25F, -0.75F, 0.5F, 2.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(102, 49).addBox(1.0F, -1.25F, -0.25F, 0.5F, 2.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.25F, 0.0F));

		PartDefinition hand_l = forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create().texOffs(65, 45).addBox(-0.75F, -1.0F, -1.0F, 1.5F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(57, 35).addBox(-1.25F, 1.0F, -1.5F, 2.5F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(53, 49).addBox(-1.0F, 1.5F, -2.25F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(88, 49).addBox(-1.75F, 0.5F, -2.0F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.75F, 0.0F));

		PartDefinition shield = hand_l.addOrReplaceChild("shield", CubeListBuilder.create().texOffs(119, 52).addBox(-1.5F, -0.25F, -0.25F, 3.0F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(101, 52).addBox(1.5F, -0.75F, -0.5F, 0.5F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(103, 52).addBox(-2.0F, -0.75F, -0.5F, 0.5F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(0, 0).addBox(-2.0F, -7.25F, -1.5F, 6.5F, 12.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(79, 45).addBox(-0.25F, -2.75F, -2.0F, 3.0F, 3.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 2.25F, -1.75F));

		PartDefinition leg_l = body.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(74, 22).addBox(-1.5F, 0.0F, -1.75F, 3.0F, 3.0F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(60, 52).addBox(-1.25F, 1.5F, -2.25F, 3.0F, 1.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(107, 29).addBox(1.5F, 0.5F, -1.5F, 0.5F, 2.5F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(3.0F, 0.0F, 0.0F));

		PartDefinition shin_l = leg_l.addOrReplaceChild("shin_l", CubeListBuilder.create().texOffs(9, 40).addBox(-1.0F, -1.0F, -1.25F, 2.0F, 2.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(59, 49).addBox(-1.0F, -1.0F, -2.25F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(68, 35).addBox(-1.25F, 1.5F, -1.5F, 2.5F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(74, 52).addBox(-1.0F, 2.0F, -2.0F, 2.0F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(96, 49).addBox(1.25F, 1.5F, -0.5F, 0.5F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(104, 49).addBox(1.25F, -0.5F, -0.25F, 0.5F, 2.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 3.5F, 0.0F));

		PartDefinition foot_l = shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(20, 45).addBox(-0.75F, -1.0F, -0.75F, 1.5F, 1.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(48, 13).addBox(-2.25F, 1.0F, -4.0F, 4.5F, 0.5F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(0, 22).addBox(-2.0F, 0.0F, -3.0F, 4.0F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(33, 52).addBox(-2.0F, 0.0F, -4.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(10, 49).addBox(-1.5F, -0.5F, 2.5F, 3.0F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.5F, -0.5F));

		PartDefinition pauldron_r = body.addOrReplaceChild("pauldron_r", CubeListBuilder.create().texOffs(0, 13).addBox(-2.0F, -3.0F, -3.0F, 3.5F, 2.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(56, 22).addBox(-2.25F, -0.5F, -2.75F, 3.5F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(58, 29).addBox(-2.5F, 0.5F, -2.5F, 3.0F, 0.5F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(-7.5F, -7.5F, 0.0F));

		PartDefinition arm_r = body.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(97, 29).addBox(-1.0F, -1.0F, -1.5F, 2.0F, 2.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(18, 40).addBox(-1.0F, 1.5F, -1.25F, 2.0F, 2.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(88, 52).addBox(-0.75F, 1.5F, -1.75F, 1.5F, 1.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(-7.5F, -7.5F, 0.0F));

		PartDefinition forearm_r = arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create().texOffs(79, 35).addBox(-1.25F, -1.0F, -1.5F, 2.5F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(27, 40).addBox(-1.0F, 1.25F, -1.25F, 2.0F, 2.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(65, 49).addBox(-1.25F, 1.25F, -1.75F, 2.5F, 2.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(90, 45).addBox(-1.5F, 1.25F, -0.75F, 0.5F, 2.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(106, 49).addBox(-1.5F, -1.25F, -0.25F, 0.5F, 2.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.25F, 0.0F));

		PartDefinition hand_r = forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create().texOffs(72, 45).addBox(-0.75F, -1.0F, -1.0F, 1.5F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(90, 35).addBox(-1.25F, 1.0F, -1.5F, 2.5F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(71, 49).addBox(-1.0F, 1.5F, -2.25F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(92, 49).addBox(1.25F, 0.5F, -2.0F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.75F, 0.0F));

		PartDefinition hammer = hand_r.addOrReplaceChild("hammer", CubeListBuilder.create().texOffs(94, 45).addBox(-0.5F, -1.0F, -0.5F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(33, 49).addBox(-0.75F, 1.0F, -1.0F, 1.5F, 0.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(77, 0).addBox(-2.0F, 1.5F, -3.0F, 4.0F, 3.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(113, 45).addBox(-2.25F, 2.0F, -2.0F, 4.5F, 2.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(0, 49).addBox(-2.25F, 2.0F, 1.5F, 4.5F, 2.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(40, 49).addBox(-1.5F, 2.0F, -3.5F, 3.0F, 2.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(36, 45).addBox(-1.0F, 2.5F, 3.0F, 2.0F, 1.5F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 2.5F, 0.0F));

		PartDefinition leg_r = body.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(87, 22).addBox(-1.5F, 0.0F, -1.75F, 3.0F, 3.0F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(67, 52).addBox(-1.75F, 1.5F, -2.25F, 3.0F, 1.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(114, 29).addBox(-2.0F, 0.5F, -1.5F, 0.5F, 2.5F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-3.0F, 0.0F, 0.0F));

		PartDefinition shin_r = leg_r.addOrReplaceChild("shin_r", CubeListBuilder.create().texOffs(36, 40).addBox(-1.0F, -1.0F, -1.25F, 2.0F, 2.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(77, 49).addBox(-1.0F, -1.0F, -2.25F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(101, 35).addBox(-1.25F, 1.5F, -1.5F, 2.5F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(79, 52).addBox(-1.0F, 2.0F, -2.0F, 2.0F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(99, 49).addBox(-1.75F, 1.5F, -0.5F, 0.5F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(108, 49).addBox(-1.75F, -0.5F, -0.25F, 0.5F, 2.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 3.5F, 0.0F));

		PartDefinition foot_r = shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(28, 45).addBox(-0.75F, -1.0F, -0.75F, 1.5F, 1.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(71, 13).addBox(-2.25F, 1.0F, -4.0F, 4.5F, 0.5F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(19, 22).addBox(-2.0F, 0.0F, -3.0F, 4.0F, 1.0F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(43, 52).addBox(-2.0F, 0.0F, -4.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(18, 49).addBox(-1.5F, -0.5F, 2.5F, 3.0F, 1.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.5F, -0.5F));

		return LayerDefinition.create(meshdefinition, 128, 128);
	}

	@Override
	public void setupAnim(State state) {
		resetPose();
		for (Map.Entry<String, float[]> bone : pose(state).entrySet()) {
			ModelPart part = parts.get(bone.getKey());
			if (part == null) {
				continue;
			}
			float[] v = bone.getValue();
			// De Blockbench a Java: X e Y van al revés, tanto al girar como al mover.
			float deg = Mth.DEG_TO_RAD;
			part.xRot += -v[0] * deg;
			part.yRot += -v[1] * deg;
			part.zRot += v[2] * deg;
			part.x += -v[3];
			part.y += -v[4];
			part.z += v[5];
			part.xScale *= v[6];
			part.yScale *= v[7];
			part.zScale *= v[8];
		}
	}

	/** Giro, posición y escala de cada hueso según lo que esté haciendo. */
	private static Map<String, float[]> pose(State state) {
		Map<String, float[]> pose = new HashMap<>();
		float seconds = state.ageInTicks / 20f;
		if (state.brokenTime >= 0f) {
			add(pose, "death", state.brokenTime, 1f);
			return pose;
		}
		if (state.reviveTime >= 0f) {
			add(pose, "revive", state.reviveTime, 1f);
			return pose;
		}
		if (state.dock != 0) {
			docked(pose, state, seconds);
		} else if (state.dischargeTime >= 0f) {
			add(pose, "discharge", state.dischargeTime, 1f);
		} else if (state.attackTime >= 0f) {
			add(pose, "attack", state.attackTime, 1f);
		} else {
			float walk = Mth.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
			if (state.covering && walk < 0.25f) {
				add(pose, "cover", seconds, 1f);
			} else {
				// Al salir de la base se endereza poco a poco.
				float stooped = 1f - Mth.clamp(state.dockTime / 0.3f, 0f, 1f);
				add(pose, "duck", seconds, stooped);
				add(pose, "idle", seconds, (1f - walk) * (1f - stooped));
				// El paso va con lo que avanza, para que los pies no patinen.
				add(pose, "walk", state.walkAnimationPos * 0.23f, walk * (1f - stooped));
				if (state.covering) {
					override(pose, "cover", seconds, SHIELD_ARM);
				}
			}
		}
		// Los gestos mandan sobre los huesos que mueven.
		if (state.angryTime >= 0f) {
			override(pose, "angry", state.angryTime, null);
		} else if (state.pokeTime >= 0f) {
			override(pose, "poke", state.pokeTime, null);
		}
		return pose;
	}

	/** En la base: entra y sale agachado por el arco, se sienta, carga sentado y se levanta. */
	private static void docked(Map<String, float[]> pose, State state, float seconds) {
		switch (state.dock) {
			case 1 -> {
				float stooped = Mth.clamp(state.dockTime / 0.3f, 0f, 1f);
				add(pose, "idle", seconds, 1f - stooped);
				add(pose, "duck", seconds, stooped);
			}
			case 3 -> add(pose, "sit", state.dockTime, 1f);
			case 4 -> add(pose, "charge", seconds, 1f);
			case 5 -> add(pose, "stand", state.dockTime, 1f);
			default -> add(pose, "duck", seconds, 1f);
		}
	}

	private static float[] rest() {
		return new float[] { 0, 0, 0, 0, 0, 0, 1, 1, 1 };
	}

	/** Suma la animación con ese peso (dos que se mezclan suman peso 1). */
	private static void add(Map<String, float[]> pose, String name, float time, float weight) {
		if (weight <= 0f) {
			return;
		}
		MechAnimations.Animation animation = MechAnimations.guardian(name);
		channel(pose, animation, animation.rotations(), time, 0, weight);
		channel(pose, animation, animation.positions(), time, 3, weight);
		animation.scales().keySet().forEach(bone -> {
			float[] v = animation.sample(animation.scales(), bone, time);
			float[] out = pose.computeIfAbsent(bone, b -> rest());
			for (int i = 0; i < 3; i++) {
				out[6 + i] += (v[i] - 1f) * weight;
			}
		});
	}

	private static void channel(Map<String, float[]> pose, MechAnimations.Animation animation, Map<String, List<MechAnimations.Key>> channel,
			float time, int from, float weight) {
		channel.keySet().forEach(bone -> {
			float[] v = animation.sample(channel, bone, time);
			float[] out = pose.computeIfAbsent(bone, b -> rest());
			for (int i = 0; i < 3; i++) {
				out[from + i] += v[i] * weight;
			}
		});
	}

	private static void override(Map<String, float[]> pose, String name, float time, List<String> only) {
		MechAnimations.Animation animation = MechAnimations.guardian(name);
		List<Map<String, List<MechAnimations.Key>>> channels = List.of(animation.rotations(), animation.positions(), animation.scales());
		for (int c = 0; c < 3; c++) {
			for (String bone : channels.get(c).keySet()) {
				if (only == null || only.contains(bone)) {
					float[] v = animation.sample(channels.get(c), bone, time);
					System.arraycopy(v, 0, pose.computeIfAbsent(bone, b -> rest()), c * 3, 3);
				}
			}
		}
	}

	public static class Renderer extends MobRenderer<GuardianRobot, State, GuardianRobotModel> {
		private static final Identifier[] TEXTURES = {
				CopperWorks.id("textures/entity/guardian_robot.png"), CopperWorks.id("textures/entity/guardian_robot_ox1.png"),
				CopperWorks.id("textures/entity/guardian_robot_ox2.png"), CopperWorks.id("textures/entity/guardian_robot_ox3.png") };
		/** Luces de noche: visera verde de ronda, roja peleando. */
		private static final Identifier GLOW_CALM = CopperWorks.id("textures/entity/guardian_robot_glow_calm.png");
		private static final Identifier GLOW_FIGHT = CopperWorks.id("textures/entity/guardian_robot_glow_fight.png");

		public Renderer(EntityRendererProvider.Context context) {
			super(context, new GuardianRobotModel(context.bakeLayer(LAYER)), 0.55f);
			addLayer(new dev.copperworks.client.paint.PaintLayer<>(this, "guardian_robot"));
			addLayer(new LivingEntityEmissiveLayer<>(this, state -> state.fighting ? GLOW_FIGHT : GLOW_CALM,
					(state, age) -> state.brokenTime >= 0f ? 0f : 1f, getModel(), RenderTypes::entityTranslucentEmissive, false));
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(GuardianRobot robot, State state, float partialTick) {
			super.extractRenderState(robot, state, partialTick);
			state.paint = robot.getPaint();
			state.stage = robot.getStage();
			state.fighting = robot.isFighting();
			state.covering = robot.isCovering();
			state.dock = robot.getDock();
			state.dockTime = robot.getDockTime(partialTick);
			state.attackTime = robot.getAttackTime(partialTick);
			state.dischargeTime = robot.getDischargeTime(partialTick);
			state.waveTime = robot.getWaveTime(partialTick);
			state.pokeTime = robot.getPokeTime(partialTick);
			state.angryTime = robot.getAngryTime(partialTick);
			state.brokenTime = robot.getBrokenTime(partialTick);
			state.reviveTime = robot.getReviveTime(partialTick);
		}

		/** En la base se encoge: agachado algo más para pasar el arco, y sentado lo justo para caber. */
		@Override
		protected void scale(State state, PoseStack pose) {
			float size = switch (state.dock) {
				// Al salir se estira cuando ya ha pasado el arco entero.
				case 0 -> Mth.lerp(Mth.clamp(state.dockTime / 0.3f, 0f, 1f), STOOPED_SIZE, 1f);
				case 1 -> Mth.lerp(Mth.clamp(state.dockTime / 0.3f, 0f, 1f), 1f, STOOPED_SIZE);
				case 2 -> STOOPED_SIZE;
				case 3 -> Mth.lerp(Mth.clamp(state.dockTime, 0f, 1f), STOOPED_SIZE, SEATED_SIZE);
				case 4 -> SEATED_SIZE;
				case 5 -> Mth.lerp(Mth.clamp(state.dockTime / 0.6f, 0f, 1f), SEATED_SIZE, STOOPED_SIZE);
				default -> STOOPED_SIZE;
			};
			pose.scale(size, size, size);
		}

		/** La onda sale mucho más allá del robot: que no se deje de dibujar al mirar a un lado. */
		@Override
		protected AABB getBoundingBoxForCulling(GuardianRobot robot) {
			AABB box = super.getBoundingBoxForCulling(robot);
			return robot.getWaveTime(0f) >= 0f ? box.inflate(8.0) : box;
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			super.submit(state, pose, collector, camera);
			if (state.waveTime >= 0f) {
				float t = state.waveTime / GuardianRobot.WAVE_SECONDS;
				collector.submitCustomGeometry(pose, RenderTypes.lightning(), (at, out) -> shockwave(at, out, t));
			}
		}

		/** Anillos de luz que se abren por el suelo, con una pared baja en el frente de la onda. */
		private static void shockwave(PoseStack.Pose at, VertexConsumer out, float t) {
			// Sale deprisa y va frenando.
			float open = 1f - (1f - t) * (1f - t) * (1f - t);
			float fade = 1f - t * t;
			float front = 0.4f + 5.6f * open;
			ring(at, out, front - 0.9f, front, 0.06f, 0.06f, 0f, fade * 0.9f);
			ring(at, out, front, front + 0.15f, 0.06f, 0.06f, fade, 0f);
			ring(at, out, front, front, 0.06f, 0.06f + 1.1f * fade, fade * 0.8f, 0f);
			float second = front * 0.55f;
			ring(at, out, second - 0.35f, second, 0.09f, 0.09f, 0f, fade * 0.7f);
		}

		/** Banda entre dos círculos (o una pared si tienen el mismo radio y distinta altura), visible por las dos caras. */
		private static void ring(PoseStack.Pose at, VertexConsumer out, float inner, float outer, float low, float high, float alphaInner, float alphaOuter) {
			int sides = 48;
			inner = Math.max(0f, inner);
			for (int i = 0; i < sides; i++) {
				float a = Mth.TWO_PI * i / sides;
				float b = Mth.TWO_PI * (i + 1) / sides;
				float[][] quad = {
						{ Mth.cos(a) * inner, low, Mth.sin(a) * inner, alphaInner }, { Mth.cos(b) * inner, low, Mth.sin(b) * inner, alphaInner },
						{ Mth.cos(b) * outer, high, Mth.sin(b) * outer, alphaOuter }, { Mth.cos(a) * outer, high, Mth.sin(a) * outer, alphaOuter } };
				for (int side = 0; side < 2; side++) {
					for (int k = 0; k < 4; k++) {
						float[] v = quad[side == 0 ? k : 3 - k];
						out.addVertex(at, v[0], v[1], v[2]).setColor(0.45f, 0.85f, 1f, v[3]);
					}
				}
			}
		}

		/** Se pone rojizo cuando se enfada. */
		@Override
		protected int getModelTint(State state) {
			return state.angryTime >= 0f ? 0xFFFF9C8C : super.getModelTint(state);
		}

		@Override
		public Identifier getTextureLocation(State state) {
			return TEXTURES[Math.max(0, Math.min(3, state.stage))];
		}
	}
}
