package dev.copperworks.client;

import dev.copperworks.kinetic.Kinetics;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.quarry.QuarryBlock;
import dev.copperworks.quarry.QuarryBlockEntity;
import dev.copperworks.quarry.QuarryCannon;
import dev.copperworks.quarry.QuarryMarkerBlockEntity;
import dev.copperworks.quarry.QuarryZone;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.registry.ModItems;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Lo que se mueve en la cantera (puente, cabezal, tubo, broca, engranajes y manómetro) y los rayos de los hitos. */
public final class QuarryRenderers {
	private QuarryRenderers() {
	}

	/** Altura, sobre la cantera, del anillo por el que corre el puente. */
	private static final float RING = QuarryZone.FRAME_HEIGHT;
	/** El primer tramo de tubo va 12 px por debajo del bloque del cabezal y llega hasta 4 px por encima. */
	private static final float TUBE_TOP = RING + 0.25f;

	/** Un objeto lanzado por el cañón, donde va ahora mismo. */
	private record Shot(ItemStackRenderState item, float x, float y, float z, float spin, int light) {
	}

	/** Un modelo colocado con la luz del sitio donde cae. */
	private record Piece(BlockModelRenderState model, float x, float y, float z, int light) {
	}

	public static class QuarryState extends BlockEntityRenderState {
		final BlockModelRenderState needle = new BlockModelRenderState();
		/** Un engranaje por esquina: cada uno lleva la pintura de su trozo de marco. */
		final BlockModelRenderState[] cornerGears = { new BlockModelRenderState(), new BlockModelRenderState(),
				new BlockModelRenderState(), new BlockModelRenderState() };
		final BlockModelRenderState pulley = new BlockModelRenderState();
		final BlockModelRenderState head = new BlockModelRenderState();
		final BlockModelRenderState tube = new BlockModelRenderState();
		final BlockModelRenderState bit = new BlockModelRenderState();
		final BlockModelRenderState bridge = new BlockModelRenderState();
		final BlockModelRenderState end = new BlockModelRenderState();
		/** El trozo de raíl que une el puente con cada carro. */
		final BlockModelRenderState joint = new BlockModelRenderState();
		int westLight, eastLight;
		float westX, eastX;
		final BlockModelRenderState endGear = new BlockModelRenderState();
		float endAngle;
		final BlockModelRenderState turret = new BlockModelRenderState();
		final BlockModelRenderState barrel = new BlockModelRenderState();
		float cannonYaw, kick;
		final List<Shot> shots = new ArrayList<>();
		/** Las piezas que no giran: tramos del puente y carros. */
		final List<Piece> pieces = new ArrayList<>();
		/** Engranajes de las esquinas: {x, y, z, hacia el sur, luz}. */
		final List<int[]> gears = new ArrayList<>();
		float yaw, needleAngle, gearAngle, pulleyAngle, bitAngle;
		boolean moving;
		float hx, hy, hz;
		/** Luz de cada tramo del tubo, de arriba abajo, y de la broca. */
		int[] tubeLight = new int[0];
		int headLight, bitLight;
		boolean outline;
		float x0, z0, x1, z1, pulse;
	}

	public static class QuarryRenderer implements BlockEntityRenderer<QuarryBlockEntity, QuarryState> {
		private final BlockModelResolver resolver;
		private final ItemModelResolver items;

		public QuarryRenderer(BlockEntityRendererProvider.Context context) {
			this.resolver = context.blockModelResolver();
			this.items = context.itemModelResolver();
		}

		/** La zona puede quedar lejos del bloque: se dibuja aunque este no esté en pantalla. */
		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public int getViewDistance() {
			return 128;
		}

		@Override
		public QuarryState createRenderState() {
			return new QuarryState();
		}

		private void fill(QuarryState quarry, BlockModelRenderState target, RotorBlock.Part part) {
			dev.copperworks.client.paint.PaintedParts.fill(resolver, quarry.blockPos, target, part);
		}

		private static int light(Level level, BlockPos pos, float x, float y, float z) {
			return LevelRenderer.getLightCoords(level, pos.offset((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
		}

		@Override
		public void extractRenderState(QuarryBlockEntity quarry, QuarryState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(quarry, state, crumbling);
			Level level = quarry.getLevel();
			BlockPos pos = quarry.getBlockPos();
			int stage = quarry.getBlockState().getValue(Oxidation.STAGE);
			int power = quarry.getBlockState().getValue(QuarryBlock.POWER) > 0 ? Kinetics.rpm(quarry) : 0;
			state.pieces.clear();
			state.gears.clear();
			state.tubeLight = new int[0];

			state.yaw = switch (quarry.facing()) {
				case EAST -> 90f;
				case SOUTH -> 180f;
				case WEST -> 270f;
				default -> 0f;
			};
			fill(state, state.needle, RotorBlock.Part.QUARRY_NEEDLE);
			// -120° en reposo (izquierda); con giro, de -90 a 90 según las RPM, con un temblor al trabajar.
			state.needleAngle = power == 0 ? -120f : -90f + 180f * power / Kinetics.MAX_RPM;
			float time = level.getGameTime() + partialTick;
			if (quarry.status() == QuarryBlockEntity.WORKING) {
				state.needleAngle += (float) Math.sin(time * 0.9f) * 4f;
			}

			QuarryZone zone = quarry.zone();
			float x0 = zone.x0() - pos.getX(), z0 = zone.z0() - pos.getZ();
			float x1 = zone.x1() - pos.getX(), z1 = zone.z1() - pos.getZ();
			state.outline = quarry.phase() == QuarryBlockEntity.WAITING && !quarry.hasMarkers();
			state.x0 = x0 + 0.5f;
			state.z0 = z0 + 0.5f;
			state.x1 = x1 + 0.5f;
			state.z1 = z1 + 0.5f;
			state.pulse = time * 0.12f;

			float travel = quarry.previousTravel + (quarry.travel - quarry.previousTravel) * partialTick;
			state.gearAngle = travel * 4.5f;
			state.pulleyAngle = travel * 9f;
			float drilled = quarry.previousDrilled + (quarry.drilled - quarry.previousDrilled) * partialTick;
			boolean diamond = quarry.has(ModItems.DIAMOND_BIT);
			state.bitAngle = drilled * (diamond ? 36f : 18f);

			boolean started = quarry.phase() != QuarryBlockEntity.WAITING;
			state.moving = quarry.phase() == QuarryBlockEntity.DIGGING || quarry.phase() == QuarryBlockEntity.DONE;
			state.shots.clear();
			Direction back = quarry.facing().getOpposite();
			for (QuarryBlockEntity.Flight flight : quarry.flights()) {
				if (flight.age < 0) {
					continue;
				}
				float done = Math.min(1f, (flight.age + partialTick) / flight.ticks);
				Vec3 at = QuarryCannon.point(flight.from.getX() - pos.getX() + 0.5, flight.from.getZ() - pos.getZ() + 0.5, back, done);
				ItemStackRenderState item = new ItemStackRenderState();
				items.updateForTopItem(item, flight.stack, ItemDisplayContext.GROUND, level, null, flight.id);
				state.shots.add(new Shot(item, (float) at.x, (float) at.y, (float) at.z, time * 20f + flight.id * 70f,
						light(level, pos, (float) at.x, (float) at.y, (float) at.z)));
			}
			if (started) {
				for (int x : new int[] { (int) x0 - 1, (int) x1 + 1 }) {
					for (int z : new int[] { (int) z0 - 1, (int) z1 + 1 }) {
						BlockPos corner = pos.offset(x, (int) RING, z);
						if (level.getBlockState(corner).is(ModBlocks.QUARRY_FRAME)) {
							dev.copperworks.client.paint.PaintedParts.fill(resolver, corner, state.cornerGears[state.gears.size()],
									RotorBlock.oxidized(RotorBlock.Part.QUARRY_FRAME_GEAR, stage));
							state.gears.add(new int[] { x, (int) RING, z, z > (int) z0 ? 1 : 0, LevelRenderer.getLightCoords(level, corner) });
						}
					}
				}
			}
			if (!state.moving) {
				return;
			}
			state.hx = (float) (quarry.previousX + (quarry.headX - quarry.previousX) * partialTick - pos.getX());
			state.hy = (float) (quarry.previousY + (quarry.headY - quarry.previousY) * partialTick - pos.getY());
			state.hz = (float) (quarry.previousZ + (quarry.headZ - quarry.previousZ) * partialTick - pos.getZ());

			fill(state, state.bridge, RotorBlock.oxidized(RotorBlock.Part.QUARRY_BRIDGE, stage));
			fill(state, state.end, RotorBlock.oxidized(RotorBlock.Part.QUARRY_BRIDGE_END, stage));
			float bridgeZ = state.hz - 0.5f;
			for (int x = (int) x0; x <= (int) x1; x++) {
				state.pieces.add(new Piece(state.bridge, x, RING, bridgeZ, light(level, pos, x, RING, state.hz)));
			}
			for (float x : new float[] { x0 - 1, x1 + 1 }) {
				state.pieces.add(new Piece(state.end, x, RING, bridgeZ, light(level, pos, x, RING, state.hz)));
			}
			fill(state, state.joint, RotorBlock.oxidized(RotorBlock.Part.QUARRY_JOINT, stage));
			state.westLight = light(level, pos, x0 - 1, RING, state.hz);
			state.eastLight = light(level, pos, x1 + 1, RING, state.hz);
			state.westX = x0 - 1;
			state.eastX = x1 + 1;
			fill(state, state.endGear, RotorBlock.oxidized(RotorBlock.Part.QUARRY_END_GEAR, stage));
			// Ruedan por la viga: media vuelta por cada bloque que avanza el carro.
			state.endAngle = (state.hz * 180f) % 360f;

			fill(state, state.turret, RotorBlock.oxidized(RotorBlock.Part.QUARRY_CANNON_BASE, stage));
			fill(state, state.barrel, RotorBlock.oxidized(RotorBlock.Part.QUARRY_BARREL, stage));
			state.cannonYaw = QuarryCannon.yaw(state.hx, state.hz);
			// El retroceso: de golpe hacia atrás al disparar y vuelve despacio.
			float left = Math.max(0f, quarry.recoil - partialTick);
			state.kick = (left > 6f ? (8f - left) / 2f : left / 6f) * 1.5f / 16f;
			fill(state, state.head, RotorBlock.oxidized(RotorBlock.Part.QUARRY_HEAD, stage));
			fill(state, state.pulley, RotorBlock.Part.QUARRY_PULLEY);
			fill(state, state.tube, RotorBlock.oxidized(RotorBlock.Part.QUARRY_TUBE, stage));
			fill(state, state.bit, diamond ? RotorBlock.Part.QUARRY_BIT_DIAMOND : RotorBlock.Part.QUARRY_BIT);
			state.headLight = light(level, pos, state.hx, RING, state.hz);
			state.bitLight = light(level, pos, state.hx, state.hy + 0.5f, state.hz);
			int segments = (int) Math.ceil(Math.max(0f, TUBE_TOP - state.hy - 1f));
			state.tubeLight = new int[segments];
			for (int i = 0; i < segments; i++) {
				state.tubeLight[i] = light(level, pos, state.hx, TUBE_TOP - i - 0.5f, state.hz);
			}
		}

		private static void draw(BlockModelRenderState model, PoseStack pose, SubmitNodeCollector collector, float x, float y, float z, int light) {
			pose.pushPose();
			pose.translate(x, y, z);
			model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}

		@Override
		public void submit(QuarryState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			paint(state, pose, collector, camera.orientation);
		}

		/**
		 * Para la guía: la cantera trabajando, con su bloque en el origen y la zona en x0..x1 y z0..z1 respecto a él.
		 * La cabeza va en ({@code hx}, {@code hz}) con la broca en {@code hy}; {@code spin} mueve los engranajes y la
		 * broca; {@code shots} son los objetos que van por el aire hacia el embudo.
		 */
		static QuarryState demo(BlockModelResolver resolver, ItemModelResolver items, int x0, int z0, int x1, int z1, float hx, float hy,
				float hz, float spin, float kick, List<ItemStack> shots, float[] done, Direction back, Level level) {
			QuarryState state = new QuarryState();
			state.moving = true;
			state.yaw = 180f;
			GuideRigs.fill(resolver, state.needle, RotorBlock.Part.QUARRY_NEEDLE);
			state.needleAngle = 30f + (float) Math.sin(spin * 0.05f) * 4f;
			state.gearAngle = spin;
			state.pulleyAngle = spin * 2f;
			state.bitAngle = spin * 4f;
			for (int x : new int[] { x0 - 1, x1 + 1 }) {
				for (int z : new int[] { z0 - 1, z1 + 1 }) {
					GuideRigs.fill(resolver, state.cornerGears[state.gears.size()], RotorBlock.Part.QUARRY_FRAME_GEAR);
					state.gears.add(new int[] { x, (int) RING, z, z > z0 ? 1 : 0, GuideRigs.LIGHT });
				}
			}
			for (int i = 0; i < shots.size(); i++) {
				float t = done[i];
				if (t < 0f || t > 1f) {
					continue;
				}
				Vec3 at = QuarryCannon.point(hx, hz, back, t);
				ItemStackRenderState item = new ItemStackRenderState();
				items.updateForTopItem(item, shots.get(i), ItemDisplayContext.GROUND, level, null, i);
				state.shots.add(new Shot(item, (float) at.x, (float) at.y, (float) at.z, spin * 6f + i * 70f, GuideRigs.LIGHT));
			}
			state.hx = hx;
			state.hy = hy;
			state.hz = hz;
			GuideRigs.fill(resolver, state.bridge, RotorBlock.Part.QUARRY_BRIDGE);
			GuideRigs.fill(resolver, state.end, RotorBlock.Part.QUARRY_BRIDGE_END);
			float bridgeZ = hz - 0.5f;
			for (int x = x0; x <= x1; x++) {
				state.pieces.add(new Piece(state.bridge, x, RING, bridgeZ, GuideRigs.LIGHT));
			}
			for (float x : new float[] { x0 - 1, x1 + 1 }) {
				state.pieces.add(new Piece(state.end, x, RING, bridgeZ, GuideRigs.LIGHT));
			}
			GuideRigs.fill(resolver, state.joint, RotorBlock.Part.QUARRY_JOINT);
			state.westLight = state.eastLight = state.headLight = state.bitLight = GuideRigs.LIGHT;
			state.westX = x0 - 1;
			state.eastX = x1 + 1;
			GuideRigs.fill(resolver, state.endGear, RotorBlock.Part.QUARRY_END_GEAR);
			state.endAngle = (hz * 180f) % 360f;
			GuideRigs.fill(resolver, state.turret, RotorBlock.Part.QUARRY_CANNON_BASE);
			GuideRigs.fill(resolver, state.barrel, RotorBlock.Part.QUARRY_BARREL);
			state.cannonYaw = QuarryCannon.yaw(hx, hz);
			state.kick = kick * 1.5f / 16f;
			GuideRigs.fill(resolver, state.head, RotorBlock.Part.QUARRY_HEAD);
			GuideRigs.fill(resolver, state.pulley, RotorBlock.Part.QUARRY_PULLEY);
			GuideRigs.fill(resolver, state.tube, RotorBlock.Part.QUARRY_TUBE);
			GuideRigs.fill(resolver, state.bit, RotorBlock.Part.QUARRY_BIT);
			int segments = (int) Math.ceil(Math.max(0f, TUBE_TOP - hy - 1f));
			state.tubeLight = new int[segments];
			java.util.Arrays.fill(state.tubeLight, GuideRigs.LIGHT);
			state.lightCoords = GuideRigs.LIGHT;
			return state;
		}

		/** Aparte del renderizador para que la guía dibuje la misma cantera; {@code facingCamera} orienta lo plano. */
		static void paint(QuarryState state, PoseStack pose, SubmitNodeCollector collector, org.joml.Quaternionf facingCamera) {
			// La aguja del manómetro, en la cara de delante.
			pose.pushPose();
			pose.translate(0.5f, 0.5f, 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(-state.yaw));
			pose.translate(-0.5f, -0.5f, -0.5f);
			pose.translate(5f / 16f, 9f / 16f, 0f);
			pose.mulPose(Axis.ZP.rotationDegrees(state.needleAngle));
			pose.translate(-5f / 16f, -9f / 16f, 0f);
			state.needle.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();

			for (int i = 0; i < state.gears.size(); i++) {
				int[] gear = state.gears.get(i);
				boolean south = gear[3] == 1;
				pose.pushPose();
				pose.translate(gear[0] + 0.5f, gear[1] + 0.5f, gear[2] + 0.5f);
				if (south) {
					pose.mulPose(Axis.YP.rotationDegrees(180f));
				}
				pose.translate(0f, 0f, -0.25f);
				// Las esquinas opuestas giran al revés.
				pose.mulPose(Axis.ZP.rotationDegrees(south ? -state.gearAngle : state.gearAngle));
				pose.translate(-0.5f, -0.5f, -0.25f);
				state.cornerGears[i].submit(pose, collector, gear[4], OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}

			for (Shot shot : state.shots) {
				boolean block = shot.item().usesBlockLight();
				float scale = block ? 1.05f : 0.75f;
				pose.pushPose();
				pose.translate(shot.x(), shot.y(), shot.z());
				if (block) {
					pose.mulPose(Axis.YP.rotationDegrees(shot.spin()));
				} else {
					pose.mulPose(facingCamera);
				}
				pose.translate(0f, -(block ? 3f : 2f) / 16f * scale, 0f);
				pose.scale(scale, scale, scale);
				shot.item().submit(pose, collector, shot.light(), OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
			if (state.outline) {
				LightRays.rectangle(pose, collector, state.x0, 11f / 16f, state.z0, state.x1, state.z1, state.pulse);
			}
			if (!state.moving) {
				return;
			}
			for (Piece piece : state.pieces) {
				draw(piece.model(), pose, collector, piece.x(), piece.y(), piece.z(), piece.light());
			}
			float left = state.hx - 0.5f, front = state.hz - 0.5f;
			// En la cara de fuera de cada carro, dos engranajes engranados: giran al revés uno del otro.
			for (int side = 0; side < 2; side++) {
				boolean east = side == 1;
				for (int i = 0; i < 2; i++) {
					boolean far = i == 1;
					pose.pushPose();
					pose.translate((east ? state.eastX + 13.75f / 16f : state.westX + 2.25f / 16f), RING + 0.5f, front + (far ? 10.5f : 5.5f) / 16f);
					pose.mulPose(Axis.XP.rotationDegrees(far ? state.endAngle + 22.5f : -state.endAngle));
					if (east) {
						pose.mulPose(Axis.YP.rotationDegrees(180f));
					}
					pose.translate(-2.25f / 16f, -0.5f, -0.5f);
					state.endGear.submit(pose, collector, east ? state.eastLight : state.westLight, OverlayTexture.NO_OVERLAY, 0);
					pose.popPose();
				}
			}
			draw(state.joint, pose, collector, state.westX, RING, front, state.westLight);
			// En el carro del otro lado, el mismo trozo dado la vuelta.
			pose.pushPose();
			pose.translate(state.eastX + 0.5f, RING, front + 0.5f);
			pose.mulPose(Axis.YP.rotationDegrees(180f));
			pose.translate(-0.5f, 0f, -0.5f);
			state.joint.submit(pose, collector, state.eastLight, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			draw(state.head, pose, collector, left, RING, front, state.headLight);
			// El cañón: la torreta gira hacia la cantera y el tubo cabecea dentro de ella.
			pose.pushPose();
			pose.translate(state.hx, RING, state.hz);
			pose.mulPose(Axis.YP.rotationDegrees(state.cannonYaw));
			pose.translate(-0.5f, 0f, -0.5f);
			state.turret.submit(pose, collector, state.headLight, OverlayTexture.NO_OVERLAY, 0);
			float pivot = (float) QuarryCannon.PIVOT_UP;
			pose.translate(0.5f, pivot, 0.5f);
			pose.mulPose(Axis.XP.rotationDegrees(QuarryCannon.PITCH));
			pose.translate(-0.5f, -pivot, -0.5f + state.kick);
			state.barrel.submit(pose, collector, state.headLight, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
			for (float offset : new float[] { -3.75f / 16f, 3.75f / 16f }) {
				pose.pushPose();
				pose.translate(left + offset + 0.5f, RING + 12.5f / 16f, front + 0.5f);
				pose.mulPose(Axis.XP.rotationDegrees(state.pulleyAngle));
				pose.translate(-0.5f, -12.5f / 16f, -0.5f);
				state.pulley.submit(pose, collector, state.headLight, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
			// El tubo telescópico: tramos de un bloque desde el cabezal y el último recortado hasta la broca.
			float length = TUBE_TOP - state.hy - 1f;
			for (int i = 0; i < state.tubeLight.length; i++) {
				float part = Math.min(1f, length - i);
				pose.pushPose();
				pose.translate(left, TUBE_TOP - i - part, front);
				pose.scale(1f, part, 1f);
				state.tube.submit(pose, collector, state.tubeLight[i], OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
			pose.pushPose();
			pose.translate(state.hx, state.hy, state.hz);
			pose.mulPose(Axis.YP.rotationDegrees(state.bitAngle));
			pose.translate(-0.5f, 0f, -0.5f);
			state.bit.submit(pose, collector, state.bitLight, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
	}

	public static class MarkerState extends BlockEntityRenderState {
		boolean draws;
		float x0, z0, x1, z1, pulse;
	}

	/** Los rayos del rectángulo: los dibuja solo uno de los hitos que lo forman. */
	public static class MarkerRenderer implements BlockEntityRenderer<QuarryMarkerBlockEntity, MarkerState> {
		public MarkerRenderer(BlockEntityRendererProvider.Context context) {
		}

		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public int getViewDistance() {
			return 96;
		}

		@Override
		public MarkerState createRenderState() {
			return new MarkerState();
		}

		@Override
		public void extractRenderState(QuarryMarkerBlockEntity marker, MarkerState state, float partialTick, Vec3 cameraPos,
				ModelFeatureRenderer.CrumblingOverlay crumbling) {
			BlockEntityRenderState.extractBase(marker, state, crumbling);
			QuarryZone zone = marker.zone();
			state.draws = zone != null && marker.draws();
			if (state.draws) {
				BlockPos pos = marker.getBlockPos();
				state.x0 = zone.x0() - pos.getX() + 0.5f;
				state.z0 = zone.z0() - pos.getZ() + 0.5f;
				state.x1 = zone.x1() - pos.getX() + 0.5f;
				state.z1 = zone.z1() - pos.getZ() + 0.5f;
				state.pulse = (marker.getLevel().getGameTime() + partialTick) * 0.12f;
			}
		}

		@Override
		public void submit(MarkerState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			if (state.draws) {
				LightRays.rectangle(pose, collector, state.x0, 11f / 16f, state.z0, state.x1, state.z1, state.pulse);
			}
		}
	}
}
