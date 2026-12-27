package dev.copperworks.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.copperworks.CopperWorks;
import dev.copperworks.entity.MechanicRobot;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Robot mecánico. La geometría es la exportada de Blockbench y las animaciones se leen tal cual de
 * assets/copperworks/animations/mechanic.animation.json.
 */
public class MechanicRobotModel extends EntityModel<MechanicRobotModel.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(CopperWorks.id("mechanic_robot"), "main");

	public static class State extends LivingEntityRenderState implements dev.copperworks.client.paint.PaintLayer.State {
		net.minecraft.world.item.DyeColor paint;

		@Override
		public net.minecraft.world.item.DyeColor paint() {
			return paint;
		}

		public int stage;
		/** Fase de la base (0 fuera) y segundos que lleva en ella. */
		public int dock;
		public float dockTime;
		/** Segundos soldando, o -1. */
		public float weldTime = -1f;
		public float pokeTime = -1f;
		public float angryTime = -1f;
		public float brokenTime = -1f;
		public float reviveTime = -1f;
	}

	/** En la base se sienta algo más pequeño para caber bajo el arco. */
	private static final float DOCKED_SIZE = 0.85f;
	private static final String[][] BONES = {
			{ "body" }, { "body", "pack" }, { "body", "head" }, { "body", "head", "visor" }, { "body", "head", "lamp" },
			{ "body", "arm_l" }, { "body", "arm_l", "forearm_l" }, { "body", "arm_l", "forearm_l", "hand_l" },
			{ "body", "leg_l" }, { "body", "leg_l", "shin_l" }, { "body", "leg_l", "shin_l", "foot_l" },
			{ "body", "arm_r" }, { "body", "arm_r", "forearm_r" }, { "body", "arm_r", "forearm_r", "torch" },
			{ "body", "leg_r" }, { "body", "leg_r", "shin_r" }, { "body", "leg_r", "shin_r", "foot_r" } };

	private final Map<String, ModelPart> parts = new HashMap<>();

	public MechanicRobotModel(ModelPart root) {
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

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(50, 11).addBox(-3.0F, -1.0F, -2.0F, 6.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(0, 0).addBox(-4.5F, -6.0F, -3.0F, 9.0F, 5.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(74, 0).addBox(-4.75F, -2.0F, -3.25F, 9.5F, 0.5F, 6.5F, new CubeDeformation(0.0F))
		.texOffs(66, 24).addBox(-3.5F, -5.5F, -3.5F, 7.0F, 3.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(14, 33).addBox(-1.0F, -4.75F, -4.0F, 2.0F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(28, 18).addBox(-2.0F, -6.5F, -2.0F, 4.0F, 0.5F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(64, 33).addBox(2.75F, -5.25F, -4.0F, 0.5F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(66, 33).addBox(-3.25F, -5.25F, -4.0F, 0.5F, 0.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 16.5F, 0.0F));

		PartDefinition pack = body.addOrReplaceChild("pack", CubeListBuilder.create().texOffs(54, 0).addBox(-3.5F, -2.0F, -1.5F, 7.0F, 4.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(44, 24).addBox(-3.75F, -1.25F, -1.75F, 7.5F, 0.5F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(88, 29).addBox(-1.0F, -0.5F, 1.5F, 2.0F, 2.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(93, 29).addBox(0.75F, -4.0F, -0.75F, 2.0F, 2.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(19, 33).addBox(-1.5F, -3.5F, -0.25F, 2.0F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(39, 29).addBox(-2.75F, -3.5F, -1.0F, 1.0F, 1.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(22, 18).addBox(-5.0F, -2.5F, -1.0F, 1.5F, 4.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(49, 33).addBox(-4.75F, -3.0F, -0.75F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -3.5F, 4.5F));

		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(9, 29).addBox(-1.0F, -0.5F, -1.0F, 2.0F, 1.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(30, 0).addBox(-3.0F, -4.0F, -3.0F, 6.0F, 4.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(0, 11).addBox(-3.25F, -3.75F, -3.5F, 6.5F, 0.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(53, 33).addBox(-1.5F, -1.0F, -3.5F, 3.0F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(98, 29).addBox(3.0F, -2.75F, -1.0F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(102, 29).addBox(-3.5F, -2.75F, -1.0F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(25, 11).addBox(-3.25F, -2.0F, -2.75F, 6.5F, 0.5F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -6.5F, 0.0F));

		PartDefinition visor = head.addOrReplaceChild("visor", CubeListBuilder.create().texOffs(45, 29).addBox(-2.75F, -1.25F, -0.5F, 5.5F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -1.75F, -3.5F));

		PartDefinition lamp = head.addOrReplaceChild("lamp", CubeListBuilder.create().texOffs(58, 29).addBox(-1.0F, -0.5F, -1.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(60, 33).addBox(-0.75F, -0.25F, -1.5F, 1.5F, 0.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -4.5F, -1.0F));

		PartDefinition arm_l = body.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(116, 18).addBox(-1.0F, -1.0F, -1.5F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(25, 29).addBox(-0.75F, 1.0F, -1.0F, 1.5F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(72, 18).addBox(-0.75F, -1.5F, -1.75F, 2.0F, 1.5F, 3.5F, new CubeDeformation(0.0F)), PartPose.offset(5.5F, -5.0F, 0.0F));

		PartDefinition forearm_l = arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create().texOffs(113, 24).addBox(-1.0F, -0.75F, -1.25F, 2.0F, 1.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(106, 11).addBox(-1.25F, 0.25F, -1.5F, 2.5F, 2.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(81, 24).addBox(-1.25F, 2.75F, -1.5F, 2.5F, 0.5F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 3.25F, 0.0F));

		PartDefinition hand_l = forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create().texOffs(44, 33).addBox(-0.5F, 0.0F, -0.75F, 1.0F, 0.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(66, 29).addBox(-1.0F, 0.5F, -1.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(106, 29).addBox(0.5F, 1.5F, -1.0F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(110, 29).addBox(-1.0F, 1.5F, -1.0F, 0.5F, 1.5F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 3.25F, 0.0F));

		PartDefinition leg_l = body.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(83, 18).addBox(-1.25F, -0.25F, -1.5F, 2.5F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(28, 24).addBox(1.25F, -0.75F, -1.75F, 0.5F, 1.5F, 3.5F, new CubeDeformation(0.0F)), PartPose.offset(2.5F, 0.25F, 0.0F));

		PartDefinition shin_l = leg_l.addOrReplaceChild("shin_l", CubeListBuilder.create().texOffs(10, 24).addBox(-1.0F, -1.25F, -1.25F, 2.0F, 2.0F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(24, 33).addBox(-1.0F, -0.75F, -1.75F, 2.0F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(117, 11).addBox(-1.25F, 0.75F, -1.5F, 2.5F, 2.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(29, 33).addBox(-1.0F, 1.25F, -2.0F, 2.0F, 1.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 2.5F, 0.0F));

		PartDefinition foot_l = shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(74, 29).addBox(-0.75F, -0.75F, -0.75F, 1.5F, 1.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(70, 11).addBox(-1.75F, 0.75F, -3.25F, 3.5F, 0.5F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(44, 18).addBox(-1.5F, -0.25F, -2.25F, 3.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(116, 29).addBox(-1.5F, -0.25F, -3.25F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 3.5F, -0.25F));

		PartDefinition arm_r = body.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(0, 24).addBox(-1.0F, -1.0F, -1.5F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(32, 29).addBox(-0.75F, 1.0F, -1.0F, 1.5F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(94, 18).addBox(-1.25F, -1.5F, -1.75F, 2.0F, 1.5F, 3.5F, new CubeDeformation(0.0F)), PartPose.offset(-5.5F, -5.0F, 0.0F));

		PartDefinition forearm_r = arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create().texOffs(0, 29).addBox(-1.0F, -0.75F, -1.25F, 2.0F, 1.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(0, 18).addBox(-1.25F, 0.25F, -1.5F, 2.5F, 2.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(92, 24).addBox(-1.25F, 2.75F, -1.5F, 2.5F, 0.5F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 3.25F, 0.0F));

		PartDefinition torch = forearm_r.addOrReplaceChild("torch", CubeListBuilder.create().texOffs(17, 29).addBox(-0.75F, 0.0F, -1.25F, 1.5F, 1.0F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(103, 24).addBox(-1.0F, 0.25F, -1.5F, 2.0F, 0.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(114, 29).addBox(-0.25F, 1.0F, -0.5F, 0.5F, 2.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(68, 33).addBox(-0.25F, 3.0F, -0.5F, 0.5F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(8, 33).addBox(-0.75F, 1.5F, -1.0F, 1.5F, 0.5F, 1.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 3.25F, 0.0F));

		PartDefinition leg_r = body.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(105, 18).addBox(-1.25F, -0.25F, -1.5F, 2.5F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(36, 24).addBox(-1.75F, -0.75F, -1.75F, 0.5F, 1.5F, 3.5F, new CubeDeformation(0.0F)), PartPose.offset(-2.5F, 0.25F, 0.0F));

		PartDefinition shin_r = leg_r.addOrReplaceChild("shin_r", CubeListBuilder.create().texOffs(19, 24).addBox(-1.0F, -1.25F, -1.25F, 2.0F, 2.0F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(34, 33).addBox(-1.0F, -0.75F, -1.75F, 2.0F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(11, 18).addBox(-1.25F, 0.75F, -1.5F, 2.5F, 2.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(39, 33).addBox(-1.0F, 1.25F, -2.0F, 2.0F, 1.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 2.5F, 0.0F));

		PartDefinition foot_r = shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(81, 29).addBox(-0.75F, -0.75F, -0.75F, 1.5F, 1.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(88, 11).addBox(-1.75F, 0.75F, -3.25F, 3.5F, 0.5F, 5.5F, new CubeDeformation(0.0F))
		.texOffs(58, 18).addBox(-1.5F, -0.25F, -2.25F, 3.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(0, 33).addBox(-1.5F, -0.25F, -3.25F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 3.5F, -0.25F));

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
		if (state.dock == 3) {
			add(pose, "sit", state.dockTime, 1f);
		} else if (state.dock == 4) {
			add(pose, "charge", seconds, 1f);
		} else if (state.dock == 5) {
			add(pose, "stand", state.dockTime, 1f);
		} else {
			// Se arrodilla a soldar en un cuarto de segundo, sin salto.
			float weld = state.weldTime < 0f ? 0f : Mth.clamp(state.weldTime / 0.25f, 0f, 1f);
			float walk = Mth.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
			add(pose, "idle", seconds, (1f - walk) * (1f - weld));
			// El paso va con lo que avanza, para que los pies no patinen.
			add(pose, "walk", state.walkAnimationPos * 0.25f, walk * (1f - weld));
			if (weld > 0f) {
				add(pose, "weld", state.weldTime, weld);
			}
		}
		// Los gestos mandan sobre los huesos que mueven.
		if (state.angryTime >= 0f) {
			override(pose, "angry", state.angryTime);
		} else if (state.pokeTime >= 0f) {
			override(pose, "poke", state.pokeTime);
		}
		return pose;
	}

	private static float[] rest() {
		return new float[] { 0, 0, 0, 0, 0, 0, 1, 1, 1 };
	}

	/** Suma la animación con ese peso (dos que se mezclan suman peso 1). */
	private static void add(Map<String, float[]> pose, String name, float time, float weight) {
		if (weight <= 0f) {
			return;
		}
		MechAnimations.Animation animation = MechAnimations.mechanic(name);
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

	private static void override(Map<String, float[]> pose, String name, float time) {
		MechAnimations.Animation animation = MechAnimations.mechanic(name);
		List<Map<String, List<MechAnimations.Key>>> channels = List.of(animation.rotations(), animation.positions(), animation.scales());
		for (int c = 0; c < 3; c++) {
			for (String bone : channels.get(c).keySet()) {
				float[] v = animation.sample(channels.get(c), bone, time);
				System.arraycopy(v, 0, pose.computeIfAbsent(bone, b -> rest()), c * 3, 3);
			}
		}
	}

	public static class Renderer extends MobRenderer<MechanicRobot, State, MechanicRobotModel> {
		private static final Identifier[] TEXTURES = {
				CopperWorks.id("textures/entity/mechanic_robot.png"), CopperWorks.id("textures/entity/mechanic_robot_ox1.png"),
				CopperWorks.id("textures/entity/mechanic_robot_ox2.png"), CopperWorks.id("textures/entity/mechanic_robot_ox3.png") };
		/** Gafas, lámpara, punta del soplete y luz del pecho. */
		private static final Identifier GLOW = CopperWorks.id("textures/entity/mechanic_robot_glow.png");

		public Renderer(EntityRendererProvider.Context context) {
			super(context, new MechanicRobotModel(context.bakeLayer(LAYER)), 0.4f);
			addLayer(new dev.copperworks.client.paint.PaintLayer<>(this, "mechanic_robot"));
			// Roto se le apagan las luces.
			addLayer(new LivingEntityEmissiveLayer<>(this, state -> GLOW,
					(state, age) -> state.brokenTime >= 0f ? 0f : 1f, getModel(), RenderTypes::entityTranslucentEmissive, false));
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(MechanicRobot robot, State state, float partialTick) {
			super.extractRenderState(robot, state, partialTick);
			state.paint = robot.getPaint();
			state.stage = robot.getStage();
			state.dock = robot.getDock();
			state.dockTime = robot.getDockTime(partialTick);
			state.weldTime = robot.getWeldTime(partialTick);
			state.pokeTime = robot.getPokeTime(partialTick);
			state.angryTime = robot.getAngryTime(partialTick);
			state.brokenTime = robot.getBrokenTime(partialTick);
			state.reviveTime = robot.getReviveTime(partialTick);
		}

		/** En la base se encoge un poco para caber. */
		@Override
		protected void scale(State state, PoseStack pose) {
			float turn = Mth.clamp(state.dockTime / 0.3f, 0f, 1f);
			float size = switch (state.dock) {
				case 0 -> Mth.lerp(turn, DOCKED_SIZE, 1f);
				case 1 -> Mth.lerp(turn, 1f, DOCKED_SIZE);
				default -> DOCKED_SIZE;
			};
			pose.scale(size, size, size);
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
