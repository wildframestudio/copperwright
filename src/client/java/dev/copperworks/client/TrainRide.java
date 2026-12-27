package dev.copperworks.client;

import dev.copperworks.entity.Locomotive;
import dev.copperworks.entity.TrainCar;
import dev.copperworks.train.CarGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/**
 * El tren visto por quien anda cerca: parado no se atraviesa, y la chimenea echa vapor cuando se mueve. Por dentro no se
 * anda: se va sentado.
 */
public final class TrainRide {
	private TrainRide() {
	}

	public static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null || client.isPaused()) {
			return;
		}
		boolean solid = !player.isSpectator() && !player.isPassenger() && !player.getAbilities().flying;
		for (TrainCar car : client.level.getEntitiesOfClass(TrainCar.class, player.getBoundingBox().inflate(48), car -> car.pose() != null)) {
			steam(client, car);
			// En marcha no se empuja a nadie: así el tren no arrastra ni lanza.
			if (solid && car.pose().equals(car.previousPose())) {
				keepOut(player, car);
			}
		}
	}

	/** Saca al jugador del casco por el lado más cercano. */
	private static void keepOut(LocalPlayer player, TrainCar car) {
		Vec3 local = car.pose().toLocal(player.position());
		double side = CarGeometry.HALF_WIDTH + 0.3;
		double end = car.length() / 2 + 0.3;
		// Por debajo del andén (a un bloque de la vía) y encima del techo se anda libremente.
		if (Math.abs(local.x) >= side || Math.abs(local.z) >= end || local.y <= -1 || local.y >= CarGeometry.ROOF) {
			return;
		}
		double x = local.x;
		double z = local.z;
		if (side - Math.abs(x) <= end - Math.abs(z)) {
			x = Math.copySign(side, x);
		} else {
			z = Math.copySign(end, z);
		}
		Vec3 to = car.pose().toWorld(x, local.y, z);
		player.setPos(to.x, player.getY(), to.z);
	}

	/** El vapor de la chimenea mientras la locomotora anda. */
	private static void steam(Minecraft client, TrainCar car) {
		if (car instanceof Locomotive loco && Math.abs(loco.speed()) > 0.01 && loco.tickCount % 3 == 0) {
			Vec3 at = car.pose().toWorld(0, 3.1, -2.45);
			client.level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y, at.z, 0, 0.05, 0);
		}
	}
}
