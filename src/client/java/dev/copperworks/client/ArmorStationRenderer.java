package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.ArmorStationBlock;
import dev.copperworks.block.ArmorStationBlockEntity;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Los brazos, la pinza y el engranaje de la estación, y la armadura guardada de pie en la plataforma. */
public class ArmorStationRenderer implements BlockEntityRenderer<ArmorStationBlockEntity, ArmorStationRenderer.State> {
	/** Las piezas móviles: nombre en la animación, modelo y centro de giro (en píxeles). */
	private enum Piece {
		ARM_RIGHT("arm_right", RotorBlock.Part.STATION_ARM_RIGHT, 18f, 18f, 14f),
		ARM_LEFT("arm_left", RotorBlock.Part.STATION_ARM_LEFT, -2f, 18f, 14f),
		ARM_HEAD("arm_head", RotorBlock.Part.STATION_HEAD_ARM, 8f, 31f, 13f),
		CLAMP("clamp", RotorBlock.Part.STATION_CLAMP, 8f, 31f, 24.5f),
		GEAR("gear", RotorBlock.Part.STATION_GEAR, 8f, 7f, 13.25f);

		final String bone;
		final RotorBlock.Part part;
		final float x, y, z;

		Piece(String bone, RotorBlock.Part part, float x, float y, float z) {
			this.bone = bone;
			this.part = part;
			this.x = x / 16f;
			this.y = y / 16f;
			this.z = z / 16f;
		}
	}

	public static class State extends BlockEntityRenderState {
		final BlockModelRenderState[] models = new BlockModelRenderState[Piece.values().length];
		final float[][] rotations = new float[Piece.values().length][];
		final ItemStack[] armor = new ItemStack[ArmorStationBlockEntity.SLOTS.length];
		final HumanoidRenderState body = new HumanoidRenderState();
		Direction facing = Direction.NORTH;

		State() {
			for (int i = 0; i < models.length; i++) {
				models[i] = new BlockModelRenderState();
			}
		}
	}

	private final BlockModelResolver resolver;

	public ArmorStationRenderer(BlockEntityRendererProvider.Context context) {
		this.resolver = context.blockModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ArmorStationBlockEntity station, State state, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(station, state, crumbling);
		var block = station.getBlockState();
		state.facing = block.getValue(ArmorStationBlock.FACING);
		long time = station.getLevel() == null ? 0 : station.getLevel().getGameTime();
		float age = time - station.started() + partialTick;
		boolean moving = age >= 0 && age < ArmorStationBlockEntity.ANIMATION_TICKS;
		boolean powered = block.getValue(ArmorStationBlock.POWER) > 0;
		MechAnimations.Animation animation = MechAnimations.station(moving ? "equip" : "idle");
		// Sin fuerza, todo quieto.
		float seconds = moving ? age / 20f : powered ? ((time % 24000) + partialTick) / 20f : 0f;
		for (Piece piece : Piece.values()) {
			int i = piece.ordinal();
			RotorBlock.Part part = RotorBlock.oxidized(piece.part, block.getValue(Oxidation.STAGE));
			dev.copperworks.client.paint.PaintedParts.fill(resolver, station.getBlockPos(), state.models[i], part);
			state.rotations[i] = animation.sample(animation.rotations(), piece.bone, seconds);
		}
		for (int i = 0; i < state.armor.length; i++) {
			state.armor[i] = station.piece(ArmorStationBlockEntity.SLOTS[i]).copy();
		}
		state.body.ageInTicks = (time % 24000) + partialTick;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		paint(state, pose, collector);
	}

	/** Para la guía: los brazos sin bloque detrás, en un instante de su animación, con la armadura que se diga. */
	static void demo(State state, BlockModelResolver resolver, Direction facing, String name, float seconds, ItemStack[] armor) {
		state.facing = facing;
		MechAnimations.Animation animation = MechAnimations.station(name);
		for (Piece piece : Piece.values()) {
			GuideRigs.fill(resolver, state.models[piece.ordinal()], piece.part);
			state.rotations[piece.ordinal()] = animation.sample(animation.rotations(), piece.bone, seconds);
		}
		for (int i = 0; i < state.armor.length; i++) {
			state.armor[i] = i < armor.length && armor[i] != null ? armor[i] : ItemStack.EMPTY;
		}
		state.body.ageInTicks = seconds * 20f;
	}

	/** Aparte del renderizador para que la guía dibuje los mismos brazos. */
	static void paint(State state, PoseStack pose, SubmitNodeCollector collector) {
		pose.pushPose();
		// Los modelos están hechos mirando al norte.
		pose.translate(0.5f, 0f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(180f - state.facing.toYRot()));
		pose.translate(-0.5f, 0f, -0.5f);
		for (Piece piece : new Piece[] { Piece.ARM_RIGHT, Piece.ARM_LEFT, Piece.ARM_HEAD, Piece.GEAR }) {
			pose.pushPose();
			turn(pose, state, piece);
			draw(pose, collector, state, piece);
			// La pinza cuelga de la punta del brazo de arriba.
			if (piece == Piece.ARM_HEAD) {
				turn(pose, state, Piece.CLAMP);
				draw(pose, collector, state, Piece.CLAMP);
			}
			pose.popPose();
		}
		// La armadura guardada, algo adelantada y encogida para que la mochila no se clave en el marco.
		pose.translate(0.5f, 2f / 16f, 6f / 16f);
		pose.scale(-0.9f, -0.9f, 0.9f);
		pose.translate(0f, -1.501f, 0f);
		for (int i = 0; i < state.armor.length; i++) {
			if (!state.armor[i].isEmpty()) {
				MechArmorRenderer.instance.submit(pose, collector, state.armor[i], state.body, ArmorStationBlockEntity.SLOTS[i], state.lightCoords, null);
			}
		}
		pose.popPose();
	}

	private static void turn(PoseStack pose, State state, Piece piece) {
		float[] rotation = state.rotations[piece.ordinal()];
		pose.translate(piece.x, piece.y, piece.z);
		pose.mulPose(Axis.XP.rotationDegrees(rotation[0]));
		pose.mulPose(Axis.YP.rotationDegrees(rotation[1]));
		pose.mulPose(Axis.ZP.rotationDegrees(rotation[2]));
		pose.translate(-piece.x, -piece.y, -piece.z);
	}

	private static void draw(PoseStack pose, SubmitNodeCollector collector, State state, Piece piece) {
		state.models[piece.ordinal()].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
	}
}
