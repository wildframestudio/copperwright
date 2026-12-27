package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.CrusherBlock;
import dev.copperworks.block.CrusherBlockEntity;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.block.ShaftBlock;
import dev.copperworks.block.ShaftBlockEntity;
import dev.copperworks.block.WaterWheelBlock;
import dev.copperworks.block.WaterWheelBlockEntity;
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
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Renderizadores de las piezas que giran: la rueda hidráulica y los rodillos del triturador. */
public final class SpinningRenderers {
	private SpinningRenderers() {
	}

	private static void fill(BlockModelResolver resolver, BlockEntityRenderState entity, BlockModelRenderState target, RotorBlock.Part part) {
		dev.copperworks.client.paint.PaintedParts.fill(resolver, entity.blockPos, target, part);
	}

	// ---------------------------------------------------------------- rueda hidráulica

	public static class WheelState extends BlockEntityRenderState {
		final BlockModelRenderState rotor = new BlockModelRenderState();
		float angle;
		Direction.Axis axis = Direction.Axis.Z;
	}

	public static class WheelRenderer implements BlockEntityRenderer<WaterWheelBlockEntity, WheelState> {
		private final BlockModelResolver resolver;

		public WheelRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public WheelState createRenderState() {
			return new WheelState();
		}

		@Override
		public void extractRenderState(WaterWheelBlockEntity wheel, WheelState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(wheel, state, crumbling);
			fill(resolver, state, state.rotor, switch (wheel.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)) {
				case 1 -> RotorBlock.Part.WHEEL_1;
				case 2 -> RotorBlock.Part.WHEEL_2;
				case 3 -> RotorBlock.Part.WHEEL_3;
				default -> RotorBlock.Part.WHEEL;
			});
			state.angle = wheel.getAngle(partialTick);
			state.axis = wheel.getBlockState().getValue(WaterWheelBlock.AXIS);
		}

		@Override
		public void submit(WheelState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			// El modelo de la rueda está hecho con el eje en Z: lo giramos para que coincida con el eje del bloque.
			switch (state.axis) {
				case X -> pose.mulPose(Axis.YP.rotationDegrees(90f));
				case Y -> pose.mulPose(Axis.XP.rotationDegrees(90f));
				default -> {
				}
			}
			// En vertical el giro del modelo sale al revés que en el eje: se invierte para que coincidan.
			pose.mulPose(Axis.ZP.rotationDegrees(state.axis == Direction.Axis.Y ? -state.angle : state.angle));
			pose.translate(-0.5f, -0.5f, -0.5f);
			state.rotor.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- bomba de agua

	public static class PumpState extends ShaftState {
		final BlockModelRenderState intake = new BlockModelRenderState();
		final BlockModelRenderState port = new BlockModelRenderState();
		/** Cuánto se hincha al chupar, de 0 a 1. */
		float pulse;
		Direction facing = Direction.NORTH;
		final BlockModelRenderState needle = new BlockModelRenderState();
		float needleAngle;
	}

	/** Temblor de la aguja del manómetro (fotogramas de Blockbench, uno cada 0,15 s). */
	private static final float[] NEEDLE = { -30, -24, -33, -26, -31, -23, -29, -34, -25, -30, -27, -33, -24, -31, -26, -32, -25, -29, -33, -27, -30 };

	public static class PumpRenderer implements BlockEntityRenderer<dev.copperworks.block.WaterPumpBlockEntity, PumpState> {
		private final BlockModelResolver resolver;

		public PumpRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public PumpState createRenderState() {
			return new PumpState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.WaterPumpBlockEntity pump, PumpState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(pump, state, crumbling);
			fill(resolver, state, state.rotor, RotorBlock.oxidized(RotorBlock.Part.PUMP_ROTOR, pump.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			state.angle = pump.getAngle(partialTick);
			fill(resolver, state, state.needle, RotorBlock.Part.PUMP_NEEDLE);
			state.facing = pump.getBlockState().getValue(dev.copperworks.block.WaterPumpBlock.FACING);
			fill(resolver, state, state.intake, RotorBlock.oxidized(RotorBlock.Part.PUMP_INTAKE, pump.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			fill(resolver, state, state.port, RotorBlock.oxidized(RotorBlock.Part.PUMP_PORT, pump.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			state.needleAngle = 0f;
			state.pulse = 0f;
			if (pump.getBlockState().getValue(dev.copperworks.block.WaterPumpBlock.POWER) > 0) {
				// Dos latidos cada 3 segundos, como en la animación "funcionando" de Blockbench.
				float beat = (pump.getLevel().getGameTime() % 30 + partialTick) / 30f;
				state.pulse = 0.5f - 0.5f * net.minecraft.util.Mth.cos(beat * net.minecraft.util.Mth.TWO_PI);
				float frame = ((pump.getLevel().getGameTime() % 60) + partialTick) / 3f;
				int i = (int) frame % (NEEDLE.length - 1);
				state.needleAngle = net.minecraft.util.Mth.lerp(frame - (int) frame, NEEDLE[i], NEEDLE[i + 1]);
			}
		}

		@Override
		public void submit(PumpState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(state.angle));
			pose.translate(-0.5f, -0.5f, -0.5f);
			state.rotor.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			pose.pushPose();
			pose.translate(0.5f, 0.5f / 16f, 0.5f);
			pose.scale(1f + 0.08f * state.pulse, 1f, 1f + 0.08f * state.pulse);
			pose.translate(-0.5f, -0.5f / 16f, -0.5f);
			state.intake.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			pose.pushPose();
			pose.translate(0.5f, 13.5f / 16f, 0.5f);
			pose.scale(1f + 0.04f * state.pulse, 1f + 0.06f * state.pulse, 1f + 0.04f * state.pulse);
			pose.translate(-0.5f, -13.5f / 16f, -0.5f);
			state.port.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			pose.pushPose();
			// La aguja gira con el manómetro (el modelo lo lleva al norte).
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(180f - state.facing.toYRot()));
			pose.translate(-0.5f, 0f, -0.5f);
			pose.translate(12f / 16f, 11.5f / 16f, 0.22f / 16f);
			pose.mulPose(Axis.ZP.rotationDegrees(state.needleAngle));
			pose.translate(-12f / 16f, -11.5f / 16f, -0.22f / 16f);
			state.needle.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- grifo

	public static class TapState extends BlockEntityRenderState {
		final BlockModelRenderState valve = new BlockModelRenderState();
		final BlockModelRenderState stream = new BlockModelRenderState();
		Direction facing = Direction.NORTH;
		float valveAngle;
		float streamLength;
	}

	/** Interpola entre fotogramas {segundos, valor}. */
	private static float keyframes(float time, float[][] frames) {
		for (int i = 1; i < frames.length; i++) {
			if (time < frames[i][0]) {
				float t = Math.max(0f, (time - frames[i - 1][0]) / (frames[i][0] - frames[i - 1][0]));
				return net.minecraft.util.Mth.lerp(t, frames[i - 1][1], frames[i][1]);
			}
		}
		return frames[frames.length - 1][1];
	}

	private static final float[][] VALVE_OPEN = { { 0f, 0f }, { 0.25f, 98f }, { 0.33f, 87f }, { 0.4f, 90f } };
	private static final float[][] VALVE_CLOSE = { { 0f, 90f }, { 0.25f, -8f }, { 0.33f, 3f }, { 0.4f, 0f } };
	private static final float[][] STREAM_ON = { { 0f, 0f }, { 0.15f, 0.01f }, { 0.4f, 1f } };
	private static final float[][] STREAM_OFF = { { 0f, 1f }, { 0.2f, 0.01f }, { 0.4f, 0f } };

	public static class TapRenderer implements BlockEntityRenderer<dev.copperworks.block.WaterTapBlockEntity, TapState> {
		private final BlockModelResolver resolver;

		public TapRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public TapState createRenderState() {
			return new TapState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.WaterTapBlockEntity tap, TapState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(tap, state, crumbling);
			fill(resolver, state, state.valve, RotorBlock.oxidized(RotorBlock.Part.TAP_VALVE, tap.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			fill(resolver, state, state.stream, RotorBlock.Part.TAP_STREAM);
			state.facing = tap.getBlockState().getValue(dev.copperworks.block.WaterTapBlock.FACING);
			boolean open = tap.getBlockState().getValue(dev.copperworks.block.WaterTapBlock.OPEN);
			state.valveAngle = keyframes(tap.sinceOpenChange(partialTick), open ? VALVE_OPEN : VALVE_CLOSE);
			state.streamLength = keyframes(tap.sinceFlowChange(partialTick), tap.isFlowing() ? STREAM_ON : STREAM_OFF);
		}

		@Override
		public void submit(TapState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			// Mismo giro que el modelo quieto del bloque (hecho con la entrada al norte).
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(180f - state.facing.toYRot()));
			pose.translate(-0.5f, 0f, -0.5f);
			pose.pushPose();
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(state.valveAngle));
			pose.translate(-0.5f, 0f, -0.5f);
			state.valve.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			if (state.streamLength > 0.02f) {
				pose.translate(0f, 0.75f / 16f, 0f);
				pose.scale(1f, state.streamLength, 1f);
				pose.translate(0f, -0.75f / 16f, 0f);
				state.stream.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			}
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- regulador

	public static class RegulatorState extends BlockEntityRenderState {
		final BlockModelRenderState needle = new BlockModelRenderState();
		Direction.Axis axis = Direction.Axis.Z;
		float angle;
	}

	public static class RegulatorRenderer implements BlockEntityRenderer<dev.copperworks.block.RegulatorBlockEntity, RegulatorState> {
		private final BlockModelResolver resolver;

		public RegulatorRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public RegulatorState createRenderState() {
			return new RegulatorState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.RegulatorBlockEntity regulator, RegulatorState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(regulator, state, crumbling);
			fill(resolver, state, state.needle, RotorBlock.Part.REGULATOR_NEEDLE);
			state.axis = regulator.getBlockState().getValue(dev.copperworks.block.RegulatorBlock.AXIS);
			state.angle = regulator.needleAngle(partialTick);
		}

		@Override
		public void submit(RegulatorState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			// Mismos giros que el modelo del bloque (hecho a lo largo del eje Z).
			switch (state.axis) {
				case X -> pose.mulPose(Axis.YP.rotationDegrees(-90f));
				case Y -> pose.mulPose(Axis.XP.rotationDegrees(-90f));
				default -> {
				}
			}
			pose.translate(-0.5f, -0.5f, -0.5f);
			// Una aguja por cada dial: la del este y, girada media vuelta, la del oeste.
			for (int side = 0; side < 2; side++) {
				pose.pushPose();
				pose.translate(0.5f, 0.5f, 0.5f);
				pose.mulPose(Axis.YP.rotationDegrees(side * 180f));
				// Hacia la derecha (vista de frente) es girar en negativo alrededor del eje que sale del dial.
				pose.mulPose(Axis.XP.rotationDegrees(-state.angle));
				pose.translate(-0.5f, -0.5f, -0.5f);
				state.needle.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- eje

	public static class ShaftState extends BlockEntityRenderState {
		final BlockModelRenderState rotor = new BlockModelRenderState();
		float angle;
		Direction.Axis axis = Direction.Axis.Y;
		/** Cuánto se mete el eje en la máquina de cada extremo, en bloques. */
		float reachNegative;
		float reachPositive;
		final BlockModelRenderState stub = new BlockModelRenderState();
	}

	/** Dibuja un trozo de eje liso desde {@code from} (en bloques, a lo largo del eje Y del modelo). */
	private static void stub(BlockModelRenderState model, int light, PoseStack pose, SubmitNodeCollector collector, float from, float length) {
		if (length <= 0f) {
			return;
		}
		pose.pushPose();
		pose.translate(0f, from, 0f);
		pose.scale(1f, length, 1f);
		model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}

	/**
	 * Las máquinas tienen la carcasa metida hacia dentro del bloque: el eje se alarga hasta ella
	 * para que se vea enchufado y no quede un hueco.
	 */
	private static float reach(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, Direction dir) {
		var state = level.getBlockState(pos.relative(dir));
		var block = state.getBlock();
		if (!(block instanceof dev.copperworks.kinetic.KineticBlock machine) || !machine.connectsTo(state, dir.getOpposite())
				|| block instanceof dev.copperworks.block.ShaftBlock || block instanceof dev.copperworks.block.ElbowBlock
				|| block instanceof dev.copperworks.block.WaterWheelBlock || block instanceof dev.copperworks.block.CrusherBlock
				|| block instanceof dev.copperworks.block.ChargerBlock || block instanceof dev.copperworks.block.RegulatorBlock) {
			return 0f;
		}
		// El volante y las fuentes nuevas tienen la entrada a ras de su cara: el eje solo entra en el agujero.
		if (block instanceof dev.copperworks.block.FlywheelBlock || block instanceof dev.copperworks.block.SourceBlock) {
			return 0.4f / 16f;
		}
		return (block instanceof dev.copperworks.block.GearBlock ? 1f : 3f) / 16f;
	}

	public static class ShaftRenderer implements BlockEntityRenderer<ShaftBlockEntity, ShaftState> {
		private final BlockModelResolver resolver;

		public ShaftRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public ShaftState createRenderState() {
			return new ShaftState();
		}

		@Override
		public void extractRenderState(ShaftBlockEntity shaft, ShaftState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(shaft, state, crumbling);
			fill(resolver, state, state.rotor, switch (shaft.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)) {
				case 1 -> RotorBlock.Part.SHAFT_1;
				case 2 -> RotorBlock.Part.SHAFT_2;
				case 3 -> RotorBlock.Part.SHAFT_3;
				default -> RotorBlock.Part.SHAFT;
			});
			state.angle = shaft.getAngle(partialTick);
			state.axis = shaft.getBlockState().getValue(ShaftBlock.AXIS);
			Direction positive = Direction.fromAxisAndDirection(state.axis, Direction.AxisDirection.POSITIVE);
			state.reachPositive = reach(shaft.getLevel(), shaft.getBlockPos(), positive);
			state.reachNegative = reach(shaft.getLevel(), shaft.getBlockPos(), positive.getOpposite());
			fill(resolver, state, state.stub, RotorBlock.oxidized(RotorBlock.Part.SHAFT_STUB, shaft.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
		}

		@Override
		public void submit(ShaftState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			// El modelo del eje está hecho en vertical (eje Y): lo tumbamos si hace falta y luego lo giramos sobre sí mismo.
			switch (state.axis) {
				case X -> pose.mulPose(Axis.ZP.rotationDegrees(-90f));
				case Z -> pose.mulPose(Axis.XP.rotationDegrees(90f));
				default -> {
				}
			}
			pose.mulPose(Axis.YP.rotationDegrees(state.angle));
			pose.translate(-0.5f, -0.5f, -0.5f);
			state.rotor.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			stub(state.stub, state.lightCoords, pose, collector, -state.reachNegative, state.reachNegative);
			stub(state.stub, state.lightCoords, pose, collector, 1f, state.reachPositive);
			pose.popPose();
		}
	}

	public static class GearboxState extends BlockEntityRenderState {
		final BlockModelRenderState gear = new BlockModelRenderState();
		float angle;
		/** Caras con una pieza enganchada: ahí no se dibuja engranaje, lo taparía. */
		final boolean[] taken = new boolean[6];
	}

	/** Un engranaje girando en cada cara libre de la caja. */
	public static class GearboxRenderer implements BlockEntityRenderer<dev.copperworks.block.GearboxBlockEntity, GearboxState> {
		private final BlockModelResolver resolver;

		public GearboxRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public GearboxState createRenderState() {
			return new GearboxState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.GearboxBlockEntity box, GearboxState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(box, state, crumbling);
			fill(resolver, state, state.gear, gearPart(box.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			state.angle = box.getAngle(partialTick);
			var level = box.getLevel();
			for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
				boolean taken = false;
				if (level != null) {
					var next = level.getBlockState(box.getBlockPos().relative(side));
					taken = next.getBlock() instanceof dev.copperworks.kinetic.KineticBlock kinetic && kinetic.connectsTo(next, side.getOpposite());
					// La luz de la cara sale del hueco de al lado; dentro del propio bloque opaco sería negra.
					if (!next.canOcclude()) {
						state.lightCoords = net.minecraft.client.renderer.LevelRenderer.getLightCoords(level, box.getBlockPos().relative(side));
					}
				}
				state.taken[side.ordinal()] = taken;
			}
		}

		@Override
		public void submit(GearboxState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
				if (state.taken[side.ordinal()]) {
					continue;
				}
				pose.pushPose();
				pose.translate(0.5f, 0.5f, 0.5f);
				// El engranaje del modelo está en la cara oeste.
				switch (side) {
					case EAST -> pose.mulPose(Axis.YP.rotationDegrees(180f));
					case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(-90f));
					case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(90f));
					case UP -> pose.mulPose(Axis.ZP.rotationDegrees(-90f));
					case DOWN -> pose.mulPose(Axis.ZP.rotationDegrees(90f));
					default -> {
					}
				}
				pose.mulPose(Axis.XP.rotationDegrees(state.angle));
				pose.translate(-0.5f, -0.5f, -0.5f);
				state.gear.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
		}
	}

	// ---------------------------------------------------------------- multiplicador

	public static class MultiplierState extends BlockEntityRenderState {
		final BlockModelRenderState big = new BlockModelRenderState();
		final BlockModelRenderState small = new BlockModelRenderState();
		float angle;
		Direction facing = Direction.NORTH;
	}

	/** El engranaje grande de la entrada y el pequeño de la salida, que gira el doble de rápido y al revés. */
	public static class MultiplierRenderer implements BlockEntityRenderer<dev.copperworks.block.MultiplierBlockEntity, MultiplierState> {
		private final BlockModelResolver resolver;

		public MultiplierRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public MultiplierState createRenderState() {
			return new MultiplierState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.MultiplierBlockEntity box, MultiplierState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(box, state, crumbling);
			int stage = box.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE);
			fill(resolver, state, state.big, RotorBlock.oxidized(RotorBlock.Part.MULTIPLIER_GEAR_BIG, stage));
			fill(resolver, state, state.small, RotorBlock.oxidized(RotorBlock.Part.MULTIPLIER_GEAR_SMALL, stage));
			state.angle = box.getAngle(partialTick);
			state.facing = box.getBlockState().getValue(dev.copperworks.block.MultiplierBlock.FACING);
		}

		@Override
		public void submit(MultiplierState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			// Las piezas se orientan igual que el modelo del bloque, que mira al norte.
			pose.translate(0.5f, 0.5f, 0.5f);
			switch (state.facing) {
				case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(180f));
				case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90f));
				case WEST -> pose.mulPose(Axis.YP.rotationDegrees(90f));
				case UP -> pose.mulPose(Axis.XP.rotationDegrees(90f));
				case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90f));
				default -> {
				}
			}
			pose.translate(-0.5f, -0.5f, -0.5f);
			turning(pose, collector, state, state.big, 10f / 16f, state.angle);
			turning(pose, collector, state, state.small, 4f / 16f, -2f * state.angle);
			pose.popPose();
		}

		private static void turning(PoseStack pose, SubmitNodeCollector collector, MultiplierState state, BlockModelRenderState gear, float z, float angle) {
			pose.pushPose();
			pose.translate(0.5f, 0f, z);
			pose.mulPose(Axis.YP.rotationDegrees(angle));
			pose.translate(-0.5f, 0f, -z);
			gear.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	public static class FlywheelState extends BlockEntityRenderState {
		final BlockModelRenderState wheel = new BlockModelRenderState();
		final BlockModelRenderState[] lights = { new BlockModelRenderState(), new BlockModelRenderState(), new BlockModelRenderState(),
				new BlockModelRenderState() };
		float angle;
		int lit;
		Direction.Axis axis = Direction.Axis.Z;
	}

	/** La rueda grande del volante y las luces que dicen cuánto guarda. */
	public static class FlywheelRenderer implements BlockEntityRenderer<dev.copperworks.block.FlywheelBlockEntity, FlywheelState> {
		private static final RotorBlock.Part[] LIGHTS = { RotorBlock.Part.FLYWHEEL_LIGHT_1, RotorBlock.Part.FLYWHEEL_LIGHT_2,
				RotorBlock.Part.FLYWHEEL_LIGHT_3, RotorBlock.Part.FLYWHEEL_LIGHT_4 };
		private final BlockModelResolver resolver;

		public FlywheelRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public FlywheelState createRenderState() {
			return new FlywheelState();
		}

		/** La rueda asoma un bloque por cada lado: se dibuja aunque el centro quede fuera de la pantalla. */
		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public void extractRenderState(dev.copperworks.block.FlywheelBlockEntity wheel, FlywheelState state, float partialTick,
				Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(wheel, state, crumbling);
			fill(resolver, state, state.wheel, RotorBlock.oxidized(RotorBlock.Part.FLYWHEEL_WHEEL,
					wheel.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			state.lit = (int) Math.ceil(4f * wheel.charge() / dev.copperworks.block.FlywheelBlockEntity.CAPACITY);
			for (int i = 0; i < state.lit && i < 4; i++) {
				fill(resolver, state, state.lights[i], LIGHTS[i]);
			}
			state.angle = wheel.getAngle(partialTick);
			state.axis = wheel.getBlockState().getValue(dev.copperworks.block.FlywheelBlock.AXIS);
		}

		@Override
		public void submit(FlywheelState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			// Los modelos tienen el eje en Z, como el del bloque.
			if (state.axis == Direction.Axis.X) {
				pose.mulPose(Axis.YP.rotationDegrees(-90f));
			}
			pose.translate(-0.5f, -0.5f, -0.5f);
			for (int i = 0; i < state.lit && i < 4; i++) {
				state.lights[i].submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			}
			pose.translate(0.5f, 0.5f, 0.5f);
			pose.mulPose(Axis.ZP.rotationDegrees(state.angle));
			pose.translate(-0.5f, -0.5f, -0.5f);
			state.wheel.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	private static RotorBlock.Part gearPart(int stage) {
		return switch (stage) {
			case 1 -> RotorBlock.Part.GEAR_1;
			case 2 -> RotorBlock.Part.GEAR_2;
			case 3 -> RotorBlock.Part.GEAR_3;
			default -> RotorBlock.Part.GEAR;
		};
	}

	/** Dibuja los tres engranajes (oeste, este y sur) girando. Se llama con el bloque ya orientado. */
	private static void gears(BlockModelRenderState gear, PoseStack pose, SubmitNodeCollector collector, int light, float angle) {
		for (int side = 0; side < 3; side++) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			float spin = angle;
			if (side == 1) {
				pose.mulPose(Axis.YP.rotationDegrees(180f));
				spin = -angle;
			} else if (side == 2) {
				pose.mulPose(Axis.YP.rotationDegrees(90f));
			}
			pose.mulPose(Axis.XP.rotationDegrees(spin));
			pose.translate(-0.5f, -0.5f, -0.5f);
			gear.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- prensa

	public static class PressState extends BlockEntityRenderState {
		final BlockModelRenderState head = new BlockModelRenderState();
		final BlockModelRenderState gear = new BlockModelRenderState();
		final net.minecraft.client.renderer.item.ItemStackRenderState item = new net.minecraft.client.renderer.item.ItemStackRenderState();
		boolean hasItem;
		int itemLight;
		float itemPulse;
		float gearAngle;
		float press;
		float yRot;
	}

	public static class PressRenderer implements BlockEntityRenderer<dev.copperworks.block.PressBlockEntity, PressState> {
		private final BlockModelResolver resolver;
		private final net.minecraft.client.renderer.item.ItemModelResolver itemResolver;

		public PressRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
			this.itemResolver = context.itemModelResolver();
		}

		/** El cabezal sube hasta el bloque de arriba: que se dibuje aunque el bloque de abajo no esté en pantalla. */
		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public PressState createRenderState() {
			return new PressState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.PressBlockEntity press, PressState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(press, state, crumbling);
			fill(resolver, state, state.head, RotorBlock.Part.PRESS_HEAD);
			fill(resolver, state, state.gear, gearPart(press.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			state.gearAngle = press.getGearAngle(partialTick);
			state.press = press.getPress(partialTick);
			// El objeto del yunque: solo uno, tumbado, y cambia con cada golpe (lingote, aplastado 1 y 2, placa).
			var shown = press.getDisplayStack(partialTick);
			state.hasItem = !shown.isEmpty() && press.getLevel() != null;
			if (state.hasItem) {
				itemResolver.updateForTopItem(state.item, shown, net.minecraft.world.item.ItemDisplayContext.FIXED, press.getLevel(), null, 0);
				state.itemLight = Math.max(state.lightCoords, net.minecraft.client.renderer.LevelRenderer.getLightCoords(press.getLevel(), press.getBlockPos().above()));
				state.itemPulse = press.getImpactPulse(partialTick);
			}
			state.yRot = switch (press.getBlockState().getValue(dev.copperworks.block.PressBlock.FACING)) {
				case EAST -> 90f;
				case SOUTH -> 180f;
				case WEST -> 270f;
				default -> 0f;
			};
		}

		@Override
		public void submit(PressState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(-state.yRot));
			pose.translate(-0.5f, -0.5f, -0.5f);
			// El cabezal baja 8 píxeles (hasta apoyarse sobre el objeto que hay en el yunque).
			pose.translate(0f, -8f / 16f * state.press, 0f);
			state.head.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.translate(0f, 8f / 16f * state.press, 0f);
			if (state.hasItem) {
				pose.pushPose();
				pose.translate(0.5f, 11.75f / 16f, 0.5f);
				pose.mulPose(Axis.YP.rotationDegrees(20f));
				pose.mulPose(Axis.XP.rotationDegrees(90f));
				float squash = 0.5f * (1f + 0.12f * state.itemPulse);
				pose.scale(squash, squash, 0.5f);
				state.item.submit(pose, collector, state.itemLight, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
			gears(state.gear, pose, collector, state.lightCoords, state.gearAngle);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- taladro

	public static class DrillState extends BlockEntityRenderState {
		final BlockModelRenderState bit = new BlockModelRenderState();
		final BlockModelRenderState gear = new BlockModelRenderState();
		float gearAngle;
		float angle;
		Direction facing = Direction.NORTH;
	}

	public static class DrillRenderer implements BlockEntityRenderer<dev.copperworks.block.DrillBlockEntity, DrillState> {
		private final BlockModelResolver resolver;

		public DrillRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public DrillState createRenderState() {
			return new DrillState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.DrillBlockEntity drill, DrillState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(drill, state, crumbling);
			fill(resolver, state, state.bit, RotorBlock.Part.DRILL_BIT);
			fill(resolver, state, state.gear, gearPart(drill.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			state.gearAngle = drill.getGearAngle(partialTick);
			state.angle = drill.getAngle(partialTick);
			state.facing = drill.getBlockState().getValue(dev.copperworks.block.DrillBlock.FACING);
		}

		@Override
		public void submit(DrillState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			// Mismos giros que el archivo de estados (el modelo base mira al norte).
			switch (state.facing) {
				case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90f));
				case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(-180f));
				case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-270f));
				case UP -> pose.mulPose(Axis.XP.rotationDegrees(90f));
				case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90f));
				default -> {
				}
			}
			pose.pushPose();
			pose.mulPose(Axis.ZP.rotationDegrees(state.angle));
			pose.translate(-0.5f, -0.5f, -0.5f);
			state.bit.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			pose.translate(-0.5f, -0.5f, -0.5f);
			gears(state.gear, pose, collector, state.lightCoords, state.gearAngle);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- triturador

	public static class CrusherState extends BlockEntityRenderState {
		final BlockModelRenderState rollerA = new BlockModelRenderState();
		final BlockModelRenderState rollerB = new BlockModelRenderState();
		float angle;
		float yRot;
	}

	public static class CrusherRenderer implements BlockEntityRenderer<CrusherBlockEntity, CrusherState> {
		private final BlockModelResolver resolver;

		public CrusherRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public CrusherState createRenderState() {
			return new CrusherState();
		}

		@Override
		public void extractRenderState(CrusherBlockEntity crusher, CrusherState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(crusher, state, crumbling);
			BlockState blockState = crusher.getBlockState();
			boolean lit = blockState.getValue(CrusherBlock.WORKING);
			fill(resolver, state, state.rollerA, lit ? RotorBlock.Part.ROLLER_A_LIT : RotorBlock.Part.ROLLER_A);
			fill(resolver, state, state.rollerB, lit ? RotorBlock.Part.ROLLER_B_LIT : RotorBlock.Part.ROLLER_B);
			state.angle = crusher.getAngle(partialTick);
			// El modelo base mira al norte; los giros del bloque son los mismos que usa el archivo de estados.
			state.yRot = switch (blockState.getValue(CrusherBlock.FACING)) {
				case EAST -> 90f;
				case SOUTH -> 180f;
				case WEST -> 270f;
				default -> 0f;
			};
		}

		@Override
		public void submit(CrusherState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(-state.yRot));
			pose.translate(-0.5f, -0.5f, -0.5f);
			// Cada rodillo gira sobre su propio eje (paralelo a X), uno en cada sentido.
			roller(state.rollerA, pose, collector, state, 11f / 16f, 5f / 16f, state.angle);
			roller(state.rollerB, pose, collector, state, 11f / 16f, 11f / 16f, -state.angle);
			pose.popPose();
		}

		private static void roller(BlockModelRenderState model, PoseStack pose, SubmitNodeCollector collector,
				CrusherState state, float y, float z, float angle) {
			pose.pushPose();
			pose.translate(0.5f, y, z);
			pose.mulPose(Axis.XP.rotationDegrees(angle));
			pose.translate(-0.5f, -y, -z);
			model.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- cinta

	public static class ConveyorState extends BlockEntityRenderState {
		boolean flatBehind;
		boolean flatAhead;
		final BlockModelRenderState roller = new BlockModelRenderState();
		float angle;
		float yRot;
		dev.copperworks.block.ConveyorBlock.Slope slope = dev.copperworks.block.ConveyorBlock.Slope.FLAT;
		dev.copperworks.block.ConveyorBlock.Turn turn = dev.copperworks.block.ConveyorBlock.Turn.STRAIGHT;
		final java.util.List<BeltItem> items = new java.util.ArrayList<>();
	}

	/** Un objeto que va sobre la cinta, ya preparado para dibujar. */
	public static class BeltItem {
		final net.minecraft.client.renderer.item.ItemStackRenderState render = new net.minecraft.client.renderer.item.ItemStackRenderState();
		float pos;
		float side;
		float yaw;
		int copies;
	}

	public static class ConveyorRenderer implements BlockEntityRenderer<dev.copperworks.block.ConveyorBlockEntity, ConveyorState> {
		private final BlockModelResolver resolver;
		private final net.minecraft.client.renderer.item.ItemModelResolver itemResolver;

		public ConveyorRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
			this.itemResolver = context.itemModelResolver();
		}

		/** Los objetos de la cinta se ven aunque el bloque quede fuera de pantalla un instante. */
		@Override
		public boolean shouldRenderOffScreen() {
			return false;
		}

		@Override
		public ConveyorState createRenderState() {
			return new ConveyorState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.ConveyorBlockEntity belt, ConveyorState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(belt, state, crumbling);
			fill(resolver, state, state.roller, RotorBlock.oxidized(RotorBlock.Part.BELT_ROLLER, belt.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			state.angle = belt.getAngle(partialTick);
			state.yRot = yawOf(belt.getBlockState().getValue(dev.copperworks.block.ConveyorBlock.FACING));
			state.slope = belt.getBlockState().getValue(dev.copperworks.block.ConveyorBlock.SLOPE);
			state.turn = belt.getBlockState().getValue(dev.copperworks.block.ConveyorBlock.TURN);
			// Junto a una cinta plana, la inclinación de la cuesta entra y sale poco a poco.
			state.flatBehind = false;
			state.flatAhead = false;
			var level = belt.getLevel();
			if (level != null && state.slope != dev.copperworks.block.ConveyorBlock.Slope.FLAT) {
				Direction facing = belt.getBlockState().getValue(dev.copperworks.block.ConveyorBlock.FACING);
				boolean up = state.slope == dev.copperworks.block.ConveyorBlock.Slope.UP;
				var behind = belt.getBlockPos().relative(facing.getOpposite());
				var ahead = belt.getBlockPos().relative(facing);
				state.flatBehind = flatBelt(level, up ? behind : behind.above());
				state.flatAhead = flatBelt(level, up ? ahead.above() : ahead);
			}
			var held = belt.getItems();
			while (state.items.size() > held.size()) {
				state.items.remove(state.items.size() - 1);
			}
			while (state.items.size() < held.size()) {
				state.items.add(new BeltItem());
			}
			for (int i = 0; i < held.size(); i++) {
				var h = held.get(i);
				BeltItem out = state.items.get(i);
				out.pos = net.minecraft.util.Mth.lerp(partialTick, h.prevPos, h.pos);
				out.side = net.minecraft.util.Mth.lerp(partialTick, h.prevSide, h.side);
				out.yaw = h.yaw;
				int count = h.stack.getCount();
				out.copies = h.stack.getItem() instanceof net.minecraft.world.item.BlockItem || count <= 1 ? 1 : count <= 16 ? 2 : 3;
				if (belt.getLevel() != null) {
					itemResolver.updateForTopItem(out.render, h.stack, net.minecraft.world.item.ItemDisplayContext.FIXED, belt.getLevel(), null, i);
				}
			}
		}

		@Override
		public void submit(ConveyorState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(-state.yRot));
			pose.translate(-0.5f, -0.5f, -0.5f);
			float angle = state.angle;
			float[][] rollers;
			switch (state.slope) {
				case UP -> rollers = new float[][] { { 15f, 2.34f }, { 9.34f, 8f } };
				case DOWN -> {
					// Mismo modelo girado media vuelta: la cuesta baja hacia donde mira, y los rodillos giran al revés.
					rollers = new float[][] { { 15f, 2.34f }, { 9.34f, 8f } };
					pose.translate(0.5f, 0f, 0.5f);
					pose.mulPose(Axis.YP.rotationDegrees(180f));
					pose.translate(-0.5f, 0f, -0.5f);
					angle = -angle;
				}
				default -> rollers = new float[][] { { 3f, 5.8f }, { 3f, 10.2f } };
			}
			// Los rodillos van bajo la banda; el modelo está centrado en (8,8,8).
			if (state.turn != dev.copperworks.block.ConveyorBlock.Turn.STRAIGHT) {
				rollers = new float[0][];
			}
			for (float[] roller : rollers) {
				pose.pushPose();
				pose.translate(0.5f, roller[0] / 16f, roller[1] / 16f);
				pose.mulPose(Axis.XP.rotationDegrees(angle));
				pose.translate(-0.5f, -0.5f, -0.5f);
				state.roller.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
			pose.popPose();
			submitItems(state, pose, collector);
		}
	}

	private static boolean flatBelt(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		return s.getBlock() instanceof dev.copperworks.block.ConveyorBlock
				&& s.getValue(dev.copperworks.block.ConveyorBlock.SLOPE) == dev.copperworks.block.ConveyorBlock.Slope.FLAT;
	}

	private static float ease(float t) {
		t = Math.max(0f, Math.min(1f, t));
		return t * t * (3f - 2f * t);
	}

	private static void submitItems(ConveyorState state, PoseStack pose, SubmitNodeCollector collector) {
		if (state.items.isEmpty()) {
			return;
		}
		pose.pushPose();
		pose.translate(0.5f, 0f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(-state.yRot));
		pose.translate(-0.5f, 0f, -0.5f);
		for (BeltItem item : state.items) {
			float height = switch (state.slope) {
				case UP -> 7f + 16f * item.pos;
				case DOWN -> 23f - 16f * item.pos;
				default -> 7f;
			};
			float tilt = switch (state.slope) {
				case UP -> 45f;
				case DOWN -> -45f;
				default -> 0f;
			};
			if (state.flatBehind) {
				tilt *= ease(item.pos / 0.25f);
			}
			if (state.flatAhead) {
				tilt *= ease((1f - item.pos) / 0.25f);
			}
			float x = 0.5f + item.side, z = 1f - item.pos, turned = 0f;
			if (state.turn != dev.copperworks.block.ConveyorBlock.Turn.STRAIGHT) {
				// Un cuarto de círculo alrededor de la esquina de dentro; el objeto va girando con él.
				boolean left = state.turn == dev.copperworks.block.ConveyorBlock.Turn.LEFT;
				float done = Math.min(1f, item.pos);
				double a = done * Math.PI / 2;
				float radius = 0.5f + (left ? item.side : -item.side);
				x = (float) (radius * Math.sin(a));
				x = left ? x : 1f - x;
				z = (float) (radius * Math.cos(a));
				turned = (left ? -90f : 90f) * (1f - done);
			}
			submitItem(item, x, height / 16f, z, tilt, turned, pose, collector, state.lightCoords);
		}
		pose.popPose();
	}

	/** Un objeto apoyado en la banda, en esa posición del bloque. */
	static void submitItem(BeltItem item, float x, float y, float z, float tilt, float turned, PoseStack pose,
			SubmitNodeCollector collector, int light) {
		boolean solid = item.render.usesBlockLight();
		for (int c = 0; c < item.copies; c++) {
			pose.pushPose();
			pose.translate(x, y, z);
			pose.mulPose(Axis.XP.rotationDegrees(tilt));
			pose.translate(0f, (solid ? 0.125f : 0.02f) + c * 0.06f, 0f);
			pose.mulPose(Axis.YP.rotationDegrees(turned + item.yaw + c * 11f));
			if (!solid) {
				pose.mulPose(Axis.XP.rotationDegrees(90f));
			}
			pose.scale(0.5f, 0.5f, 0.5f);
			item.render.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- divisores y unificadores

	public static class JunctionState extends BlockEntityRenderState {
		final java.util.List<BeltItem> items = new java.util.ArrayList<>();
		/** Desde el centro del bloque, para cada objeto. */
		final java.util.List<float[]> places = new java.util.ArrayList<>();
		/** La flecha o el engranaje de la capota, con el giro del bloque y el suyo. */
		final BlockModelRenderState top = new BlockModelRenderState();
		float yRot;
		float angle;
		/** Las bocas que se enseñan al mirarlo con una cinta en la mano: cara y dibujo. */
		final java.util.List<Port> ports = new java.util.ArrayList<>();
		float pulse;
	}

	/** Altura de las flechas: por encima de tejados y engranajes, para que no se metan en la pieza de al lado. */
	private static final float PORT_HEIGHT = 18f;

	record Port(Direction face, net.minecraft.resources.Identifier texture) {
	}

	private static final net.minecraft.resources.Identifier PORT_IN = dev.copperworks.CopperWorks.id("textures/misc/belt_port_in.png");
	private static final net.minecraft.resources.Identifier PORT_OUT = dev.copperworks.CopperWorks.id("textures/misc/belt_port_out.png");
	private static final net.minecraft.resources.Identifier PORT_CLOSED = dev.copperworks.CopperWorks.id("textures/misc/belt_port_closed.png");

	/** ¿El jugador mira este divisor o unificador con una cinta (u otra pieza de cinta) en la mano? */
	private static boolean showsPorts(net.minecraft.core.BlockPos pos) {
		var client = net.minecraft.client.Minecraft.getInstance();
		if (client.player == null || client.options.hideGui
				|| !(client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) || !hit.getBlockPos().equals(pos)) {
			return false;
		}
		var held = client.player.getMainHandItem();
		var blocks = new net.minecraft.world.level.block.Block[] { dev.copperworks.registry.ModBlocks.COPPER_CONVEYOR,
				dev.copperworks.registry.ModBlocks.BELT_SPLITTER, dev.copperworks.registry.ModBlocks.BELT_MERGER,
				dev.copperworks.registry.ModBlocks.SMART_SPLITTER };
		return java.util.Arrays.stream(blocks).anyMatch(block -> held.is(block.asItem()));
	}

	public static class JunctionRenderer implements BlockEntityRenderer<dev.copperworks.block.BeltJunctionBlockEntity, JunctionState> {
		private final BlockModelResolver resolver;
		private final net.minecraft.client.renderer.item.ItemModelResolver itemResolver;

		public JunctionRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
			this.itemResolver = context.itemModelResolver();
		}

		@Override
		public JunctionState createRenderState() {
			return new JunctionState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.BeltJunctionBlockEntity junction, JunctionState state, float partialTick,
				Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(junction, state, crumbling);
			var block = junction.getBlockState();
			var kind = ((dev.copperworks.block.BeltJunctionBlock) block.getBlock()).kind();
			fill(resolver, state, state.top, RotorBlock.oxidized(switch (kind) {
				case SPLITTER -> RotorBlock.Part.SPLITTER_VANE;
				case MERGER -> RotorBlock.Part.MERGER_GEAR;
				case SMART -> RotorBlock.Part.SMART_VANE;
			}, block.getValue(dev.copperworks.block.Oxidation.STAGE)));
			state.yRot = yawOf(block.getValue(dev.copperworks.block.BeltJunctionBlock.FACING));
			state.angle = junction.topAngle(partialTick);
			state.ports.clear();
			if (showsPorts(junction.getBlockPos())) {
				var piece = (dev.copperworks.block.BeltJunctionBlock) block.getBlock();
				// Las entradas dicen hacia dónde va el objeto: la boca está en la cara contraria.
				for (Direction travel : piece.inputs(block)) {
					state.ports.add(new Port(travel.getOpposite(), PORT_IN));
				}
				var outputs = piece.outputs(block);
				for (int i = 0; i < outputs.size(); i++) {
					boolean closed = kind == dev.copperworks.block.BeltJunctionBlock.Kind.SMART
							&& junction.mode(i) == dev.copperworks.block.BeltJunctionBlockEntity.Filter.NONE;
					state.ports.add(new Port(outputs.get(i), closed ? PORT_CLOSED : PORT_OUT));
				}
				state.pulse = (junction.getLevel().getGameTime() % 20 + partialTick) / 20f;
			}
			var held = junction.parcels();
			state.items.clear();
			state.places.clear();
			for (int i = 0; i < held.size(); i++) {
				var parcel = held.get(i);
				float pos = Math.min(1f, net.minecraft.util.Mth.lerp(partialTick, parcel.prevPos, parcel.pos));
				// Primera mitad, hacia el centro por donde entró; segunda, del centro hacia su salida.
				Direction way = pos < 0.5f || parcel.out == null ? parcel.in : parcel.out;
				float along = pos - 0.5f;
				state.places.add(new float[] { 0.5f + way.getStepX() * along, 0.5f + way.getStepZ() * along });
				BeltItem item = new BeltItem();
				item.yaw = (Math.floorMod(parcel.stack.getItem().hashCode(), 40) - 20) * 1f;
				int count = parcel.stack.getCount();
				item.copies = parcel.stack.getItem() instanceof net.minecraft.world.item.BlockItem || count <= 1 ? 1 : count <= 16 ? 2 : 3;
				if (junction.getLevel() != null) {
					itemResolver.updateForTopItem(item.render, parcel.stack, net.minecraft.world.item.ItemDisplayContext.FIXED,
							junction.getLevel(), null, i);
				}
				state.items.add(item);
			}
		}

		@Override
		public void submit(JunctionState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(-state.yRot + state.angle));
			pose.translate(-0.5f, 0f, -0.5f);
			state.top.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			for (int i = 0; i < state.items.size(); i++) {
				float[] at = state.places.get(i);
				submitItem(state.items.get(i), at[0], 7f / 16f, at[1], 0f, 0f, pose, collector, state.lightCoords);
			}
			int alpha = 204 + (int) (51 * Math.sin(state.pulse * Math.PI * 2));
			for (Port port : state.ports) {
				pose.pushPose();
				// Dibujada en la cara sur y girada hasta la suya.
				pose.translate(0.5f, 0f, 0.5f);
				pose.mulPose(Axis.YP.rotationDegrees(180f - yawOf(port.face())));
				pose.translate(-0.5f, 0f, -0.5f);
				collector.submitCustomGeometry(pose, net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucentEmissive(port.texture()),
						(matrix, buffer) -> {
							// La parte de arriba del dibujo apunta hacia fuera del bloque.
							portCorner(matrix, buffer, 4, 25, 0, 0, alpha);
							portCorner(matrix, buffer, 12, 25, 1, 0, alpha);
							portCorner(matrix, buffer, 12, 17, 1, 1, alpha);
							portCorner(matrix, buffer, 4, 17, 0, 1, alpha);
						});
				pose.popPose();
			}
		}

		private static void portCorner(PoseStack.Pose matrix, com.mojang.blaze3d.vertex.VertexConsumer buffer, float x, float z, float u,
				float v, int alpha) {
			buffer.addVertex(matrix, x / 16f, PORT_HEIGHT / 16f, z / 16f).setColor(alpha << 24 | 0xFFFFFF).setUv(u, v)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(net.minecraft.util.LightCoordsUtil.FULL_BRIGHT).setNormal(matrix, 0f, 1f, 0f);
		}
	}

	private static float yawOf(Direction facing) {
		return switch (facing) {
			case EAST -> 90f;
			case SOUTH -> 180f;
			case WEST -> 270f;
			default -> 0f;
		};
	}

	// ---------------------------------------------------------------- brazo mecánico

	public static class ArmState extends BlockEntityRenderState {
		final BlockModelRenderState turret = new BlockModelRenderState();
		final BlockModelRenderState lower = new BlockModelRenderState();
		final BlockModelRenderState lowerRod = new BlockModelRenderState();
		final BlockModelRenderState lowerHead = new BlockModelRenderState();
		final BlockModelRenderState upper = new BlockModelRenderState();
		final BlockModelRenderState upperRod = new BlockModelRenderState();
		final BlockModelRenderState upperHead = new BlockModelRenderState();
		final BlockModelRenderState hand = new BlockModelRenderState();
		final BlockModelRenderState finger = new BlockModelRenderState();
		final net.minecraft.client.renderer.item.ItemStackRenderState item = new net.minecraft.client.renderer.item.ItemStackRenderState();
		boolean hasItem;
		float progress;
		/** Cada punto clave: {giro, distancia horizontal, altura de la muñeca}, en grados y píxeles. */
		final float[] lowSrc = new float[4];
		final float[] lowDst = new float[4];
		/** 0 = trabajando, 1 = recogido y esperando. */
		float idle;
	}

	public static class ArmRenderer implements BlockEntityRenderer<dev.copperworks.block.ArmBlockEntity, ArmState> {
		private final BlockModelResolver resolver;
		private final net.minecraft.client.renderer.item.ItemModelResolver itemResolver;

		public ArmRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
			this.itemResolver = context.itemModelResolver();
		}

		/** El brazo llega hasta 3 bloques: que se dibuje aunque su bloque no esté en pantalla. */
		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public ArmState createRenderState() {
			return new ArmState();
		}

		/** Giro, distancia y altura de la muñeca para dejar los dedos sobre el bloque indicado. */
		private static void key(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos arm, net.minecraft.core.BlockPos target, float[] out) {
			int dx = target.getX() - arm.getX();
			int dy = target.getY() - arm.getY();
			int dz = target.getZ() - arm.getZ();
			double horizontal = Math.hypot(dx, dz);
			out[0] = horizontal < 1e-6 ? 0f : (float) Math.toDegrees(Math.atan2(-dx, -dz));
			out[1] = (float) Math.max(16.0, 16.0 * horizontal);
			var targetState = level == null ? null : level.getBlockState(target);
			boolean belt = targetState != null && targetState.getBlock() instanceof dev.copperworks.block.ConveyorBlock;
			float beltSurface = belt ? dev.copperworks.block.ConveyorBlock.surfaceHeight(targetState) : 7f;
			// Los dedos quedan sobre la superficie (16 px en un contenedor, 7 en la cinta); la muñeca 7,5 px más arriba.
			boolean press = level != null && level.getBlockState(target).getBlock() instanceof dev.copperworks.block.PressBlock;
			// En la prensa la placa está sobre el yunque, más abajo que un cofre.
			out[2] = 16f * dy + (belt ? beltSurface : (press ? 11.75f : 16f)) + 7.5f;
			out[3] = press ? 1f : 0f;
		}

		@Override
		public void extractRenderState(dev.copperworks.block.ArmBlockEntity arm, ArmState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(arm, state, crumbling);
			int ox = arm.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE);
			fill(resolver, state, state.turret, RotorBlock.oxidized(RotorBlock.Part.ARM_TURRET, ox));
			fill(resolver, state, state.lower, RotorBlock.oxidized(RotorBlock.Part.ARM_LOWER, ox));
			fill(resolver, state, state.lowerRod, RotorBlock.oxidized(RotorBlock.Part.ARM_LOWER_ROD, ox));
			fill(resolver, state, state.lowerHead, RotorBlock.oxidized(RotorBlock.Part.ARM_LOWER_HEAD, ox));
			fill(resolver, state, state.upper, RotorBlock.oxidized(RotorBlock.Part.ARM_UPPER, ox));
			fill(resolver, state, state.upperRod, RotorBlock.oxidized(RotorBlock.Part.ARM_UPPER_ROD, ox));
			fill(resolver, state, state.upperHead, RotorBlock.oxidized(RotorBlock.Part.ARM_UPPER_HEAD, ox));
			fill(resolver, state, state.hand, RotorBlock.oxidized(RotorBlock.Part.ARM_HAND, ox));
			fill(resolver, state, state.finger, RotorBlock.oxidized(RotorBlock.Part.ARM_FINGER, ox));
			state.progress = arm.getProgress(partialTick);
			state.idle = arm.getIdle(partialTick);
			var level = arm.getLevel();
			key(level, arm.getBlockPos(), arm.getSource(), state.lowSrc);
			key(level, arm.getBlockPos(), arm.getTarget(), state.lowDst);
			state.hasItem = !arm.getHeld().isEmpty() && level != null;
			if (state.hasItem) {
				itemResolver.updateForTopItem(state.item, arm.getHeld(), net.minecraft.world.item.ItemDisplayContext.FIXED, level, null, 0);
			}
		}

		private static float smooth(float t) {
			t = Math.max(0f, Math.min(1f, t));
			return t * t * (3f - 2f * t);
		}

		/** Mezcla dos puntos clave; el giro va por el camino corto. */
		private static float[] mix(float[] from, float[] to, float t) {
			float s = smooth(t);
			float turn = ((to[0] - from[0] + 540f) % 360f) - 180f;
			return new float[] { from[0] + turn * s, from[1] + (to[1] - from[1]) * s, from[2] + (to[2] - from[2]) * s };
		}

		/** Baja desde el punto alto hasta el objeto; en la prensa baja por fuera y entra por el lado, por debajo del pistón. */
		private static float[] approach(float[] high, float[] low, float t) {
			if (low[3] == 0f) {
				return mix(high, low, t);
			}
			float[] side = { low[0], high[1], low[2] };
			return t < 0.55f ? mix(high, side, t / 0.55f) : mix(side, low, (t - 0.55f) / 0.45f);
		}

		@Override
		public void submit(ArmState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			paint(state, pose, collector);
		}

		/**
		 * Para la guía: el brazo sin bloque detrás, cogiendo de {@code from} y dejando en {@code to}
		 * ({dx, dy, dz, altura de la superficie en píxeles} respecto al bloque del brazo).
		 */
		static void demo(ArmState state, BlockModelResolver resolver, float[] from, float[] to, float progress) {
			BlockModelRenderState[] models = { state.turret, state.lower, state.lowerRod, state.lowerHead, state.upper, state.upperRod,
					state.upperHead, state.hand, state.finger };
			RotorBlock.Part[] parts = { RotorBlock.Part.ARM_TURRET, RotorBlock.Part.ARM_LOWER, RotorBlock.Part.ARM_LOWER_ROD,
					RotorBlock.Part.ARM_LOWER_HEAD, RotorBlock.Part.ARM_UPPER, RotorBlock.Part.ARM_UPPER_ROD, RotorBlock.Part.ARM_UPPER_HEAD,
					RotorBlock.Part.ARM_HAND, RotorBlock.Part.ARM_FINGER };
			for (int i = 0; i < parts.length; i++) {
				GuideRigs.fill(resolver, models[i], parts[i]);
			}
			state.progress = progress;
			state.idle = 0f;
			demoKey(from, state.lowSrc);
			demoKey(to, state.lowDst);
		}

		private static void demoKey(float[] at, float[] out) {
			double horizontal = Math.hypot(at[0], at[2]);
			out[0] = horizontal < 1e-6 ? 0f : (float) Math.toDegrees(Math.atan2(-at[0], -at[2]));
			out[1] = (float) Math.max(16.0, 16.0 * horizontal);
			out[2] = 16f * at[1] + at[3] + 7.5f;
			out[3] = 0f;
		}

		/** Aparte del renderizador para que la guía dibuje el mismo brazo. */
		static void paint(ArmState state, PoseStack pose, SubmitNodeCollector collector) {
			float p = state.progress;
			float lift = Math.max(state.lowSrc[2], state.lowDst[2]) + 12f + (state.lowSrc[3] + state.lowDst[3] > 0f ? 6f : 0f);
			float[] rs = { state.lowSrc[0], Math.max(2f, state.lowSrc[1] - 14f * state.lowSrc[3]), lift };
			float[] rd = { state.lowDst[0], Math.max(2f, state.lowDst[1] - 14f * state.lowDst[3]), lift };
			float[] ls = state.lowSrc;
			float[] ld = state.lowDst;
			float holding = state.hasItem ? 1.6f : 0f;
			float[] k;
			float gap;
			// Ciclo de 60 unidades: bajar, cerrar, subir, girar, bajar, abrir, subir, volver.
			if (p < 7) {
				k = approach(rs, ls, p / 7f);
				gap = 2f;
			} else if (p < 10) {
				k = ls;
				gap = 2f + (holding - 2f) * smooth((p - 7f) / 3f);
			} else if (p < 17) {
				k = approach(rs, ls, 1f - (p - 10f) / 7f);
				gap = holding;
			} else if (p < 30) {
				k = mix(rs, rd, (p - 17f) / 13f);
				gap = holding;
			} else if (p < 37) {
				k = approach(rd, ld, (p - 30f) / 7f);
				gap = holding;
			} else if (p < 40) {
				k = ld;
				// Si aún lleva el objeto (esperando a que haya sitio) no abre los dedos.
				gap = state.hasItem ? holding : 1.6f + 0.4f * smooth((p - 37f) / 3f);
			} else if (p < 47) {
				k = approach(rd, ld, 1f - (p - 40f) / 7f);
				gap = 2f;
			} else {
				k = mix(rd, rs, (p - 47f) / 13f);
				gap = 2f;
			}
			// El brazo es telescópico: cada tramo mide l (mínimo 20 px) según lo lejos que haya que llegar.
			float reach = 0f;
			for (float[] key : new float[][] { rs, ls, rd, ld }) {
				reach = Math.max(reach, (float) Math.hypot(key[1], key[2] - 17f));
			}
			float l = Math.max(20f, reach / 1.75f);
			float yaw = k[0];
			float dist = k[1];
			float height = k[2] - 17f;
			float d = (float) Math.hypot(dist, height);
			float phi = (float) Math.atan2(dist, height);
			float al = (float) Math.acos(Math.min(1f, d / (2f * l)));
			float ar = -(phi - al);
			float br = -(phi + al);
			float a = (float) Math.toDegrees(ar);
			float b = (float) Math.toDegrees(br);
			// Sin nada que hacer el brazo se recoge, plegado sobre sí mismo, y vuelve a desplegarse al empezar.
			float fold = smooth(state.idle);
			if (fold > 0f) {
				a += (75f - a) * fold;
				b += (-75f - b) * fold;
				l += (20f - l) * fold;
				gap *= 1f - fold;
				ar = (float) Math.toRadians(a);
				br = (float) Math.toRadians(b);
			}
			float ey = 17f + l * (float) Math.cos(ar);
			float ez = 8f + l * (float) Math.sin(ar);
			float wy = ey + l * (float) Math.cos(br);
			float wz = ez + l * (float) Math.sin(br);

			pose.pushPose();
			// Giro de toda la torreta alrededor del centro del bloque.
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(yaw));
			pose.translate(-0.5f, 0f, -0.5f);

			state.turret.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);

			section(pose, collector, state, 0.5f, 17f / 16f, 0.5f, a, l, state.lower, state.lowerRod, state.lowerHead);
			section(pose, collector, state, 0.5f, ey / 16f, ez / 16f, b, l, state.upper, state.upperRod, state.upperHead);

			// Mano y dedos: el punto (8,8,8) de sus modelos va a la muñeca.
			pose.pushPose();
			pose.translate(0f, (wy - 8f) / 16f, (wz - 8f) / 16f);
			state.hand.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.pushPose();
			pose.translate(gap / 16f, 0f, 0f);
			state.finger.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			pose.pushPose();
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(180f));
			pose.translate(-0.5f, 0f, -0.5f);
			pose.translate(gap / 16f, 0f, 0f);
			state.finger.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			pose.popPose();

			if (state.hasItem) {
				pose.pushPose();
				pose.translate(0.5f, (wy - 6f) / 16f, wz / 16f);
				pose.mulPose(Axis.YP.rotationDegrees(90f));
				pose.scale(0.35f, 0.35f, 0.35f);
				state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
			pose.popPose();
		}

		/** Un tramo del brazo: cuerpo en el pivote, varilla estirada hasta l y cabeza al final. */
		private static void section(PoseStack pose, SubmitNodeCollector collector, ArmState state, float x, float y, float z, float angle,
				float l, BlockModelRenderState body, BlockModelRenderState rod, BlockModelRenderState head) {
			pose.pushPose();
			pose.translate(x, y, z);
			pose.mulPose(Axis.XP.rotationDegrees(angle));
			pose.pushPose();
			pose.translate(-0.5f, 0f, -0.5f);
			body.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			pose.pushPose();
			pose.scale(1f, l / 20f, 1f);
			pose.translate(-0.5f, 0f, -0.5f);
			rod.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			pose.pushPose();
			pose.translate(-0.5f, l / 16f, -0.5f);
			head.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- codo

	public static class ElbowState extends BlockEntityRenderState {
		final BlockModelRenderState arm = new BlockModelRenderState();
		final BlockModelRenderState armB = new BlockModelRenderState();
		float angle;
		final float[] reach = new float[6];
		final BlockModelRenderState stub = new BlockModelRenderState();
		final boolean[] arms = new boolean[6];
	}

	public static class ElbowRenderer implements BlockEntityRenderer<dev.copperworks.block.ElbowBlockEntity, ElbowState> {
		private final BlockModelResolver resolver;

		public ElbowRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public ElbowState createRenderState() {
			return new ElbowState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.ElbowBlockEntity elbow, ElbowState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(elbow, state, crumbling);
			fill(resolver, state, state.arm, switch (elbow.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)) {
				case 1 -> RotorBlock.Part.ELBOW_ARM_1;
				case 2 -> RotorBlock.Part.ELBOW_ARM_2;
				case 3 -> RotorBlock.Part.ELBOW_ARM_3;
				default -> RotorBlock.Part.ELBOW_ARM;
			});
			int stage = elbow.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE);
			fill(resolver, state, state.armB, switch (stage) {
				case 1 -> RotorBlock.Part.ELBOW_ARM_B_1;
				case 2 -> RotorBlock.Part.ELBOW_ARM_B_2;
				case 3 -> RotorBlock.Part.ELBOW_ARM_B_3;
				default -> RotorBlock.Part.ELBOW_ARM_B;
			});
			state.angle = elbow.getAngle(partialTick);
			fill(resolver, state, state.stub, RotorBlock.oxidized(RotorBlock.Part.SHAFT_STUB, stage));
			for (Direction dir : Direction.values()) {
				state.arms[dir.ordinal()] = dev.copperworks.block.ElbowBlock.hasArm(elbow.getBlockState(), dir);
				state.reach[dir.ordinal()] = state.arms[dir.ordinal()] ? reach(elbow.getLevel(), elbow.getBlockPos(), dir) : 0f;
			}
		}

		@Override
		public void submit(ElbowState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			boolean first = true;
			for (Direction dir : Direction.values()) {
				if (state.arms[dir.ordinal()]) {
					// La primera punta lleva los dientes en una fase y las demás en otra, para que engranen.
					arm(first ? state.arm : state.armB, state, pose, collector, dir, spinFor(dir, state.angle));
					first = false;
				}
			}
		}

		/** Cada punta gira como el eje que tiene pegado: mismo sentido alrededor del eje positivo del mundo. */
		private static float spinFor(Direction dir, float angle) {
			return dir.getAxisDirection() == Direction.AxisDirection.POSITIVE ? -angle : angle;
		}

		private static void arm(BlockModelRenderState model, ElbowState state, PoseStack pose, SubmitNodeCollector collector, Direction dir, float spin) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			// El modelo apunta al norte; mismos giros que el archivo de estados.
			switch (dir) {
				case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90f));
				case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(-180f));
				case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-270f));
				case UP -> pose.mulPose(Axis.XP.rotationDegrees(90f));
				case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90f));
				default -> {
				}
			}
			pose.mulPose(Axis.ZP.rotationDegrees(spin));
			pose.translate(-0.5f, -0.5f, -0.5f);
			model.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			if (state.reach[dir.ordinal()] > 0f) {
				// Trozo liso desde el borde hasta la carcasa de la máquina (el modelo del trozo va en el eje Y).
				pose.translate(0.5f, 0.5f, 0f);
				pose.mulPose(Axis.XP.rotationDegrees(-90f));
				pose.translate(-0.5f, 0f, -0.5f);
				stub(state.stub, state.lightCoords, pose, collector, 0f, state.reach[dir.ordinal()]);
			}
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- compresor

	public static class CompressorState extends BlockEntityRenderState {
		final BlockModelRenderState piston = new BlockModelRenderState();
		final BlockModelRenderState needle = new BlockModelRenderState();
		final BlockModelRenderState tank = new BlockModelRenderState();
		Direction facing = Direction.NORTH;
		boolean hasTank;
		float fill;
		float lift;
	}

	public static class CompressorRenderer implements BlockEntityRenderer<dev.copperworks.block.CompressorBlockEntity, CompressorState> {
		private final BlockModelResolver resolver;

		public CompressorRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public CompressorState createRenderState() {
			return new CompressorState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.CompressorBlockEntity compressor, CompressorState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(compressor, state, crumbling);
			BlockState block = compressor.getBlockState();
			fill(resolver, state, state.piston, RotorBlock.oxidized(RotorBlock.Part.COMPRESSOR_PISTON, block.getValue(dev.copperworks.block.Oxidation.STAGE)));
			fill(resolver, state, state.needle, RotorBlock.Part.COMPRESSOR_NEEDLE);
			fill(resolver, state, state.tank, RotorBlock.Part.COMPRESSOR_TANK);
			state.facing = block.getValue(dev.copperworks.block.CompressorBlock.FACING);
			state.hasTank = !compressor.tank().isEmpty();
			state.fill = state.hasTank ? (float) dev.copperworks.item.AirTankItem.air(compressor.tank()) / dev.copperworks.item.AirTankItem.CAPACITY : 0f;
			float time = compressor.getLevel() == null ? 0f : (compressor.getLevel().getGameTime() % 24000) + partialTick;
			state.lift = compressor.running() ? 1.5f - 1.5f * (float) Math.cos(time * 0.6f) : 0f;
		}

		@Override
		public void submit(CompressorState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			// El modelo está hecho mirando al norte.
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(180f - state.facing.toYRot()));
			pose.translate(-0.5f, 0f, -0.5f);
			pose.pushPose();
			pose.translate(0f, state.lift / 16f, 0f);
			state.piston.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			// La aguja: de -120 grados (vacío) a 120 (lleno) alrededor del centro del dial.
			pose.pushPose();
			pose.translate(15.5f / 16f, 7.5f / 16f, 10f / 16f);
			pose.mulPose(Axis.XP.rotationDegrees(-120f + 240f * state.fill));
			pose.translate(-15.5f / 16f, -7.5f / 16f, -10f / 16f);
			state.needle.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			if (state.hasTank) {
				pose.translate(0f, 3f / 16f, -5.25f / 16f);
				state.tank.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			}
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- radar de la baliza

	public static class BeaconState extends BlockEntityRenderState {
		final BlockModelRenderState head = new BlockModelRenderState();
		float angle;
		boolean hospital;
	}

	/** El radar de arriba de la baliza gira mientras su robot trabaja. */
	public static class BeaconRenderer implements BlockEntityRenderer<dev.copperworks.block.RobotBeaconBlockEntity, BeaconState> {
		private final BlockModelResolver resolver;

		public BeaconRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public BeaconState createRenderState() {
			return new BeaconState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.RobotBeaconBlockEntity beacon, BeaconState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(beacon, state, crumbling);
			// El hospital no lleva radar: tiene su luz de emergencia dibujada en el bloque.
			state.hospital = beacon.getBlockState().getValue(dev.copperworks.block.RobotBeaconBlock.HOSPITAL);
			fill(resolver, state, state.head, RotorBlock.oxidized(RotorBlock.Part.BEACON_HEAD, beacon.getBlockState().getValue(dev.copperworks.block.Oxidation.STAGE)));
			if (beacon.getBlockState().getValue(dev.copperworks.block.RobotBeaconBlock.LAMP) == 1) {
				// Una vuelta cada tres segundos.
				beacon.radarAngle = (beacon.getLevel().getGameTime() % 60 + partialTick) * 6f;
			}
			state.angle = beacon.radarAngle;
		}

		@Override
		public void submit(BeaconState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			if (state.hospital) {
				return;
			}
			pose.pushPose();
			pose.translate(0.5f, 0f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(state.angle));
			pose.translate(-0.5f, 0f, -0.5f);
			state.head.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	// ---------------------------------------------------------------- manivela

	public static class CrankState extends BlockEntityRenderState {
		final BlockModelRenderState handle = new BlockModelRenderState();
		float angle;
		Direction facing = Direction.NORTH;
		/** Lo que hay que alargar el eje si la máquina de detrás tiene la entrada metida hacia dentro. */
		float reach;
		final BlockModelRenderState stub = new BlockModelRenderState();
	}

	public static class CrankRenderer implements BlockEntityRenderer<dev.copperworks.block.CrankBlockEntity, CrankState> {
		private final BlockModelResolver resolver;

		public CrankRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public CrankState createRenderState() {
			return new CrankState();
		}

		@Override
		public void extractRenderState(dev.copperworks.block.CrankBlockEntity crank, CrankState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(crank, state, crumbling);
			BlockState block = crank.getBlockState();
			fill(resolver, state, state.handle, RotorBlock.oxidized(RotorBlock.Part.CRANK_HANDLE, block.getValue(dev.copperworks.block.Oxidation.STAGE)));
			state.facing = block.getValue(dev.copperworks.block.CrankBlock.FACING);
			state.angle = crank.getAngle(partialTick);
			state.reach = reach(crank.getLevel(), crank.getBlockPos(), state.facing.getOpposite());
			fill(resolver, state, state.stub, RotorBlock.oxidized(RotorBlock.Part.SHAFT_STUB, block.getValue(dev.copperworks.block.Oxidation.STAGE)));
		}

		@Override
		public void submit(CrankState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			// Gira alrededor de su eje en el mismo sentido que un eje de cobre.
			pose.mulPose((switch (state.facing.getAxis()) {
				case X -> Axis.XP;
				case Y -> Axis.YP;
				case Z -> Axis.ZP;
			}).rotationDegrees(state.angle));
			// El modelo mira hacia arriba: se le da la vuelta o se tumba contra la pared (en reposo el mango queda arriba).
			if (state.facing == Direction.DOWN) {
				pose.mulPose(Axis.XP.rotationDegrees(180f));
			} else if (state.facing != Direction.UP) {
				pose.mulPose(Axis.YP.rotationDegrees(180f - state.facing.toYRot()));
				pose.mulPose(Axis.XP.rotationDegrees(-90f));
				pose.mulPose(Axis.YP.rotationDegrees(180f));
			}
			pose.translate(-0.5f, -0.5f, -0.5f);
			state.handle.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			stub(state.stub, state.lightCoords, pose, collector, -state.reach, state.reach);
			pose.popPose();
		}
	}
}
