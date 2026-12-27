package dev.copperworks.entity;

import dev.copperworks.arena.Invocation;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * La espada rota que se queda clavada en el pedestal tras el ritual, a la espera de que alguien acepte el reto. Es una
 * entidad para que se vea, se guarde con el mundo y se pueda pulsar por encima del bloque.
 */
public class StuckSword extends Entity {
	public StuckSword(EntityType<? extends StuckSword> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** El pedestal en el que está clavada. */
	public BlockPos pedestal() {
		return BlockPos.containing(getX(), getY() - Invocation.SLOT_Y + 0.5, getZ());
	}

	/** La espada clavada en ese pedestal, o null. */
	public static StuckSword at(Level level, BlockPos pos) {
		AABB around = new AABB(pos).expandTowards(0, 2, 0);
		for (StuckSword sword : level.getEntitiesOfClass(StuckSword.class, around, s -> s.pedestal().equals(pos))) {
			return sword;
		}
		return null;
	}

	/** El punto donde va la entidad sobre ese pedestal. */
	public static Vec3 slot(BlockPos pos) {
		return Vec3.atBottomCenterOf(pos).add(0, Invocation.SLOT_Y, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && tickCount % 20 == 0 && !level().getBlockState(pedestal()).is(ModBlocks.KNIGHT_PORTAL)) {
			discard();
		}
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 where) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			Invocation.use(serverPlayer, pedestal());
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
