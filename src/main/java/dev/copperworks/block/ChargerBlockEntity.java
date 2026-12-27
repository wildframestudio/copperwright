package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Guarda las mejoras del robot en el hangar de la estación de carga. */
public class ChargerBlockEntity extends BlockEntity {
	public static final int UPGRADE_SLOTS = 6;
	public static final int RANGE_RADIUS = 14;

	private final SimpleContainer upgrades = new SimpleContainer(UPGRADE_SLOTS) {
		@Override
		public void setChanged() {
			super.setChanged();
			ChargerBlockEntity.this.setChanged();
			ChargerBlockEntity.this.syncToClients();
		}
	};

	public ChargerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CHARGER, pos, state);
	}

	/** El cliente necesita saber las mejoras para dibujar el rango con la llave. */
	private void syncToClients() {
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
		return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	/** Radio de trabajo del robot de esta estación. */
	public int radius() {
		return has(Upgrade.RANGE) ? RANGE_RADIUS : dev.copperworks.entity.CleanerRobot.RADIUS;
	}

	public SimpleContainer getUpgrades() {
		return upgrades;
	}

	public static boolean has(net.minecraft.world.Container slots, Upgrade upgrade) {
		for (int i = 0; i < slots.getContainerSize(); i++) {
			if (slots.getItem(i).getItem() instanceof dev.copperworks.item.UpgradeItem item && item.upgrade == upgrade) {
				return true;
			}
		}
		return false;
	}

	public boolean has(Upgrade upgrade) {
		return has(upgrades, upgrade);
	}

	/** Balizas emparejadas, en el orden de las pestañas. */
	private final java.util.List<BlockPos> beacons = new java.util.ArrayList<>();
	/** Robot que tiene ahora el turno para entrar a cargar. */
	private java.util.UUID occupant;

	public java.util.List<BlockPos> beacons() {
		return java.util.Collections.unmodifiableList(beacons);
	}

	public void addBeacon(BlockPos beacon) {
		if (!beacons.contains(beacon)) {
			beacons.add(beacon.immutable());
			setChanged();
			syncToClients();
		}
	}

	public void removeBeacon(BlockPos beacon) {
		if (beacons.remove(beacon)) {
			setChanged();
			syncToClients();
		}
	}

	/**
	 * ¿Hay otro robot usando ahora mismo el sitio de carga? Solo hay uno. Si quien pregunta tiene prioridad y el
	 * otro no, lo echa y se queda con el turno, pero espera a que el sitio quede vacío.
	 */
	public boolean busyFor(dev.copperworks.entity.CleanerRobot robot) {
		if (!(level instanceof net.minecraft.server.level.ServerLevel server)) {
			return false;
		}
		if (leaving != null) {
			if (server.getEntity(leaving) instanceof dev.copperworks.entity.CleanerRobot gone && gone != robot && !gone.isRemoved() && gone.getDock() != 0) {
				return true;
			}
			leaving = null;
		}
		if (occupant == null || occupant.equals(robot.getUUID()) || !(server.getEntity(occupant) instanceof dev.copperworks.entity.CleanerRobot other)
				|| other.isRemoved() || !other.holdsTurn(worldPosition)) {
			// Con prioridad se apunta ya, aunque aún venga de lejos.
			if (robot.hasPriority()) {
				occupant = robot.getUUID();
			}
			return false;
		}
		if (!robot.hasPriority() || other.hasPriority()) {
			return true;
		}
		other.evict();
		occupant = robot.getUUID();
		leaving = other.getUUID();
		return other.getDock() != 0;
	}

	/** Quien está saliendo porque le han echado. */
	private java.util.UUID leaving;

	/** Coge el turno; solo lo hace quien ya está llegando a la puerta. */
	public void claim(dev.copperworks.entity.CleanerRobot robot) {
		occupant = robot.getUUID();
	}

	public void release(dev.copperworks.entity.CleanerRobot robot) {
		if (robot.getUUID().equals(occupant)) {
			occupant = null;
		}
	}

	public void dropContents(Level level, BlockPos pos) {
		Containers.dropContents(level, pos, upgrades);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null) {
			dropContents(level, pos);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		// Que nunca vaya vacío: así el cliente también se entera al quitar la última mejora.
		output.putBoolean("Sync", true);
		output.store("Beacons", BlockPos.CODEC.listOf(), beacons);
		for (int i = 0; i < UPGRADE_SLOTS; i++) {
			ItemStack s = upgrades.getItem(i);
			if (!s.isEmpty()) {
				output.store("Upgrade" + i, ItemStack.CODEC, s);
			}
		}
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		beacons.clear();
		beacons.addAll(in.read("Beacons", BlockPos.CODEC.listOf()).orElse(java.util.List.of()));
		for (int i = 0; i < UPGRADE_SLOTS; i++) {
			upgrades.setItem(i, in.read("Upgrade" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
		}
	}
}
