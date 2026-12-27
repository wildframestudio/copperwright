package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.AirTurbineBlock;
import dev.copperworks.block.AirTurbineBlockEntity;
import dev.copperworks.block.BoilerBlock;
import dev.copperworks.block.BoilerBlockEntity;
import dev.copperworks.block.LargeWheelBlock;
import dev.copperworks.block.LargeWheelBlockEntity;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.RedstoneEngineBlock;
import dev.copperworks.block.RedstoneEngineBlockEntity;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.block.SteamEngineBlock;
import dev.copperworks.block.SteamEngineBlockEntity;
import dev.copperworks.block.WindmillBlock;
import dev.copperworks.block.WindmillBlockEntity;
import dev.copperworks.kinetic.Spin;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** Las piezas móviles de las fuentes de giro: velas, pistones, la rueda grande, la turbina y los motores. */
public final class SourceRenderers {
	private SourceRenderers() {
	}

	public static class State extends BlockEntityRenderState {
		final BlockModelRenderState first = new BlockModelRenderState();
		final BlockModelRenderState second = new BlockModelRenderState();
		final BlockModelRenderState third = new BlockModelRenderState();
		Direction facing = Direction.NORTH;
		/** El ángulo de giro en grados. */
		float angle;
		int count;
		float level;
	}

	/** Lo común: preparar las piezas con su óxido y su pintura, y orientarlas como el modelo, que mira al norte. */
	private abstract static class Turning<T extends BlockEntity> implements BlockEntityRenderer<T, State> {
		private final BlockModelResolver resolver;

		Turning(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(T entity, State state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(entity, state, crumbling);
			extract(entity, state, partialTick);
		}

		abstract void extract(T entity, State state, float partialTick);

		/** La pieza con el óxido del bloque. */
		void part(State state, BlockModelRenderState target, RotorBlock.Part part, T entity) {
			int stage = entity.getBlockState().getValue(Oxidation.STAGE);
			dev.copperworks.client.paint.PaintedParts.fill(resolver, state.blockPos, target, RotorBlock.oxidized(part, stage));
		}

		/** La pieza tal cual (no se oxida). */
		void plain(State state, BlockModelRenderState target, RotorBlock.Part part) {
			dev.copperworks.client.paint.PaintedParts.fill(resolver, state.blockPos, target, part);
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			switch (state.facing) {
				case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(180f));
				case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90f));
				case WEST -> pose.mulPose(Axis.YP.rotationDegrees(90f));
				default -> {
				}
			}
			pose.translate(-0.5f, -0.5f, -0.5f);
			draw(state, pose, collector);
			pose.popPose();
		}

		/** Dibuja las piezas con el bloque ya orientado. */
		abstract void draw(State state, PoseStack pose, SubmitNodeCollector collector);

		static void model(BlockModelRenderState model, State state, PoseStack pose, SubmitNodeCollector collector) {
			model.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		}

		/** Gira alrededor del eje Z que pasa por el centro del bloque. */
		static void spun(BlockModelRenderState model, State state, PoseStack pose, SubmitNodeCollector collector, float degrees) {
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0f);
			pose.mulPose(Axis.ZP.rotationDegrees(degrees));
			pose.translate(-0.5f, -0.5f, 0f);
			model(model, state, pose, collector);
			pose.popPose();
		}

		/** El ángulo visto desde el modelo: girado 180°, el eje del bloque le queda al revés. */
		static float turn(Direction facing, float angle) {
			return facing == Direction.SOUTH || facing == Direction.EAST ? -angle : angle;
		}
	}

	// ---------------------------------------------------------------- molino

	public static class Windmill extends Turning<WindmillBlockEntity> {
		/** A qué altura del modelo (en Z) queda el centro de las velas. */
		private static final float SAIL_Z = -2.75f / 16f;

		public Windmill(BlockEntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public int getViewDistance() {
			return 160;
		}

		@Override
		void extract(WindmillBlockEntity mill, State state, float partialTick) {
			state.facing = mill.getBlockState().getValue(WindmillBlock.FACING);
			state.angle = turn(state.facing, Spin.angle(mill, partialTick));
			state.count = mill.sails();
			part(state, state.first, RotorBlock.Part.WINDMILL_ROTOR, mill);
			part(state, state.second, RotorBlock.Part.WINDMILL_SAIL, mill);
		}

		@Override
		void draw(State state, PoseStack pose, SubmitNodeCollector collector) {
			spun(state.first, state, pose, collector, state.angle);
			// Las velas se reparten de una en una por los cuatro brazos, de dentro afuera.
			for (int sail = 0; sail < state.count; sail++) {
				pose.pushPose();
				pose.translate(0.5f, 0.5f, SAIL_Z);
				pose.mulPose(Axis.ZP.rotationDegrees(state.angle + 90f * (sail % 4)));
				pose.translate(-0.5f, 0.5f + sail / 4, -0.5f);
				model(state.second, state, pose, collector);
				pose.popPose();
			}
		}
	}

	// ---------------------------------------------------------------- motor de vapor

	public static class SteamEngine extends Turning<SteamEngineBlockEntity> {
		/** Lo que sube cada pistón, en píxeles. */
		private static final float STROKE = 3f;

		public SteamEngine(BlockEntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		void extract(SteamEngineBlockEntity engine, State state, float partialTick) {
			state.facing = engine.getBlockState().getValue(SteamEngineBlock.AXIS) == Direction.Axis.X ? Direction.WEST : Direction.NORTH;
			state.angle = Spin.angle(engine, partialTick);
			part(state, state.first, RotorBlock.Part.STEAM_ENGINE_PISTON_A, engine);
			part(state, state.second, RotorBlock.Part.STEAM_ENGINE_PISTON_B, engine);
			part(state, state.third, RotorBlock.Part.STEAM_ENGINE_WHEEL, engine);
		}

		@Override
		void draw(State state, PoseStack pose, SubmitNodeCollector collector) {
			float swing = Mth.sin(state.angle * Mth.DEG_TO_RAD);
			pose.pushPose();
			pose.translate(0f, STROKE / 32f * (1f + swing), 0f);
			model(state.first, state, pose, collector);
			pose.popPose();
			pose.pushPose();
			pose.translate(0f, STROKE / 32f * (1f - swing), 0f);
			model(state.second, state, pose, collector);
			pose.popPose();
			spun(state.third, state, pose, collector, state.angle);
		}
	}

	// ---------------------------------------------------------------- rueda grande

	public static class LargeWheel extends Turning<LargeWheelBlockEntity> {
		public LargeWheel(BlockEntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public int getViewDistance() {
			return 128;
		}

		@Override
		void extract(LargeWheelBlockEntity wheel, State state, float partialTick) {
			state.facing = wheel.getBlockState().getValue(LargeWheelBlock.AXIS) == Direction.Axis.X ? Direction.WEST : Direction.NORTH;
			state.angle = Spin.angle(wheel, partialTick);
			part(state, state.first, RotorBlock.Part.LARGE_WATER_WHEEL_HUB, wheel);
			part(state, state.second, RotorBlock.Part.LARGE_WATER_WHEEL_SEGMENT, wheel);
		}

		@Override
		void draw(State state, PoseStack pose, SubmitNodeCollector collector) {
			spun(state.first, state, pose, collector, state.angle);
			// El sector está dibujado con el centro de la rueda en (8, -16): se sube ahí y se repite ocho veces.
			for (int i = 0; i < 8; i++) {
				pose.pushPose();
				pose.translate(0.5f, 0.5f, 0.5f);
				pose.mulPose(Axis.ZP.rotationDegrees(state.angle + 45f * i));
				pose.translate(-0.5f, 1f, -0.5f);
				model(state.second, state, pose, collector);
				pose.popPose();
			}
		}
	}

	// ---------------------------------------------------------------- turbina de aire

	public static class AirTurbine extends Turning<AirTurbineBlockEntity> {
		public AirTurbine(BlockEntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		void extract(AirTurbineBlockEntity turbine, State state, float partialTick) {
			state.facing = turbine.getBlockState().getValue(AirTurbineBlock.FACING);
			state.angle = turn(state.facing, Spin.angle(turbine, partialTick));
			state.count = turbine.tank().isEmpty() ? 0 : 1;
			part(state, state.first, RotorBlock.Part.AIR_TURBINE_FAN, turbine);
			part(state, state.second, RotorBlock.Part.AIR_TURBINE_TANK, turbine);
		}

		@Override
		void draw(State state, PoseStack pose, SubmitNodeCollector collector) {
			spun(state.first, state, pose, collector, state.angle);
			if (state.count > 0) {
				model(state.second, state, pose, collector);
			}
		}
	}

	// ---------------------------------------------------------------- motor de redstone

	public static class RedstoneEngine extends Turning<RedstoneEngineBlockEntity> {
		public RedstoneEngine(BlockEntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		void extract(RedstoneEngineBlockEntity engine, State state, float partialTick) {
			state.facing = engine.getBlockState().getValue(RedstoneEngineBlock.FACING);
			state.angle = turn(state.facing, Spin.angle(engine, partialTick));
			part(state, state.first, RotorBlock.Part.REDSTONE_ENGINE_GEAR, engine);
		}

		@Override
		void draw(State state, PoseStack pose, SubmitNodeCollector collector) {
			spun(state.first, state, pose, collector, state.angle);
		}
	}

	// ---------------------------------------------------------------- aguja de la caldera

	public static class Boiler extends Turning<BoilerBlockEntity> {
		public Boiler(BlockEntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		void extract(BoilerBlockEntity boiler, State state, float partialTick) {
			state.facing = boiler.getBlockState().getValue(BoilerBlock.FACING);
			boolean lit = boiler.getBlockState().getValue(BoilerBlock.LIT);
			// Con presión la aguja sube y tiembla un poco.
			float shake = lit ? Mth.sin((boiler.getLevel().getGameTime() + partialTick) * 0.9f) * 4f : 0f;
			state.level = (lit ? 50f : -40f) + shake;
			plain(state, state.first, RotorBlock.Part.BOILER_NEEDLE);
		}

		@Override
		void draw(State state, PoseStack pose, SubmitNodeCollector collector) {
			pose.pushPose();
			pose.translate(0.5f, 11f / 16f, 0f);
			pose.mulPose(Axis.ZP.rotationDegrees(state.level));
			pose.translate(-0.5f, -11f / 16f, 0f);
			model(state.first, state, pose, collector);
			pose.popPose();
		}
	}
}
