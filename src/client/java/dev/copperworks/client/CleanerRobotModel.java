package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.entity.CleanerRobot;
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
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Robot limpiador: modelo hecho en Blockbench (textura 256x128, doble densidad sobre un mapa de 128x64) y su animación. */
public class CleanerRobotModel extends EntityModel<CleanerRobotModel.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(CopperWorks.id("cleaner_robot"), "main");

	public static class State extends LivingEntityRenderState implements dev.copperworks.client.paint.PaintLayer.State {
		net.minecraft.world.item.DyeColor paint;

		@Override
		public net.minecraft.world.item.DyeColor paint() {
			return paint;
		}

		public int activity;
		public int stage;
		public float jumpTime = -1f;
		public int dock;
		public float dockTime;
		public float pokeTime = -1f;
		public float angryTime = -1f;
		public float brokenTime = -1f;
		public float reviveTime = -1f;
	}

	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart eye;
	private final ModelPart antenna;
	private final ModelPart wheelL;
	private final ModelPart wheelR;
	private final ModelPart brush;

	public CleanerRobotModel(ModelPart root) {
		super(root);
		this.body = root.getChild("body");
		this.head = body.getChild("head");
		this.eye = head.getChild("eye");
		this.antenna = head.getChild("antenna");
		this.wheelL = root.getChild("wheel_l");
		this.wheelR = root.getChild("wheel_r");
		this.brush = root.getChild("brush");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 5.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(32, 0).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.2F))
		.texOffs(84, 0).addBox(-3.0F, -9.0F, -3.0F, 6.0F, 1.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(24, 13).addBox(-2.0F, -12.0F, 0.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(76, 13).addBox(-2.0F, -10.0F, 0.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.2F))
		.texOffs(92, 13).addBox(-2.0F, -12.0F, 0.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.2F))
		.texOffs(28, 26).addBox(-1.0F, -13.0F, 1.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(-0.1F))
		.texOffs(40, 26).addBox(1.2F, -10.6F, 1.5F, 2.0F, 1.0F, 1.0F, new CubeDeformation(-0.05F))
		.texOffs(90, 21).addBox(2.4F, -10.8F, 1.5F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.02F))
		.texOffs(108, 13).addBox(-3.3F, -12.0F, 2.6F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(46, 26).addBox(-3.3F, -12.6F, 2.6F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.25F))
		.texOffs(102, 21).addBox(-2.5F, -7.0F, 3.6F, 5.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(66, 13).addBox(-1.0F, -3.0F, 2.4F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(114, 21).addBox(-2.0F, -4.0F, 3.4F, 1.0F, 3.0F, 1.0F, new CubeDeformation(-0.1F))
		.texOffs(114, 21).mirror().addBox(1.0F, -4.0F, 3.4F, 1.0F, 3.0F, 1.0F, new CubeDeformation(-0.1F)).mirror(false)
		.texOffs(40, 13).addBox(-6.0F, -7.3F, -3.0F, 2.0F, 1.0F, 6.0F, new CubeDeformation(-0.05F))
		.texOffs(40, 13).mirror().addBox(4.0F, -7.3F, -3.0F, 2.0F, 1.0F, 6.0F, new CubeDeformation(-0.05F)).mirror(false)
		.texOffs(54, 26).addBox(-6.0F, -6.4F, 2.6F, 2.0F, 1.0F, 1.0F, new CubeDeformation(-0.05F))
		.texOffs(54, 26).mirror().addBox(4.0F, -6.4F, 2.6F, 2.0F, 1.0F, 1.0F, new CubeDeformation(-0.05F)).mirror(false)
		.texOffs(56, 13).addBox(-4.0F, -4.0F, -8.0F, 1.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(56, 13).mirror().addBox(3.0F, -4.0F, -8.0F, 1.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(60, 26).addBox(-4.6F, -2.5F, -7.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.1F))
		.texOffs(60, 26).mirror().addBox(3.6F, -2.5F, -7.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.1F)).mirror(false)
		.texOffs(0, 21).addBox(-3.0F, -5.0F, -9.0F, 6.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(64, 0).addBox(-3.0F, -2.5F, -3.0F, 6.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(54, 21).addBox(-2.0F, -3.5F, -2.0F, 4.0F, 1.0F, 3.0F, new CubeDeformation(-0.25F))
		.texOffs(68, 21).addBox(-1.5F, -1.5F, -3.6F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.25F))
		.texOffs(16, 26).addBox(-2.0F, -2.5F, -4.4F, 4.0F, 1.0F, 2.0F, new CubeDeformation(-0.1F))
		.texOffs(84, 21).addBox(-3.6F, -1.0F, -2.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(84, 21).mirror().addBox(2.6F, -1.0F, -2.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(50, 26).addBox(-2.0F, -3.5F, -0.6F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.2F)), PartPose.offset(0.0F, -7.5F, -4.0F));

		PartDefinition eye = head.addOrReplaceChild("eye", CubeListBuilder.create().texOffs(76, 21).addBox(-1.5F, -1.5F, -0.6F, 3.0F, 3.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offset(0.0F, 0.0F, -3.5F));

		PartDefinition antenna = head.addOrReplaceChild("antenna", CubeListBuilder.create().texOffs(36, 26).addBox(-0.5F, -1.8F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.25F))
		.texOffs(94, 21).addBox(-1.0F, -3.2F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.25F)), PartPose.offset(-1.5F, -3.3F, -0.1F));

		PartDefinition wheel_l = partdefinition.addOrReplaceChild("wheel_l", CubeListBuilder.create().texOffs(110, 0).addBox(-2.0F, -2.0F, -2.0F, 2.0F, 4.0F, 4.0F, new CubeDeformation(0.12F))
		.texOffs(0, 13).addBox(-2.0F, -3.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(-0.02F))
		.texOffs(8, 13).addBox(-2.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(-0.02F))
		.texOffs(118, 21).addBox(-2.4F, -1.0F, -1.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.0F, 21.0F, 0.0F));

		PartDefinition wheel_l_diag = wheel_l.addOrReplaceChild("wheel_l_diag", CubeListBuilder.create().texOffs(110, 0).addBox(-2.0F, -2.0F, -2.0F, 2.0F, 4.0F, 4.0F, new CubeDeformation(0.08F))
		.texOffs(0, 13).addBox(-2.0F, -3.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(-0.06F))
		.texOffs(8, 13).addBox(-2.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(-0.06F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r = partdefinition.addOrReplaceChild("wheel_r", CubeListBuilder.create().texOffs(110, 0).mirror().addBox(0.0F, -2.0F, -2.0F, 2.0F, 4.0F, 4.0F, new CubeDeformation(0.12F)).mirror(false)
		.texOffs(0, 13).mirror().addBox(0.0F, -3.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(-0.02F)).mirror(false)
		.texOffs(8, 13).mirror().addBox(0.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(-0.02F)).mirror(false)
		.texOffs(118, 21).mirror().addBox(1.4F, -1.0F, -1.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(4.0F, 21.0F, 0.0F));

		PartDefinition wheel_r_diag = wheel_r.addOrReplaceChild("wheel_r_diag", CubeListBuilder.create().texOffs(110, 0).mirror().addBox(0.0F, -2.0F, -2.0F, 2.0F, 4.0F, 4.0F, new CubeDeformation(0.08F)).mirror(false)
		.texOffs(0, 13).mirror().addBox(0.0F, -3.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(-0.06F)).mirror(false)
		.texOffs(8, 13).mirror().addBox(0.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(-0.06F)).mirror(false), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition brush = partdefinition.addOrReplaceChild("brush", CubeListBuilder.create().texOffs(0, 26).addBox(-3.0F, -1.0F, -1.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(-0.1F))
		.texOffs(20, 21).addBox(-3.0F, -2.0F, -0.5F, 6.0F, 4.0F, 1.0F, new CubeDeformation(-0.02F))
		.texOffs(34, 21).addBox(-3.0F, -0.5F, -2.0F, 6.0F, 1.0F, 4.0F, new CubeDeformation(-0.02F)), PartPose.offset(0.0F, 22.0F, -7.0F));

		PartDefinition brush_diag = brush.addOrReplaceChild("brush_diag", CubeListBuilder.create().texOffs(20, 21).addBox(-3.0F, -2.0F, -0.5F, 6.0F, 4.0F, 1.0F, new CubeDeformation(-0.02F))
		.texOffs(34, 21).addBox(-3.0F, -0.5F, -2.0F, 6.0F, 1.0F, 4.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 128, 64);
	}

	@Override
	public void setupAnim(State state) {
		resetPose();
		// Las reacciones a los toques sustituyen a lo que estuviera haciendo.
		if (state.brokenTime >= 0f) {
			death(Math.min(state.brokenTime, 1.6f));
		} else if (state.reviveTime >= 0f) {
			revive(state.reviveTime);
		} else if (state.angryTime >= 0f) {
			angry(state.angryTime);
		} else if (state.pokeTime >= 0f) {
			squish(state.pokeTime);
		} else {
			basePose(state);
		}
	}

	// Animaciones "death" y "revive" hechas en Blockbench (tools/muerte.animation.json): {tiempo, x, y, z, salto}.
	private static final float[][] DEATH_BODY_ROT = { {0, 0, 0, 0, 0}, {0.06f, 0, 0, 4, 0}, {0.12f, 0, 0, -4, 0}, {0.18f, 0, 0, 3, 0}, {0.24f, 0, 0, -3, 0}, {0.3f, 0, 0, 0, 0}, {0.9f, 0, 0, 14, 0}, {1.05f, 0, 0, 10.5f, 0}, {1.2f, 0, 0, 12, 0}, {1.6f, 0, 0, 12, 0} };
	private static final float[][] DEATH_BODY_POS = { {0, 0, 0, 0, 0}, {0.5f, 0, 0, 0, 0}, {0.9f, 0, -1.5f, 0, 0}, {1.05f, 0, -0.9f, 0, 0}, {1.2f, 0, -1.2f, 0, 0}, {1.6f, 0, -1.2f, 0, 0} };
	private static final float[][] DEATH_HEAD_ROT = { {0, 0, 0, 0, 0}, {0.08f, 0, 8, 0, 0}, {0.16f, 0, -8, 0, 0}, {0.24f, 0, 5, 0, 0}, {0.32f, 0, 0, 0, 0}, {0.5f, -6, 0, 0, 0}, {1, 38, 0, 8, 0}, {1.15f, 31, 0, 8, 0}, {1.3f, 34, 0, 8, 0}, {1.6f, 34, 0, 8, 0} };
	private static final float[][] DEATH_ANTENNA_ROT = { {0, 0, 0, 0, 0}, {0.5f, 0, 0, 0, 0}, {0.95f, 0, 0, 70, 0}, {1.1f, 0, 0, 55, 0}, {1.25f, 0, 0, 64, 0}, {1.4f, 0, 0, 61, 0}, {1.6f, 0, 0, 62, 0} };
	private static final float[][] DEATH_EYE_SCA = { {0, 1, 1, 1, 0}, {0.2f, 1, 0.3f, 1, 1}, {0.28f, 1, 1, 1, 1}, {0.4f, 1, 0.3f, 1, 1}, {0.46f, 1, 1, 1, 1}, {0.7f, 1, 0.15f, 1, 0}, {1.6f, 1, 0.15f, 1, 0} };
	private static final float[][] DEATH_WHEEL_L_ROT = { {0, 0, 0, 0, 0}, {0.6f, -25, 0, 0, 0}, {0.9f, -18, 0, 0, 0}, {1.6f, -18, 0, 0, 0} };
	private static final float[][] DEATH_WHEEL_R_ROT = { {0, 0, 0, 0, 0}, {0.6f, -25, 0, 0, 0}, {0.9f, -18, 0, 0, 0}, {1.6f, -18, 0, 0, 0} };
	private static final float[][] REVIVE_BODY_ROT = { {0, 0, 0, 12, 0}, {0.257f, 0, 0, 12, 0}, {0.309f, 0, 0, 9, 0}, {0.36f, 0, 0, 12, 0}, {0.411f, 0, 0, 9, 0}, {0.771f, 0, 0, -3, 0}, {0.943f, 0, 0, 1.5f, 0}, {1.2f, 0, 0, 0, 0} };
	private static final float[][] REVIVE_BODY_POS = { {0, 0, -1.2f, 0, 0}, {0.429f, 0, -1.2f, 0, 0}, {0.729f, 0, 1.2f, 0, 0}, {0.9f, 0, -0.3f, 0, 0}, {1.029f, 0, 0.2f, 0, 0}, {1.2f, 0, 0, 0, 0} };
	private static final float[][] REVIVE_HEAD_ROT = { {0, 34, 0, 8, 0}, {0.429f, 34, 0, 8, 0}, {0.771f, -10, 0, -2, 0}, {0.943f, 4, 0, 0, 0}, {1.2f, 0, 0, 0, 0} };
	private static final float[][] REVIVE_ANTENNA_ROT = { {0, 0, 0, 62, 0}, {0.514f, 0, 0, 62, 0}, {0.729f, 0, 0, -25, 0}, {0.857f, 0, 0, 14, 0}, {0.986f, 0, 0, -6, 0}, {1.2f, 0, 0, 0, 0} };
	private static final float[][] REVIVE_EYE_SCA = { {0, 1, 0.15f, 1, 0}, {0.514f, 1, 0.15f, 1, 0}, {0.566f, 1, 1.1f, 1, 1}, {0.617f, 1, 0.3f, 1, 1}, {0.686f, 1, 1, 1, 1}, {1.2f, 1, 1, 1, 0} };
	private static final float[][] REVIVE_WHEEL_L_ROT = { {0, -18, 0, 0, 0}, {0.729f, -18, 0, 0, 0}, {1.2f, 0, 0, 0, 0} };
	private static final float[][] REVIVE_WHEEL_R_ROT = { {0, -18, 0, 0, 0}, {0.729f, -18, 0, 0, 0}, {1.2f, 0, 0, 0, 0} };

	/** Como sample, pero respetando las claves que saltan de golpe (última columna a 1). */
	private static float key(float[][] keys, int col, float t) {
		for (int i = 1; i < keys.length; i++) {
			if (t < keys[i][0]) {
				return keys[i - 1][4] == 1 ? keys[i - 1][col] : sample(keys, col, t);
			}
		}
		return keys[keys.length - 1][col];
	}

	private void pose(float t, float[][] bodyRot, float[][] bodyPos, float[][] headRot, float[][] antennaRot, float[][] eyeSca,
			float[][] wheelLRot, float[][] wheelRRot) {
		float deg = (float) Math.PI / 180f;
		body.xRot = -key(bodyRot, 1, t) * deg;
		body.yRot = -key(bodyRot, 2, t) * deg;
		body.zRot = key(bodyRot, 3, t) * deg;
		body.x += key(bodyPos, 1, t);
		body.y -= key(bodyPos, 2, t);
		body.z += key(bodyPos, 3, t);
		head.xRot = -key(headRot, 1, t) * deg;
		head.yRot = -key(headRot, 2, t) * deg;
		head.zRot = key(headRot, 3, t) * deg;
		antenna.zRot = key(antennaRot, 3, t) * deg;
		eye.xScale = key(eyeSca, 1, t);
		eye.yScale = key(eyeSca, 2, t);
		wheelL.xRot = -key(wheelLRot, 1, t) * deg;
		wheelR.xRot = -key(wheelRRot, 1, t) * deg;
	}

	private void death(float t) {
		pose(t, DEATH_BODY_ROT, DEATH_BODY_POS, DEATH_HEAD_ROT, DEATH_ANTENNA_ROT, DEATH_EYE_SCA, DEATH_WHEEL_L_ROT, DEATH_WHEEL_R_ROT);
	}

	private void revive(float t) {
		pose(t, REVIVE_BODY_ROT, REVIVE_BODY_POS, REVIVE_HEAD_ROT, REVIVE_ANTENNA_ROT, REVIVE_EYE_SCA, REVIVE_WHEEL_L_ROT, REVIVE_WHEEL_R_ROT);
	}

	// Animaciones "poke" y "angry" hechas en Blockbench: {tiempo, x, y, z}.
	private static final float[][] POKE_BODY_POS = { {0, 0, 0, 0}, {.07f, 0, -.6f, 0}, {.2f, 0, .4f, 0}, {.32f, 0, 0, 0}, {.7f, 0, 0, 0} };
	private static final float[][] POKE_BODY_SCA = { {0, 1, 1, 1}, {.07f, 1.18f, .72f, 1.18f}, {.2f, .94f, 1.1f, .94f}, {.32f, 1.04f, .96f, 1.04f}, {.45f, .99f, 1.02f, .99f}, {.7f, 1, 1, 1} };
	private static final float[][] POKE_HEAD_ROT = { {0, 0, 0, 0}, {.07f, -8, 0, 0}, {.2f, 6, 0, 4}, {.32f, -3, 0, -3}, {.45f, 1, 0, 1}, {.7f, 0, 0, 0} };
	private static final float[][] POKE_EYE_SCA = { {0, 1, 1, 1}, {.05f, 1.1f, .15f, 1}, {.3f, 1.1f, .15f, 1}, {.4f, 1, 1.15f, 1}, {.7f, 1, 1, 1} };
	private static final float[][] POKE_ANTENNA_ROT = { {0, 0, 0, 0}, {.07f, 0, 0, -25}, {.18f, 0, 0, 20}, {.3f, 0, 0, -12}, {.42f, 0, 0, 6}, {.55f, 0, 0, -2}, {.7f, 0, 0, 0} };
	private static final float[][] ANGRY_BODY_ROT = { {0, 0, 0, 0}, {.1f, -5, 0, 0}, {1.2f, -5, 0, 0}, {1.8f, 0, 0, 0} };
	private static final float[][] ANGRY_BODY_POS = { {0, 0, 0, 0}, {.1f, .25f, 0, 0}, {.16f, -.25f, 0, 0}, {.22f, .25f, 0, 0}, {.28f, -.25f, 0, 0}, {.34f, .25f, 0, 0}, {.4f, -.25f, 0, 0}, {.46f, .25f, 0, 0}, {.52f, -.25f, 0, 0}, {.58f, .25f, 0, 0}, {.64f, -.25f, 0, 0}, {.7f, .25f, 0, 0}, {.76f, -.25f, 0, 0}, {.82f, .25f, 0, 0}, {.88f, -.25f, 0, 0}, {.94f, .25f, 0, 0}, {1, -.25f, 0, 0}, {1.06f, 0, 0, 0}, {1.3f, 0, .8f, 0}, {1.4f, 0, -.5f, 0}, {1.5f, 0, .6f, 0}, {1.6f, 0, -.4f, 0}, {1.8f, 0, 0, 0} };
	private static final float[][] ANGRY_BODY_SCA = { {0, 1, 1, 1}, {.1f, 1.04f, .94f, 1.04f}, {1.2f, 1.04f, .94f, 1.04f}, {1.4f, 1.1f, .85f, 1.1f}, {1.6f, 1.1f, .85f, 1.1f}, {1.8f, 1, 1, 1} };
	private static final float[][] ANGRY_HEAD_ROT = { {0, 0, 0, 0}, {.08f, 10, 0, 0}, {.1f, 10, 14, 0}, {.18f, 10, -14, 0}, {.26f, 10, 14, 0}, {.34f, 10, -14, 0}, {.42f, 10, 14, 0}, {.5f, 10, -14, 0}, {.58f, 10, 14, 0}, {.66f, 10, -14, 0}, {.74f, 10, 14, 0}, {.82f, 10, -14, 0}, {.9f, 10, 14, 0}, {.98f, 10, -14, 0}, {1.06f, 10, 0, 0}, {1.3f, 14, 0, 0}, {1.8f, 0, 0, 0} };
	private static final float[][] ANGRY_EYE_SCA = { {0, 1, 1, 1}, {.08f, 1.25f, .4f, 1}, {1.5f, 1.25f, .4f, 1}, {1.8f, 1, 1, 1} };
	private static final float[][] ANGRY_ANTENNA_ROT = { {0, 0, 0, 0}, {.1f, 0, 0, 10}, {.16f, 0, 0, -10}, {.22f, 0, 0, 10}, {.28f, 0, 0, -10}, {.34f, 0, 0, 10}, {.4f, 0, 0, -10}, {.46f, 0, 0, 10}, {.52f, 0, 0, -10}, {.58f, 0, 0, 10}, {.64f, 0, 0, -10}, {.7f, 0, 0, 10}, {.76f, 0, 0, -10}, {.82f, 0, 0, 10}, {.88f, 0, 0, -10}, {.94f, 0, 0, 10}, {1, 0, 0, -10}, {1.06f, 0, 0, 0}, {1.4f, 0, 0, 0}, {1.8f, 0, 0, 0} };
	private static final float[][] ANGRY_ANTENNA_SCA = { {0, 1, 1, 1}, {.1f, 1, 1.25f, 1}, {1.4f, 1, 1.25f, 1}, {1.8f, 1, 1, 1} };
	private static final float[][] ANGRY_WHEEL_L_ROT = { {0, 0, 0, 0}, {.4f, 40, 0, 0}, {.7f, -40, 0, 0}, {1, 40, 0, 0}, {1.3f, 0, 0, 0}, {1.8f, 0, 0, 0} };
	private static final float[][] ANGRY_WHEEL_R_ROT = { {0, 0, 0, 0}, {.4f, 40, 0, 0}, {.7f, -40, 0, 0}, {1, 40, 0, 0}, {1.3f, 0, 0, 0}, {1.8f, 0, 0, 0} };

	private void squish(float t) {
		float deg = (float) Math.PI / 180f;
		body.x += sample(POKE_BODY_POS, 1, t);
		body.y -= sample(POKE_BODY_POS, 2, t);
		body.z += sample(POKE_BODY_POS, 3, t);
		body.xScale = sample(POKE_BODY_SCA, 1, t);
		body.yScale = sample(POKE_BODY_SCA, 2, t);
		body.zScale = sample(POKE_BODY_SCA, 3, t);
		head.xRot = -sample(POKE_HEAD_ROT, 1, t) * deg;
		head.zRot = sample(POKE_HEAD_ROT, 3, t) * deg;
		eye.xScale = sample(POKE_EYE_SCA, 1, t);
		eye.yScale = sample(POKE_EYE_SCA, 2, t);
		eye.zScale = sample(POKE_EYE_SCA, 3, t);
		antenna.zRot = sample(POKE_ANTENNA_ROT, 3, t) * deg;
	}

	private void angry(float t) {
		float deg = (float) Math.PI / 180f;
		body.xRot = -sample(ANGRY_BODY_ROT, 1, t) * deg;
		body.x += sample(ANGRY_BODY_POS, 1, t);
		body.y -= sample(ANGRY_BODY_POS, 2, t);
		body.z += sample(ANGRY_BODY_POS, 3, t);
		body.xScale = sample(ANGRY_BODY_SCA, 1, t);
		body.yScale = sample(ANGRY_BODY_SCA, 2, t);
		body.zScale = sample(ANGRY_BODY_SCA, 3, t);
		head.xRot = -sample(ANGRY_HEAD_ROT, 1, t) * deg;
		head.yRot = -sample(ANGRY_HEAD_ROT, 2, t) * deg;
		eye.xScale = sample(ANGRY_EYE_SCA, 1, t);
		eye.yScale = sample(ANGRY_EYE_SCA, 2, t);
		eye.zScale = sample(ANGRY_EYE_SCA, 3, t);
		antenna.zRot = sample(ANGRY_ANTENNA_ROT, 3, t) * deg;
		antenna.xScale = sample(ANGRY_ANTENNA_SCA, 1, t);
		antenna.yScale = sample(ANGRY_ANTENNA_SCA, 2, t);
		antenna.zScale = sample(ANGRY_ANTENNA_SCA, 3, t);
		wheelL.xRot = -sample(ANGRY_WHEEL_L_ROT, 1, t) * deg;
		wheelR.xRot = -sample(ANGRY_WHEEL_R_ROT, 1, t) * deg;
	}

	private void basePose(State state) {
		float t = state.ageInTicks;
		float walk = state.walkAnimationPos;
		boolean moving = state.walkAnimationSpeed > 0.02f;
		// Parado: mira a un lado y a otro (ciclo de 4 s), antena balanceándose y parpadeo del ojo.
		float cycle = (t % 80f) / 80f;
		head.yRot = (float) Math.toRadians(16) * Mth.sin(cycle * Mth.TWO_PI);
		antenna.zRot = (float) Math.toRadians(9) * Mth.sin(cycle * Mth.TWO_PI * 2f);
		float blinkA = (t % 80f);
		if ((blinkA > 37f && blinkA < 41f) || (blinkA > 70f && blinkA < 74f)) {
			eye.yScale = 0.1f;
		}
		body.y += 0.12f * Mth.sin(cycle * Mth.TWO_PI * 2f);
		if (moving) {
			// Las ruedas giran con la distancia recorrida (radio 3 px) y el cuerpo bota.
			float spin = walk * 16f / 3f * 0.6662f * 2f;
			wheelL.xRot = spin;
			wheelR.xRot = spin;
			body.y += 0.18f * Math.abs(Mth.sin(walk * 1.3f));
			body.zRot = (float) Math.toRadians(0.8) * Mth.sin(walk * 1.3f);
			head.yRot = 0f;
		}
		if (state.dock != 0) {
			dockPose(state);
			return;
		}
		if (state.jumpTime >= 0f) {
			jump(state.jumpTime);
			return;
		}
		if (state.activity == 1) {
			// Limpiando: el cepillo da dos vueltas por segundo, mira hacia abajo y vibra.
			brush.xRot = t * 0.628f;
			head.xRot = (float) Math.toRadians(6);
			head.yRot = 0f;
			body.x += 0.12f * Mth.sin(t * 1.57f);
			body.y += 0.08f * Math.abs(Mth.sin(t * 1.57f));
			antenna.zRot = (float) Math.toRadians(6) * Mth.sin(t * 1.57f);
		} else if (state.activity == 2) {
			// Cargando: la antena late como una luz.
			antenna.yScale = 1f + 0.15f * (0.5f + 0.5f * Mth.sin(t * 0.4f));
		}
	}

	// Animación de salto de Blockbench: {tiempo, valores...}. En Java xRot y la posición y llevan el signo cambiado.
	private static final float[][] BODY_ROT = { {0, 0}, {.12f, 7}, {.3f, 2}, {.48f, -6}, {.6f, -2}, {.75f, 1}, {.9f, 0} };
	private static final float[][] BODY_Y = { {0, 0}, {.12f, .5f}, {.3f, .7f}, {.48f, .4f}, {.6f, -.1f}, {.75f, .2f}, {.9f, 0} };
	private static final float[][] BODY_SCALE = { {0, 1.04f, .9f, 1.04f}, {.12f, .96f, 1.08f, .96f}, {.3f, 1, 1, 1}, {.48f, .98f, 1.04f, .98f}, {.6f, 1.05f, .92f, 1.05f}, {.75f, .98f, 1.04f, .98f}, {.9f, 1, 1, 1} };
	private static final float[][] BRUSH_POS = { {0, -.2f, 0}, {.12f, 1.5f, .2f}, {.3f, 1, 0}, {.48f, -.3f, -.2f}, {.6f, -.1f, 0}, {.75f, .1f, 0}, {.9f, 0, 0} };
	private static final float[][] BRUSH_ROT = { {0, 0}, {.6f, 180}, {.9f, 180} };
	private static final float[][] WHEEL_Y = { {0, 0}, {.12f, -.6f}, {.48f, -.8f}, {.6f, 0}, {.9f, 0} };
	private static final float[][] WHEEL_ROT = { {0, 0}, {.55f, -300}, {.9f, -360} };
	private static final float[][] HEAD_ROT = { {0, 0}, {.12f, 6}, {.3f, 0}, {.48f, -10}, {.6f, -6}, {.75f, 3}, {.9f, 0} };
	private static final float[][] EYE_SCALE = { {0, .6f}, {.12f, 1.15f}, {.48f, 1.15f}, {.6f, .2f}, {.75f, 1}, {.9f, 1} };
	private static final float[][] ANTENNA_ROT = { {0, 0}, {.12f, -22}, {.3f, -6}, {.48f, 16}, {.6f, 28}, {.7f, -14}, {.8f, 7}, {.9f, 0} };

	/** Valor de la columna {@code col} (1 = primer valor) en el instante t, con interpolación lineal. */
	private static float sample(float[][] keys, int col, float t) {
		if (t <= keys[0][0]) {
			return keys[0][col];
		}
		for (int i = 1; i < keys.length; i++) {
			if (t <= keys[i][0]) {
				float k = (t - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0]);
				return Mth.lerp(k, keys[i - 1][col], keys[i][col]);
			}
		}
		return keys[keys.length - 1][col];
	}

	// Animaciones de carga de Blockbench (charge_start, charge, charge_end).
	private static final float[][] CS_BODY_POS = { {0, 0, 0}, {.25f, 0, .35f}, {.35f, 0, -.15f}, {.5f, .25f, 0}, {.7f, -.25f, 0}, {1, -.2f, 0} };
	private static final float[][] CS_BODY_ROT = { {0, 0}, {.25f, -2.5f}, {.4f, 1.5f}, {.7f, 0}, {1, 0} };
	private static final float[][] CS_HEAD = { {0, 0}, {.25f, -5}, {.45f, 7}, {.75f, -6}, {1, -5} };
	private static final float[][] CS_ANT = { {0, 0}, {.25f, 20}, {.4f, -18}, {.55f, 10}, {.75f, -4}, {1, 0} };
	private static final float[][] CS_EYE = { {0, 1, 1}, {.3f, 1.15f, 1.2f}, {.5f, 1.15f, 1.2f}, {.8f, 1, .35f}, {1, 1, .35f} };
	private static final float[][] C_BODY_Y = { {0, -.2f}, {1.5f, .15f}, {3, -.2f} };
	private static final float[][] C_BODY_SC = { {0, 1, 1, 1}, {1.5f, 1.012f, 1.02f, 1.012f}, {3, 1, 1, 1} };
	private static final float[][] C_HEAD = { {0, -5}, {1.5f, -1}, {3, -5} };
	private static final float[][] C_EYE = { {0, .35f}, {.75f, .6f}, {1.5f, .8f}, {2.25f, .6f}, {3, .35f} };
	private static final float[][] C_ANT_Z = { {0, 0}, {.75f, 4}, {1.5f, 0}, {2.25f, -4}, {3, 0} };
	private static final float[][] C_ANT_SC = { {0, 1}, {.25f, 1.18f}, {.5f, 1}, {1, 1}, {1.25f, 1.18f}, {1.5f, 1}, {2, 1}, {2.25f, 1.18f}, {2.5f, 1}, {3, 1} };
	private static final float[][] CE_BODY_Y = { {0, -.2f}, {.2f, .6f}, {.4f, -.1f}, {.6f, 0} };
	private static final float[][] CE_HEAD = { {0, -5}, {.2f, 8}, {.6f, 0} };
	private static final float[][] CE_EYE = { {0, 1, .35f}, {.2f, 1.15f, 1.2f}, {.6f, 1, 1} };
	private static final float[][] CE_ANT_Z = { {0, 0}, {.15f, 14}, {.3f, -11}, {.45f, 5}, {.6f, 0} };

	/** Entrando, girando, cargando o saliendo de la estación. */
	private void dockPose(State state) {
		float deg = (float) Math.PI / 180f;
		float t = state.dockTime;
		switch (state.dock) {
			case 1, 6 -> {
				// Conduce: las ruedas giran y el cuerpo vibra un poco.
				float spin = state.ageInTicks * 0.45f * (state.dock == 1 ? 1f : 1f);
				wheelL.xRot = spin;
				wheelR.xRot = spin;
				body.y += 0.12f * Math.abs(Mth.sin(state.ageInTicks * 0.8f));
			}
			case 2 -> {
				wheelL.xRot = state.ageInTicks * 0.3f;
				wheelR.xRot = -state.ageInTicks * 0.3f;
			}
			case 3 -> {
				float k = Math.min(t, 1f);
				body.x += 0f;
				body.z += sample(CS_BODY_POS, 2, k);
				body.y -= sample(CS_BODY_POS, 1, k);
				body.xRot = -sample(CS_BODY_ROT, 1, k) * deg;
				head.xRot = -sample(CS_HEAD, 1, k) * deg;
				antenna.xRot = -sample(CS_ANT, 1, k) * deg;
				eye.xScale = sample(CS_EYE, 1, k);
				eye.yScale = sample(CS_EYE, 2, k);
			}
			case 4 -> {
				float k = t % 3f;
				body.y -= sample(C_BODY_Y, 1, k);
				body.xScale = sample(C_BODY_SC, 1, k);
				body.yScale = sample(C_BODY_SC, 2, k);
				body.zScale = sample(C_BODY_SC, 3, k);
				head.xRot = -sample(C_HEAD, 1, k) * deg;
				eye.yScale = sample(C_EYE, 1, k);
				antenna.zRot = sample(C_ANT_Z, 1, k) * deg;
				float as = sample(C_ANT_SC, 1, k);
				antenna.xScale = as;
				antenna.yScale = as;
				antenna.zScale = as;
			}
			default -> {
				float k = Math.min(t, 0.6f);
				body.y -= sample(CE_BODY_Y, 1, k);
				head.xRot = -sample(CE_HEAD, 1, k) * deg;
				eye.xScale = sample(CE_EYE, 1, k);
				eye.yScale = sample(CE_EYE, 2, k);
				antenna.zRot = sample(CE_ANT_Z, 1, k) * deg;
			}
		}
	}

	private void jump(float t) {
		float deg = (float) Math.PI / 180f;
		body.xRot = -sample(BODY_ROT, 1, t) * deg;
		body.y -= sample(BODY_Y, 1, t);
		body.xScale = sample(BODY_SCALE, 1, t);
		body.yScale = sample(BODY_SCALE, 2, t);
		body.zScale = sample(BODY_SCALE, 3, t);
		brush.y -= sample(BRUSH_POS, 1, t);
		brush.z += sample(BRUSH_POS, 2, t);
		brush.xRot = -sample(BRUSH_ROT, 1, t) * deg;
		float wy = sample(WHEEL_Y, 1, t);
		wheelL.y -= wy;
		wheelR.y -= wy;
		wheelL.xRot = -sample(WHEEL_ROT, 1, t) * deg;
		wheelR.xRot = wheelL.xRot;
		head.xRot = -sample(HEAD_ROT, 1, t) * deg;
		eye.yScale = sample(EYE_SCALE, 1, t);
		antenna.xRot = -sample(ANTENNA_ROT, 1, t) * deg;
	}

	public static class Renderer extends MobRenderer<CleanerRobot, State, CleanerRobotModel> {
		private static final Identifier[] TEXTURES = {
				CopperWorks.id("textures/entity/cleaner_robot.png"), CopperWorks.id("textures/entity/cleaner_robot_ox1.png"),
				CopperWorks.id("textures/entity/cleaner_robot_ox2.png"), CopperWorks.id("textures/entity/cleaner_robot_ox3.png") };
		/** Solo los píxeles que brillan en la oscuridad (ojo y pilotos). */
		private static final Identifier GLOW = CopperWorks.id("textures/entity/cleaner_robot_glow.png");

		public Renderer(EntityRendererProvider.Context context) {
			super(context, new CleanerRobotModel(context.bakeLayer(LAYER)), 0.4f);
			addLayer(new dev.copperworks.client.paint.PaintLayer<>(this, "cleaner_robot"));
			// Roto se le apagan las luces.
			addLayer(new net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer<>(this, state -> GLOW,
					(state, age) -> state.brokenTime >= 0f ? 0f : 1f, getModel(), net.minecraft.client.renderer.rendertype.RenderTypes::entityTranslucentEmissive, false));
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(CleanerRobot robot, State state, float partialTick) {
			super.extractRenderState(robot, state, partialTick);
			state.paint = robot.getPaint();
			state.activity = robot.getActivity();
			state.stage = robot.getStage();
			state.jumpTime = robot.getJumpTime(partialTick);
			state.dock = robot.getDock();
			state.dockTime = robot.getDockTime(partialTick);
			state.pokeTime = robot.getPokeTime(partialTick);
			state.angryTime = robot.getAngryTime(partialTick);
			state.brokenTime = robot.getBrokenTime(partialTick);
			state.reviveTime = robot.getReviveTime(partialTick);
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
