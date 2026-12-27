package dev.copperworks.train;

import net.minecraft.world.phys.Vec3;

/**
 * Medidas de los coches. Cada uno tiene sus coordenadas propias: x hacia su derecha, z hacia su cola (el morro está en
 * -z) e y desde lo alto de la vía. El índice dice cuál es: -1 la locomotora, -2 el ténder y de 0 en adelante los vagones.
 */
public final class CarGeometry {
	public static final int LOCO = -1;
	public static final int TENDER = -2;
	public static final double LOCO_LENGTH = 6;
	/** El ténder mide 46 píxeles: su cuerpo empieza 2 más atrás que un bloque y medio desde su centro. */
	public static final double TENDER_LENGTH = 46 / 16.0;
	/** Del morro del ténder a su centro (el centro del modelo, que no está justo en la mitad). */
	private static final double TENDER_FRONT = 22 / 16.0;
	public static final double WAGON_LENGTH = 5;
	/** Hueco entre dos coches: ahí va el enganche. */
	public static final double GAP = 4 / 16.0;
	public static final int MAX_WAGONS = 4;
	public static final double HALF_WIDTH = 1.5;
	public static final double ROOF = 3.0;

	private CarGeometry() {
	}

	/** Dónde está y hacia dónde mira un coche. */
	public record CarPose(double x, double y, double z, float yaw, float slope) {
		public Vec3 toWorld(double lx, double ly, double lz) {
			double sin = Math.sin(Math.toRadians(yaw));
			double cos = Math.cos(Math.toRadians(yaw));
			// Derecha = (-cos, 0, -sin); delante = (-sin, 0, cos).
			return new Vec3(x - cos * lx + sin * lz, y + ly - lz * slope, z - sin * lx - cos * lz);
		}

		public Vec3 toLocal(Vec3 world) {
			double sin = Math.sin(Math.toRadians(yaw));
			double cos = Math.cos(Math.toRadians(yaw));
			double dx = world.x - x;
			double dz = world.z - z;
			double lx = -cos * dx - sin * dz;
			double lz = sin * dx - cos * dz;
			return new Vec3(lx, world.y - y + lz * slope, lz);
		}
	}

	public static double length(int index) {
		return index == LOCO ? LOCO_LENGTH : index == TENDER ? TENDER_LENGTH : WAGON_LENGTH;
	}

	/** Lo que mide el tren (locomotora, ténder y esos vagones). */
	public static double trainLength(int wagons) {
		return LOCO_LENGTH + GAP + TENDER_LENGTH + wagons * (WAGON_LENGTH + GAP);
	}

	/** Distancia de la cabeza del tren al centro de ese coche. */
	public static double centerBehindHead(int index) {
		if (index == LOCO) {
			return LOCO_LENGTH / 2;
		}
		if (index == TENDER) {
			return LOCO_LENGTH + GAP + TENDER_FRONT;
		}
		return trainLength(index) + GAP + WAGON_LENGTH / 2;
	}

	/** De su centro a la punta de delante. */
	public static double front(int index) {
		return index == TENDER ? TENDER_FRONT : length(index) / 2;
	}

	/** De su centro a la punta de atrás. */
	public static double back(int index) {
		return length(index) - front(index);
	}

	/** Lo que separa los dos puntos que guían al coche, a cada lado de su centro. */
	public static double bogie(int index) {
		return index == LOCO ? 2.0 : index == TENDER ? 0.9 : 1.5;
	}
}
