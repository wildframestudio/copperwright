package dev.copperworks.entity;

import java.util.UUID;

import dev.copperworks.block.ArmorStationBlockEntity;
import dev.copperworks.item.AirTankItem;
import dev.copperworks.item.MechArmorItem;
import dev.copperworks.registry.ModEntities;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * La armadura mecánica sin nadie dentro: donde murió su dueño o donde se la quitó. No recibe daño ni se mueve
 * a golpes o empujones, y con clic derecho su dueño se la vuelve a poner entera.
 */
public class MechSuit extends ArmorStand {
	/** Momento del mundo en que se dejó, para las animaciones. */
	private static final EntityDataAccessor<Long> LEFT_AT = SynchedEntityData.defineId(MechSuit.class, EntityDataSerializers.LONG);
	private UUID owner;

	public MechSuit(EntityType<? extends MechSuit> type, Level level) {
		super(type, level);
		setInvisible(true);
	}

	/** Saca las piezas mecánicas que lleve el jugador y las deja de pie donde está. */
	public static boolean leave(ServerPlayer player) {
		ServerLevel level = (ServerLevel) player.level();
		MechSuit suit = new MechSuit(ModEntities.MECH_SUIT, level);
		suit.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0f);
		suit.yBodyRot = suit.yHeadRot = player.getYRot();
		boolean any = false;
		for (EquipmentSlot slot : ArmorStationBlockEntity.SLOTS) {
			ItemStack stack = player.getItemBySlot(slot);
			if (stack.getItem() instanceof MechArmorItem) {
				suit.setItemSlot(slot, stack.copy());
				player.setItemSlot(slot, ItemStack.EMPTY);
				any = true;
			}
		}
		if (!any) {
			return false;
		}
		dev.copperworks.item.SuitIntegrity.forget(player);
		suit.owner = player.getUUID();
		suit.entityData.set(LEFT_AT, level.getGameTime());
		// Si queda en agua o lava no se hunde.
		suit.setNoGravity(player.isInWater() || player.isInLava());
		level.addFreshEntity(suit);
		level.playSound(null, suit.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.8f, 1.3f);
		level.sendParticles(ParticleTypes.CLOUD, suit.getX(), suit.getY() + 1, suit.getZ(), 12, 0.25, 0.5, 0.25, 0.02);
		return true;
	}

	/** Deja la armadura y saca al jugador de dentro con un saltito hacia atrás. */
	public static void eject(ServerPlayer player) {
		if (leave(player)) {
			Vec3 back = player.getLookAngle().multiply(-1, 0, -1).normalize().scale(0.45);
			player.setDeltaMovement(back.x, 0.2, back.z);
			player.hurtMarked = true;
		}
	}

	public long leftAt() {
		return entityData.get(LEFT_AT);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(LEFT_AT, 0L);
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 where) {
		if (level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (owner != null && !owner.equals(player.getUUID())) {
			player.sendOverlayMessage(Component.translatable("gui.copperworks.suit.not_yours"));
			return InteractionResult.SUCCESS;
		}
		if (player.isShiftKeyDown() && tank(player, hand)) {
			return InteractionResult.SUCCESS;
		}
		for (EquipmentSlot slot : ArmorStationBlockEntity.SLOTS) {
			if (!getItemBySlot(slot).isEmpty() && player.getItemBySlot(slot).getItem() instanceof MechArmorItem) {
				player.sendOverlayMessage(Component.translatable("gui.copperworks.suit.already"));
				return InteractionResult.SUCCESS;
			}
		}
		for (EquipmentSlot slot : ArmorStationBlockEntity.SLOTS) {
			ItemStack piece = getItemBySlot(slot);
			if (piece.isEmpty()) {
				continue;
			}
			ItemStack worn = player.getItemBySlot(slot);
			player.setItemSlot(slot, piece.copy());
			if (!worn.isEmpty() && !player.getInventory().add(worn)) {
				player.drop(worn, false);
			}
		}
		level().playSound(null, blockPosition(), SoundEvents.ARMOR_EQUIP_COPPER.value(), SoundSource.PLAYERS, 1f, 1f);
		((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 20, 0.3, 0.6, 0.3, 0.05);
		discard();
		return InteractionResult.SUCCESS;
	}

	/** Agachado: con un tanque en la mano se mete en la mochila; con la mano vacía, se saca. */
	private boolean tank(Player player, InteractionHand hand) {
		ItemStack chest = getItemBySlot(EquipmentSlot.CHEST).copy();
		ItemStack held = player.getItemInHand(hand);
		boolean insert = held.getItem() instanceof AirTankItem;
		if (chest.isEmpty() || !insert && !(held.isEmpty() && MechArmorItem.hasTank(chest))) {
			return false;
		}
		ItemStack out = insert ? MechArmorItem.swapTank(chest, held) : MechArmorItem.takeTank(chest);
		if (insert) {
			held.shrink(1);
		}
		if (!out.isEmpty()) {
			if (player.getItemInHand(hand).isEmpty()) {
				player.setItemInHand(hand, out);
			} else if (!player.getInventory().add(out)) {
				player.drop(out, false);
			}
		}
		setItemSlot(EquipmentSlot.CHEST, chest);
		level().playSound(null, blockPosition(), SoundEvents.ARMOR_EQUIP_COPPER.value(), SoundSource.PLAYERS, 1f, insert ? 1.4f : 0.8f);
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean skipAttackInteraction(Entity attacker) {
		return true;
	}

	@Override
	public void knockback(double strength, double x, double z) {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(Entity other) {
	}

	@Override
	public void push(double x, double y, double z) {
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	@Override
	public PushReaction getPistonPushReaction() {
		return PushReaction.IGNORE;
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (owner != null) {
			output.store("Owner", UUIDUtil.CODEC, owner);
		}
		output.putLong("LeftAt", entityData.get(LEFT_AT));
		output.putBoolean("Floating", isNoGravity());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
		entityData.set(LEFT_AT, input.getLongOr("LeftAt", 0L));
		setInvisible(true);
		setNoGravity(input.getBooleanOr("Floating", false));
	}
}
