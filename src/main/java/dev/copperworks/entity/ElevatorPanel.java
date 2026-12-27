package dev.copperworks.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Panel de la plataforma: el botón de arriba sube un piso y el de abajo baja uno. No se guarda: la plataforma lo
 * vuelve a crear, y en cada lado se coloca solo sobre ella.
 */
public class ElevatorPanel extends Entity {
	/** Sitio del poste respecto al centro de la cubierta, con la plataforma mirando al norte (raíles al sur). */
	public static final Vec3 OFFSET = new Vec3(17 / 16.0, 0, 17 / 16.0);
	/** Del suelo de la cubierta a lo alto de la caja de botones: el poste y la caja son sólidos. */
	public static final float HEIGHT = 24 / 16f;
	/** Alturas donde empiezan el botón de bajar (la caja) y el de subir. */
	private static final double BOX_BOTTOM = 12 / 16.0;
	private static final double UP_BOTTOM = 18 / 16.0;
	private static final EntityDataAccessor<Integer> PLATFORM = SynchedEntityData.defineId(ElevatorPanel.class, EntityDataSerializers.INT);

	public ElevatorPanel(EntityType<? extends ElevatorPanel> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(PLATFORM, -1);
	}

	public ElevatorPlatform platform() {
		return level().getEntity(entityData.get(PLATFORM)) instanceof ElevatorPlatform platform && !platform.isRemoved() ? platform : null;
	}

	void attach(ElevatorPlatform platform) {
		entityData.set(PLATFORM, platform.getId());
		follow(platform);
	}

	/** Se coloca en su esquina de la plataforma. */
	void follow(ElevatorPlatform platform) {
		Vec3 offset = OFFSET.yRot((float) Math.toRadians(180 - platform.facing().toYRot()));
		setPos(platform.getX() + offset.x, platform.top(), platform.getZ() + offset.z);
	}

	@Override
	public void tick() {
		super.tick();
		ElevatorPlatform platform = platform();
		if (platform != null) {
			follow(platform);
		} else if (!level().isClientSide()) {
			discard();
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (location.y < BOX_BOTTOM) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			ElevatorPlatform platform = platform();
			if (platform != null) {
				platform.press(server, location.y >= UP_BOTTOM);
				dev.copperworks.guide.Guide.award(server, "elevator");
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean canBeCollidedWith(Entity other) {
		// Como la plataforma: a los jugadores los frena su propio cliente, no el servidor.
		return !(other instanceof ServerPlayer);
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
