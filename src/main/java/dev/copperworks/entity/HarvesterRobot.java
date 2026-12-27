package dev.copperworks.entity;

import java.util.ArrayList;
import java.util.List;

import dev.copperworks.block.ChargerBlock;
import dev.copperworks.block.ConveyorBlockEntity;
import dev.copperworks.block.RobotBeaconBlockEntity;
import dev.copperworks.block.Upgrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import dev.copperworks.registry.ModItems;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.FlyNodeEvaluator;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Robot cosechador: vuela alrededor de su baliza recogiendo los cultivos maduros y volviendo a plantarlos.
 * Guarda la cosecha en una bolsa y la deja en el cofre, tolva o cinta pegada a su base; para entrar en ella aterriza.
 */
public class HarvesterRobot extends CleanerRobot {
	public static final int BATTERY_SIZE = 40;
	private static final int BAG_SLOTS = 9;
	private static final int MEAL_MAX = 16;
	/** Lo que tarda en meter en la cesta lo que acaba de cortar. */
	public static final int STORE_TICKS = 16;
	private static final byte EVENT_STORE = 102;
	/** Coger la mochila, volcarla sacudiéndola delante y volver a ponérsela. */
	public static final int DUMP_TICKS = 40;
	private static final byte EVENT_DUMP = 103;
	private static final int PLANT_TICKS = 12;
	private static final byte EVENT_PLANT = 104;
	/** Lo que lleva en las pinzas mientras lo guarda. */
	private static final EntityDataAccessor<ItemStack> CARRIED = SynchedEntityData.defineId(HarvesterRobot.class, EntityDataSerializers.ITEM_STACK);
	/** Altura a la que vuela sobre el suelo. */
	private static final double HOVER = 1.2;
	private static final EntityDataAccessor<Boolean> AIRBORNE = SynchedEntityData.defineId(HarvesterRobot.class, EntityDataSerializers.BOOLEAN);
	/** Cuánto lleva en la bolsa (0 a 9), para dibujarla. */
	private static final EntityDataAccessor<Integer> LOAD = SynchedEntityData.defineId(HarvesterRobot.class, EntityDataSerializers.INT);

	private final SimpleContainer bag = new SimpleContainer(BAG_SLOTS);
	private int boneMeal;
	/** Lo que le queda del gesto que está haciendo (guardar o volcar). */
	private int busyTicks;
	private BlockPos dumpPos;
	/** Solo en el cliente: cuándo empezó cada gesto. */
	private int storeStart = -1000;
	private int dumpStart = -1000;
	private int plantStart = -1000;
	/** Último tick en el que estaba bajando delante de la puerta. */
	private int landingTick = -10;
	/** Último tick en que iba hacia un trabajo: mientras, no corrige su altura solo. */
	private int approachTick = -10;
	/** Solo en el cliente: cuándo despegó o aterrizó. */
	private boolean wasAirborne = true;
	private int flightChange = -1000;

	public HarvesterRobot(EntityType<? extends HarvesterRobot> type, Level level) {
		super(type, level);
		this.moveControl = new FlyingMoveControl(this, 20, true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return CleanerRobot.createAttributes().add(Attributes.FLYING_SPEED, 0.12);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(AIRBORNE, true);
		builder.define(LOAD, 0);
		builder.define(CARRIED, ItemStack.EMPTY);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new WorkGoal(this));
		goalSelector.addGoal(1, new HoverHomeGoal());
		goalSelector.addGoal(3, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(this, Player.class, 6.0f));
	}

	// ------------------------------------------------------------ vuelo

	public boolean isAirborne() {
		return entityData.get(AIRBORNE);
	}

	/** Segundos desde que despegó o aterrizó. */
	public float getFlightTime(float partialTick) {
		return Math.max(0f, (tickCount - flightChange + partialTick) / 20f);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		FlyingPathNavigation navigation = new FlyingPathNavigation(this, level) {
			@Override
			protected PathFinder createPathFinder(int maxVisitedNodes) {
				nodeEvaluator = new FlyNodeEvaluator() {
					@Override
					public PathType getPathType(PathfindingContext context, int x, int y, int z) {
						BlockPos here = new BlockPos(x, y, z);
						if (context.getBlockState(here).getBlock() instanceof ChargerBlock || inTheWay(level, here)) {
							return PathType.BLOCKED;
						}
						return super.getPathType(context, x, y, z);
					}
				};
				return new PathFinder(nodeEvaluator, maxVisitedNodes);
			}
		};
		navigation.setCanOpenDoors(false);
		return navigation;
	}

	@Override
	public void travel(Vec3 input) {
		if (isAirborne() && !isInWater()) {
			travelFlying(input, getSpeed());
		} else {
			super.travel(input);
		}
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
	}

	@Override
	protected boolean walks() {
		return false;
	}

	@Override
	protected void applySpeed() {
		super.applySpeed();
		var flying = getAttribute(Attributes.FLYING_SPEED);
		if (flying != null) {
			flying.setBaseValue(0.12 * (1.0 - 0.2 * getStage()) * (has(Upgrade.SPEED) ? 1.5 : 1.0) * tired());
		}
	}

	@Override
	public void aiStep() {
		if (!level().isClientSide()) {
			boolean landing = tickCount - landingTick <= 1;
			boolean airborne = !isBroken() && getReviveTime(0f) < 0f && getDock() == 0 && !landing;
			entityData.set(AIRBORNE, airborne);
			if (busyTicks > 0 && !isBroken() && level() instanceof ServerLevel server) {
				tickDump(server);
				if (--busyTicks == 0) {
					entityData.set(CARRIED, ItemStack.EMPTY);
					dumpPos = null;
				}
			}
			if (getDock() == 0 && !landing) {
				setNoGravity(airborne);
				noPhysics = false;
			}
		}
		super.aiStep();
		if (isAirborne() != wasAirborne) {
			wasAirborne = isAirborne();
			flightChange = tickCount <= 2 ? tickCount - 1000 : tickCount;
		}
		// Sin nada que hacer se sostiene a su altura.
		if (!level().isClientSide() && isAirborne() && getNavigation().isDone() && !getMoveControl().hasWanted() && getActivity() != 1 && !isBusy() && tickCount - approachTick > 2) {
			double floor = floorBelow();
			double wanted = Double.isNaN(floor) ? getY() - 0.3 : floor + HOVER;
			Vec3 motion = getDeltaMovement();
			setDeltaMovement(motion.x, motion.y * 0.6 + Math.clamp((wanted - getY()) * 0.08, -0.06, 0.06), motion.z);
		}
	}

	/** Altura del suelo (o del cultivo) que tiene debajo, o NaN si está muy alto. */
	private double floorBelow() {
		BlockPos pos = blockPosition();
		for (int i = 0; i < 6; i++) {
			BlockPos p = pos.below(i);
			BlockState state = level().getBlockState(p);
			var shape = state.getCollisionShape(level(), p);
			if (!shape.isEmpty()) {
				return p.getY() + shape.max(Direction.Axis.Y);
			}
			if (!state.getFluidState().isEmpty()) {
				return p.getY() + 1;
			}
		}
		return Double.NaN;
	}

	private void fly(double x, double y, double z) {
		if (distanceToSqr(x, y, z) < 6.0) {
			getNavigation().stop();
			getMoveControl().setWantedPosition(x, y, z, 1.0);
		} else if (getNavigation().isDone() || tickCount % 40 == 0) {
			getNavigation().moveTo(x, y, z, 1.0);
		}
	}

	/** Vuela hasta encima de la puerta, baja hasta el suelo y entonces entra. */
	@Override
	protected boolean reachDoor(Vec3 front, Direction facing) {
		double dx = getX() - front.x;
		double dz = getZ() - front.z;
		if (tickCount - landingTick <= 2) {
			// Bajando: en vertical y despacio, mientras pliega los brazos.
			landingTick = tickCount;
			getNavigation().stop();
			getMoveControl().setWait();
			noPhysics = true;
			setNoGravity(true);
			Vec3 delta = front.subtract(position());
			double length = delta.length();
			Vec3 next = length <= 0.07 ? front : position().add(delta.scale(0.07 / length));
			snapTo(next.x, next.y, next.z, facing.getOpposite().toYRot(), 0f);
			setDeltaMovement(Vec3.ZERO);
			return length <= 0.07;
		}
		Vec3 above = front.add(0.0, HOVER, 0.0);
		if (dx * dx + dz * dz < 0.12 && Math.abs(getY() - above.y) < 0.6) {
			landingTick = tickCount;
		} else if (dx * dx + dz * dz < 4.0 && dx * facing.getStepX() + dz * facing.getStepZ() > -0.7) {
			getNavigation().stop();
			getMoveControl().setWantedPosition(above.x, above.y, above.z, 0.8);
		} else {
			fly(above.x, above.y, above.z);
		}
		return false;
	}

	@Override
	protected void waitBy(BlockPos station, BlockState state) {
		Direction facing = state.getValue(ChargerBlock.FACING);
		BlockPos spot = station.relative(facing, 3).relative(facing.getClockWise(), 1 + Math.floorMod(getId(), 2));
		setActivity(0);
		if (spot.distToCenterSqr(position()) > 2.0) {
			fly(spot.getX() + 0.5, spot.getY() + HOVER, spot.getZ() + 0.5);
		}
	}

	@Override
	protected void onBreak() {
		landingTick = -10;
		entityData.set(AIRBORNE, false);
		noPhysics = false;
		setNoGravity(false);
		getMoveControl().setWait();
	}

	/** Sin trabajo, da vueltas cerca de su baliza. */
	private class HoverHomeGoal extends Goal {
		HoverHomeGoal() {
			setFlags(java.util.EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			// Sin batería no da vueltas: solo vuelve junto a la baliza.
			return isAirborne() && !isBusy() && getNavigation().isDone() && syncedBeacon() != BlockPos.ZERO
					&& (getBattery() > 0 ? random.nextInt(60) == 0 || syncedBeacon().distToCenterSqr(position()) > 36.0
							: syncedBeacon().distToCenterSqr(position()) > 9.0);
		}

		@Override
		public void start() {
			BlockPos home = syncedBeacon();
			getNavigation().moveTo(home.getX() + 0.5 + random.nextInt(7) - 3, home.getY() + HOVER, home.getZ() + 0.5 + random.nextInt(7) - 3, 0.7);
		}

		@Override
		public boolean canContinueToUse() {
			return isAirborne() && !getNavigation().isDone();
		}
	}

	// ------------------------------------------------------------ cosecha

	private static boolean isMature(BlockState state) {
		return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
	}

	private static boolean isYoung(BlockState state) {
		return state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state);
	}

	private boolean canFertilize(BlockState state) {
		return boneMeal > 0 && has(Upgrade.FERTILIZE) && isYoung(state);
	}

	// ------------------------------------------------------------ abono

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!isBroken() && player.isSecondaryUseActive() && stack.is(ModItems.COPPER_WRENCH)) {
			if (!level().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.copperworks.use_linker"));
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	/** El cofre del abono elegido con el emparejador, si sigue en su sitio. */
	private BlockPos supplyChest() {
		if (level().getBlockEntity(syncedBeacon()) instanceof RobotBeaconBlockEntity be && be.supply() != null
				&& level().isLoaded(be.supply()) && HopperBlockEntity.getContainerAt(level(), be.supply()) != null) {
			return be.supply();
		}
		return null;
	}

	private static boolean hasMeal(Container container) {
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			if (container.getItem(slot).is(Items.BONE_MEAL)) {
				return true;
			}
		}
		return false;
	}

	/** Toca ir a por abono: no le queda, puede usarlo y en su cofre hay. */
	private boolean needsMeal(BlockPos chest) {
		if (boneMeal > 0 || !has(Upgrade.FERTILIZE) || chest == null) {
			return false;
		}
		Container container = HopperBlockEntity.getContainerAt(level(), chest);
		return container != null && hasMeal(container);
	}

	private void takeMeal(Container container) {
		for (int slot = 0; slot < container.getContainerSize() && boneMeal < MEAL_MAX; slot++) {
			if (container.getItem(slot).is(Items.BONE_MEAL)) {
				boneMeal += container.removeItem(slot, MEAL_MAX - boneMeal).getCount();
			}
		}
		container.setChanged();
	}

	@Override
	protected int baseBattery() {
		return BATTERY_SIZE;
	}

	@Override
	protected BlockPos findWork(BlockPos centre) {
		long now = level().getGameTime();
		ignored.values().removeIf(until -> until < now);
		int radius = radius();
		BlockPos ripe = null;
		BlockPos young = null;
		double ripeDist = Double.MAX_VALUE;
		double youngDist = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-radius, -radius / 2, -radius), centre.offset(radius, radius / 2, radius))) {
			if (p.distSqr(centre) > (radius - 1) * (radius - 1) || ignored.containsKey(p)) {
				continue;
			}
			BlockState state = level().getBlockState(p);
			double d = p.distSqr(blockPosition());
			if (isMature(state) && d < ripeDist) {
				ripeDist = d;
				ripe = p.immutable();
			} else if (d < youngDist && has(Upgrade.FERTILIZE) && isYoung(state)) {
				youngDist = d;
				young = p.immutable();
			}
		}
		BlockPos dump = dumpTarget(ripe == null);
		if (dump != null) {
			return dump;
		}
		if (cargoFull()) {
			return null;
		}
		// Primero recoge; abonar es para cuando no queda nada maduro.
		if (ripe != null || young == null) {
			return ripe;
		}
		if (boneMeal > 0) {
			return young;
		}
		BlockPos chest = supplyChest();
		return needsMeal(chest) ? chest : null;
	}

	@Override
	protected boolean isWork(BlockPos pos) {
		BlockState state = level().getBlockState(pos);
		return isMature(state) || canFertilize(state) || isOutput(pos) && !bag.isEmpty() && roomFor(pos)
				|| pos.equals(supplyChest()) && needsMeal(pos);
	}

	@Override
	protected boolean costsBattery(BlockPos target) {
		return level().getBlockState(target).getBlock() instanceof CropBlock;
	}

	@Override
	protected void approach(BlockPos target) {
		// Sobre un cofre o una cinta se pone más alto, para que la mochila le quepa por debajo.
		double height = level().getBlockState(target).getBlock() instanceof CropBlock ? 0.9 : 1.4;
		approachTick = tickCount;
		fly(target.getX() + 0.5, target.getY() + height, target.getZ() + 0.5);
	}

	@Override
	protected boolean inReach(BlockPos target) {
		double dx = getX() - target.getX() - 0.5;
		double dz = getZ() - target.getZ() - 0.5;
		double dy = getY() - target.getY();
		if (dx * dx + dz * dz >= 0.3) {
			return false;
		}
		// Sobre el cofre baja hasta casi su altura de volcado; sobre el cultivo vale cualquier altura cómoda.
		return level().getBlockState(target).getBlock() instanceof CropBlock ? dy > 0.3 && dy < 1.7 : dy > 1.1 && dy < 1.6;
	}

	@Override
	protected int workTicks() {
		return (16 + 6 * getStage()) / (has(Upgrade.SPEED) ? 2 : 1);
	}

	@Override
	protected void doWork(BlockPos target) {
		BlockState state = level().getBlockState(target);
		// En el cofre del abono coge un puñado (si además es donde vuelca y lleva carga, primero vuelca).
		if (target.equals(supplyChest()) && needsMeal(target) && (bag.isEmpty() || !target.equals(destination()))) {
			takeMeal(HopperBlockEntity.getContainerAt(level(), target));
			entityData.set(CARRIED, new ItemStack(Items.BONE_MEAL));
			busyTicks = STORE_TICKS;
			level().broadcastEntityEvent(this, EVENT_STORE);
			getMoveControl().setWait();
			return;
		}
		if (isOutput(target)) {
			dumpPos = target.immutable();
			busyTicks = DUMP_TICKS;
			level().broadcastEntityEvent(this, EVENT_DUMP);
			getMoveControl().setWait();
			return;
		}
		if (!isMature(state)) {
			if (canFertilize(state) && net.minecraft.world.item.BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level(), target)) {
				boneMeal--;
				level().levelEvent(1505, target, 15);
				busyTicks = PLANT_TICKS;
				level().broadcastEntityEvent(this, EVENT_PLANT);
				getMoveControl().setWait();
			}
			return;
		}
		harvest(target);
		if (!has(Upgrade.SICKLE)) {
			return;
		}
		// Hoz ancha: también lo maduro del cuadrado de 3×3.
		for (BlockPos next : BlockPos.betweenClosed(target.offset(-1, 0, -1), target.offset(1, 0, 1))) {
			if (!cargoFull() && level().isLoaded(next) && isMature(level().getBlockState(next))) {
				harvest(next.immutable());
			}
		}
	}

	/** Recoge el cultivo y, con una de las semillas que suelta, lo vuelve a plantar. */
	private void harvest(BlockPos pos) {
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		BlockState state = server.getBlockState(pos);
		if (!(state.getBlock() instanceof CropBlock crop)) {
			return;
		}
		List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, server, pos, null));
		boolean replant = false;
		for (ItemStack drop : drops) {
			if (drop.is(crop.asItem())) {
				drop.shrink(1);
				replant = true;
				break;
			}
		}
		// Solo se queda con el cultivo: las semillas que sobran tras replantar no se recogen.
		drops.removeIf(drop -> drop.is(net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags.SEEDS));
		server.levelEvent(2001, pos, Block.getId(state));
		server.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1f, 1f);
		server.setBlock(pos, replant ? crop.getStateForAge(0) : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
		// En las pinzas se ve la cosecha (no la semilla que sobra, si hay otra cosa).
		ItemStack shown = drops.stream().filter(drop -> !drop.isEmpty() && !drop.is(crop.asItem())).findFirst()
				.orElse(drops.stream().filter(drop -> !drop.isEmpty()).findFirst().orElse(ItemStack.EMPTY));
		entityData.set(CARRIED, shown.copyWithCount(1));
		if (busyTicks == 0) {
			busyTicks = STORE_TICKS;
			server.broadcastEntityEvent(this, EVENT_STORE);
			getMoveControl().setWait();
		}
		for (ItemStack drop : drops) {
			ItemStack left = drop.isEmpty() ? drop : bag.addItem(drop);
			if (!left.isEmpty()) {
				Block.popResource(server, pos, left);
			}
		}
		updateLoad();
	}

	@Override
	protected boolean isBusy() {
		return busyTicks > 0;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_STORE) {
			storeStart = tickCount;
		} else if (id == EVENT_DUMP) {
			dumpStart = tickCount;
		} else if (id == EVENT_PLANT) {
			plantStart = tickCount;
		} else {
			super.handleEntityEvent(id);
		}
	}

	/** Segundos que lleva guardando lo cortado, o -1. */
	public float getStoreTime(float partialTick) {
		return tickCount - storeStart < STORE_TICKS ? (tickCount - storeStart + partialTick) / 20f : -1f;
	}

	/** Segundos que lleva volcando la mochila, o -1. */
	public float getDumpTime(float partialTick) {
		return tickCount - dumpStart < DUMP_TICKS ? (tickCount - dumpStart + partialTick) / 20f : -1f;
	}

	/** Segundos que lleva echando abono, o -1. */
	public float getPlantTime(float partialTick) {
		return tickCount - plantStart < PLANT_TICKS ? (tickCount - plantStart + partialTick) / 20f : -1f;
	}

	public ItemStack getCarried() {
		return entityData.get(CARRIED);
	}

	// ------------------------------------------------------------ bolsa

	/** Huecos ocupados de la bolsa. */
	public int getLoad() {
		return entityData.get(LOAD);
	}

	private void updateLoad() {
		int used = 0;
		for (int i = 0; i < BAG_SLOTS; i++) {
			if (!bag.getItem(i).isEmpty()) {
				used++;
			}
		}
		entityData.set(LOAD, used);
	}

	@Override
	protected boolean cargoFull() {
		for (int i = 0; i < BAG_SLOTS; i++) {
			if (bag.getItem(i).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** Donde deja la cosecha: el elegido con la llave o, si no, un cofre, tolva o cinta pegado a la base. */
	private BlockPos destination() {
		if (level().getBlockEntity(syncedBeacon()) instanceof RobotBeaconBlockEntity be && be.drop() != null
				&& level().isLoaded(be.drop()) && isOutput(be.drop())) {
			return be.drop();
		}
		if (base == null || !level().isLoaded(base)) {
			return null;
		}
		for (BlockPos pos : outputs(base)) {
			if (roomFor(pos)) {
				return pos;
			}
		}
		return null;
	}

	private boolean isOutput(BlockPos pos) {
		return HopperBlockEntity.getContainerAt(level(), pos) != null || level().getBlockEntity(pos) instanceof ConveyorBlockEntity;
	}

	/** ¿Cabe allí algo de lo que lleva? */
	private boolean roomFor(BlockPos pos) {
		Container container = HopperBlockEntity.getContainerAt(level(), pos);
		if (container == null) {
			if (level().getBlockEntity(pos) instanceof ConveyorBlockEntity belt) {
				for (int i = 0; i < BAG_SLOTS; i++) {
					if (!bag.getItem(i).isEmpty() && belt.canPlace(bag.getItem(i), 0.5f)) {
						return true;
					}
				}
			}
			return false;
		}
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			ItemStack there = container.getItem(slot);
			for (int i = 0; i < BAG_SLOTS; i++) {
				ItemStack mine = bag.getItem(i);
				if (!mine.isEmpty() && (there.isEmpty() ? container.canPlaceItem(slot, mine)
						: ItemStack.isSameItemSameComponents(there, mine) && there.getCount() < container.getMaxStackSize(there))) {
					return true;
				}
			}
		}
		return false;
	}

	/** Cofres, tolvas y cintas pegados a cualquiera de los bloques de la base. */
	private List<BlockPos> outputs(BlockPos station) {
		List<BlockPos> found = new ArrayList<>();
		for (BlockPos part : BlockPos.betweenClosed(station.offset(-2, 0, -2), station.offset(2, 1, 2))) {
			if (!(level().getBlockState(part).getBlock() instanceof ChargerBlock)) {
				continue;
			}
			for (Direction side : Direction.values()) {
				BlockPos next = part.relative(side);
				if (!found.contains(next) && !(level().getBlockState(next).getBlock() instanceof ChargerBlock) && isOutput(next)) {
					found.add(next.immutable());
				}
			}
		}
		return found;
	}

	/** Toca ir a volcar la mochila: está llena, o no queda nada maduro y lleva algo. */
	private BlockPos dumpTarget(boolean nothingRipe) {
		if (bag.isEmpty() || !cargoFull() && !nothingRipe) {
			return null;
		}
		BlockPos pos = destination();
		return pos != null && roomFor(pos) ? pos : null;
	}

	/** Volcando: vacía la bolsa poco a poco mientras la sacude. */
	private void tickDump(ServerLevel server) {
		int elapsed = DUMP_TICKS - busyTicks;
		if (dumpPos == null || elapsed < 12 || elapsed > 28 || elapsed % 2 != 0) {
			return;
		}
		Container container = HopperBlockEntity.getContainerAt(server, dumpPos);
		for (int i = 0; i < BAG_SLOTS; i++) {
			ItemStack stack = bag.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			ItemStack shown = stack.copy();
			if (container != null) {
				ItemStack left = HopperBlockEntity.addItem(null, container, stack, null);
				if (left.getCount() == shown.getCount()) {
					continue;
				}
				bag.setItem(i, left);
			} else if (server.getBlockEntity(dumpPos) instanceof ConveyorBlockEntity belt && belt.place(stack.copy(), 0.5f, 0f, false)) {
				bag.setItem(i, ItemStack.EMPTY);
			} else {
				continue;
			}
			server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(shown)),
					dumpPos.getX() + 0.5, dumpPos.getY() + 1.05, dumpPos.getZ() + 0.5, 6, 0.15, 0.05, 0.15, 0.04);
			playSound(SoundEvents.ITEM_PICKUP, 0.6f, 0.8f + random.nextFloat() * 0.4f);
			break;
		}
		// Sin cofre de abono propio, lo coge del mismo cofre donde vuelca.
		BlockPos chest = supplyChest();
		if (elapsed == 28 && container != null && has(Upgrade.FERTILIZE) && (chest == null || chest.equals(dumpPos))) {
			takeMeal(container);
		}
		updateLoad();
	}

	private void dropBag() {
		if (level() instanceof ServerLevel server) {
			for (int i = 0; i < BAG_SLOTS; i++) {
				if (!bag.getItem(i).isEmpty()) {
					spawnAtLocation(server, bag.removeItemNoUpdate(i));
				}
			}
			if (boneMeal > 0) {
				spawnAtLocation(server, new ItemStack(Items.BONE_MEAL, boneMeal));
				boneMeal = 0;
			}
		}
	}

	@Override
	public void vanish() {
		dropBag();
		super.vanish();
	}

	@Override
	public void die(DamageSource source) {
		dropBag();
		super.die(source);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("BoneMeal", boneMeal);
		for (int i = 0; i < BAG_SLOTS; i++) {
			if (!bag.getItem(i).isEmpty()) {
				output.store("Bag" + i, ItemStack.CODEC, bag.getItem(i));
			}
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		boneMeal = in.getIntOr("BoneMeal", 0);
		for (int i = 0; i < BAG_SLOTS; i++) {
			bag.setItem(i, in.read("Bag" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
		}
		updateLoad();
		// La batería entera del cosechador es mayor que la del limpiador.
		if (in.getIntOr("Battery", -1) < 0) {
			fillBattery();
		}
	}
}
