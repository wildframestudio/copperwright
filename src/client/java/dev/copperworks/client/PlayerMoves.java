package dev.copperworks.client;

import java.util.HashMap;
import java.util.Map;

import dev.copperworks.item.KnightSwordItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * El jugador levanta la espada del Caballero al cargar el rayo y la baja de golpe al soltarlo; el resto del tiempo se
 * mueve como siempre. Las poses vienen de Blockbench (animations/player.animation.json); las de primera persona empiezan
 * por fp_.
 */
public final class PlayerMoves {
	/** Los huesos, en el orden de las poses. */
	static final String[] BONES = { "root", "head", "body", "right_arm", "left_arm", "right_leg", "left_leg", "sword" };
	static final int ROOT = 0, HEAD = 1, BODY = 2, RIGHT_ARM = 3, LEFT_ARM = 4, RIGHT_LEG = 5, LEFT_LEG = 6, SWORD = 7;
	/** Ticks que tarda en pasar de una a otra. */
	private static final float BLEND = 3f;
	/** La carga se hizo en Blockbench para 1 s; a este ritmo el brazo está arriba en poco más de un tercio. */
	private static final float CHARGE_SPEED = 2f;
	/** Ticks que el brazo aguanta arriba al soltar, mientras llega el aviso de la descarga. */
	private static final int RELEASE_WAIT = 4;

	/** Cuánto manda la animación sobre cada hueso (0 a 1), y cuánto lo gira y lo mueve. */
	static final class Pose {
		final float[] weight = new float[BONES.length];
		final float[][] rotation = new float[BONES.length][3];
		final float[][] position = new float[BONES.length][3];
	}

	private static final class Track {
		String clip, from, shot;
		long start, fromStart, changed, shotStart, lastUse;
		int used;
		/** Manteniendo la espada, cargue o no. */
		boolean holding;
	}

	private static final Map<Integer, Track> TRACKS = new HashMap<>();
	private static long clock;

	private PlayerMoves() {
	}

	/** Una animación que ocurre una vez (la manda el servidor). */
	static void play(int player, String clip) {
		Track track = TRACKS.computeIfAbsent(player, id -> new Track());
		track.shot = clip;
		track.shotStart = clock;
	}

	static void tick(Minecraft mc) {
		if (mc.level == null) {
			TRACKS.clear();
			return;
		}
		clock++;
		for (Player player : mc.level.players()) {
			Track track = TRACKS.computeIfAbsent(player.getId(), id -> new Track());
			boolean holds = player.getMainHandItem().getItem() instanceof KnightSwordItem;
			if (track.shot != null) {
				MechAnimations.Animation animation = MechAnimations.player(track.shot);
				if (animation == null || clock - track.shotStart > animation.length() * 20f || !holds) {
					track.shot = null;
				}
			}
			String clip = null;
			long start = track.start;
			boolean using = holds && player.isUsingItem() && player.getUseItem().getItem() instanceof KnightSwordItem
					&& !KnightSwordItem.cold(player);
			track.holding = holds && player.isUsingItem();
			if (track.shot != null) {
				clip = track.shot;
				start = track.shotStart;
			} else if (using) {
				clip = "carga";
				track.used = player.getTicksUsingItem();
				start = clock - track.used;
				track.lastUse = clock;
			} else if (holds && "carga".equals(track.clip) && track.used >= KnightSwordItem.CHARGE - 2 && clock - track.lastUse <= RELEASE_WAIT) {
				// Sin esta espera el brazo bajaba de golpe y volvía a subir para descargar.
				clip = "carga";
			}
			boolean same = java.util.Objects.equals(clip, track.clip) && (clip == null || start == track.start || clip.equals("carga"));
			if (!same) {
				track.from = track.clip;
				track.fromStart = track.start;
				// Desde el reposo entra ya empezada: si no, el primer fotograma sale sin brazo.
				track.changed = track.clip == null ? clock - 1 : clock;
			}
			track.clip = clip;
			track.start = start;
		}
		TRACKS.keySet().removeIf(id -> mc.level.getEntity(id) == null);
	}

	/** Si la espada le está moviendo el brazo a ese jugador, también mientras vuelve a su sitio. */
	public static boolean active(int player) {
		Track track = TRACKS.get(player);
		return track != null && (track.holding || track.clip != null || track.from != null && clock - track.changed < BLEND);
	}

	/** La pose de ese jugador ahora, o null si va como siempre. */
	static Pose pose(int player, float partialTick, boolean firstPerson) {
		Track track = TRACKS.get(player);
		if (track == null) {
			return null;
		}
		float now = clock + partialTick;
		float mix = Math.clamp((now - track.changed) / BLEND, 0f, 1f);
		MechAnimations.Animation to = clip(track.clip, firstPerson);
		MechAnimations.Animation from = mix < 1f ? clip(track.from, firstPerson) : null;
		if (to == null && from == null) {
			return null;
		}
		Pose pose = new Pose();
		add(pose, from, seconds(track.from, now - track.fromStart), 1f - mix);
		add(pose, to, seconds(track.clip, now - track.start), mix);
		for (int bone = 0; bone < BONES.length; bone++) {
			if (pose.weight[bone] > 0f) {
				for (int axis = 0; axis < 3; axis++) {
					pose.rotation[bone][axis] /= pose.weight[bone];
					pose.position[bone][axis] /= pose.weight[bone];
				}
			}
		}
		return pose;
	}

	private static float seconds(String clip, float ticks) {
		return ticks / 20f * ("carga".equals(clip) ? CHARGE_SPEED : 1f);
	}

	private static MechAnimations.Animation clip(String name, boolean firstPerson) {
		return name == null ? null : MechAnimations.player(firstPerson ? "fp_" + name : name);
	}

	/** Suma una animación con su peso; los huesos que no toca siguen como iban. */
	private static void add(Pose pose, MechAnimations.Animation animation, float seconds, float weight) {
		if (animation == null || weight <= 0f) {
			return;
		}
		for (int bone = 0; bone < BONES.length; bone++) {
			String name = BONES[bone];
			if (!animation.rotations().containsKey(name) && !animation.positions().containsKey(name)) {
				continue;
			}
			float[] rotation = animation.sample(animation.rotations(), name, Math.max(0f, seconds));
			float[] position = animation.sample(animation.positions(), name, Math.max(0f, seconds));
			pose.weight[bone] += weight;
			for (int axis = 0; axis < 3; axis++) {
				pose.rotation[bone][axis] += rotation[axis] * weight;
				pose.position[bone][axis] += position[axis] * weight;
			}
		}
	}
}
