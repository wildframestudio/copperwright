package dev.copperworks.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** Una voluta de humo morado: sube un poco, se abre y se deshace. Brilla también a oscuras. */
public final class KnightSmokeParticle extends SingleQuadParticle {
	private final SpriteSet sprites;
	private final float size;

	private KnightSmokeParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, RandomSource random) {
		super(level, x, y, z, sprites.get(0, 1));
		this.sprites = sprites;
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		friction = 0.95f;
		hasPhysics = false;
		lifetime = 22 + random.nextInt(16);
		size = 0.32f + random.nextFloat() * 0.18f;
		quadSize = size;
		setSpriteFromAge(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		if (isAlive()) {
			setSpriteFromAge(sprites);
			float life = (float) age / lifetime;
			// El dibujo ya crece y se apaga de un fotograma a otro: esto solo lo abre un poco más.
			quadSize = size * (1f + 0.5f * life);
		}
	}

	@Override
	protected Layer getLayer() {
		return Layer.TRANSLUCENT;
	}

	@Override
	protected int getLightCoords(float partialTick) {
		return 0xF000F0;
	}

	public static final class Provider implements ParticleProvider<SimpleParticleType> {
		private final SpriteSet sprites;

		public Provider(SpriteSet sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
				RandomSource random) {
			return new KnightSmokeParticle(level, x, y, z, xd, yd, zd, sprites, random);
		}
	}
}
