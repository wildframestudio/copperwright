package dev.copperworks.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Una espada de energía del Caballero: aparece en el aire, apunta un momento y cae. */
public class PhantomSword extends Entity implements net.minecraft.world.entity.projectile.ItemSupplier {
	public static final int HOVER = 16;
	private static final double FALL = 0.9;
	/** Las que invoca en la última fase son moradas. */
	private static final EntityDataAccessor<Boolean> PURPLE = SynchedEntityData.defineId(PhantomSword.class, EntityDataSerializers.BOOLEAN);

	private LivingEntity owner;
	/** Las de un jugador persiguen a su presa mientras apuntan. */
	private LivingEntity prey;
	/** Lo que tarda en caer: las del jugador, la mitad que las del jefe. */
	private int hover = HOVER;

	public PhantomSword(EntityType<? extends PhantomSword> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	void setOwner(LivingEntity owner) {
		this.owner = owner;
	}

	/** Una espada que un jugador lanza contra {@code target}: cae antes y daña a sus enemigos. */
	public void hunt(net.minecraft.world.entity.player.Player player, LivingEntity target) {
		owner = player;
		prey = target;
		hover = HOVER / 2;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(PURPLE, false);
	}

	void setPurple(boolean purple) {
		entityData.set(PURPLE, purple);
	}

	public boolean purple() {
		return entityData.get(PURPLE);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (tickCount < hover) {
			if (prey != null && prey.isAlive()) {
				setPos(prey.getX(), getY(), prey.getZ());
			}
			// El aviso en el suelo.
			var ground = level.clip(new net.minecraft.world.level.ClipContext(position(), position().add(0, -10, 0),
					net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getLocation();
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, ground.x, ground.y + 0.1, ground.z, 3, 0.3, 0.02, 0.3, 0);
			return;
		}
		setPos(getX(), getY() - FALL, getZ());
		level.sendParticles(purple() ? dev.copperworks.registry.ModParticles.KNIGHT_SMOKE : ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1, getZ(), 2,
				0.05, 0.3, 0.05, 0);
		boolean landed = !level.getBlockState(blockPosition()).getCollisionShape(level, blockPosition()).isEmpty();
		if (owner instanceof ServerPlayer mine) {
			for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4, 0.8, 0.4),
					e -> dev.copperworks.item.KnightSwordItem.target(mine, e))) {
				target.hurtServer(level, damageSources().playerAttack(mine), 10f);
				landed = true;
			}
		}
		for (ServerPlayer player : owner instanceof ServerPlayer ? java.util.List.<ServerPlayer>of() : level.players()) {
			if (player.getBoundingBox().intersects(getBoundingBox().inflate(0.3))) {
				if (!player.isCreative() && !player.isSpectator()) {
					player.hurtServer(level, damageSources().source(CopperKnight.DAMAGE, this, owner),
							owner instanceof CopperKnight knight ? knight.power(6f) : 6f);
				}
				landed = true;
			}
		}
		if (landed || tickCount > 60) {
			level.sendParticles(ParticleTypes.GUST, getX(), getY() + 0.3, getZ(), 1, 0, 0, 0, 0);
			level.playSound(null, getX(), getY(), getZ(), dev.copperworks.registry.ModSounds.KNIGHT_IMPACT, SoundSource.HOSTILE, 0.9f, 1.4f);
			discard();
		}
	}

	@Override
	public net.minecraft.world.item.ItemStack getItem() {
		var sword = new net.minecraft.world.item.ItemStack(dev.copperworks.registry.ModItems.KNIGHT_SWORD);
		if (purple()) {
			sword.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, dev.copperworks.CopperWorks.id("knight_sword_phase3"));
		}
		return sword;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		discard();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
