package dev.copperworks.kinetic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Recorre los ejes y máquinas conectados y calcula a qué velocidad gira cada pieza y cuánta fuerza piden.
 *
 * <p>La red gira a la velocidad de su fuente más rápida; los reguladores la bajan y los multiplicadores la doblan
 * en el tramo que queda detrás. Cada fuente aporta fuerza (SU) y cada máquina gasta "SU por RPM" según lo rápido
 * que gire. Si las máquinas piden más de lo que hay, toda la red se para (sobrecargada). Los volantes de inercia
 * ponen lo que falta y, sin fuentes, mueven la red con lo que guardaban.
 */
public final class KineticNetwork {
	/** Marchas que puede guardar la propiedad "power" del estado: 0 parada a 3 deprisa. */
	public static final int MAX_LEVEL = 3;
	/** Piezas que se miran como mucho. Si se quedara corto, una fábrica grande parecería no tener fuerza. */
	private static final int MAX_BLOCKS = 512;
	/** Rozamiento de las piezas que solo transmiten (ejes, codos...): SU por RPM por cada 10 % de óxido. */
	private static final float TRANSMISSION_FRICTION = 2f;

	private KineticNetwork() {
	}

	/**
	 * Cómo está la red. {@code rpm} es la velocidad que enseña cada pieza (0 en todas si está sobrecargada) y
	 * {@code wanted} la que tendría si hubiera fuerza de sobra. {@code capacity} es la fuerza que se está poniendo;
	 * {@code driven}, la parte que ponen las fuentes de verdad (sin los volantes). {@code coasting}: no hay fuentes y la
	 * mueven los volantes de {@code stores}.
	 */
	public record Result(int sourceRpm, int capacity, float stress, boolean overloaded, Map<BlockPos, Integer> rpm,
			Map<BlockPos, Integer> wanted, int driven, boolean coasting, List<BlockPos> stores) {
		public int rpmAt(BlockPos pos) {
			return rpm.getOrDefault(pos, 0);
		}
	}

	private record Link(BlockPos to, Direction out, Direction in) {
	}

	private record Step(BlockPos pos, float rpm, Direction in) {
	}

	/** Las redes ya calculadas en este tick, apuntadas en cada una de sus piezas. */
	private static final class Done {
		private long tick;
		private final Map<BlockPos, Result> members = new HashMap<>();
	}

	private static final Map<Level, Done> DONE = new WeakHashMap<>();

	/** Dentro de cuántos ticks vuelve a mirarse una pieza que gira: todas a la vez, para calcular cada red una vez. */
	public static int recheck(Level level) {
		return 40 - (int) (level.getGameTime() % 40);
	}

	/**
	 * Lo que cada máquina hace cada medio segundo. Todas las de una red pasan por aquí en el mismo tick, así que la red
	 * se calcula una sola vez: en fábricas grandes, calcularla por máquina daba tirones. Cuando algo cambia de verdad
	 * (se pone, se quita o una fuente arranca o para) se llama a {@link #sync}.
	 */
	public static int tickSync(Level level, BlockPos pos) {
		Done done = DONE.get(level);
		if (done != null && done.tick == level.getGameTime()) {
			Result result = done.members.get(pos);
			if (result != null) {
				if (level instanceof ServerLevel server) {
					dev.copperworks.guide.Guide.network(server, pos, result);
				}
				return Kinetics.gear(result.rpmAt(pos));
			}
		}
		return sync(level, pos);
	}

	/**
	 * Calcula la red y la aplica a todas sus piezas en el mismo tick. Si cada una se actualizara por su cuenta,
	 * durante un rato girarían a velocidades distintas y se verían desincronizadas.
	 *
	 * @return la marcha (0 a 3) de la pieza consultada
	 */
	public static int sync(Level level, BlockPos start) {
		Result result = analyze(level, start);
		// Se mira antes de parar nada: el aviso solo suena si la red estaba girando y se acaba de sobrecargar.
		boolean wasSpinning = result.overloaded() && result.rpm().keySet().stream().anyMatch(pos -> Kinetics.rpm(level, pos) > 0);
		Map<Integer, Float> phases = phases(level, result.rpm());
		for (Map.Entry<BlockPos, Integer> member : result.rpm().entrySet()) {
			BlockPos pos = member.getKey();
			int rpm = member.getValue();
			int gear = Kinetics.gear(rpm);
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof KineticBlock)) {
				continue;
			}
			BlockEntity entity = level.getBlockEntity(pos);
			if (entity != null && rpm > 0) {
				float phase = phases.getOrDefault(rpm, 0f);
				if (entity.getAttachedOrElse(Kinetics.PHASE, 0f) != phase) {
					entity.setAttached(Kinetics.PHASE, phase);
				}
			}
			if (entity != null && Kinetics.rpm(entity) != rpm) {
				entity.setAttached(Kinetics.RPM, rpm);
			}
			if (entity instanceof PoweredEntity powered) {
				powered.setPowerLevel(gear);
			}
			for (var property : state.getProperties()) {
				if (property instanceof IntegerProperty power && power.getName().equals("power") && state.getValue(power) != gear) {
					level.setBlock(pos, state.setValue(power, gear), Block.UPDATE_ALL);
				}
			}
		}
		Done done = DONE.computeIfAbsent(level, k -> new Done());
		if (done.tick != level.getGameTime()) {
			done.tick = level.getGameTime();
			done.members.clear();
		}
		result.rpm().keySet().forEach(pos -> done.members.put(pos, result));
		if (level instanceof ServerLevel server) {
			dev.copperworks.guide.Guide.network(server, start, result);
		}
		if (result.overloaded() && level instanceof ServerLevel server) {
			steam(server, result.wanted().keySet(), wasSpinning);
		}
		return Kinetics.gear(result.rpmAt(start));
	}

	/**
	 * Un desfase para cada velocidad de la red: el de las piezas que ya iban a ella o, si es nueva, el que hace que las
	 * que cambian sigan girando desde donde estaban.
	 */
	private static Map<Integer, Float> phases(Level level, Map<BlockPos, Integer> speeds) {
		Map<Integer, Float> kept = new HashMap<>();
		Map<Integer, Float> phases = new HashMap<>();
		double turned = level.getGameTime() * (double) Kinetics.DEGREES_PER_TICK_PER_RPM;
		for (Map.Entry<BlockPos, Integer> member : speeds.entrySet()) {
			int rpm = member.getValue();
			if (rpm <= 0) {
				continue;
			}
			BlockEntity entity = level.getBlockEntity(member.getKey());
			int old = Kinetics.rpm(entity);
			if (old == rpm) {
				kept.putIfAbsent(rpm, entity.getAttachedOrElse(Kinetics.PHASE, 0f));
			} else if (old > 0) {
				phases.putIfAbsent(rpm, (float) Math.floorMod(Math.round((turned * (old - rpm)
						+ entity.getAttachedOrElse(Kinetics.PHASE, 0f)) * 100), 36000L) / 100f);
			}
		}
		phases.putAll(kept);
		return phases;
	}

	/** Cuándo echó vapor y cuándo resopló por última vez cada red sobrecargada (por su primera posición). */
	private static final Map<ServerLevel, Map<BlockPos, long[]>> OVERLOADS = new WeakHashMap<>();

	/**
	 * Una red sobrecargada echa un poco de vapor cada par de segundos y resopla una sola vez, al pararse. Todas sus
	 * máquinas pasan por aquí, así que el ritmo se lleva por red y no por máquina.
	 */
	private static void steam(ServerLevel level, Set<BlockPos> members, boolean justStopped) {
		BlockPos first = members.stream().min(BlockPos::compareTo).orElse(null);
		if (first == null) {
			return;
		}
		long now = level.getGameTime();
		long[] last = OVERLOADS.computeIfAbsent(level, k -> new HashMap<>()).computeIfAbsent(first, k -> new long[] { -1000, -1000 });
		if (justStopped && now - last[1] >= 200) {
			last[1] = now;
			level.playSound(null, first, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.15f, 1.4f);
		}
		if (now - last[0] < 40) {
			return;
		}
		last[0] = now;
		List<BlockPos> all = new ArrayList<>(members);
		for (int i = 0; i < Math.min(6, all.size()); i++) {
			BlockPos pos = all.get(level.getRandom().nextInt(all.size()));
			level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 1, 0.2, 0.05, 0.2, 0.01);
		}
	}

	public static Result analyze(Level level, BlockPos start) {
		// Primero se recorre toda la red apuntando qué pieza toca con cuál y por qué caras.
		Map<BlockPos, List<Link>> links = new HashMap<>();
		Map<BlockPos, BlockState> states = new HashMap<>();
		Set<BlockPos> visited = new HashSet<>();
		List<BlockPos> sources = new ArrayList<>();
		List<BlockPos> stores = new ArrayList<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		visited.add(start);
		queue.add(start);
		int sourceRpm = 0;
		int capacity = 0;

		while (!queue.isEmpty() && visited.size() <= MAX_BLOCKS) {
			BlockPos pos = queue.poll();
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof KineticBlock kinetic)) {
				continue;
			}
			states.put(pos, state);
			int own = kinetic.sourceRpm(level, pos, state);
			if (own > 0) {
				sourceRpm = Math.max(sourceRpm, own);
				capacity += kinetic.sourceCapacity(level, pos, state);
				sources.add(pos);
			}
			if (kinetic instanceof InertiaStore) {
				stores.add(pos);
			}

			for (BlockPos link : kinetic.extraLinks(level, pos, state)) {
				if (level.getBlockState(link).getBlock() instanceof KineticBlock) {
					links.computeIfAbsent(pos, k -> new ArrayList<>()).add(new Link(link, null, null));
					links.computeIfAbsent(link, k -> new ArrayList<>()).add(new Link(pos, null, null));
					if (visited.add(link)) {
						queue.add(link);
					}
				}
			}
			for (Direction dir : Direction.values()) {
				if (!kinetic.connectsTo(state, dir)) {
					continue;
				}
				BlockPos next = pos.relative(dir);
				BlockState nextState = level.getBlockState(next);
				if (nextState.getBlock() instanceof KineticBlock nextKinetic
						&& nextKinetic.connectsTo(nextState, dir.getOpposite())) {
					links.computeIfAbsent(pos, k -> new ArrayList<>()).add(new Link(next, dir, dir.getOpposite()));
					links.computeIfAbsent(next, k -> new ArrayList<>()).add(new Link(pos, dir.getOpposite(), dir));
					if (visited.add(next)) {
						queue.add(next);
					}
				}
			}
		}

		// Sin ninguna fuente, los volantes cargados hacen de fuente.
		int driven = capacity;
		boolean coasting = false;
		if (sources.isEmpty()) {
			for (BlockPos store : stores) {
				InertiaStore inertia = (InertiaStore) states.get(store).getBlock();
				int coast = inertia.coastRpm(level, store);
				if (coast > 0) {
					coasting = true;
					sourceRpm = Math.max(sourceRpm, coast);
					capacity += inertia.peak(states.get(store));
					sources.add(store);
				}
			}
		}

		// Después, desde las fuentes, cada pieza se queda con el camino que más velocidad le da. Cada una se fija
		// una sola vez, así que un bucle con multiplicadores no se acelera solo.
		Map<BlockPos, Integer> wanted = new HashMap<>();
		Map<BlockPos, Float> speeds = new HashMap<>();
		PriorityQueue<Step> steps = new PriorityQueue<>((a, b) -> Float.compare(b.rpm(), a.rpm()));
		for (BlockPos source : sources) {
			BlockState state = states.get(source);
			steps.add(new Step(source, Math.min(sourceRpm, ((KineticBlock) state.getBlock()).rpmCap(level, source, state)), null));
		}
		float stress = 0f;
		while (!steps.isEmpty()) {
			Step step = steps.poll();
			if (speeds.containsKey(step.pos())) {
				continue;
			}
			speeds.put(step.pos(), step.rpm());
			BlockState state = states.get(step.pos());
			KineticBlock kinetic = (KineticBlock) state.getBlock();
			int shown = Math.round(kinetic.shownRpm(state, step.in(), Math.round(step.rpm())));
			wanted.put(step.pos(), shown);
			float per = kinetic.stressPerRpm(state);
			float loss = kinetic.getOxidationLoss(state);
			stress += shown * (per > 0f ? per * (1f + loss) : TRANSMISSION_FRICTION * loss);

			for (Link link : links.getOrDefault(step.pos(), List.of())) {
				BlockState next = states.get(link.to());
				if (next == null || speeds.containsKey(link.to())) {
					continue;
				}
				float out = step.rpm();
				if (step.in() != null && link.out() != null) {
					out *= kinetic.ratio(state, step.in(), link.out());
				}
				float cap = ((KineticBlock) next.getBlock()).rpmCap(level, link.to(), next);
				steps.add(new Step(link.to(), Math.min(Math.min(out, cap), Kinetics.MAX_RPM), link.in()));
			}
		}
		for (BlockPos pos : states.keySet()) {
			wanted.putIfAbsent(pos, 0);
		}

		// Si las máquinas piden más de lo que dan las fuentes, los volantes cargados ponen la diferencia.
		if (!coasting && driven > 0 && stress > capacity + 0.01f) {
			int reserve = 0;
			for (BlockPos store : stores) {
				InertiaStore inertia = (InertiaStore) states.get(store).getBlock();
				if (inertia.hasCharge(level, store)) {
					reserve += inertia.peak(states.get(store));
				}
			}
			if (stress <= capacity + reserve + 0.01f) {
				capacity = (int) Math.ceil(stress);
			}
		}

		boolean overloaded = stress > capacity + 0.01f;
		Map<BlockPos, Integer> rpm = wanted;
		if (overloaded) {
			rpm = new HashMap<>();
			for (BlockPos pos : wanted.keySet()) {
				rpm.put(pos, 0);
			}
		}
		return new Result(sourceRpm, capacity, stress, overloaded, rpm, wanted, driven, coasting, stores);
	}
}
