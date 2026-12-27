package dev.copperworks.client;

import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.copperworks.CopperWorks;
import dev.copperworks.item.MechArmorItem;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Dibuja la armadura mecánica 3D (con su mochila) y la anima. */
public final class MechArmorRenderer implements ArmorRenderer {
	/** Lo necesario para colocar la armadura en el momento de dibujarla. */
	record Frame(HumanoidModel<HumanoidRenderState> wearer, HumanoidRenderState state, EquipmentSlot slot, boolean tank) {
	}

	private final ArmorModel model = new ArmorModel(MechArmorMesh.create().bakeRoot());

	static void register() {
		instance = new MechArmorRenderer();
		ArmorRenderer.register(instance, ModItems.MECH_HELMET, ModItems.MECH_CHESTPLATE, ModItems.MECH_LEGGINGS, ModItems.MECH_BOOTS);
	}

	/** El modelo compartido, para dibujar la armadura guardada en la estación. */
	static MechArmorRenderer instance;

	@Override
	public void render(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, EquipmentSlot slot, int light,
			HumanoidModel<HumanoidRenderState> wearer) {
		submit(pose, collector, stack, state, slot, light, wearer);
	}

	/** Dibuja una pieza; sin nadie que la lleve ({@code wearer} nulo) queda de pie y quieta. */
	void submit(PoseStack pose, SubmitNodeCollector collector, ItemStack stack, HumanoidRenderState state, EquipmentSlot slot, int light,
			HumanoidModel<HumanoidRenderState> wearer) {
		int stage = Math.clamp(MechArmorItem.stage(stack), 0, 3);
		Identifier texture = CopperWorks.id("textures/armor/copper_mech" + (stage == 0 ? "" : "_ox" + stage) + ".png");
		Frame frame = new Frame(wearer, state, slot, MechArmorItem.hasTank(stack));
		collector.submitModel(model, frame, pose, RenderTypes.armorCutoutNoCull(texture), light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		if (stack.hasFoil()) {
			collector.submitModel(model, frame, pose, RenderTypes.armorEntityGlint(), light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
		}
	}

	private static final class ArmorModel extends Model<Frame> {
		private static final float TO_RAD = (float) Math.PI / 180f;
		private final ModelPart head, body, rightArm, leftArm, rightLeg, leftLeg;
		private final ModelPart waist, jetpack, jetpackTank, gearChest, gearKneeR, gearKneeL, bootR, bootL;
		private final Map<String, ModelPart> whole = new java.util.HashMap<>();
		/** Las piezas con nombre propio que se mueven solas. */
		private final Map<String, ModelPart> extras = new java.util.HashMap<>();

		ArmorModel(ModelPart root) {
			super(root, RenderTypes::armorCutoutNoCull);
			head = root.getChild("head");
			body = root.getChild("body");
			rightArm = root.getChild("right_arm");
			leftArm = root.getChild("left_arm");
			rightLeg = root.getChild("right_leg");
			leftLeg = root.getChild("left_leg");
			waist = body.getChild("waist");
			jetpack = body.getChild("jetpack");
			jetpackTank = jetpack.getChild("jetpack_tank");
			gearChest = body.getChild("gear_chest");
			gearKneeR = rightLeg.getChild("gear_knee_r");
			gearKneeL = leftLeg.getChild("gear_knee_l");
			bootR = rightLeg.getChild("right_boot");
			bootL = leftLeg.getChild("left_boot");
			add(head, "gear_brow", "gear_ear_r", "gear_ear_l");
			add(body, "gear_chest");
			add(waist, "flap_front_r", "flap_front_l", "flap_back", "flap_side_r", "flap_side_l");
			add(jetpack, "gear_jet_r", "gear_jet_l", "thruster_r", "thruster_l", "gauge_needle_r", "gauge_needle_l", "gear_valve");
			add(rightArm, "gear_shoulder_r");
			add(leftArm, "gear_shoulder_l");
			add(rightLeg, "gear_knee_r");
			add(leftLeg, "gear_knee_l");
			add(bootR, "gear_ankle_r");
			add(bootL, "gear_ankle_l");
			extras.put("jetpack", jetpack);
			// Los huesos principales y las botas solo los mueven las animaciones de la armadura vacía: puesta, van con el
			// jugador (si se les suman las claves de andar o volar, la armadura se desacompasa y lo atraviesa).
			whole.put("head", head);
			whole.put("body", body);
			whole.put("right_arm", rightArm);
			whole.put("left_arm", leftArm);
			whole.put("right_leg", rightLeg);
			whole.put("left_leg", leftLeg);
			whole.put("right_boot", bootR);
			whole.put("left_boot", bootL);
		}

		private void add(ModelPart parent, String... names) {
			for (String name : names) {
				extras.put(name, parent.getChild(name));
			}
		}

		@Override
		public void setupAnim(Frame frame) {
			resetPose();
			HumanoidRenderState state = frame.state();
			HumanoidModel<HumanoidRenderState> wearer = frame.wearer();
			if (wearer != null) {
				wearer.setupAnim(state);
				root().loadPose(wearer.root().storePose());
				head.loadPose(wearer.head.storePose());
				body.loadPose(wearer.body.storePose());
				rightArm.loadPose(wearer.rightArm.storePose());
				leftArm.loadPose(wearer.leftArm.storePose());
				rightLeg.loadPose(wearer.rightLeg.storePose());
				leftLeg.loadPose(wearer.leftLeg.storePose());
			}
			show(frame.slot(), frame.tank());
			animate(state);
		}

		/** Cada pieza de la armadura enseña solo su parte. */
		private void show(EquipmentSlot slot, boolean tank) {
			boolean chest = slot == EquipmentSlot.CHEST;
			boolean legs = slot == EquipmentSlot.LEGS;
			boolean feet = slot == EquipmentSlot.FEET;
			head.visible = slot == EquipmentSlot.HEAD;
			body.visible = chest || legs;
			body.skipDraw = !chest;
			gearChest.visible = chest;
			jetpack.visible = chest;
			jetpackTank.visible = tank;
			waist.visible = legs;
			rightArm.visible = leftArm.visible = chest;
			rightLeg.visible = leftLeg.visible = legs || feet;
			rightLeg.skipDraw = leftLeg.skipDraw = !legs;
			gearKneeR.visible = gearKneeL.visible = legs;
			bootR.visible = bootL.visible = feet;
		}

		private void animate(HumanoidRenderState state) {
			JetpackClient.Motion motion = state instanceof AvatarRenderState avatar ? JetpackClient.motion(avatar.id) : null;
			float seconds = state.ageInTicks / 20f;
			float flight = motion == null ? 0f : motion.flight;
			float walk = Math.min(1f, state.walkAnimationSpeed * 2f) * (1f - flight);
			// El paso de la animación va al ritmo de las piernas del jugador.
			float stride = (state.walkAnimationPos * 0.6662f / ((float) Math.PI * 2f) + 0.5f) % 1f;
			add(MechAnimations.get("idle"), seconds, 1f - flight - walk);
			add(MechAnimations.get("walk"), stride, walk);
			add(MechAnimations.get("fly"), seconds, flight);
			if (state instanceof MechSuitRenderer.State suit) {
				MechAnimations.Animation off = MechAnimations.get("quitarse");
				// Al abrirse, los engranajes dan un acelerón.
				if (off != null) {
					off.spins().forEach((bone, spin) -> spin(bone, spin.axis(), Math.min(suit.left, off.length()) * spin.degreesPerSecond()));
				}
				if (off != null && suit.left < off.length()) {
					add(off, suit.left, 1f);
					addWhole(off, suit.left);
				} else if (MechAnimations.get("esperando") != null) {
					// La espera empieza donde acaba la otra, para que no dé un salto.
					add(MechAnimations.get("esperando"), suit.left - (off == null ? 0f : off.length()), 1f);
					addWhole(MechAnimations.get("esperando"), suit.left - (off == null ? 0f : off.length()));
				}
			}
			MechAnimations.spins("idle").forEach((bone, spin) -> {
				float degrees = motion == null ? seconds * spin.degreesPerSecond() : motion.spins.getOrDefault(bone, 0f);
				spin(bone, spin.axis(), degrees);
			});
		}

		private void spin(String bone, char axis, float degrees) {
			ModelPart part = extras.get(bone);
			if (part == null) {
				return;
			}
			switch (axis) {
				// Mismo cambio de signo que hace Blockbench al exportar.
				case 'x' -> part.xRot -= degrees * TO_RAD;
				case 'y' -> part.yRot -= degrees * TO_RAD;
				default -> part.zRot += degrees * TO_RAD;
			}
		}

		private void add(MechAnimations.Animation animation, float time, float weight) {
			apply(extras, animation, time, weight);
		}

		private void addWhole(MechAnimations.Animation animation, float time) {
			apply(whole, animation, time, 1f);
		}

		private void apply(Map<String, ModelPart> parts, MechAnimations.Animation animation, float time, float weight) {
			if (weight <= 0f) {
				return;
			}
			for (Map.Entry<String, ModelPart> extra : parts.entrySet()) {
				ModelPart part = extra.getValue();
				if (animation.rotations().containsKey(extra.getKey())) {
					float[] r = animation.sample(animation.rotations(), extra.getKey(), time);
					part.xRot -= r[0] * TO_RAD * weight;
					part.yRot -= r[1] * TO_RAD * weight;
					part.zRot += r[2] * TO_RAD * weight;
				}
				if (animation.positions().containsKey(extra.getKey())) {
					float[] p = animation.sample(animation.positions(), extra.getKey(), time);
					part.x += p[0] * weight;
					part.y -= p[1] * weight;
					part.z += p[2] * weight;
				}
			}
		}
	}
}
