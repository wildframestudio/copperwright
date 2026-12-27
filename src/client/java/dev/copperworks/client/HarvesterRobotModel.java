package dev.copperworks.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.copperworks.CopperWorks;
import dev.copperworks.entity.HarvesterRobot;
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
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * Robot cosechador: modelo hecho en Blockbench (textura 256x128, doble densidad sobre un mapa de 128x64). Las
 * animaciones se leen tal cual de assets/copperworks/animations/harvester.animation.json.
 */
public class HarvesterRobotModel extends EntityModel<HarvesterRobotModel.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(CopperWorks.id("harvester_robot"), "main");

	public static class State extends LivingEntityRenderState implements dev.copperworks.client.paint.PaintLayer.State {
		net.minecraft.world.item.DyeColor paint;

		@Override
		public net.minecraft.world.item.DyeColor paint() {
			return paint;
		}

		public int stage;
		public int activity;
		public int dock;
		public boolean airborne = true;
		public float flightTime = 100f;
		public float storeTime = -1f;
		public float dumpTime = -1f;
		public float plantTime = -1f;
		public float pokeTime = -1f;
		public float angryTime = -1f;
		public float brokenTime = -1f;
		public float reviveTime = -1f;
		public final ItemStackRenderState carried = new ItemStackRenderState();
	}

	private static final String[][] BONES = {
			{ "body" }, { "body", "head" }, { "body", "head", "eye" }, { "body", "head", "antenna" },
			{ "body", "wing_l" }, { "body", "wing_l", "wingtip_l" }, { "body", "wing_r" }, { "body", "wing_r", "wingtip_r" },
			{ "body", "arm_l" }, { "body", "arm_l", "forearm_l" }, { "body", "arm_l", "forearm_l", "claw_l" },
			{ "body", "arm_r" }, { "body", "arm_r", "forearm_r" }, { "body", "arm_r", "forearm_r", "claw_r" },
			{ "body", "leg_l" }, { "body", "leg_l", "wheel_l" }, { "body", "leg_r" }, { "body", "leg_r", "wheel_r" },
			{ "body", "leg_front" }, { "body", "leg_front", "wheel_front" }, { "body", "basket" }, { "body", "basket", "basket_lid" } };

	private final Map<String, ModelPart> parts = new HashMap<>();

	public HarvesterRobotModel(ModelPart root) {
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

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -9.0F, -4.0F, 8.0F, 5.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(81, 0).addBox(-3.5F, -4.0F, -3.5F, 7.0F, 1.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(0, 13).addBox(-3.0F, -9.5F, -3.0F, 6.0F, 0.5F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(32, 0).addBox(-4.25F, -7.0F, -4.25F, 8.5F, 1.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(82, 13).addBox(-2.5F, -7.5F, -5.5F, 5.0F, 3.0F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(91, 24).addBox(-2.0F, -6.5F, -6.0F, 4.0F, 1.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(78, 27).addBox(-0.5F, -8.0F, -5.0F, 1.0F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(81, 27).addBox(2.5F, -8.5F, -4.5F, 1.0F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(84, 27).addBox(-3.5F, -8.5F, -4.5F, 1.0F, 0.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(109, 0).addBox(-2.5F, -3.0F, -2.5F, 5.0F, 3.0F, 4.5F, new CubeDeformation(0.0F))
		.texOffs(22, 20).addBox(-2.0F, -3.5F, -2.0F, 4.0F, 0.5F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(55, 27).addBox(-2.75F, -2.75F, -2.75F, 5.5F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(37, 27).addBox(2.5F, -2.0F, -1.0F, 0.5F, 1.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(40, 27).addBox(-3.0F, -2.0F, -1.0F, 0.5F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -9.5F, -1.0F));

		PartDefinition eye = head.addOrReplaceChild("eye", CubeListBuilder.create().texOffs(118, 24).addBox(-1.5F, -0.6F, -0.25F, 3.0F, 1.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -1.4F, -2.75F));

		PartDefinition antenna = head.addOrReplaceChild("antenna", CubeListBuilder.create().texOffs(63, 24).addBox(-0.5F, -1.25F, -0.5F, 1.0F, 1.25F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(0, 27).addBox(-0.75F, -1.75F, -0.75F, 1.5F, 0.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(74, 27).addBox(-2.0F, -1.0F, -0.25F, 1.5F, 0.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(-1.5F, -3.5F, 1.0F));

		PartDefinition wing_l = body.addOrReplaceChild("wing_l", CubeListBuilder.create().texOffs(17, 24).addBox(-0.5F, -0.5F, -1.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(50, 13).addBox(0.5F, -0.25F, -2.0F, 4.0F, 0.5F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(71, 24).addBox(0.5F, -0.75F, -2.5F, 3.75F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(79, 20).addBox(3.0F, -0.75F, -1.5F, 0.5F, 0.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(86, 20).addBox(1.5F, -0.75F, -1.5F, 0.5F, 0.5F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(4.5F, -8.75F, 0.5F));

		PartDefinition wingtip_l = wing_l.addOrReplaceChild("wingtip_l", CubeListBuilder.create().texOffs(37, 20).addBox(0.0F, 0.25F, -1.5F, 3.5F, 0.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(100, 24).addBox(0.0F, -0.25F, -2.0F, 3.5F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(43, 27).addBox(3.5F, 0.25F, -1.0F, 0.5F, 0.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(4.5F, -0.75F, 0.0F));

		PartDefinition wing_r = body.addOrReplaceChild("wing_r", CubeListBuilder.create().texOffs(23, 24).addBox(-0.5F, -0.5F, -1.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(66, 13).addBox(-4.5F, -0.25F, -2.0F, 4.0F, 0.5F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(81, 24).addBox(-4.25F, -0.75F, -2.5F, 3.75F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(93, 20).addBox(-3.5F, -0.75F, -1.5F, 0.5F, 0.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(100, 20).addBox(-2.0F, -0.75F, -1.5F, 0.5F, 0.5F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.5F, -8.75F, 0.5F));

		PartDefinition wingtip_r = wing_r.addOrReplaceChild("wingtip_r", CubeListBuilder.create().texOffs(50, 20).addBox(-3.5F, 0.25F, -1.5F, 3.5F, 0.5F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(109, 24).addBox(-3.5F, -0.25F, -2.0F, 3.5F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(46, 27).addBox(-4.0F, 0.25F, -1.0F, 0.5F, 0.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.5F, -0.75F, 0.0F));

		PartDefinition arm_l = body.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(29, 24).addBox(-0.5F, -0.75F, -0.75F, 1.25F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(107, 13).addBox(-0.25F, 0.75F, -0.5F, 0.75F, 3.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(67, 24).addBox(0.25F, 1.25F, -0.25F, 0.5F, 2.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(4.75F, -7.25F, -2.25F));

		PartDefinition forearm_l = arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create().texOffs(35, 24).addBox(-0.5F, -0.75F, -0.75F, 1.5F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(63, 20).addBox(-0.25F, -0.5F, -3.75F, 0.75F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.0F, 0.0F));

		PartDefinition claw_l = forearm_l.addOrReplaceChild("claw_l", CubeListBuilder.create().texOffs(53, 24).addBox(-0.5F, -0.75F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(21, 27).addBox(-0.5F, -0.75F, -1.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(25, 27).addBox(-0.5F, 0.25F, -1.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -3.75F));

		PartDefinition arm_r = body.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(41, 24).addBox(-0.75F, -0.75F, -0.75F, 1.25F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(111, 13).addBox(-0.5F, 0.75F, -0.5F, 0.75F, 3.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(69, 24).addBox(-0.75F, 1.25F, -0.25F, 0.5F, 2.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(-4.75F, -7.25F, -2.25F));

		PartDefinition forearm_r = arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create().texOffs(47, 24).addBox(-1.0F, -0.75F, -0.75F, 1.5F, 1.5F, 1.5F, new CubeDeformation(0.0F))
		.texOffs(71, 20).addBox(-0.5F, -0.5F, -3.75F, 0.75F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 4.0F, 0.0F));

		PartDefinition claw_r = forearm_r.addOrReplaceChild("claw_r", CubeListBuilder.create().texOffs(58, 24).addBox(-1.0F, -0.75F, -0.5F, 1.5F, 1.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(29, 27).addBox(-0.5F, -0.75F, -1.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(33, 27).addBox(-0.5F, 0.25F, -1.5F, 1.0F, 0.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -3.75F));

		PartDefinition leg_l = body.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(49, 27).addBox(-0.25F, 0.0F, -0.25F, 0.5F, 1.25F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(2.0F, -3.0F, 0.0F));

		PartDefinition wheel_l = leg_l.addOrReplaceChild("wheel_l", CubeListBuilder.create().texOffs(95, 13).addBox(-0.5F, -1.25F, -1.0F, 1.0F, 2.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(107, 20).addBox(-0.25F, -0.75F, -1.25F, 0.5F, 1.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(6, 27).addBox(-0.75F, -0.5F, -0.5F, 1.5F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.75F, 1.75F, 0.0F));

		PartDefinition leg_r = body.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(51, 27).addBox(-0.25F, 0.0F, -0.25F, 0.5F, 1.25F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(-2.0F, -3.0F, 0.0F));

		PartDefinition wheel_r = leg_r.addOrReplaceChild("wheel_r", CubeListBuilder.create().texOffs(101, 13).addBox(-0.5F, -1.25F, -1.0F, 1.0F, 2.5F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(113, 20).addBox(-0.25F, -0.75F, -1.25F, 0.5F, 1.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(11, 27).addBox(-0.75F, -0.5F, -0.5F, 1.5F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-0.75F, 1.75F, 0.0F));

		PartDefinition leg_front = body.addOrReplaceChild("leg_front", CubeListBuilder.create().texOffs(53, 27).addBox(-0.25F, 0.0F, -0.25F, 0.5F, 1.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -3.0F, -3.25F));

		PartDefinition wheel_front = leg_front.addOrReplaceChild("wheel_front", CubeListBuilder.create().texOffs(119, 20).addBox(-0.5F, -1.0F, -1.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(16, 27).addBox(-0.75F, -0.5F, -0.5F, 1.5F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 2.0F, 0.0F));

		PartDefinition basket = body.addOrReplaceChild("basket", CubeListBuilder.create().texOffs(0, 24).addBox(-3.0F, -0.5F, 0.5F, 6.0F, 0.5F, 2.5F, new CubeDeformation(0.0F))
		.texOffs(24, 13).addBox(-3.0F, -5.0F, 0.0F, 6.0F, 5.0F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(65, 0).addBox(3.0F, -5.0F, 0.0F, 0.5F, 5.0F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(73, 0).addBox(-3.5F, -5.0F, 0.0F, 0.5F, 5.0F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(37, 13).addBox(-3.0F, -5.0F, 3.0F, 6.0F, 5.0F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -3.5F, 4.0F));

		PartDefinition basket_lid = basket.addOrReplaceChild("basket_lid", CubeListBuilder.create().texOffs(0, 20).addBox(-3.75F, 0.0F, -3.5F, 7.5F, 0.5F, 3.5F, new CubeDeformation(0.0F))
		.texOffs(87, 27).addBox(1.0F, -0.5F, -2.0F, 0.5F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(89, 27).addBox(-1.5F, -0.5F, -2.0F, 0.5F, 0.5F, 0.5F, new CubeDeformation(0.0F))
		.texOffs(67, 27).addBox(-1.5F, -1.0F, -2.0F, 3.0F, 0.5F, 0.5F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -5.5F, 3.5F));

				return LayerDefinition.create(meshdefinition, 128, 64);
	}

	@Override
	public void setupAnim(State state) {
		resetPose();
		for (Map.Entry<String, float[]> bone : pose(state).entrySet()) {
			ModelPart part = parts.get(bone.getKey());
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
		// Las ruedas giran mientras rueda para entrar o salir de la base.
		if (state.dock == 1 || state.dock == 6) {
			float spin = state.ageInTicks * 0.45f;
			parts.get("wheel_l").xRot += spin;
			parts.get("wheel_r").xRot += spin;
			parts.get("wheel_front").xRot += spin;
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
		if (!state.airborne) {
			if (state.dock == 0 && state.flightTime < 0.8f) {
				add(pose, "land", state.flightTime, 1f);
			} else {
				// Plegado: quieto mientras rueda, respirando cuando carga.
				add(pose, "charge", state.dock >= 3 && state.dock <= 5 ? seconds : 0f, 1f);
			}
		} else if (state.dumpTime >= 0f) {
			add(pose, "dump", state.dumpTime, 1f);
		} else if (state.storeTime >= 0f) {
			add(pose, "store", state.storeTime, 1f);
		} else if (state.plantTime >= 0f) {
			add(pose, "plant", state.plantTime, 1f);
		} else if (state.activity == 1) {
			add(pose, "harvest", seconds, 1f);
		} else if (state.flightTime < 0.8f) {
			add(pose, "takeoff", state.flightTime, 1f);
		} else {
			// Se inclina hacia delante según lo rápido que vaya.
			float speed = Mth.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
			add(pose, "idle_fly", seconds, 1f - speed);
			add(pose, "fly", seconds, speed);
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
		MechAnimations.Animation animation = MechAnimations.harvester(name);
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
		MechAnimations.Animation animation = MechAnimations.harvester(name);
		animation.rotations().keySet().forEach(bone -> {
			float[] v = animation.sample(animation.rotations(), bone, time);
			System.arraycopy(v, 0, pose.computeIfAbsent(bone, b -> rest()), 0, 3);
		});
		animation.positions().keySet().forEach(bone -> {
			float[] v = animation.sample(animation.positions(), bone, time);
			System.arraycopy(v, 0, pose.computeIfAbsent(bone, b -> rest()), 3, 3);
		});
		animation.scales().keySet().forEach(bone -> {
			float[] v = animation.sample(animation.scales(), bone, time);
			System.arraycopy(v, 0, pose.computeIfAbsent(bone, b -> rest()), 6, 3);
		});
	}

	/** Lo recién cortado, entre los dedos de la pinza derecha. */
	private static class CarriedLayer extends RenderLayer<State, HarvesterRobotModel> {
		CarriedLayer(RenderLayerParent<State, HarvesterRobotModel> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
			if (state.carried.isEmpty()) {
				return;
			}
			HarvesterRobotModel model = getParentModel();
			pose.pushPose();
			model.root().translateAndRotate(pose);
			for (String bone : new String[] { "body", "arm_r", "forearm_r", "claw_r" }) {
				model.parts.get(bone).translateAndRotate(pose);
			}
			pose.translate(0f, 0f, -1.5f / 16f);
			pose.mulPose(Axis.XP.rotationDegrees(180f));
			pose.scale(0.45f, 0.45f, 0.45f);
			pose.translate(0f, -0.12f, 0f);
			state.carried.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			pose.popPose();
		}
	}

	public static class Renderer extends MobRenderer<HarvesterRobot, State, HarvesterRobotModel> {
		private static final Identifier[] TEXTURES = {
				CopperWorks.id("textures/entity/harvester_robot.png"), CopperWorks.id("textures/entity/harvester_robot_ox1.png"),
				CopperWorks.id("textures/entity/harvester_robot_ox2.png"), CopperWorks.id("textures/entity/harvester_robot_ox3.png") };
		/** Solo los píxeles que brillan en la oscuridad (ojo y pilotos). */
		private static final Identifier GLOW = CopperWorks.id("textures/entity/harvester_robot_glow.png");
		private final ItemModelResolver items;

		public Renderer(EntityRendererProvider.Context context) {
			super(context, new HarvesterRobotModel(context.bakeLayer(LAYER)), 0.35f);
			addLayer(new dev.copperworks.client.paint.PaintLayer<>(this, "harvester_robot"));
			// Roto se le apagan las luces.
			addLayer(new net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer<>(this, state -> GLOW,
					(state, age) -> state.brokenTime >= 0f ? 0f : 1f, getModel(), net.minecraft.client.renderer.rendertype.RenderTypes::entityTranslucentEmissive, false));
			this.items = context.getItemModelResolver();
			addLayer(new CarriedLayer(this));
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(HarvesterRobot robot, State state, float partialTick) {
			super.extractRenderState(robot, state, partialTick);
			state.paint = robot.getPaint();
			state.stage = robot.getStage();
			state.activity = robot.getActivity();
			state.dock = robot.getDock();
			state.airborne = robot.isAirborne();
			state.flightTime = robot.getFlightTime(partialTick);
			state.storeTime = robot.getStoreTime(partialTick);
			state.dumpTime = robot.getDumpTime(partialTick);
			state.plantTime = robot.getPlantTime(partialTick);
			state.pokeTime = robot.getPokeTime(partialTick);
			state.angryTime = robot.getAngryTime(partialTick);
			state.brokenTime = robot.getBrokenTime(partialTick);
			state.reviveTime = robot.getReviveTime(partialTick);
			// Lo suelta al meterlo en la mochila, a mitad del gesto.
			boolean holding = state.storeTime >= 0f && state.storeTime < 0.5f;
			items.updateForLiving(state.carried, holding ? robot.getCarried() : net.minecraft.world.item.ItemStack.EMPTY,
					ItemDisplayContext.GROUND, robot);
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
