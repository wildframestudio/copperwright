package dev.copperworks.quarry;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Las cuentas del cañón del carro: hacia dónde mira y por dónde vuela lo que lanza. Todo relativo a la cantera, con el
 * carro dado por su centro (x, z).
 */
public final class QuarryCannon {
	/** El eje del tubo, sobre el anillo del marco y en el centro del carro. */
	public static final double PIVOT_UP = 21 / 16.0;
	/** Del eje a la boca. */
	private static final double BARREL = 10 / 16.0;
	/** Lo que se levanta el tubo, en grados. */
	public static final float PITCH = 55f;
	/** El final: la rejilla del fondo del embudo. */
	private static final Vec3 FUNNEL = new Vec3(0.5, 14.5 / 16.0, 0.5);

	private QuarryCannon() {
	}

	/** Giro (grados, sobre Y) para que el tubo, que en reposo mira al norte, apunte a la cantera. */
	public static float yaw(double x, double z) {
		return (float) Math.toDegrees(Math.atan2(x - 0.5, z - 0.5));
	}

	private static Vec3 aim(double x, double z) {
		double yaw = Math.toRadians(yaw(x, z)), pitch = Math.toRadians(PITCH);
		return new Vec3(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch));
	}

	public static Vec3 muzzle(double x, double z) {
		return new Vec3(x, QuarryZone.FRAME_HEIGHT + PIVOT_UP, z).add(aim(x, z).scale(BARREL));
	}

	/**
	 * El punto {@code t} (0 a 1) del arco desde la boca hasta dentro del embudo. Primero sube hasta un punto detrás de la
	 * cantera, por encima de la viga del marco que le pasa por encima, y desde ahí cae casi a plomo en el embudo.
	 *
	 * @param back hacia dónde queda la zona desde la cantera
	 */
	public static Vec3 point(double x, double z, Direction back, double t) {
		Vec3 start = muzzle(x, z);
		Vec3 behind = new Vec3(back.getStepX(), 0, back.getStepZ());
		Vec3 above = new Vec3(0.5, 2.5, 0.5).add(behind);
		double first = start.distanceTo(above) + 1;
		double split = first / (first + 1.7);
		if (t < split) {
			double a = t / split, s = 1 - a;
			Vec3 out = start.add(aim(x, z).scale(0.6 + Math.hypot(x - 0.5, z - 0.5) * 0.15));
			Vec3 in = above.add(behind).add(0, 0.3, 0);
			return start.scale(s * s * s).add(out.scale(3 * s * s * a)).add(in.scale(3 * s * a * a)).add(above.scale(a * a * a));
		}
		double a = (t - split) / (1 - split), s = 1 - a;
		return above.scale(s * s).add(new Vec3(0.5, 2.2, 0.5).scale(2 * s * a)).add(FUNNEL.scale(a * a));
	}

	/** Lo que tarda en llegar. */
	public static int ticks(double x, double z) {
		return (int) Math.max(14, Math.min(40, Math.round(12 + Math.hypot(x - 0.5, z - 0.5) * 1.5)));
	}
}
