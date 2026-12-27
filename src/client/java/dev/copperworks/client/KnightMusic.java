package dev.copperworks.client;

import dev.copperworks.CopperWorks;
import dev.copperworks.entity.CopperKnight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/**
 * La música de la pelea contra el Caballero: empieza cuando se pone en pie, suena suave en bucle y se apaga poco a poco
 * al derrotarlo o al morir. Cuando cae de rodillas entra la de la última fase ("Endless Storm", de Makai Symphony; ver
 * CREDITS.md).
 */
public final class KnightMusic {
	private static final SoundEvent SONG = SoundEvent.createVariableRangeEvent(CopperWorks.id("music.knight"));
	private static final SoundEvent FINAL_SONG = SoundEvent.createVariableRangeEvent(CopperWorks.id("music.knight_final"));
	/** Volumen de la pelea (además de lo que tenga puesto el jugador en Música). */
	private static final float VOLUME = 0.45f;
	/** Sube o baja en un par de segundos. */
	private static final float STEP = VOLUME / 40f;
	/** El tick de la caída en el que la rodilla toca el suelo. */
	private static final float LANDS = 26f;

	private static Track track;
	/** La canción que toca ahora mismo, o null si no toca ninguna. */
	private static SoundEvent wanted;
	private static int retry;

	private KnightMusic() {
	}

	public static void tick(Minecraft client) {
		wanted = wanted(client);
		if (retry > 0) {
			retry--;
		}
		if (track != null && (track.isStopped() || !client.getSoundManager().isActive(track))) {
			track = null;
		}
		// La de la última fase entra en el golpe de la caída, sin esperar a que la otra termine de apagarse.
		if (track != null && wanted == FINAL_SONG && track.song != FINAL_SONG) {
			track = null;
			retry = 0;
		}
		if (wanted != null && track == null && retry == 0) {
			track = new Track(wanted);
			if (wanted == FINAL_SONG) {
				track.startAt(VOLUME * 0.7f);
			}
			client.getSoundManager().play(track);
			// Si no puede sonar (música a cero) no se insiste cada tick.
			retry = 40;
		}
		// Sin la música normal del juego por encima.
		if (track != null && client.getMusicManager().getCurrentMusicTranslationKey() != null) {
			client.getMusicManager().stopPlaying();
		}
	}

	/** Con la música del juego a cero suena por el volumen de tocadiscos: la pelea se tiene que oír. */
	private static SoundSource source() {
		return Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MUSIC) > 0f ? SoundSource.MUSIC : SoundSource.RECORDS;
	}

	private static SoundEvent wanted(Minecraft client) {
		if (client.level == null || client.player == null || !client.player.isAlive()) {
			return null;
		}
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof CopperKnight knight && knight.isAlive() && knight.rise() >= 1f && knight.distanceToSqr(client.player) < 64 * 64) {
				boolean fallen = knight.action() == CopperKnight.Action.KNEEL && knight.actionAge(0f) >= LANDS;
				return knight.phase() >= 2 || fallen ? FINAL_SONG : SONG;
			}
		}
		return null;
	}

	private static final class Track extends AbstractTickableSoundInstance {
		private final SoundEvent song;

		Track(SoundEvent song) {
			super(song, source(), SoundInstance.createUnseededRandom());
			this.song = song;
			looping = true;
			delay = 0;
			relative = true;
			attenuation = Attenuation.NONE;
			volume = STEP;
		}

		void startAt(float loudness) {
			volume = loudness;
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			volume = wanted == song ? Math.min(VOLUME, volume + STEP) : volume - STEP;
			if (volume <= 0f) {
				volume = 0f;
				stop();
			}
		}
	}
}
