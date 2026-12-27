package dev.copperworks.client;

import dev.copperworks.kinetic.Kinetics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.deco.DecoGearBlock;
import dev.copperworks.deco.DecoGearBlockEntity;
import dev.copperworks.deco.DecoValveBlockEntity;
import dev.copperworks.deco.SlidingDoorBlock;
import dev.copperworks.deco.SlidingDoorBlockEntity;
import dev.copperworks.kinetic.Spin;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** La hoja de la puerta corredera, la rueda del engranaje de adorno y el volante del grifo. */
public final class DecoRenderers {
	private DecoRenderers() {
	}

	private static void fill(BlockModelResolver resolver, BlockModelRenderState target, RotorBlock.Part part) {
		resolver.update(target, RotorBlock.of(ModBlocks.ROTOR, part), BlockDisplayContext.create());
	}

	public static class DoorState extends BlockEntityRenderState {
		final BlockModelRenderState leaf = new BlockModelRenderState();
		Direction facing = Direction.NORTH;
		float shift;
	}

	public static class Door implements BlockEntityRenderer<SlidingDoorBlockEntity, DoorState> {
		private final BlockModelResolver resolver;

		public Door(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public DoorState createRenderState() {
			return new DoorState();
		}

		@Override
		public void extractRenderState(SlidingDoorBlockEntity door, DoorState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(door, state, crumbling);
			var block = door.getBlockState();
			// La bisagra derecha lleva la hoja en espejo: así los tiradores de una puerta doble quedan en el centro.
			boolean upper = block.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER;
			boolean mirrored = block.getValue(DoorBlock.HINGE) == DoorHingeSide.RIGHT;
			fill(resolver, state.leaf, upper ? mirrored ? RotorBlock.Part.SLIDE_TOP_M : RotorBlock.Part.SLIDE_TOP
					: mirrored ? RotorBlock.Part.SLIDE_BOTTOM_M : RotorBlock.Part.SLIDE_BOTTOM);
			state.facing = block.getValue(DoorBlock.FACING);
			state.shift = door.slide(partialTick) * SlidingDoorBlock.direction(block) * 14f / 16f;
		}

		@Override
		public void submit(DoorState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(180f - state.facing.toYRot()));
			// Un pelín más pequeña para que no parpadee contra la pared en la que se mete.
			pose.scale(0.999f, 0.999f, 0.999f);
			pose.translate(-0.5f + state.shift, -0.5f, -0.5f);
			state.leaf.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	public static class GearState extends BlockEntityRenderState {
		final BlockModelRenderState wheel = new BlockModelRenderState();
		Direction facing = Direction.NORTH;
		float angle;
	}

	public static class Gear implements BlockEntityRenderer<DecoGearBlockEntity, GearState> {
		private final BlockModelResolver resolver;

		public Gear(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public GearState createRenderState() {
			return new GearState();
		}

		@Override
		public void extractRenderState(DecoGearBlockEntity gear, GearState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(gear, state, crumbling);
			fill(resolver, state.wheel, RotorBlock.Part.DECO_GEAR);
			var block = gear.getBlockState();
			state.facing = block.getValue(DecoGearBlock.FACING);
			// Los de al lado giran al revés y medio diente desfasados, como si engranaran.
			BlockPos pos = gear.getBlockPos();
			boolean odd = ((pos.getX() + pos.getY() + pos.getZ()) & 1) != 0;
			int power = block.getValue(DecoGearBlock.POWER);
			int rpm = power > 0 ? Kinetics.rpm(gear) : block.getValue(DecoGearBlock.SPINNING) ? 10 : 0;
			float angle = power > 0 ? Spin.angle(gear, partialTick) : Spin.angle(gear.getLevel(), rpm, partialTick);
			state.angle = odd ? 22.5f - angle : angle;
		}

		@Override
		public void submit(GearState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			switch (state.facing) {
				case UP -> pose.mulPose(Axis.XP.rotationDegrees(90f));
				case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90f));
				default -> pose.mulPose(Axis.YP.rotationDegrees(180f - state.facing.toYRot()));
			}
			pose.mulPose(Axis.ZP.rotationDegrees(state.angle));
			pose.translate(-0.5f, -0.5f, -0.5f);
			state.wheel.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	public static class ValveState extends BlockEntityRenderState {
		final BlockModelRenderState wheel = new BlockModelRenderState();
		float angle;
	}

	public static class Valve implements BlockEntityRenderer<DecoValveBlockEntity, ValveState> {
		private final BlockModelResolver resolver;

		public Valve(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public ValveState createRenderState() {
			return new ValveState();
		}

		@Override
		public void extractRenderState(DecoValveBlockEntity valve, ValveState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(valve, state, crumbling);
			fill(resolver, state.wheel, RotorBlock.Part.DECO_WHEEL);
			state.angle = valve.turn(partialTick) * 405f;
		}

		@Override
		public void submit(ValveState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(-state.angle));
			pose.translate(-0.5f, 0f, -0.5f);
			state.wheel.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}
}
