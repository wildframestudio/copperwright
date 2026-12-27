package dev.copperworks.entity;

import dev.copperworks.block.station.StationBenchBlock;
import dev.copperworks.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** El sitio de un banco: no se ve y desaparece al levantarse. */
public class StationSeat extends Entity {
	public StationSeat(EntityType<? extends StationSeat> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	public static void sit(Level level, BlockPos pos, Player player) {
		if (!level.getEntitiesOfClass(StationSeat.class, new AABB(pos)).isEmpty()) {
			return;
		}
		StationSeat seat = ModEntities.STATION_SEAT.create(level, EntitySpawnReason.TRIGGERED);
		if (seat == null) {
			return;
		}
		seat.setPos(pos.getX() + 0.5, pos.getY() + StationBenchBlock.SEAT / 16, pos.getZ() + 0.5);
		level.addFreshEntity(seat);
		BlockState state = level.getBlockState(pos);
		player.setYRot(state.getValue(StationBenchBlock.FACING).toYRot());
		player.startRiding(seat);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && (!isVehicle() || !(level().getBlockState(blockPosition()).getBlock() instanceof StationBenchBlock))) {
			discard();
		}
	}

	/** Al levantarse, delante del banco. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		BlockPos pos = blockPosition();
		BlockState state = level().getBlockState(pos);
		if (state.getBlock() instanceof StationBenchBlock) {
			Direction front = state.getValue(StationBenchBlock.FACING);
			Vec3 at = Vec3.atBottomCenterOf(pos.relative(front));
			if (level().noCollision(passenger, passenger.getDimensions(Pose.STANDING).makeBoundingBox(at))) {
				return at;
			}
		}
		return Vec3.atBottomCenterOf(pos.above());
	}

	@Override
	public boolean shouldBeSaved() {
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

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}
}
