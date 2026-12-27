package dev.copperworks.block;

import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

/** Recuerda la base con la que está emparejada y cuál es su robot. */
public class RobotBeaconBlockEntity extends BlockEntity implements WorldlyContainer {
	/** Huecos para placas de la baliza hospital (la del mecánico). */
	public static final int PLATE_SLOTS = 9;
	private static final int[] ALL_SLOTS = { 0, 1, 2, 3, 4, 5, 6, 7, 8 };
	private static final int[] NO_SLOTS = {};
	private final NonNullList<ItemStack> plates = NonNullList.withSize(PLATE_SLOTS, ItemStack.EMPTY);

	/** Solo para el dibujo (cliente): por dónde va el radar, para que no salte al pararse. */
	public float radarAngle;

	/** Distancia máxima (en bloques) entre una baliza y su base. */
	public static final int PAIR_RANGE = 32;

	private BlockPos base;
	/** Cofre, tolva o cinta donde el cosechador deja la cosecha (elegido con la llave). */
	private BlockPos drop;
	/** Cofre del que el cosechador saca el abono (elegido con la llave sobre el propio robot). */
	private BlockPos supply;
	private UUID robot;
	/** Qué robot se creó aquí (nada hasta que se paga). */
	private RobotType type;
	/** Si se pagó con materiales, se devuelven al romper la baliza. */
	private boolean paid;

	public RobotBeaconBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ROBOT_BEACON, pos, state);
	}

	public BlockPos base() {
		return base;
	}

	public BlockPos drop() {
		return drop;
	}

	/** Con null se quita. */
	public void setDrop(BlockPos pos) {
		drop = pos == null ? null : pos.immutable();
		setChanged();
	}

	public BlockPos supply() {
		return supply;
	}

	/** Con null se quita. */
	public void setSupply(BlockPos pos) {
		supply = pos == null ? null : pos.immutable();
		setChanged();
	}

	public RobotType type() {
		return type;
	}

	/** Paga y crea el robot. Hace falta estar emparejada y no tener ya uno. */
	public boolean buy(net.minecraft.world.entity.player.Player player, RobotType wanted) {
		if (!(level instanceof ServerLevel server) || base == null || type != null || !wanted.canPay(player)
				|| !(server.getBlockEntity(base) instanceof ChargerBlockEntity charger)) {
			return false;
		}
		paid = !player.hasInfiniteMaterials();
		if (paid) {
			wanted.pay(player);
		}
		type = wanted;
		dev.copperworks.guide.Guide.award(player, wanted.name().toLowerCase(java.util.Locale.ROOT));
		charger.addBeacon(worldPosition);
		hospital(type == RobotType.MECHANIC);
		setChanged();
		ensureRobot(server);
		return true;
	}

	/** Botón «Eliminar»: quita el robot y devuelve lo que costó. La baliza queda lista para crear otro. */
	public boolean remove(net.minecraft.world.entity.player.Player player) {
		if (!(level instanceof ServerLevel server) || type == null) {
			return false;
		}
		CleanerRobot mine = robot(server);
		if (mine != null) {
			mine.vanish();
		}
		if (paid) {
			type.cost().forEach(stack -> player.getInventory().placeItemBackInInventory(stack));
		}
		// Sin mecánico el cofre desaparece: las placas vuelven al jugador.
		for (int i = 0; i < PLATE_SLOTS; i++) {
			if (!plates.get(i).isEmpty()) {
				player.getInventory().placeItemBackInInventory(plates.get(i));
				plates.set(i, ItemStack.EMPTY);
			}
		}
		hospital(false);
		if (base != null && server.getBlockEntity(base) instanceof ChargerBlockEntity charger) {
			charger.removeBeacon(worldPosition);
		}
		type = null;
		robot = null;
		paid = false;
		setChanged();
		return true;
	}

	/** Cambia el dibujo de las dos mitades entre baliza normal y hospital. */
	private void hospital(boolean on) {
		for (BlockPos at : new BlockPos[] { worldPosition, worldPosition.above() }) {
			BlockState state = level.getBlockState(at);
			if (state.getBlock() instanceof RobotBeaconBlock && state.getValue(RobotBeaconBlock.HOSPITAL) != on) {
				level.setBlock(at, state.setValue(RobotBeaconBlock.HOSPITAL, on), 3);
			}
		}
	}

	/** Cuántas placas quedan en el cofre. */
	public int plateCount() {
		int total = 0;
		for (ItemStack stack : plates) {
			total += stack.getCount();
		}
		return total;
	}

	/** Gasta placas si hay bastantes. */
	public boolean takePlates(int amount) {
		if (plateCount() < amount) {
			return false;
		}
		for (int i = PLATE_SLOTS - 1; i >= 0 && amount > 0; i--) {
			amount -= plates.get(i).split(amount).getCount();
		}
		setChanged();
		return true;
	}

	@Override
	public int getContainerSize() {
		return PLATE_SLOTS;
	}

	@Override
	public boolean isEmpty() {
		return plateCount() == 0;
	}

	@Override
	public ItemStack getItem(int slot) {
		return plates.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack taken = ContainerHelper.removeItem(plates, slot, amount);
		if (!taken.isEmpty()) {
			setChanged();
		}
		return taken;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return ContainerHelper.takeItem(plates, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		plates.set(slot, stack);
		setChanged();
	}

	@Override
	public boolean stillValid(net.minecraft.world.entity.player.Player player) {
		return net.minecraft.world.Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		plates.clear();
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return type == RobotType.MECHANIC && stack.is(ModItems.COPPER_PLATE);
	}

	@Override
	public int[] getSlotsForFace(Direction side) {
		return type == RobotType.MECHANIC ? ALL_SLOTS : NO_SLOTS;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
		return canPlaceItem(slot, stack);
	}

	/** Las placas no se las lleva una tolva de debajo. */
	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return false;
	}

	public static boolean inRange(BlockPos beacon, BlockPos station) {
		return beacon.distSqr(station) <= PAIR_RANGE * PAIR_RANGE;
	}

	/** Se suelta de su base. */
	public void unpair() {
		if (level != null && base != null && level.getBlockEntity(base) instanceof ChargerBlockEntity old) {
			old.removeBeacon(worldPosition);
		}
		base = null;
		setChanged();
	}

	public void pair(BlockPos station) {
		if (level != null && level.getBlockEntity(station) instanceof ChargerBlockEntity charger) {
			// Si cambia de base, la anterior la suelta.
			if (base != null && !base.equals(station) && level.getBlockEntity(base) instanceof ChargerBlockEntity old) {
				old.removeBeacon(worldPosition);
			}
			base = station.immutable();
			if (type != null) {
				charger.addBeacon(worldPosition);
			}
			setChanged();
		}
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, RobotBeaconBlockEntity beacon) {
		if ((level.getGameTime() + pos.hashCode()) % 20 != 0 || !(level instanceof ServerLevel server)) {
			return;
		}
		// Las balizas de cuando medían un bloque reciben su parte de arriba.
		BlockState above = level.getBlockState(pos.above());
		if (above.isAir()) {
			level.setBlock(pos.above(), state.setValue(RobotBeaconBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
		}
		// La base se rompió: queda libre.
		if (beacon.base != null && server.isLoaded(beacon.base)) {
			if (!(server.getBlockEntity(beacon.base) instanceof ChargerBlockEntity charger)) {
				beacon.base = null;
				beacon.setChanged();
			} else if (beacon.type != null) {
				charger.addBeacon(pos);
			}
		}
		if (beacon.type != null) {
			beacon.ensureRobot(server);
		} else if (state.getValue(RobotBeaconBlock.LAMP) != 3 || state.getValue(RobotBeaconBlock.ALARM)) {
			server.setBlock(pos, state.setValue(RobotBeaconBlock.LAMP, 3).setValue(RobotBeaconBlock.ALARM, false), 3);
		}
	}

	/** El robot de esta baliza, si está cargado. */
	public CleanerRobot robot(ServerLevel server) {
		return robot != null && server.getEntity(robot) instanceof CleanerRobot r && !r.isRemoved() ? r : null;
	}

	/** Dónde aparece el robot: un hueco con suelo al lado de la baliza o, si no hay, encima de ella. */
	public static net.minecraft.world.phys.Vec3 spot(Level level, BlockPos beacon) {
		for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
			BlockPos p = beacon.relative(side);
			if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
					&& !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
				return net.minecraft.world.phys.Vec3.atBottomCenterOf(p);
			}
		}
		return net.minecraft.world.phys.Vec3.atBottomCenterOf(beacon.above(2));
	}

	private void ensureRobot(ServerLevel server) {
		if (robot(server) != null) {
			return;
		}
		// Solo si toda la zona está cargada: si no, el robot puede estar en un trozo sin cargar y saldría duplicado.
		int reach = PAIR_RANGE + CleanerRobot.MAX_RADIUS + 6;
		for (int x = (worldPosition.getX() - reach) >> 4; x <= (worldPosition.getX() + reach) >> 4; x++) {
			for (int z = (worldPosition.getZ() - reach) >> 4; z <= (worldPosition.getZ() + reach) >> 4; z++) {
				if (robot != null && !server.areEntitiesLoaded(ChunkPos.pack(x, z))) {
					return;
				}
			}
		}
		CleanerRobot fresh = type.entity().create(server, null, worldPosition.above(), EntitySpawnReason.SPAWN_ITEM_USE, false, false);
		if (fresh != null) {
			fresh.setBeacon(worldPosition);
			fresh.fillBattery();
			fresh.snapTo(spot(server, worldPosition), 0f, 0f);
			server.addFreshEntity(fresh);
			robot = fresh.getUUID();
			setChanged();
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level instanceof ServerLevel server) {
			if (base != null && server.getBlockEntity(base) instanceof ChargerBlockEntity charger) {
				charger.removeBeacon(pos);
			}
			CleanerRobot mine = robot(server);
			if (mine != null) {
				mine.vanish();
			}
			if (paid && type != null) {
				type.cost().forEach(stack -> net.minecraft.world.level.block.Block.popResource(server, pos, stack));
			}
			Containers.dropContents(server, pos, this);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (base != null) {
			output.store("Base", BlockPos.CODEC, base);
		}
		if (drop != null) {
			output.store("Drop", BlockPos.CODEC, drop);
		}
		if (supply != null) {
			output.store("Supply", BlockPos.CODEC, supply);
		}
		if (type != null) {
			output.putString("Type", type.name());
			output.putBoolean("Paid", paid);
		}
		if (robot != null) {
			output.store("Robot", net.minecraft.core.UUIDUtil.CODEC, robot);
		}
		ContainerHelper.saveAllItems(output, plates);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		base = input.read("Base", BlockPos.CODEC).orElse(null);
		drop = input.read("Drop", BlockPos.CODEC).orElse(null);
		supply = input.read("Supply", BlockPos.CODEC).orElse(null);
		robot = input.read("Robot", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
		// Las balizas de la versión anterior ya tenían su robot puesto.
		String saved = input.getStringOr("Type", robot != null ? RobotType.CLEANER.name() : "");
		type = saved.isEmpty() ? null : RobotType.valueOf(saved);
		paid = input.getBooleanOr("Paid", false);
		plates.clear();
		ContainerHelper.loadAllItems(input, plates);
	}
}
