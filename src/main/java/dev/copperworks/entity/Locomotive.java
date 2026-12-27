package dev.copperworks.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import dev.copperworks.block.CompressorBlockEntity;
import dev.copperworks.block.ConveyorBlockEntity;
import dev.copperworks.block.CopperDetectorRailBlock;
import dev.copperworks.block.CopperSwitchRailBlock;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.TrackSignalBlock;
import dev.copperworks.block.WaterTankBlockEntity;
import dev.copperworks.train.Wagon;
import dev.copperworks.block.CopperBrakeRailBlock;
import dev.copperworks.block.TrainStationBlockEntity;
import dev.copperworks.train.StationNetwork;
import dev.copperworks.item.AirTankItem;
import dev.copperworks.item.RouteSheetItem;
import dev.copperworks.item.WagonItem;
import dev.copperworks.item.WrenchItem;
import dev.copperworks.registry.ModEntities;
import dev.copperworks.registry.ModItems;
import dev.copperworks.train.CarGeometry;
import dev.copperworks.train.CarGeometry.CarPose;
import dev.copperworks.train.RouteSheet;
import dev.copperworks.train.Track;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * La locomotora manda en todo el tren: lleva el camino por la vía, el aire, la hoja de ruta y lo que cargan los
 * vagones. Los vagones y las zonas que se tocan los crea ella, así que solo ella se guarda.
 */
public class Locomotive extends TrainCar {
	public static final int AIR_CAPACITY = 2400;
	/** Bloques por tick: la velocidad punta de una vagoneta. */
	public static final double MAX_SPEED = 0.4;
	private static final double MAX_REVERSE = 0.2;
	private static final double SLOW_SPEED = 0.2;
	private static final double ACCEL = 0.008;
	/** Frenada con la que calcula dónde parar, y la de los mandos. */
	private static final double BRAKING = 0.01;
	private static final double HARD_BRAKING = 0.02;
	/** Dónde queda la cabeza del tren respecto al raíl de la estación: la puerta de la cabina justo pasado el poste. */
	private static final double STOP_AHEAD = 4;

	private static final EntityDataAccessor<Integer> AIR = SynchedEntityData.defineId(Locomotive.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(Locomotive.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> MANUAL = SynchedEntityData.defineId(Locomotive.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<String> NEXT = SynchedEntityData.defineId(Locomotive.class, EntityDataSerializers.STRING);

	/** Las locomotoras que están funcionando en el servidor, para que las estaciones sepan quién viene. */
	private static final Set<Locomotive> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());

	private Track track;
	private double head;
	private double speed;
	private double rolled;
	private float airUsed;
	private final List<Wagon> cargo = new ArrayList<>();
	/** Qué poner en cada aguja para llegar a la estación que busca. */
	private Map<Track.Turn, Direction> turns = Map.of();
	/** Conduciendo a mano: hacia dónde quiere ir en la próxima aguja (-1 izquierda, 1 derecha). */
	private int turn;
	/** Los raíles de los tramos que ha reservado al pasar un semáforo. */
	private final Set<BlockPos> claim = new HashSet<>();
	private int direction;
	private boolean waiting;
	/** El semáforo que tiene delante: no lo pone en rojo para él mismo. */
	private BlockPos facingSignal;
	/** Haciendo una maniobra: va a un punto en el que dar la vuelta, no a la estación. */
	private boolean shunting;
	/** Por qué no avanza, para contarlo en las gafas. */
	private boolean lost;
	private boolean atEnd;
	private ItemStack sheet = ItemStack.EMPTY;
	private int stop;
	/** La estación a la que va y lo que falta (con signo). */
	private BlockPos target;
	private double remaining;
	/** Ticks parado en la estación, o -1 si no está en ninguna. */
	private int dwell = -1;
	private int quiet;
	private int searchWait;
	private boolean manual;
	private TrainCar tender;
	private final Map<Integer, TrainCar> wagonCars = new HashMap<>();
	private final Map<Integer, TrainPart> parts = new HashMap<>();

	public Locomotive(EntityType<? extends Locomotive> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(AIR, 0);
		builder.define(SPEED, 0f);
		builder.define(MANUAL, false);
		builder.define(NEXT, "");
	}

	public static Locomotive of(TrainCar car) {
		return car instanceof Locomotive loco ? loco : car.engine;
	}

	public int air() {
		return entityData.get(AIR);
	}

	public float speed() {
		return entityData.get(SPEED);
	}

	public boolean manual() {
		return entityData.get(MANUAL);
	}

	public String next() {
		return entityData.get(NEXT);
	}

	public int stopIndex() {
		return stop;
	}

	private void setAir(int value) {
		entityData.set(AIR, Math.clamp(value, 0, AIR_CAPACITY));
	}

	private double trainLength() {
		return CarGeometry.trainLength(cargo.size());
	}

	/** Pone el tren nuevo en su camino. */
	public void start(Track path, double at, int air) {
		track = path;
		head = at;
		setAir(air);
		CarPose pose = poseAt(-1);
		setPos(pose.x(), pose.y(), pose.z());
		setSlot(CarGeometry.LOCO, null);
		place(pose, 0);
	}

	public boolean occupies(BlockPos pos) {
		return track != null && track.anyBetween(head - trainLength(), head, pos::equals);
	}

	public SimpleContainer wagonCargo(int index) {
		return cargo.get(index).items();
	}

	public List<Wagon> wagons() {
		return cargo;
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel server) {
			drive(server);
		}
	}

	private ServerPlayer driver() {
		TrainPart seat = parts.get(key(-1, TrainPart.Role.SEAT, 0));
		return seat != null && seat.getFirstPassenger() instanceof ServerPlayer player ? player : null;
	}

	/** Quien se sienta toma los mandos; con la R los suelta sin levantarse. */
	public void toggleManual(ServerPlayer player) {
		if (driver() == player) {
			manual = !manual;
			target = null;
		}
	}

	private void drive(ServerLevel server) {
		if (track == null) {
			discard();
			return;
		}
		ACTIVE.add(this);
		ServerPlayer driver = driver();
		if (driver == null) {
			manual = false;
		}
		track.setChooser(this::choose);
		double before = speed;
		if (manual) {
			steer(server, driver.getLastClientInput());
		} else {
			follow(server);
		}
		brake(server);
		if (air() <= 0) {
			reserveAir();
		}
		if (air() <= 0) {
			speed = approach(speed, 0, HARD_BRAKING);
		}
		traffic(server);
		boolean blocked = false;
		double wanted = speed;
		double step = speed;
		if (step > 0 && !track.extendHead(server, head + step)) {
			step = Math.max(0, track.end() - head);
			blocked = true;
		} else if (step < 0 && !track.extendTail(server, head - trainLength() + step)) {
			step = Math.min(0, track.start() - (head - trainLength()));
			blocked = true;
		}
		if (blocked) {
			speed = 0;
		}
		if (blocked || step != 0) {
			atEnd = blocked;
		}
		head += step;
		rolled += step;
		track.trim(head - trainLength(), head);
		spend(Math.abs(step));
		if (target != null && !manual && dwell < 0) {
			remaining -= step;
			arriveIfThere(server, blocked, wanted);
		}
		if (step != 0 && before == 0) {
			server.playSound(null, blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.NEUTRAL, 0.6f, 0.6f);
		}
		if (Math.abs(step) > 0.05 && tickCount % Math.max(4, (int) (2.4 / Math.abs(step))) == 0) {
			server.playSound(null, blockPosition(), SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, 0.25f, 0.7f);
		}
		entityData.set(SPEED, (float) step);
		entityData.set(MANUAL, manual);
		List<RouteSheet.Stop> stops = RouteSheet.stops(sheet);
		entityData.set(NEXT, stops.isEmpty() ? "" : stops.get(stop % stops.size()).station());
		press(server);
		layout(server);
		keepLoaded(server, stops.isEmpty());
		care(server);
	}

	private static double approach(double value, double goal, double rate) {
		return value < goal ? Math.min(goal, value + rate) : Math.max(goal, value - rate);
	}

	private void steer(ServerLevel server, Input input) {
		if (input.forward()) {
			speed = speed < 0 ? Math.min(0, speed + HARD_BRAKING) : Math.min(MAX_SPEED, speed + ACCEL);
		} else if (input.backward()) {
			speed = speed > 0 ? Math.max(0, speed - HARD_BRAKING) : Math.max(-MAX_REVERSE, speed - ACCEL);
		} else {
			speed = approach(speed, 0, 0.002);
		}
		if (input.left() != input.right() && turn != (input.left() ? -1 : 1)) {
			turn = input.left() ? -1 : 1;
			ServerPlayer driver = driver();
			if (driver != null) {
				driver.sendOverlayMessage(Component.translatable(turn < 0 ? "message.copperworks.train.turn_left" : "message.copperworks.train.turn_right"));
			}
		}
		// Si se lo lleva de una estación, deja lo que estaba haciendo en ella.
		if (speed != 0 && dwell >= 0) {
			occupy(server, false);
			dwell = -1;
			target = null;
		}
	}

	private void follow(ServerLevel server) {
		List<RouteSheet.Stop> stops = RouteSheet.stops(sheet);
		if (stops.isEmpty()) {
			if (dwell >= 0) {
				occupy(server, false);
				dwell = -1;
			}
			target = null;
			speed = approach(speed, 0, HARD_BRAKING);
			return;
		}
		stop = Math.floorMod(stop, stops.size());
		RouteSheet.Stop next = stops.get(stop);
		if (dwell >= 0) {
			speed = 0;
			waitAtStation(server, next, stops.size());
		} else if (target == null) {
			speed = approach(speed, 0, HARD_BRAKING);
			if (--searchWait <= 0) {
				search(server, next.station());
			}
		} else {
			boolean passing = next.what() == RouteSheet.Action.PASS && !shunting;
			double allowed = passing ? MAX_SPEED : Math.max(0.02, Math.sqrt(2 * BRAKING * Math.abs(remaining)));
			double want = Math.signum(remaining) * Math.min(MAX_SPEED, allowed);
			boolean slowing = speed * want < 0 || Math.abs(want) < Math.abs(speed);
			speed = approach(speed, want, slowing ? HARD_BRAKING : ACCEL);
			if (!passing && speed * remaining > 0 && Math.abs(speed) > Math.abs(remaining)) {
				speed = remaining;
			}
		}
	}

	private void search(ServerLevel server, String station) {
		BlockPos[] found = new BlockPos[1];
		Set<BlockPos> others = new HashSet<>();
		claim.clear();
		turns = Map.of();
		Track.Route route = track.find(server, segment -> {
			BlockPos pos = stationBeside(server, segment, station, others);
			if (pos != null) {
				found[0] = pos;
			}
			return pos != null;
		});
		shunting = false;
		lost = false;
		if (route == null) {
			// No se llega de un tirón: quizá pasando una aguja y volviendo por otra rama.
			Track.Shunt shunt = track.shunt(server, segment -> {
				BlockPos pos = stationBeside(server, segment, station, others);
				if (pos != null) {
					found[0] = pos;
				}
				return pos != null;
			}, head, trainLength());
			if (shunt != null) {
				shunting = true;
				target = found[0];
				remaining = shunt.head() - head;
				searchWait = 40;
				return;
			}
			searchWait = 100;
			lost = true;
			ServerPlayer driver = driver();
			if (driver != null) {
				driver.sendOverlayMessage(Component.translatable("message.copperworks.train.no_station", station));
			}
			return;
		}
		turns = route.turns();
		target = found[0];
		remaining = route.at() + STOP_AHEAD - head;
		searchWait = 40;
	}

	private Direction choose(BlockPos pos, Direction from, List<Direction> options) {
		if (!manual) {
			return turns.get(new Track.Turn(pos, from));
		}
		Direction heading = from.getOpposite();
		Direction wanted = turn < 0 ? heading.getCounterClockWise() : turn > 0 ? heading.getClockWise() : null;
		return wanted != null && options.contains(wanted) ? wanted : null;
	}

	/** El semáforo que mira a ese raíl, o null. */
	private static BlockPos signalBeside(Level level, Track.Segment segment) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (!segment.curve() && side.getAxis() == segment.in().getAxis()) {
				continue;
			}
			for (int away = 1; away <= 3; away++) {
				for (int up = 0; up <= 1; up++) {
					BlockPos pos = segment.pos().relative(side, away).above(up);
					BlockState state = level.getBlockState(pos);
					if (state.getBlock() instanceof TrackSignalBlock && TrackSignalBlock.watches(state, side.getOpposite())) {
						return pos;
					}
				}
			}
		}
		return null;
	}

	/** Los raíles que tiene debajo. */
	private Set<BlockPos> occupied() {
		return track == null ? Set.of() : new HashSet<>(track.between(head - trainLength(), head));
	}

	/** Lo que ocupan o tienen reservado los demás trenes. */
	private static Set<BlockPos> claimed(ServerLevel level, Locomotive self) {
		return claimed(level, self, null);
	}

	private static Set<BlockPos> claimed(ServerLevel level, Locomotive self, BlockPos signal) {
		Set<BlockPos> found = new HashSet<>();
		for (Locomotive loco : ACTIVE) {
			if (loco != self && loco.level() == level && !loco.isRemoved() && (signal == null || !signal.equals(loco.facingSignal))) {
				found.addAll(loco.occupied());
				found.addAll(loco.claim);
			}
		}
		return found;
	}

	/** Velocidad desde la que todavía se frena en esa distancia. */
	private static double stoppable(double distance) {
		return distance <= 0.01 ? 0 : Math.sqrt(2 * BRAKING * distance);
	}

	/**
	 * Mira lo que viene: para antes de chocar con otro tren, espera en los semáforos a que el tramo quede libre (conduciendo
	 * solo) y va dejando las agujas puestas.
	 */
	private void traffic(ServerLevel server) {
		Set<BlockPos> own = occupied();
		claim.removeAll(own);
		int going = speed > 0 ? 1 : speed < 0 ? -1 : 0;
		if (going != 0 && direction != 0 && going != direction) {
			claim.clear();
		}
		if (manual) {
			claim.clear();
		}
		if (going == 0) {
			return;
		}
		direction = going;
		boolean forward = going > 0;
		double front = forward ? head : head - trainLength();
		double reach = speed * speed / (2 * BRAKING) + 6;
		Set<BlockPos> others = claimed(server, this);
		boolean held = false;
		double allowed = Double.MAX_VALUE;
		BlockPos facing = null;
		for (Track.Ahead next : track.ahead(server, front, forward, Math.max(reach, 16))) {
			BlockPos pos = next.segment().pos();
			if (others.contains(pos) && !own.contains(pos)) {
				allowed = stoppable(next.distance() - 1.5);
				held = true;
				break;
			}
			BlockPos signal = next.distance() > 0 ? signalBeside(server, next.segment()) : null;
			if (signal != null && facing == null) {
				facing = signal;
			}
			if (!manual && signal != null && !claim.contains(pos) && !reserve(server, front, forward, next, others)) {
				allowed = stoppable(next.distance() - 0.3);
				held = true;
				break;
			}
			if (next.distance() > 0 && server.getBlockState(pos).getBlock() instanceof CopperSwitchRailBlock) {
				Track.Segment way = next.segment();
				CopperSwitchRailBlock.set(server, pos, way.in(), way.out());
			}
		}
		facingSignal = facing;
		if (Math.abs(speed) > allowed) {
			speed = going * allowed;
		}
		ServerPlayer driver = driver();
		if (held && driver != null && (!waiting || tickCount % 40 == 0) && Math.abs(speed) < 0.1) {
			driver.sendOverlayMessage(Component.translatable("message.copperworks.train.waiting"));
		}
		waiting = held;
	}

	/** Reserva el tramo que empieza en ese semáforo y llega hasta el siguiente. False si otro tren está en él. */
	private boolean reserve(ServerLevel server, double front, boolean forward, Track.Ahead signal, Set<BlockPos> others) {
		List<BlockPos> block = new ArrayList<>();
		boolean inside = false;
		for (Track.Ahead next : track.ahead(server, front, forward, signal.distance() + 128)) {
			if (next.segment().equals(signal.segment())) {
				inside = true;
			} else if (inside && signalBeside(server, next.segment()) != null) {
				break;
			}
			if (inside) {
				if (others.contains(next.segment().pos())) {
					return false;
				}
				block.add(next.segment().pos());
			}
		}
		claim.addAll(block);
		return true;
	}

	/** Para los semáforos: ¿hay un tren en el tramo de alguno de los dos lados de su raíl? */
	public static boolean busy(ServerLevel level, BlockPos signal, Direction toTrack) {
		Set<BlockPos> taken = claimed(level, null, signal);
		if (taken.isEmpty()) {
			return false;
		}
		for (int away = 1; away <= 3; away++) {
			for (int down = 0; down <= 1; down++) {
				BlockPos rail = signal.relative(toTrack, away).below(down);
				BlockState state = level.getBlockState(rail);
				if (!(state.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock base)) {
					continue;
				}
				for (Direction side : Track.exits(state.getValue(base.getShapeProperty()))) {
					Track.Segment start = Track.enter(level, rail, side, Track.up(state.getValue(base.getShapeProperty())) == side);
					if (start != null && along(level, start, taken)) {
						return true;
					}
				}
				return false;
			}
		}
		return false;
	}

	private static boolean along(ServerLevel level, Track.Segment at, Set<BlockPos> taken) {
		for (int i = 0; i < 128 && at != null; i++) {
			if (taken.contains(at.pos())) {
				return true;
			}
			if (i > 0 && signalBeside(level, at) != null) {
				return false;
			}
			at = Track.next(level, at, true, null);
		}
		return false;
	}

	/** Enciende las vías detectoras que tiene debajo. */
	private void press(ServerLevel server) {
		for (BlockPos pos : track.between(head - trainLength(), head)) {
			BlockState state = server.getBlockState(pos);
			if (state.getBlock() instanceof CopperDetectorRailBlock detector) {
				detector.press(server, pos, state);
			}
		}
	}

	/** Sin aire, tira del que lleve en las cisternas. */
	private void reserveAir() {
		for (Wagon wagon : cargo) {
			if (wagon.air > 0) {
				int give = Math.min(600, wagon.air);
				wagon.air -= give;
				setAir(air() + give);
				return;
			}
		}
	}

	/** La estación con ese nombre junto a ese raíl: su suelo queda a dos o tres bloques del centro de la vía. */
	private static BlockPos stationBeside(ServerLevel level, Track.Segment segment, String name, Set<BlockPos> others) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if (!segment.curve() && side.getAxis() == segment.in().getAxis()) {
				continue;
			}
			for (int away = 2; away <= 3; away++) {
				for (int up = 0; up <= 1; up++) {
					BlockPos pos = segment.pos().relative(side, away).above(up);
					if (others.contains(pos) || !StationNetwork.piece(level, pos)) {
						continue;
					}
					BlockPos core = StationNetwork.core(level, pos);
					if (core != null && level.getBlockEntity(core) instanceof TrainStationBlockEntity station && station.name().equals(name)) {
						return core;
					}
					// No es la que se busca: no hace falta volver a recorrerla.
					others.addAll(StationNetwork.pieces(level, pos));
				}
			}
		}
		return null;
	}

	private void arriveIfThere(ServerLevel server, boolean blocked, double wanted) {
		List<RouteSheet.Stop> stops = RouteSheet.stops(sheet);
		if (stops.isEmpty()) {
			return;
		}
		boolean passes = !shunting && stops.get(stop % stops.size()).what() == RouteSheet.Action.PASS;
		boolean there = passes ? Math.abs(remaining) < 0.5 : Math.abs(remaining) < 0.01;
		// Al final de la vía no siempre se llega al sitio exacto: basta con tener la estación al lado del tren.
		if (!there && blocked && Math.abs(remaining) <= trainLength() + 2) {
			there = true;
		}
		if (there && shunting) {
			// Ya está donde dar la vuelta: se olvida el camino de más allá y vuelve a buscar.
			track.cut(head - trainLength(), head);
			shunting = false;
			speed = 0;
			target = null;
			searchWait = 0;
		} else if (there) {
			if (passes) {
				stop = (stop + 1) % stops.size();
				target = null;
				searchWait = 0;
			} else {
				speed = 0;
				dwell = 0;
				quiet = 0;
				occupy(server, true);
				server.playSound(null, target, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1f, 1f);
			}
		} else if (blocked && wanted * remaining > 0) {
			target = null;
			searchWait = 100;
		}
	}

	private void occupy(ServerLevel server, boolean value) {
		if (target != null) {
			StationNetwork.occupy(server, target, value);
		}
	}

	private void waitAtStation(ServerLevel server, RouteSheet.Stop current, int stops) {
		dwell++;
		boolean gone = target == null || !(server.getBlockEntity(target) instanceof TrainStationBlockEntity);
		if (!gone) {
			boolean busy = refuel(server);
			if (dwell % 5 == 0) {
				busy |= current.what() == RouteSheet.Action.LOAD ? load(server, current) : unload(server, current);
				busy |= pump(server, current.what() == RouteSheet.Action.LOAD);
				quiet = busy ? 0 : quiet + 5;
			}
		}
		if (gone || ready(server, current)) {
			occupy(server, false);
			server.playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.NEUTRAL, 1.5f, 0.6f);
			dwell = -1;
			stop = (stop + 1) % stops;
			target = null;
			searchWait = 0;
		}
	}

	/** ¿Se cumple ya lo que pide la parada para salir? Siempre espera al menos unos segundos. */
	private boolean ready(ServerLevel server, RouteSheet.Stop current) {
		if (dwell < 60) {
			return false;
		}
		return switch (current.leaves()) {
			case DONE -> quiet >= 40;
			case FULL -> quiet >= 40 && full();
			case EMPTY -> empty(current);
			case TIME -> dwell >= current.seconds() * 20;
			case REDSTONE -> StationNetwork.pieces(server, target).stream().anyMatch(server::hasNeighborSignal);
		};
	}

	/** Sin huecos libres en ningún vagón de carga ni sitio en ninguna cisterna (y sin ellos, nada que esperar). */
	private boolean full() {
		return cargo.stream().allMatch(wagon -> wagon.items().getItems().stream().noneMatch(ItemStack::isEmpty)
				&& (wagon.kind() != Wagon.Kind.TANK || wagon.tankFull()));
	}

	/** Ya no queda en los vagones nada de lo que esta parada descarga. */
	private boolean empty(RouteSheet.Stop current) {
		return cargo.stream().allMatch(wagon -> wagon.tankEmpty()
				&& wagon.items().getItems().stream().allMatch(stack -> stack.isEmpty() || !current.wants(stack)));
	}

	/** Las cisternas cogen agua de los depósitos o aire del compresor de la estación, o lo dejan allí. */
	private boolean pump(ServerLevel server, boolean load) {
		boolean moved = false;
		for (Wagon wagon : cargo) {
			if (wagon.kind() != Wagon.Kind.TANK) {
				continue;
			}
			for (BlockPos pos : StationNetwork.around(server, target).keySet()) {
				BlockEntity entity = server.getBlockEntity(pos);
				if (entity instanceof WaterTankBlockEntity && wagon.air == 0) {
					if (load && wagon.water < Wagon.WATER_CAPACITY && WaterTankBlockEntity.extract(server, pos)) {
						wagon.water++;
						moved = true;
						break;
					}
					if (!load && wagon.water > 0 && WaterTankBlockEntity.insert(server, pos)) {
						wagon.water--;
						moved = true;
						break;
					}
				} else if (entity instanceof CompressorBlockEntity compressor && wagon.water == 0 && !compressor.tank().isEmpty()) {
					ItemStack tank = compressor.tank();
					int give = load ? Math.min(40, Math.min(AirTankItem.air(tank), Wagon.AIR_CAPACITY - wagon.air))
							: Math.min(40, Math.min(wagon.air, AirTankItem.CAPACITY - AirTankItem.air(tank)));
					if (give > 0) {
						AirTankItem.setAir(tank, AirTankItem.air(tank) + (load ? -give : give));
						compressor.setTank(tank);
						wagon.air += load ? give : -give;
						moved = true;
						break;
					}
				}
			}
		}
		return moved;
	}

	/** Rellena el depósito desde el tanque de un compresor pegado a la estación. */
	private boolean refuel(ServerLevel server) {
		for (BlockPos pos : StationNetwork.around(server, target).keySet()) {
			if (air() < AIR_CAPACITY && server.getBlockEntity(pos) instanceof CompressorBlockEntity compressor) {
				ItemStack tank = compressor.tank();
				int give = tank.isEmpty() ? 0 : Math.min(8, Math.min(AirTankItem.air(tank), AIR_CAPACITY - air()));
				if (give > 0) {
					AirTankItem.setAir(tank, AirTankItem.air(tank) - give);
					compressor.setTank(tank);
					setAir(air() + give);
					return true;
				}
			}
		}
		return false;
	}

	/** Mete en los vagones lo que quepa de ese montón y devuelve lo que sobra. */
	private ItemStack stow(ItemStack stack) {
		for (Wagon wagon : cargo) {
			stack = HopperBlockEntity.addItem(null, wagon.items(), stack, null);
			if (stack.isEmpty()) {
				break;
			}
		}
		return stack;
	}

	/** Un montoncito de los cofres, tolvas o cintas de la estación a los vagones. */
	private boolean load(ServerLevel server, RouteSheet.Stop current) {
		if (cargo.isEmpty()) {
			return false;
		}
		for (var touching : StationNetwork.around(server, target).entrySet()) {
			BlockPos pos = touching.getKey();
			Direction side = touching.getValue();
			BlockEntity entity = server.getBlockEntity(pos);
			if (entity instanceof CompressorBlockEntity) {
				continue;
			}
			if (entity instanceof ConveyorBlockEntity belt) {
				ConveyorBlockEntity.Held held = belt.first();
				if (held != null && current.wants(held.stack)) {
					int count = Math.min(16, held.stack.getCount());
					int moved = count - stow(held.stack.copyWithCount(count)).getCount();
					if (moved > 0) {
						belt.take(held, moved);
						return true;
					}
				}
				continue;
			}
			Container from = HopperBlockEntity.getContainerAt(server, pos);
			if (from == null) {
				continue;
			}
			for (int slot = 0; slot < from.getContainerSize(); slot++) {
				ItemStack stack = from.getItem(slot);
				if (stack.isEmpty() || !current.wants(stack) || from instanceof WorldlyContainer sided && !sided.canTakeItemThroughFace(slot, stack, side.getOpposite())) {
					continue;
				}
				int count = Math.min(16, stack.getCount());
				int moved = count - stow(stack.copyWithCount(count)).getCount();
				if (moved > 0) {
					from.removeItem(slot, moved);
					from.setChanged();
					return true;
				}
			}
		}
		return false;
	}

	/** Un montoncito de los vagones a los cofres, tolvas o cintas de la estación. */
	private boolean unload(ServerLevel server, RouteSheet.Stop current) {
		var around = StationNetwork.around(server, target);
		for (Wagon car : cargo) {
			SimpleContainer wagon = car.items();
			for (int slot = 0; slot < wagon.getContainerSize(); slot++) {
				ItemStack stack = wagon.getItem(slot);
				if (stack.isEmpty() || !current.wants(stack)) {
					continue;
				}
				for (var touching : around.entrySet()) {
					BlockPos pos = touching.getKey();
					Direction side = touching.getValue();
					BlockEntity entity = server.getBlockEntity(pos);
					if (entity instanceof CompressorBlockEntity) {
						continue;
					}
					if (entity instanceof ConveyorBlockEntity belt) {
						int count = Math.min(4, stack.getCount());
						if (belt.place(stack.copyWithCount(count), 0.5f, 0f, false)) {
							stack.shrink(count);
							return true;
						}
						continue;
					}
					Container to = HopperBlockEntity.getContainerAt(server, pos);
					if (to == null) {
						continue;
					}
					int count = Math.min(16, stack.getCount());
					int moved = count - HopperBlockEntity.addItem(null, to, stack.copyWithCount(count), side.getOpposite()).getCount();
					if (moved > 0) {
						stack.shrink(moved);
						return true;
					}
				}
			}
		}
		return false;
	}

	/** La vía de freno: con redstone para el tren mientras tenga alguna debajo; sin ella, lo hace ir despacio. */
	private void brake(ServerLevel server) {
		if (speed == 0) {
			return;
		}
		// La vía oxidada frena un poco.
		BlockState under = server.getBlockState(track.segmentAt(speed > 0 ? head : head - trainLength()).pos());
		if (under.hasProperty(Oxidation.STAGE)) {
			double top = MAX_SPEED * (1 - Oxidation.loss(under));
			if (Math.abs(speed) > top) {
				speed = approach(speed, Math.signum(speed) * top, HARD_BRAKING);
			}
		}
		double tail = head - trainLength();
		boolean stopping = track.anyBetween(tail, head, pos -> {
			BlockState state = server.getBlockState(pos);
			return state.getBlock() instanceof CopperBrakeRailBlock && state.getValue(CopperBrakeRailBlock.POWERED);
		});
		if (stopping) {
			speed = approach(speed, 0, HARD_BRAKING + 0.01);
		} else if (Math.abs(speed) > SLOW_SPEED
				&& server.getBlockState(track.segmentAt(speed > 0 ? head : tail).pos()).getBlock() instanceof CopperBrakeRailBlock) {
			speed = approach(speed, Math.signum(speed) * SLOW_SPEED, HARD_BRAKING);
		}
	}

	private void spend(double distance) {
		airUsed += (float) (distance * (1 + 0.25 * cargo.size()));
		if (airUsed >= 1) {
			int whole = (int) airUsed;
			airUsed -= whole;
			setAir(air() - whole);
		}
	}

	private CarPose poseAt(int index) {
		double center = head - CarGeometry.centerBehindHead(index);
		double half = CarGeometry.bogie(index);
		Vec3 front = track.point(center + half);
		Vec3 back = track.point(center - half);
		double dx = front.x - back.x;
		double dz = front.z - back.z;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float slope = (float) ((front.y - back.y) / Math.max(1.0e-3, Math.hypot(dx, dz)));
		return new CarPose((front.x + back.x) / 2, (front.y + back.y) / 2, (front.z + back.z) / 2, yaw, slope);
	}

	private static int key(int index, TrainPart.Role role, int slot) {
		return (index + 2) * 32 + role.ordinal() * 8 + slot;
	}

	/** El coche de ese índice, o null si aún no está. */
	private TrainCar car(int index) {
		return index == CarGeometry.LOCO ? this : index == CarGeometry.TENDER ? tender : wagonCars.get(index);
	}

	/** El coche que va justo delante de ese. */
	private TrainCar ahead(int index) {
		return index == CarGeometry.LOCO ? null : car(index == CarGeometry.TENDER ? CarGeometry.LOCO : index == 0 ? CarGeometry.TENDER : index - 1);
	}

	private TrainCar spawnCar(ServerLevel server, int index, CarPose pose) {
		TrainCar car = ModEntities.TRAIN_WAGON.create(server, EntitySpawnReason.TRIGGERED);
		car.engine = this;
		car.setSlot(index, ahead(index));
		car.place(pose, (float) rolled);
		server.addFreshEntity(car);
		return car;
	}

	/** Lleva cada coche y cada pieza a su sitio, creando lo que falte. */
	private void layout(ServerLevel server) {
		for (int n = 0; n < cargo.size() + 2; n++) {
			int index = n == 0 ? CarGeometry.LOCO : n == 1 ? CarGeometry.TENDER : n - 2;
			CarPose pose = poseAt(index);
			TrainCar car = car(index);
			if (car == null || car.isRemoved()) {
				car = spawnCar(server, index, pose);
				if (index == CarGeometry.TENDER) {
					tender = car;
				} else {
					wagonCars.put(index, car);
				}
			}
			car.setSlot(index, ahead(index));
			car.setKind(index >= 0 ? cargo.get(index).kind() : Wagon.Kind.CARGO);
			car.place(pose, (float) rolled);
			// Los asientos van en la cabina y en los vagones de pasajeros.
			for (int slot = 0; slot < seats(index); slot++) {
				part(server, car, TrainPart.Role.SEAT, slot);
			}
			// El casco cubre el coche de punta a punta.
			for (int slot = 0; slot < (index == CarGeometry.TENDER ? 1 : 3); slot++) {
				part(server, car, TrainPart.Role.HULL, slot);
			}
		}
	}

	private boolean passenger(int index) {
		return cargo.get(index).kind() == Wagon.Kind.PASSENGER;
	}

	private int seats(int index) {
		return index == CarGeometry.LOCO ? 2 : index >= 0 && passenger(index) ? 6 : 0;
	}

	private void part(ServerLevel server, TrainCar car, TrainPart.Role role, int slot) {
		int key = key(car.index(), role, slot);
		TrainPart part = parts.get(key);
		if (part == null || part.isRemoved()) {
			part = ModEntities.TRAIN_PART.create(server, EntitySpawnReason.TRIGGERED);
			part.attach(car, role, slot);
			server.addFreshEntity(part);
			parts.put(key, part);
		} else {
			part.follow(car);
		}
	}

	/** En ruta, el tren mantiene cargado el mundo a su paso. */
	private void keepLoaded(ServerLevel server, boolean noRoute) {
		if (tickCount % 10 != 1 || speed == 0 && (noRoute || manual || air() <= 0)) {
			return;
		}
		server.getChunkSource().addTicketWithRadius(ModEntities.TRAIN_TICKET, chunkPosition(), 3);
		BlockPos tail = BlockPos.containing(track.point(head - trainLength()));
		server.getChunkSource().addTicketWithRadius(ModEntities.TRAIN_TICKET, net.minecraft.world.level.ChunkPos.containing(tail), 2);
	}

	/** Quien va en el tren no acumula caída ni cuenta como si volara. */
	private void care(ServerLevel server) {
		for (ServerPlayer player : server.players()) {
			if (player.distanceToSqr(this) > 40 * 40) {
				continue;
			}
			for (int index = CarGeometry.TENDER; index < cargo.size(); index++) {
				TrainCar car = car(index);
				if (car == null || car.pose() == null) {
					continue;
				}
				Vec3 local = car.pose().toLocal(player.position());
				// Con margen: el cliente va un poco por detrás del servidor.
				if (Math.abs(local.x) < 2.5 && Math.abs(local.z) < car.length() / 2 + 2.5 && local.y > -0.5 && local.y < 4) {
					player.resetFallDistance();
					player.connection.resetFlyingTicks();
					break;
				}
			}
		}
	}

	/** Un jugador ha usado una zona del tren. */
	void use(ServerPlayer player, InteractionHand hand, TrainCar car, TrainPart part, Vec3 at) {
		ItemStack held = player.getItemInHand(hand);
		ServerLevel server = player.level();
		if (held.getItem() instanceof WrenchItem && player.isShiftKeyDown()) {
			if (car.index() < 0) {
				dismantle(server, player);
			} else if (car.index() == cargo.size() - 1) {
				removeLastWagon(server, player);
			} else {
				say(player, "message.copperworks.train.last_first");
			}
		} else if (held.getItem() instanceof WagonItem) {
			addWagon(server, player, held);
		} else if (car.index() >= 0 && cargo.get(car.index()).kind() == Wagon.Kind.TANK
				&& (held.is(Items.WATER_BUCKET) || held.is(Items.BUCKET) || held.getItem() instanceof AirTankItem)) {
			cistern(server, player, hand, cargo.get(car.index()));
		} else if (held.getItem() instanceof RouteSheetItem) {
			ItemStack old = sheet;
			sheet = held.split(1);
			if (!old.isEmpty()) {
				give(player, old);
			}
			stop = 0;
			target = null;
			searchWait = 0;
			say(player, "message.copperworks.train.sheet_in", RouteSheet.stops(sheet).size());
		} else if (held.getItem() instanceof AirTankItem) {
			int give = Math.min(AirTankItem.air(held), AIR_CAPACITY - air());
			AirTankItem.setAir(held, AirTankItem.air(held) - give);
			setAir(air() + give);
			say(player, "message.copperworks.train.air", air() * 100 / AIR_CAPACITY);
			server.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.6f);
		} else if (held.isEmpty() && !player.isShiftKeyDown() && seatAt(car, at) >= 0) {
			sit(player, car, at);
		} else if (held.isEmpty() && !player.isShiftKeyDown() && car.index() >= 0 && passenger(car.index())) {
			ride(player, car, at);
		} else if (car.index() >= 0 && cargo.get(car.index()).kind() == Wagon.Kind.TANK) {
			say(player, cargo.get(car.index()));
		} else if (car.index() >= 0 && !passenger(car.index())) {
			SimpleContainer wagon = cargo.get(car.index()).items();
			player.openMenu(new SimpleMenuProvider((id, inventory, who) -> ChestMenu.threeRows(id, inventory, wagon),
					Component.translatable("container.copperworks.cargo_wagon", car.index() + 1)));
		} else if (player.isShiftKeyDown() && held.isEmpty() && !sheet.isEmpty()) {
			give(player, sheet);
			sheet = ItemStack.EMPTY;
			say(player, "message.copperworks.train.sheet_out");
		} else {
			say(player, "message.copperworks.train.status", air() * 100 / AIR_CAPACITY,
					next().isEmpty() ? Component.translatable("message.copperworks.train.no_sheet") : Component.literal(next()));
		}
	}

	/** Con un cubo o un tanque de aire: mete o saca de la cisterna (agachado, saca el aire al tanque). */
	private void cistern(ServerLevel server, ServerPlayer player, InteractionHand hand, Wagon wagon) {
		ItemStack held = player.getItemInHand(hand);
		if (held.is(Items.WATER_BUCKET) && wagon.air == 0 && wagon.water < Wagon.WATER_CAPACITY) {
			wagon.water++;
			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BUCKET)));
			server.playSound(null, player.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1f, 1f);
		} else if (held.is(Items.BUCKET) && wagon.water > 0) {
			wagon.water--;
			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.WATER_BUCKET)));
			server.playSound(null, player.blockPosition(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1f, 1f);
		} else if (held.getItem() instanceof AirTankItem && wagon.water == 0) {
			boolean take = player.isShiftKeyDown();
			int give = take ? Math.min(wagon.air, AirTankItem.CAPACITY - AirTankItem.air(held))
					: Math.min(AirTankItem.air(held), Wagon.AIR_CAPACITY - wagon.air);
			AirTankItem.setAir(held, AirTankItem.air(held) + (take ? give : -give));
			wagon.air += take ? -give : give;
			server.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.6f);
		}
		say(player, wagon);
	}

	private static void say(ServerPlayer player, Wagon wagon) {
		if (wagon.air > 0) {
			say(player, "message.copperworks.train.tank_air", wagon.air * 100 / Wagon.AIR_CAPACITY);
		} else {
			say(player, "message.copperworks.train.tank_water", wagon.water, Wagon.WATER_CAPACITY);
		}
	}

	/** El vagón de carga parado sobre ese bloque, para que el brazo mecánico coja y deje en él. */
	public static Container wagonAt(ServerLevel level, BlockPos pos) {
		for (Locomotive loco : ACTIVE) {
			if (loco.level() != level || loco.isRemoved() || loco.speed() != 0) {
				continue;
			}
			for (int index = 0; index < loco.cargo.size(); index++) {
				TrainCar car = loco.car(index);
				Wagon wagon = loco.cargo.get(index);
				if (wagon.kind() != Wagon.Kind.CARGO || car == null || car.pose() == null) {
					continue;
				}
				Vec3 local = car.pose().toLocal(Vec3.atCenterOf(pos));
				if (Math.abs(local.x) <= 1.5 && Math.abs(local.z) <= car.length() / 2 && local.y > -1 && local.y < 3) {
					return wagon.items();
				}
			}
		}
		return null;
	}

	/** Qué está haciendo, o por qué está parado. */
	private Component state() {
		String key;
		if (air() <= 0) {
			key = "no_air";
		} else if (manual) {
			key = "manual";
		} else if (RouteSheet.stops(sheet).isEmpty()) {
			key = "no_sheet";
		} else if (dwell >= 0) {
			key = "station";
		} else if (waiting) {
			key = "waiting";
		} else if (lost) {
			return Component.translatable("goggles.copperworks.state.lost", next());
		} else if (atEnd) {
			key = "end";
		} else {
			key = shunting ? "shunting" : "running";
		}
		return Component.translatable("goggles.copperworks.state." + key);
	}

	/** El tren al que pertenece esa pieza, contado para las gafas. */
	public void describe(java.util.function.BiConsumer<Component, Component> row) {
		row.accept(info("train_state"), state());
		row.accept(info("air"), Component.literal(air() * 100 / AIR_CAPACITY + " %"));
		row.accept(info("next"), next().isEmpty() ? Component.translatable("message.copperworks.train.no_sheet") : Component.literal(next()));
		row.accept(info("mode"), Component.translatable(manual ? "gui.copperworks.train.manual" : "gui.copperworks.train.auto"));
		for (int i = 0; i < cargo.size(); i++) {
			Wagon wagon = cargo.get(i);
			Component label = Component.translatable("goggles.copperworks.info.wagon", i + 1);
			row.accept(label, switch (wagon.kind()) {
				case PASSENGER -> Component.translatable("item.copperworks.passenger_wagon");
				case TANK -> wagon.air > 0 ? Component.translatable("goggles.copperworks.info.wagon_air", wagon.air * 100 / Wagon.AIR_CAPACITY)
						: Component.translatable("goggles.copperworks.info.wagon_water", wagon.water, Wagon.WATER_CAPACITY);
				case CARGO -> Component.translatable("goggles.copperworks.info.wagon_items",
						wagon.items().getItems().stream().mapToInt(ItemStack::getCount).sum(),
						(int) wagon.items().getItems().stream().filter(stack -> !stack.isEmpty()).count(), wagon.items().getContainerSize());
			});
		}
	}

	private static Component info(String key) {
		return Component.translatable("goggles.copperworks.info." + key);
	}

	/** ¿Qué asiento de la cabina (izquierda o derecha) se ha pulsado? -1 si ninguno. */
	private static int seatAt(TrainCar car, Vec3 at) {
		return car.index() == CarGeometry.LOCO && at.z > 1.2 ? (at.x < 0 ? 0 : 1) : -1;
	}

	/** Sentarse; si el asiento pulsado está ocupado vale el otro. Quien va al primero lleva los mandos. */
	private void sit(ServerPlayer player, TrainCar car, Vec3 at) {
		int wanted = seatAt(car, at);
		for (int i = 0; i < 2; i++) {
			int slot = (wanted + i) % 2;
			TrainPart seat = parts.get(key(car.index(), TrainPart.Role.SEAT, slot));
			if (seat == null || seat.getFirstPassenger() != null || !player.startRiding(seat)) {
				continue;
			}
			player.setYRot(car.getYRot());
			dev.copperworks.guide.Guide.award(player, "train_ride");
			if (slot == 0) {
				manual = true;
				target = null;
				if (air() <= 0) {
					say(player, "message.copperworks.train.no_air");
				}
			}
			return;
		}
	}

	/** Sentarse en el asiento libre del vagón más cercano a donde se ha pulsado. */
	private void ride(ServerPlayer player, TrainCar car, Vec3 at) {
		TrainPart best = null;
		double nearest = Double.MAX_VALUE;
		for (int slot = 0; slot < seats(car.index()); slot++) {
			TrainPart seat = parts.get(key(car.index(), TrainPart.Role.SEAT, slot));
			if (seat == null || seat.getFirstPassenger() != null) {
				continue;
			}
			double away = TrainPart.seat(slot).distanceToSqr(at);
			if (away < nearest) {
				nearest = away;
				best = seat;
			}
		}
		if (best == null) {
			say(player, "message.copperworks.train.no_seat");
		} else if (player.startRiding(best)) {
			player.setYRot(car.getYRot());
			dev.copperworks.guide.Guide.award(player, "train_ride");
		}
	}

	private static void say(ServerPlayer player, String key, Object... args) {
		player.sendOverlayMessage(Component.translatable(key, args));
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			player.drop(stack, false);
		}
	}

	public boolean addWagon(ServerLevel server, ServerPlayer player, ItemStack held) {
		Wagon.Kind kind = ((WagonItem) held.getItem()).kind();
		if (cargo.size() >= CarGeometry.MAX_WAGONS) {
			say(player, "message.copperworks.train.full", CarGeometry.MAX_WAGONS);
			return false;
		}
		if (!track.extendTail(server, head - CarGeometry.trainLength(cargo.size() + 1))) {
			say(player, "message.copperworks.train.no_room_behind");
			return false;
		}
		Wagon added = wagon(kind);
		// La cisterna guarda lo que llevaba cuando se quitó.
		CustomData data = held.get(DataComponents.CUSTOM_DATA);
		if (kind == Wagon.Kind.TANK && data != null) {
			added.water = data.copyTag().getIntOr("Water", 0);
			added.air = data.copyTag().getIntOr("Air", 0);
		}
		cargo.add(added);
		if (!player.hasInfiniteMaterials()) {
			held.shrink(1);
		}
		server.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 1.4f);
		layout(server);
		return true;
	}

	/** Un vagón vacío; su inventario se cierra si el tren se aleja o desaparece. */
	private Wagon wagon(Wagon.Kind kind) {
		return new Wagon(kind, new SimpleContainer(kind == Wagon.Kind.CARGO ? 27 : 0) {
			@Override
			public boolean stillValid(Player player) {
				return !Locomotive.this.isRemoved() && player.distanceToSqr(Locomotive.this) < 40 * 40;
			}
		});
	}

	private void drop(ServerLevel server, Vec3 at, ItemStack stack) {
		if (!stack.isEmpty()) {
			server.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(server, at.x, at.y + 1, at.z, stack));
		}
	}

	private void removeLastWagon(ServerLevel server, ServerPlayer player) {
		int index = cargo.size() - 1;
		Vec3 at = poseAt(index).toWorld(0, 1, 0);
		Wagon removed = cargo.remove(index);
		ItemStack item = new ItemStack(switch (removed.kind()) {
			case CARGO -> ModItems.CARGO_WAGON;
			case PASSENGER -> ModItems.PASSENGER_WAGON;
			case TANK -> ModItems.TANK_WAGON;
		});
		if (!removed.tankEmpty()) {
			CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> {
				tag.putInt("Water", removed.water);
				tag.putInt("Air", removed.air);
			});
		}
		removed.items().removeAllItems().forEach(stack -> drop(server, at, stack));
		drop(server, at, item);
		TrainCar car = wagonCars.remove(index);
		if (car != null) {
			car.discard();
		}
		parts.entrySet().removeIf(entry -> {
			if (entry.getKey() / 32 == index + 2) {
				entry.getValue().discard();
				return true;
			}
			return false;
		});
	}

	private void dismantle(ServerLevel server, ServerPlayer player) {
		while (!cargo.isEmpty()) {
			removeLastWagon(server, player);
		}
		Vec3 at = position();
		ItemStack item = new ItemStack(ModItems.COPPER_LOCOMOTIVE);
		int air = air();
		if (air > 0) {
			CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.putInt("Air", air));
		}
		drop(server, at, item);
		drop(server, at, sheet);
		sheet = ItemStack.EMPTY;
		occupy(server, false);
		discard();
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide()) {
			ACTIVE.remove(this);
			wagonCars.values().forEach(Entity::discard);
			if (tender != null) {
				tender.discard();
				tender = null;
			}
			parts.values().forEach(Entity::discard);
			wagonCars.clear();
			parts.clear();
		}
		super.remove(reason);
	}

	/** El tren que para o viene a esa estación, si hay alguno. */
	public static Component arrival(ServerLevel level, BlockPos station) {
		Component best = null;
		double nearest = Double.MAX_VALUE;
		for (Locomotive loco : ACTIVE) {
			if (loco.level() != level || loco.isRemoved() || !station.equals(loco.target)) {
				continue;
			}
			if (loco.dwell >= 0) {
				return Component.translatable("gui.copperworks.station.here");
			}
			double away = Math.abs(loco.remaining);
			if (away < nearest) {
				nearest = away;
				best = Component.translatable("gui.copperworks.station.coming", (int) Math.ceil(away), (int) Math.ceil(away / MAX_SPEED / 20) + 2);
			}
		}
		return best != null ? best : Component.translatable("gui.copperworks.station.none");
	}

	/** ¿Hay un tren encima de ese raíl? */
	public static Locomotive on(ServerLevel level, BlockPos rail) {
		for (Locomotive loco : ACTIVE) {
			if (loco.level() == level && !loco.isRemoved() && loco.occupies(rail)) {
				return loco;
			}
		}
		return null;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		if (track == null) {
			return;
		}
		ValueOutput.TypedOutputList<Track.Segment> path = output.list("Track", Track.Segment.CODEC);
		track.segments().forEach(path::add);
		output.putDouble("Head", head - track.start());
		output.putDouble("Speed", speed);
		output.putDouble("Rolled", rolled);
		output.putInt("Air", air());
		output.putInt("Stop", stop);
		ValueOutput.ValueOutputList wagons = output.childrenList("Wagons");
		cargo.forEach(wagon -> {
			ValueOutput child = wagons.addChild();
			child.putString("Kind", wagon.kind().name());
			child.putInt("Water", wagon.water);
			child.putInt("Air", wagon.air);
			ContainerHelper.saveAllItems(child, wagon.items().getItems());
		});
		if (!sheet.isEmpty()) {
			output.store("Sheet", ItemStack.CODEC, sheet);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		List<Track.Segment> path = new ArrayList<>();
		input.listOrEmpty("Track", Track.Segment.CODEC).forEach(path::add);
		track = path.isEmpty() ? null : new Track(path);
		head = input.getDoubleOr("Head", 0);
		speed = input.getDoubleOr("Speed", 0);
		rolled = input.getDoubleOr("Rolled", 0);
		setAir(input.getIntOr("Air", 0));
		stop = input.getIntOr("Stop", 0);
		cargo.clear();
		input.childrenListOrEmpty("Wagons").forEach(child -> {
			// Los guardados antes de las cisternas solo decían si eran de pasajeros.
			Wagon wagon = wagon(Wagon.Kind.valueOf(child.getStringOr("Kind", child.getBooleanOr("Passenger", false) ? "PASSENGER" : "CARGO")));
			wagon.water = child.getIntOr("Water", 0);
			wagon.air = child.getIntOr("Air", 0);
			NonNullList<ItemStack> items = wagon.items().getItems();
			ContainerHelper.loadAllItems(child, items);
			cargo.add(wagon);
		});
		sheet = input.read("Sheet", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}
}
