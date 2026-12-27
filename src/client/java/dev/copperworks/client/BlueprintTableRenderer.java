package dev.copperworks.client;

import net.minecraft.core.Direction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.BlueprintTableBlock;
import dev.copperworks.block.BlueprintTableBlockEntity;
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
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** Las piezas móviles de la mesa de planos: tablero, hoja, regla, flexo y rollo. */
public class BlueprintTableRenderer implements BlockEntityRenderer<BlueprintTableBlockEntity, BlueprintTableRenderer.State> {
	private static final String[] BONES = { "tablero", "hoja", "regla", "lampara", "rollo" };

	public static class State extends BlockEntityRenderState {
		final BlockModelRenderState[] models = new BlockModelRenderState[5];
		final float[][] rotations = new float[5][3];
		float[] sheetScale = { 1f, 1f, 1f };
		float[] ruler = new float[3];
		float facing;

		State() {
			for (int i = 0; i < models.length; i++) {
				models[i] = new BlockModelRenderState();
			}
		}
	}

	private final BlockModelResolver resolver;

	public BlueprintTableRenderer(BlockEntityRendererProvider.Context context) {
		this.resolver = context.blockModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(BlueprintTableBlockEntity table, State state, float partialTick, Vec3 cameraPos,
			ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(table, state, crumbling);
		var block = table.getBlockState();
		state.facing = -block.getValue(BlueprintTableBlock.FACING).toYRot();
		float since = table.since(partialTick);
		MechAnimations.Animation animation = MechAnimations.table(table.open() ? "abrir" : "cerrar");
		// Sin haberse abierto nunca, la postura de cerrada es el principio de "abrir".
		if (!table.open() && since > animation.length()) {
			animation = MechAnimations.table("abrir");
			since = 0f;
		}
		for (int i = 0; i < BONES.length; i++) {
			state.rotations[i] = animation.sample(animation.rotations(), BONES[i], since);
		}
		state.sheetScale = animation.scales().containsKey("hoja") ? animation.sample(animation.scales(), "hoja", since) : new float[] { 1, 1, 1 };
		state.ruler = animation.sample(animation.positions(), "regla", since);
		// La bombilla se enciende con el flexo ya encima de la hoja.
		boolean lit = table.open() ? since >= 0.85f : since < 0.25f && table.since(partialTick) < 0.25f;
		int ox = block.getValue(Oxidation.STAGE);
		RotorBlock.Part[] parts = { RotorBlock.Part.BT_BOARD, RotorBlock.Part.BT_SHEET, RotorBlock.Part.BT_RULER,
				lit ? RotorBlock.Part.BT_LAMP_ON : RotorBlock.Part.BT_LAMP, RotorBlock.Part.BT_ROLL };
		for (int i = 0; i < parts.length; i++) {
			dev.copperworks.client.paint.PaintedParts.fill(resolver, table.getBlockPos(), state.models[i], RotorBlock.oxidized(parts[i], ox));
		}
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		paint(state, pose, collector);
	}

	/** Para la guía: el tablero sin bloque detrás; {@code since} son los segundos desde que se abrió. */
	static void demo(State state, BlockModelResolver resolver, Direction facing, boolean open, float since) {
		state.facing = -facing.toYRot();
		MechAnimations.Animation animation = MechAnimations.table("abrir");
		float seconds = open ? since : 0f;
		for (int i = 0; i < BONES.length; i++) {
			state.rotations[i] = animation.sample(animation.rotations(), BONES[i], seconds);
		}
		state.sheetScale = animation.scales().containsKey("hoja") ? animation.sample(animation.scales(), "hoja", seconds) : new float[] { 1, 1, 1 };
		state.ruler = animation.sample(animation.positions(), "regla", seconds);
		RotorBlock.Part[] parts = { RotorBlock.Part.BT_BOARD, RotorBlock.Part.BT_SHEET, RotorBlock.Part.BT_RULER,
				open && since >= 0.85f ? RotorBlock.Part.BT_LAMP_ON : RotorBlock.Part.BT_LAMP, RotorBlock.Part.BT_ROLL };
		for (int i = 0; i < parts.length; i++) {
			GuideRigs.fill(resolver, state.models[i], parts[i]);
		}
	}

	/** Aparte del renderizador para que la guía dibuje el mismo tablero. */
	static void paint(State state, PoseStack pose, SubmitNodeCollector collector) {
		pose.pushPose();
		pose.translate(0.5f, 0f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(state.facing));
		pose.translate(-0.5f, 0f, -0.5f);
		// Tablero, con la hoja y la regla encima.
		pose.pushPose();
		turn(pose, 8, 13, 13.5f, state.rotations[0]);
		draw(state, 0, pose, collector);
		if (state.sheetScale[2] > 0.03f) {
			pose.pushPose();
			pose.translate(0.5f, 14f / 16f, 3f / 16f);
			pose.scale(state.sheetScale[0], state.sheetScale[1], state.sheetScale[2]);
			pose.translate(-0.5f, -14f / 16f, -3f / 16f);
			draw(state, 1, pose, collector);
			pose.popPose();
		}
		pose.translate(state.ruler[0] / 16f, state.ruler[1] / 16f, state.ruler[2] / 16f);
		draw(state, 2, pose, collector);
		pose.popPose();
		pose.pushPose();
		turn(pose, -11, 24.5f, 12, state.rotations[3]);
		draw(state, 3, pose, collector);
		pose.popPose();
		pose.pushPose();
		turn(pose, 27.25f, 14.5f, 2.25f, state.rotations[4]);
		draw(state, 4, pose, collector);
		pose.popPose();
		pose.popPose();
	}

	private static void turn(PoseStack pose, float x, float y, float z, float[] rotation) {
		pose.translate(x / 16f, y / 16f, z / 16f);
		pose.mulPose(Axis.ZP.rotationDegrees(rotation[2]));
		pose.mulPose(Axis.YP.rotationDegrees(rotation[1]));
		pose.mulPose(Axis.XP.rotationDegrees(rotation[0]));
		pose.translate(-x / 16f, -y / 16f, -z / 16f);
	}

	private static void draw(State state, int model, PoseStack pose, SubmitNodeCollector collector) {
		state.models[model].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
	}
}
