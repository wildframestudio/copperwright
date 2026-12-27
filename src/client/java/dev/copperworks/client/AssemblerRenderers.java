package dev.copperworks.client;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.AssemblerArmBlock;
import dev.copperworks.block.AssemblerArmBlockEntity;
import dev.copperworks.block.AssemblerPanelBlockEntity;
import dev.copperworks.block.AssemblerStructure;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Las piezas móviles de la ensambladora: los dos brazos y, sobre la cinta del medio, el pórtico con su imán. */
public final class AssemblerRenderers {
	private AssemblerRenderers() {
	}

	private static BlockModelRenderState[] models(int count) {
		BlockModelRenderState[] models = new BlockModelRenderState[count];
		for (int i = 0; i < count; i++) {
			models[i] = new BlockModelRenderState();
		}
		return models;
	}

	private static void fill(BlockModelResolver resolver, BlockEntityRenderState entity, BlockModelRenderState model, RotorBlock.Part part) {
		dev.copperworks.client.paint.PaintedParts.fill(resolver, entity.blockPos, model, part);
	}

	private static void draw(BlockModelRenderState model, PoseStack pose, SubmitNodeCollector collector, int light) {
		model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
	}

	/** Gira alrededor de un punto dado en píxeles. */
	private static void turn(PoseStack pose, float x, float y, float z, float[] rotation) {
		pose.translate(x / 16f, y / 16f, z / 16f);
		pose.mulPose(Axis.YP.rotationDegrees(rotation[1]));
		pose.mulPose(Axis.ZP.rotationDegrees(rotation[2]));
		pose.translate(-x / 16f, -y / 16f, -z / 16f);
	}

	private static void turnBlock(PoseStack pose, float degrees) {
		pose.translate(0.5f, 0f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(degrees));
		pose.translate(-0.5f, 0f, -0.5f);
	}

	// --- Brazos ---

	public static class ArmState extends BlockEntityRenderState {
		/** Torreta, brazo, antebrazo, cabeza, dedo a, dedo b y punta. */
		final BlockModelRenderState[] models = AssemblerRenderers.models(7);
		final float[][] rotations = new float[5][3];
		float fingerA;
		float fingerB;
		float facing;
		boolean welder;
		boolean holding;
		final ItemStackRenderState item = new ItemStackRenderState();
	}

	public static class Arm implements BlockEntityRenderer<AssemblerArmBlockEntity, ArmState> {
		private static final String[] BONES = { "turret", "upper", "fore", "head", "bit" };

		private final BlockModelResolver resolver;
		private final ItemModelResolver items;

		public Arm(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
			this.items = context.itemModelResolver();
		}

		/** El brazo se asoma sobre la cinta de al lado. */
		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public ArmState createRenderState() {
			return new ArmState();
		}

		@Override
		public void extractRenderState(AssemblerArmBlockEntity arm, ArmState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(arm, state, crumbling);
			var block = arm.getBlockState();
			// Los modelos tienen la cinta al este.
			state.facing = 270f - block.getValue(AssemblerArmBlock.FACING).toYRot();
			state.welder = arm.welder();
			int ox = block.getValue(Oxidation.STAGE);
			RotorBlock.Part[] parts = { RotorBlock.Part.ASM_TURRET, RotorBlock.Part.ASM_UPPER, RotorBlock.Part.ASM_FORE,
					state.welder ? RotorBlock.Part.ASM_WELD : RotorBlock.Part.ASM_GRIP, RotorBlock.Part.ASM_FINGER_A,
					RotorBlock.Part.ASM_FINGER_B, RotorBlock.Part.ASM_BIT };
			for (int i = 0; i < parts.length; i++) {
				fill(resolver, state, state.models[i], RotorBlock.oxidized(parts[i], ox));
			}

			var level = arm.getLevel();
			AssemblerPanelBlockEntity panel = level != null && arm.panel() != null
					&& level.getBlockEntity(arm.panel()) instanceof AssemblerPanelBlockEntity found && found.formed() ? found : null;
			String name = "desplegar";
			float seconds = 0f;
			ItemStack held = ItemStack.EMPTY;
			if (panel != null) {
				float age = panel.formedAge(partialTick);
				float picking = panel.pickAge(partialTick);
				if (age < 24f) {
					seconds = age / 20f;
				} else if (!state.welder && picking < AssemblerPanelBlockEntity.PICK_TICKS) {
					name = panel.pickToStore() ? "guardar" : "coger_colocar";
					seconds = picking / 20f;
					held = panel.picked();
				} else if (panel.working()) {
					float cycle = panel.cycle(partialTick);
					name = state.welder ? "soldar" : "coger_colocar";
					seconds = Math.min(0.999f, cycle % 1f) * (state.welder ? 2.7f : 2.6f);
					if (!state.welder && !panel.shownNeed().isEmpty()) {
						held = panel.shownNeed().get((int) cycle % panel.shownNeed().size());
					}
				} else {
					name = "reposo";
					seconds = ((level.getGameTime() % 24000) + partialTick) / 20f;
				}
			}
			MechAnimations.Animation animation = MechAnimations.assembler((state.welder ? "soldador_" : "pinza_") + name);
			for (int i = 0; i < BONES.length; i++) {
				state.rotations[i] = animation.sample(animation.rotations(), BONES[i], seconds);
			}
			// El gesto de guardar gira hacia el lado de la entrada; si el cofre está al otro, se gira al revés una vez cogida la pieza.
			if (name.equals("guardar") && !arm.getBlockPos()
					.relative(block.getValue(AssemblerArmBlock.FACING).getClockWise().getOpposite()).equals(panel.chest())) {
				float[] turret = state.rotations[0];
				float mirrored = Math.clamp((seconds - 1f) / 0.4f, 0f, 1f);
				state.rotations[0] = new float[] { turret[0], turret[1] * (1f - 2f * mirrored), turret[2] };
			}
			state.fingerA = animation.sample(animation.positions(), "finger_a", seconds)[0];
			state.fingerB = animation.sample(animation.positions(), "finger_b", seconds)[0];
			// Lleva la pieza desde que la agarra hasta que la suelta.
			state.holding = (name.equals("coger_colocar") || name.equals("guardar")) && seconds >= 0.8f && seconds < 1.82f && !held.isEmpty();
			if (state.holding) {
				items.updateForTopItem(state.item, held, ItemDisplayContext.FIXED, level, null, 0);
			}
		}

		@Override
		public void submit(ArmState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			paint(state, pose, collector);
		}

		/** Para la guía: el brazo sin bloque detrás, en un instante de una de sus animaciones. */
		static void demo(ArmState state, BlockModelResolver resolver, Direction facing, boolean welder, String name, float seconds) {
			state.facing = 270f - facing.toYRot();
			state.welder = welder;
			RotorBlock.Part[] parts = { RotorBlock.Part.ASM_TURRET, RotorBlock.Part.ASM_UPPER, RotorBlock.Part.ASM_FORE,
					welder ? RotorBlock.Part.ASM_WELD : RotorBlock.Part.ASM_GRIP, RotorBlock.Part.ASM_FINGER_A, RotorBlock.Part.ASM_FINGER_B,
					RotorBlock.Part.ASM_BIT };
			for (int i = 0; i < parts.length; i++) {
				GuideRigs.fill(resolver, state.models[i], parts[i]);
			}
			MechAnimations.Animation animation = MechAnimations.assembler((welder ? "soldador_" : "pinza_") + name);
			for (int i = 0; i < BONES.length; i++) {
				state.rotations[i] = animation.sample(animation.rotations(), BONES[i], seconds);
			}
			state.fingerA = animation.sample(animation.positions(), "finger_a", seconds)[0];
			state.fingerB = animation.sample(animation.positions(), "finger_b", seconds)[0];
			state.holding = name.equals("coger_colocar") && seconds >= 0.8f && seconds < 1.82f;
		}

		/** Aparte del renderizador para que la guía dibuje el mismo brazo. */
		static void paint(ArmState state, PoseStack pose, SubmitNodeCollector collector) {
			int light = state.lightCoords;
			pose.pushPose();
			turnBlock(pose, state.facing);
			turn(pose, 8, 12, 8, state.rotations[0]);
			draw(state.models[0], pose, collector, light);
			turn(pose, 8, 16, 8, state.rotations[1]);
			draw(state.models[1], pose, collector, light);
			turn(pose, 8, 26, 8, state.rotations[2]);
			draw(state.models[2], pose, collector, light);
			turn(pose, 18, 26, 8, state.rotations[3]);
			draw(state.models[3], pose, collector, light);
			if (state.welder) {
				turn(pose, 18, 17, 8, state.rotations[4]);
				draw(state.models[6], pose, collector, light);
			} else {
				pose.pushPose();
				pose.translate(state.fingerA / 16f, 0f, 0f);
				draw(state.models[4], pose, collector, light);
				pose.popPose();
				pose.pushPose();
				pose.translate(state.fingerB / 16f, 0f, 0f);
				draw(state.models[5], pose, collector, light);
				pose.popPose();
				if (state.holding) {
					pose.translate(18f / 16f, 17.5f / 16f, 8f / 16f);
					pose.scale(0.3f, 0.3f, 0.3f);
					state.item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
				}
			}
			pose.popPose();
		}
	}

	// --- Pórtico ---

	public static class PanelState extends BlockEntityRenderState {
		/** Pórtico, imán y luces. */
		final BlockModelRenderState[] models = AssemblerRenderers.models(3);
		boolean formed;
		boolean lit;
		boolean piece;
		/** Cuánto lleva formado (0 a 1) y hacia dónde mira para verse de frente. */
		float built;
		float towardsCamera;
		/** De la terminal a la cinta del medio. */
		float dx, dy, dz;
		float facing;
		float[] gantry = new float[3];
		float[] clamp = new float[3];
		int middleLight;
		final ItemStackRenderState item = new ItemStackRenderState();
		final BuildingPiece shape = new BuildingPiece();
		/** Lo que se ve dentro del cofre: dónde está (respecto a la cinta del medio), su luz y cada hueco. */
		boolean chest;
		float chestX, chestY, chestZ;
		int chestLight;
		final float[] chestTurn = new float[AssemblerPanelBlockEntity.STORE];
		final boolean[] stored = new boolean[AssemblerPanelBlockEntity.STORE];
		final ItemStackRenderState[] storedItems = new ItemStackRenderState[AssemblerPanelBlockEntity.STORE];
		final BuildingPiece[] storedShapes = new BuildingPiece[AssemblerPanelBlockEntity.STORE];
	}

	public static class Panel implements BlockEntityRenderer<AssemblerPanelBlockEntity, PanelState> {
		private final BlockModelResolver resolver;
		private final ItemModelResolver items;

		public Panel(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
			this.items = context.itemModelResolver();
		}

		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public PanelState createRenderState() {
			return new PanelState();
		}

		@Override
		public void extractRenderState(AssemblerPanelBlockEntity panel, PanelState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(panel, state, crumbling);
			var level = panel.getLevel();
			AssemblerStructure machine = level != null && panel.formed() ? AssemblerStructure.find(level, panel.getBlockPos(), null) : null;
			state.formed = machine != null;
			if (machine == null) {
				return;
			}
			var at = machine.middle().subtract(panel.getBlockPos());
			state.dx = at.getX();
			state.dy = at.getY();
			state.dz = at.getZ();
			state.facing = -machine.facing().toYRot();
			state.middleLight = LevelRenderer.getLightCoords(level, machine.middle().above());
			int ox = panel.getBlockState().getValue(Oxidation.STAGE);
			fill(resolver, state, state.models[0], RotorBlock.oxidized(RotorBlock.Part.ASM_GANTRY, ox));
			fill(resolver, state, state.models[1], RotorBlock.oxidized(RotorBlock.Part.ASM_CLAMP, ox));

			// Verde montando o cogiendo piezas; ámbar mientras espera.
			boolean busy = panel.working() || panel.pickAge(partialTick) < AssemblerPanelBlockEntity.PICK_TICKS;
			state.lit = panel.running();
			if (state.lit) {
				fill(resolver, state, state.models[2], busy ? RotorBlock.Part.ASM_GLOW_WORK : RotorBlock.Part.ASM_GLOW_WAIT);
			}

			MechAnimations.Animation forming = MechAnimations.assembler("portico_formar");
			float seconds = panel.formedAge(partialTick) / 20f;
			state.gantry = forming.sample(forming.positions(), "gantry", seconds);
			state.clamp = forming.sample(forming.positions(), "clamp", seconds);

			// Mientras fabrica, bajo el imán está el holograma de la pieza, que se va haciendo de verdad por capas.
			state.piece = panel.running() && !panel.shownResult().isEmpty();
			if (state.piece) {
				items.updateForTopItem(state.item, panel.shownResult(), ItemDisplayContext.FIXED, level, null, 0);
				state.shape.read(state.item);
				state.built = panel.built(partialTick);
				Vec3 centre = machine.at(8, 13, 8);
				state.towardsCamera = (float) Math.toDegrees(Math.atan2(cameraPos.x - centre.x, cameraPos.z - centre.z));
			}

			// El almacén, de pie en los huecos del cofre.
			BlockPos chest = panel.chest();
			state.chest = chest != null;
			if (state.chest) {
				var offset = chest.subtract(machine.middle());
				state.chestX = offset.getX();
				state.chestY = offset.getY();
				state.chestZ = offset.getZ();
				state.chestLight = LevelRenderer.getLightCoords(level, chest.above());
				for (int i = 0; i < AssemblerPanelBlockEntity.STORE; i++) {
					ItemStack stack = panel.getItem(AssemblerPanelBlockEntity.PLANS + i);
					state.stored[i] = !stack.isEmpty();
					if (state.stored[i]) {
						if (state.storedItems[i] == null) {
							state.storedItems[i] = new ItemStackRenderState();
							state.storedShapes[i] = new BuildingPiece();
						}
						items.updateForTopItem(state.storedItems[i], stack, ItemDisplayContext.GUI, level, null, 0);
						state.storedShapes[i].read(state.storedItems[i]);
						double x = chest.getX() + (4.5 + 3.5 * (i % 3)) / 16, z = chest.getZ() + (4.5 + 3.5 * (i / 3)) / 16;
						state.chestTurn[i] = (float) Math.toDegrees(Math.atan2(cameraPos.x - x, cameraPos.z - z));
					}
				}
			}
		}

		@Override
		public void submit(PanelState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			paint(state, pose, collector);
		}

		/** Para la guía: el pórtico sobre la cinta del medio, formado hace {@code formed} segundos. */
		static void demo(PanelState state, BlockModelResolver resolver, Direction facing, float formed, boolean working) {
			state.formed = true;
			state.chest = false;
			state.facing = -facing.toYRot();
			GuideRigs.fill(resolver, state.models[0], RotorBlock.Part.ASM_GANTRY);
			GuideRigs.fill(resolver, state.models[1], RotorBlock.Part.ASM_CLAMP);
			state.lit = true;
			GuideRigs.fill(resolver, state.models[2], working ? RotorBlock.Part.ASM_GLOW_WORK : RotorBlock.Part.ASM_GLOW_WAIT);
			MechAnimations.Animation forming = MechAnimations.assembler("portico_formar");
			state.gantry = forming.sample(forming.positions(), "gantry", formed);
			state.clamp = forming.sample(forming.positions(), "clamp", formed);
		}

		/** Aparte del renderizador para que la guía dibuje el mismo pórtico. */
		static void paint(PanelState state, PoseStack pose, SubmitNodeCollector collector) {
			if (!state.formed) {
				return;
			}
			pose.pushPose();
			pose.translate(state.dx, state.dy, state.dz);
			if (state.chest) {
				float size = 3f / 16f;
				for (int i = 0; i < AssemblerPanelBlockEntity.STORE; i++) {
					if (!state.stored[i]) {
						continue;
					}
					pose.pushPose();
					pose.translate(state.chestX + (4.5f + 3.5f * (i % 3)) / 16f, state.chestY + 9f / 16f + size * state.storedShapes[i].top(),
							state.chestZ + (4.5f + 3.5f * (i / 3)) / 16f);
					pose.mulPose(Axis.YP.rotationDegrees(state.chestTurn[i]));
					pose.scale(size, size, size);
					state.storedShapes[i].submit(pose, collector, state.chestLight, 1f);
					pose.popPose();
				}
			}
			if (state.piece) {
				// De pie, colgando justo debajo del imán (su cara de abajo está a 16,5 px).
				pose.pushPose();
				pose.translate(0.5f, (16.4f - AssemblerPanelBlockEntity.PIECE_SIZE * state.shape.top()) / 16f, 0.5f);
				pose.mulPose(Axis.YP.rotationDegrees(state.towardsCamera));
				float size = AssemblerPanelBlockEntity.PIECE_SIZE / 16f;
				pose.scale(size, size, size);
				state.shape.submit(pose, collector, state.middleLight, state.built);
				pose.popPose();
			}
			turnBlock(pose, state.facing);
			pose.translate(state.gantry[0] / 16f, state.gantry[1] / 16f, state.gantry[2] / 16f);
			draw(state.models[0], pose, collector, state.middleLight);
			if (state.lit) {
				// Un pelín por fuera, para que no parpadee contra la lámpara apagada.
				pose.pushPose();
				pose.translate(0.5f, 0.5f, 0.5f);
				pose.scale(1.001f, 1.001f, 1.001f);
				pose.translate(-0.5f, -0.5f, -0.5f);
				draw(state.models[2], pose, collector, state.middleLight);
				pose.popPose();
			}
			pose.translate(state.clamp[0] / 16f, state.clamp[1] / 16f, state.clamp[2] / 16f);
			draw(state.models[1], pose, collector, state.middleLight);
			pose.popPose();
		}
	}
}
