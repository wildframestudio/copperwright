package dev.copperworks.client;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.copperworks.CopperWorks;
import dev.copperworks.item.KnightArmorItem;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Dibuja la armadura del Caballero: la capa ondea, los engranajes giran y las vetas brillan. */
public final class KnightArmorRenderer implements ArmorRenderer {
	private record Frame(HumanoidModel<HumanoidRenderState> wearer, HumanoidRenderState state, EquipmentSlot slot) {
	}

	private static final Identifier GLOW = CopperWorks.id("textures/armor/knight_glow.png");

	private final ArmorModel model = new ArmorModel(KnightArmorMesh.createBodyLayer().bakeRoot());

	static void register() {
		ArmorRenderer.register(new KnightArmorRenderer(), ModItems.KNIGHT_HELMET, ModItems.KNIGHT_CHESTPLATE, ModItems.KNIGHT_LEGGINGS,
				ModItems.KNIGHT_BOOTS);
	}

	@Override
	public void render(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, EquipmentSlot slot, int light,
			HumanoidModel<HumanoidRenderState> wearer) {
		int stage = Math.clamp(KnightArmorItem.stage(stack), 0, 3);
		Identifier texture = CopperWorks.id("textures/armor/knight" + (stage == 0 ? "" : "_ox" + stage) + ".png");
		Frame frame = new Frame(wearer, state, slot);
		collector.submitModel(model, frame, pose, RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		// Las vetas, el núcleo y la visera brillan de noche; el óxido las apaga. Van sobre la misma malla, así que la capa
		// de abajo no puede ser la de armadura normal: se adelanta un poco hacia la cámara y taparía el brillo.
		if (stage < 2 && !state.isInvisible) {
			collector.order(1).submitModel(model, frame, pose, RenderTypes.entityTranslucentEmissive(GLOW), 0xF000F0, OverlayTexture.NO_OVERLAY,
					state.outlineColor, null);
		}
		if (stack.hasFoil()) {
			collector.order(2).submitModel(model, frame, pose, RenderTypes.entityGlint(), light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		}
	}

	private static final class ArmorModel extends Model<Frame> {
		private static final float TO_RAD = (float) Math.PI / 180f;
		/** Los engranajes de delante y detrás giran sobre z; los de los lados, sobre x. */
		private static final String[] FACING = { "head/gear_brow", "body/gear_chest", "right_arm/gear_elbow_r", "left_arm/gear_elbow_l",
				"right_leg/gear_knee_r", "left_leg/gear_knee_l" };
		private static final String[] SIDEWAYS = { "head/gear_ear_r", "head/gear_ear_l", "right_arm/gear_shoulder_r", "left_arm/gear_shoulder_l",
				"right_leg/right_boot/gear_ankle_r", "left_leg/left_boot/gear_ankle_l" };

		private final ModelPart head, body, rightArm, leftArm, rightLeg, leftLeg, waist, chestGear, bootR, bootL;
		private final ModelPart[] cape = new ModelPart[4];
		private final ModelPart[] flaps = new ModelPart[3];
		private final ModelPart[] plume = new ModelPart[2];
		private final Map<String, ModelPart> gears = new HashMap<>();

		ArmorModel(ModelPart root) {
			super(root, RenderTypes::armorCutoutNoCull);
			head = root.getChild("head");
			body = root.getChild("body");
			rightArm = root.getChild("right_arm");
			leftArm = root.getChild("left_arm");
			rightLeg = root.getChild("right_leg");
			leftLeg = root.getChild("left_leg");
			waist = body.getChild("waist");
			chestGear = body.getChild("gear_chest");
			bootR = rightLeg.getChild("right_boot");
			bootL = leftLeg.getChild("left_boot");
			ModelPart part = body;
			for (int i = 0; i < cape.length; i++) {
				cape[i] = part = part.getChild("cape_" + (i + 1));
			}
			flaps[0] = waist.getChild("flap_front_r");
			flaps[1] = waist.getChild("flap_front_l");
			flaps[2] = waist.getChild("flap_back");
			plume[0] = head.getChild("plume_1");
			plume[1] = plume[0].getChild("plume_2");
			for (String[] group : new String[][] { FACING, SIDEWAYS }) {
				for (String path : group) {
					ModelPart gear = root;
					for (String name : path.split("/")) {
						gear = gear.getChild(name);
					}
					gears.put(path, gear);
				}
			}
		}

		@Override
		public void setupAnim(Frame frame) {
			resetPose();
			HumanoidRenderState state = frame.state();
			HumanoidModel<HumanoidRenderState> wearer = frame.wearer();
			wearer.setupAnim(state);
			root().loadPose(wearer.root().storePose());
			head.loadPose(wearer.head.storePose());
			body.loadPose(wearer.body.storePose());
			rightArm.loadPose(wearer.rightArm.storePose());
			leftArm.loadPose(wearer.leftArm.storePose());
			rightLeg.loadPose(wearer.rightLeg.storePose());
			leftLeg.loadPose(wearer.leftLeg.storePose());
			show(frame.slot());
			animate(state);
		}

		/** Cada pieza de la armadura enseña solo su parte. */
		private void show(EquipmentSlot slot) {
			boolean chest = slot == EquipmentSlot.CHEST;
			boolean legs = slot == EquipmentSlot.LEGS;
			boolean feet = slot == EquipmentSlot.FEET;
			head.visible = slot == EquipmentSlot.HEAD;
			body.visible = chest || legs;
			body.skipDraw = !chest;
			chestGear.visible = chest;
			cape[0].visible = chest;
			waist.visible = legs;
			rightArm.visible = leftArm.visible = chest;
			rightLeg.visible = leftLeg.visible = legs || feet;
			rightLeg.skipDraw = leftLeg.skipDraw = !legs;
			gears.get("right_leg/gear_knee_r").visible = gears.get("left_leg/gear_knee_l").visible = legs;
			bootR.visible = bootL.visible = feet;
		}

		private void animate(HumanoidRenderState state) {
			// Los engranajes giran despacio y se aceleran al andar.
			float turn = (state.ageInTicks * 3f + state.walkAnimationPos * 40f) % 360f * TO_RAD;
			for (String path : FACING) {
				gears.get(path).zRot += path.startsWith("left") ? -turn : turn;
			}
			for (String path : SIDEWAYS) {
				gears.get(path).xRot += turn;
			}
			// La capa sigue la misma física que la del juego y se curva un poco más en cada tramo.
			float back, side = 0f;
			if (state instanceof AvatarRenderState avatar) {
				back = (avatar.capeLean / 2f + avatar.capeFlap) * TO_RAD;
				side = avatar.capeLean2 / 2f * TO_RAD;
			} else {
				back = state.walkAnimationSpeed * 0.9f;
			}
			back = Math.clamp(back, 0f, 1.5f);
			cape[0].xRot += 0.06f + back * 0.85f + (float) Math.sin(state.ageInTicks * 0.09f) * 0.015f;
			cape[0].zRot += side * 0.5f;
			for (int i = 1; i < cape.length; i++) {
				cape[i].xRot += back * 0.08f + (float) Math.sin(state.ageInTicks * 0.09f - i * 0.9f) * (0.012f + back * 0.03f);
			}
			// Los faldones acompañan a la pierna que se adelanta.
			flaps[0].xRot += Math.min(0f, rightLeg.xRot) * 0.9f;
			flaps[1].xRot += Math.min(0f, leftLeg.xRot) * 0.9f;
			flaps[2].xRot += Math.max(0f, Math.max(rightLeg.xRot, leftLeg.xRot)) * 0.9f;
			// El penacho ondea y se tumba al correr.
			for (int i = 0; i < plume.length; i++) {
				plume[i].xRot += back * 0.15f + (float) Math.sin(state.ageInTicks * 0.13f - i) * 0.05f;
			}
		}
	}
}
