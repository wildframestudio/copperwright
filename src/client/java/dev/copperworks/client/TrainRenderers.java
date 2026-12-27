package dev.copperworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.copperworks.block.RotorBlock;
import dev.copperworks.entity.TrainCar;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.train.CarGeometry;
import dev.copperworks.train.CarGeometry.CarPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** La locomotora, el ténder y los vagones, con sus ruedas y bielas. Sus modelos miran al norte y arrancan en lo alto de la vía. */
public final class TrainRenderers {
	/** Ruedas de un coche: su radio en píxeles y dónde van sus ejes, en píxeles desde el centro. */
	private record Axles(RotorBlock.Part wheel, float radius, float... at) {
	}

	private static final Axles[] LOCO = { new Axles(RotorBlock.Part.WHEEL_SMALL, 5, -34), new Axles(RotorBlock.Part.WHEEL_DRIVE, 10, -14, 8, 30) };
	private static final Axles[] TENDER = { new Axles(RotorBlock.Part.WHEEL_MID, 6, -14, 0, 14) };
	private static final Axles[] WAGON = { new Axles(RotorBlock.Part.WHEEL_MID, 6, -29, -15, 15, 29) };
	/** A cada lado del centro van las ruedas (sobre los carriles) y, más afuera, las bielas. */
	private static final float WHEEL_SIDE = 20f / 16;
	private static final float ROD_SIDE = 22.5f / 16;
	private static final float CRANK = 6f / 16;
	/** Altura del enganche sobre la vía: la de los topes. */
	private static final double COUPLER_HEIGHT = 14.0 / 16;

	private TrainRenderers() {
	}

	public static class State extends EntityRenderState {
		final BlockModelRenderState front = new BlockModelRenderState();
		final BlockModelRenderState rear = new BlockModelRenderState();
		final BlockModelRenderState small = new BlockModelRenderState();
		final BlockModelRenderState big = new BlockModelRenderState();
		final BlockModelRenderState rod = new BlockModelRenderState();
		final BlockModelRenderState coupler = new BlockModelRenderState();
		/** Centro (desde el coche), giro, cabeceo y estirado del enganche con el coche de delante. */
		Vec3 link;
		float linkYaw;
		float linkPitch;
		float linkStretch;
		int index;
		float yaw;
		float pitch;
		float rolled;
	}

	public static class Car<T extends TrainCar> extends EntityRenderer<T, State> {
		private final BlockModelResolver resolver;

		public Car(EntityRendererProvider.Context context) {
			super(context);
			this.resolver = context.getBlockModelResolver();
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		/** El coche es mucho más largo que su caja: que no desaparezca al mirarlo de lado. */
		@Override
		protected AABB getBoundingBoxForCulling(T car) {
			return car.getBoundingBox().inflate(3);
		}

		private void fill(BlockModelRenderState target, RotorBlock.Part part) {
			resolver.update(target, RotorBlock.of(ModBlocks.ROTOR, part), BlockDisplayContext.create());
		}

		@Override
		public void extractRenderState(T car, State state, float partialTick) {
			super.extractRenderState(car, state, partialTick);
			state.index = car.isLoco() ? CarGeometry.LOCO : car.index();
			if (state.index == CarGeometry.LOCO) {
				fill(state.front, RotorBlock.Part.LOCO_FRONT);
				fill(state.rear, RotorBlock.Part.LOCO_REAR);
				fill(state.small, RotorBlock.Part.WHEEL_SMALL);
				fill(state.big, RotorBlock.Part.WHEEL_DRIVE);
				fill(state.rod, RotorBlock.Part.LOCO_ROD);
			} else if (state.index == CarGeometry.TENDER) {
				fill(state.front, RotorBlock.Part.TENDER);
				fill(state.small, RotorBlock.Part.WHEEL_MID);
			} else {
				fill(state.front, switch (car.kind()) {
					case CARGO -> RotorBlock.Part.WAGON_FRONT;
					case PASSENGER -> RotorBlock.Part.WAGON_PASSENGER_FRONT;
					case TANK -> RotorBlock.Part.WAGON_TANK_FRONT;
				});
				fill(state.rear, switch (car.kind()) {
					case CARGO -> RotorBlock.Part.WAGON_REAR;
					case PASSENGER -> RotorBlock.Part.WAGON_PASSENGER_REAR;
					case TANK -> RotorBlock.Part.WAGON_TANK_REAR;
				});
				fill(state.small, RotorBlock.Part.WHEEL_MID);
			}
			state.yaw = Mth.rotLerp(partialTick, car.yRotO, car.getYRot());
			state.pitch = Mth.lerp(partialTick, car.xRotO, car.getXRot());
			state.rolled = car.rolled(partialTick);
			link(car, state, partialTick);
		}

		/**
		 * El enganche va de la punta de atrás del coche de delante a la de delante de este, así que aguanta curvas y
		 * cuestas.
		 */
		private void link(T car, State state, float partialTick) {
			state.link = null;
			TrainCar ahead = car.ahead();
			if (ahead == null || ahead.pose() == null || car.pose() == null) {
				return;
			}
			int other = ahead.isLoco() ? CarGeometry.LOCO : ahead.index();
			Vec3 from = between(ahead, partialTick).toWorld(0, COUPLER_HEIGHT, CarGeometry.back(other));
			Vec3 to = between(car, partialTick).toWorld(0, COUPLER_HEIGHT, -CarGeometry.front(state.index));
			Vec3 middle = from.add(to).scale(0.5);
			Vec3 along = from.subtract(to);
			// Se dibuja en los ejes del mundo, desde la posición de este coche.
			state.link = middle.subtract(car.getPosition(partialTick));
			state.linkYaw = (float) Math.atan2(along.x, along.z);
			state.linkPitch = (float) -Math.atan2(along.y, Math.hypot(along.x, along.z));
			// El modelo mide 12 píxeles: los 4 del hueco y 4 metidos en cada coche.
			state.linkStretch = (float) ((along.length() + 8.0 / 16) / (12.0 / 16));
			fill(state.coupler, RotorBlock.Part.COUPLER);
		}

		private static CarPose between(TrainCar car, float partialTick) {
			CarPose a = car.previousPose();
			CarPose b = car.pose();
			return new CarPose(Mth.lerp(partialTick, a.x(), b.x()), Mth.lerp(partialTick, a.y(), b.y()), Mth.lerp(partialTick, a.z(), b.z()),
					Mth.rotLerp(partialTick, a.yaw(), b.yaw()), Mth.lerp(partialTick, a.slope(), b.slope()));
		}

		private static void draw(PoseStack pose, SubmitNodeCollector collector, State state, BlockModelRenderState part, float z) {
			pose.pushPose();
			pose.translate(-0.5f, 1f, z);
			part.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}

		/** Lo que ha girado una rueda; las del lado derecho van un cuarto de vuelta adelantadas. */
		private static float turn(State state, float radius, int side) {
			return -state.rolled / radius % Mth.TWO_PI + (side > 0 ? Mth.HALF_PI : 0);
		}

		/** Un modelo centrado en ese punto, girado sobre el eje de las ruedas. */
		private static void place(PoseStack pose, SubmitNodeCollector collector, State state, BlockModelRenderState part, float x, float y, float z,
				float turn) {
			pose.pushPose();
			pose.translate(x, y, z);
			pose.mulPose(Axis.XP.rotation(turn));
			pose.translate(-0.5f, -0.5f, -0.5f);
			part.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
			if (state.link != null) {
				pose.pushPose();
				pose.translate(state.link.x, state.link.y, state.link.z);
				pose.mulPose(Axis.YP.rotation(state.linkYaw));
				pose.mulPose(Axis.XP.rotation(state.linkPitch));
				pose.scale(1f, 1f, state.linkStretch);
				pose.translate(-0.5f, -0.5f, -0.5f);
				state.coupler.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
			pose.pushPose();
			pose.mulPose(Axis.YP.rotationDegrees(180f - state.yaw));
			pose.mulPose(Axis.XP.rotationDegrees(state.pitch));
			Axles[] axles;
			if (state.index == CarGeometry.LOCO) {
				axles = LOCO;
				draw(pose, collector, state, state.front, -2f);
				draw(pose, collector, state, state.rear, 1f);
			} else if (state.index == CarGeometry.TENDER) {
				axles = TENDER;
				draw(pose, collector, state, state.front, -0.5f);
			} else {
				axles = WAGON;
				draw(pose, collector, state, state.front, -1.75f);
				draw(pose, collector, state, state.rear, 0.75f);
			}
			for (Axles group : axles) {
				float radius = group.radius() / 16;
				BlockModelRenderState wheel = group.wheel() == RotorBlock.Part.WHEEL_DRIVE ? state.big : state.small;
				for (float axle : group.at()) {
					for (int side = -1; side <= 1; side += 2) {
						place(pose, collector, state, wheel, side * WHEEL_SIDE, radius, axle / 16, turn(state, radius, side));
					}
				}
			}
			if (state.index == CarGeometry.LOCO) {
				// Una biela por lado, que une las tres ruedas grandes; la derecha va un cuarto de vuelta adelantada.
				float radius = 10f / 16;
				for (int side = -1; side <= 1; side += 2) {
					float turn = turn(state, radius, side);
					// Sigue al perno de las ruedas (hacia atrás con la rueda sin girar). Sus pernos están a 22 píxeles de su
					// centro, que va en z = 8 píxeles (el eje de en medio).
					place(pose, collector, state, state.rod, side * ROD_SIDE, radius - Mth.sin(turn) * CRANK, 8f / 16 + Mth.cos(turn) * CRANK, 0);
				}
			}
			pose.popPose();
			super.submit(state, pose, collector, camera);
		}
	}
}
