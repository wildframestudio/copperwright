package dev.copperworks.train;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.copperworks.block.CopperRailBlock;
import dev.copperworks.block.CopperSwitchRailBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

/**
 * El camino que sigue un tren: la fila de raíles que tiene debajo, de la cola a la cabeza, medida en bloques de
 * recorrido. Los raíles se leen igual que los de Minecraft (recta, curva y cuesta de un bloque).
 */
public final class Track {
	/** Altura de la vía sobre el suelo de su bloque. */
	public static final double RAIL_TOP = 2 / 16.0;
	/** Raíles que se llegan a mirar al buscar una estación. */
	private static final int SEARCH_LIMIT = 2000;

	/**
	 * Un raíl recorrido: por qué lado se entra, por cuál se sale y si cada lado está arriba de la cuesta. En una curva
	 * amplia, {@code third} dice qué tercio del arco es (0 el recto de antes, 1 la curva, 2 el recto de después; -1 si no
	 * es parte de ninguna; {@link #SWITCH} si es una aguja) y {@code turn} el lado de la curva que ese recto no tiene.
	 */
	public record Segment(BlockPos pos, Direction in, Direction out, boolean inHigh, boolean outHigh, int third, Optional<Direction> turn) {
		public static final int SWITCH = -2;

		public static final Codec<Segment> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Segment::pos),
				Direction.CODEC.fieldOf("in").forGetter(Segment::in),
				Direction.CODEC.fieldOf("out").forGetter(Segment::out),
				Codec.BOOL.optionalFieldOf("in_high", false).forGetter(Segment::inHigh),
				Codec.BOOL.optionalFieldOf("out_high", false).forGetter(Segment::outHigh),
				Codec.INT.optionalFieldOf("third", -1).forGetter(Segment::third),
				Direction.CODEC.optionalFieldOf("turn").forGetter(Segment::turn)).apply(i, Segment::new));

		public Segment(BlockPos pos, Direction in, Direction out, boolean inHigh, boolean outHigh) {
			this(pos, in, out, inHigh, outHigh, -1, Optional.empty());
		}

		/** El mismo raíl recorrido al revés. */
		public Segment reversed() {
			return new Segment(pos, out, in, outHigh, inHigh, third < 0 ? third : 2 - third, turn);
		}

		public boolean curve() {
			return in.getAxis() != out.getAxis();
		}

		public double length() {
			// Un cuarto de círculo de radio medio; en la curva amplia, un tercio de otro de radio uno y medio: lo mismo.
			if (third >= 0 || curve()) {
				return Math.PI / 4;
			}
			return inHigh != outHigh ? Math.sqrt(2) : 1;
		}

		private Vec3 edge(Direction side, boolean high) {
			return new Vec3(pos.getX() + 0.5 + side.getStepX() * 0.5, pos.getY() + RAIL_TOP + (high ? 1 : 0), pos.getZ() + 0.5 + side.getStepZ() * 0.5);
		}

		/** El punto a la fracción {@code t} del recorrido de este raíl. */
		public Vec3 point(double t) {
			if (third >= 0) {
				Direction first = third == 2 ? turn.orElse(in) : in;
				Direction last = third == 0 ? turn.orElse(out) : out;
				BlockPos curve = third == 0 ? pos.relative(out) : third == 2 ? pos.relative(in) : pos;
				return arc(curve, first, last, 1.5, (third + t) / 3);
			}
			if (curve()) {
				return arc(pos, in, out, 0.5, t);
			}
			return edge(in, inHigh).lerp(edge(out, outHigh), t);
		}

		/** Cuarto de círculo de la curva de {@code curve}, desde su lado {@code first} hasta {@code last}. */
		private static Vec3 arc(BlockPos curve, Direction first, Direction last, double radius, double t) {
			double cornerX = curve.getX() + 0.5 + (first.getStepX() + last.getStepX()) * radius;
			double cornerZ = curve.getZ() + 0.5 + (first.getStepZ() + last.getStepZ()) * radius;
			double angle = t * Math.PI / 2;
			double cos = Math.cos(angle) * radius;
			double sin = Math.sin(angle) * radius;
			return new Vec3(cornerX - last.getStepX() * cos - first.getStepX() * sin, curve.getY() + RAIL_TOP,
					cornerZ - last.getStepZ() * cos - first.getStepZ() * sin);
		}
	}

	/** Un raíl del camino con la distancia a la que empieza. */
	private record Placed(Segment segment, double start) {
		double end() {
			return start + segment.length();
		}
	}

	/** Quién elige por dónde se sale de una aguja: recibe el raíl y el lado por el que se entra. Null: como esté puesta. */
	public interface Chooser {
		Direction choose(BlockPos pos, Direction from, List<Direction> options);
	}

	/** Lo que hay que elegir en una aguja para llegar a un sitio. */
	public record Turn(BlockPos pos, Direction from) {
	}

	/** Un sitio encontrado: a qué distancia (en la medida del camino) y qué poner en cada aguja. */
	public record Route(double at, Map<Turn, Direction> turns) {
	}

	/** Una maniobra: a dónde tiene que llegar la cabeza antes de cambiar de sentido para salir por otra rama. */
	public record Shunt(double head) {
	}

	/** Un raíl de por delante y lo que falta para llegar a él. */
	public record Ahead(Segment segment, double distance) {
	}

	private final List<Placed> segments = new ArrayList<>();
	private Chooser chooser;

	public void setChooser(Chooser value) {
		chooser = value;
	}

	public Track(List<Segment> list) {
		double at = 0;
		for (Segment segment : list) {
			segments.add(new Placed(segment, at));
			at += segment.length();
		}
	}

	public List<Segment> segments() {
		return segments.stream().map(Placed::segment).toList();
	}

	public double start() {
		return segments.getFirst().start();
	}

	public double end() {
		return segments.getLast().end();
	}

	private int index(double s) {
		for (int i = segments.size() - 1; i > 0; i--) {
			if (segments.get(i).start() <= s) {
				return i;
			}
		}
		return 0;
	}

	public Segment segmentAt(double s) {
		return segments.get(index(s)).segment();
	}

	/** El punto a esa distancia; más allá de las puntas sigue en línea recta. */
	public Vec3 point(double s) {
		if (s < start()) {
			Segment first = segments.getFirst().segment();
			return first.point(0).add(Vec3.atLowerCornerOf(first.in().getUnitVec3i()).scale(start() - s));
		}
		if (s > end()) {
			Segment last = segments.getLast().segment();
			return last.point(1).add(Vec3.atLowerCornerOf(last.out().getUnitVec3i()).scale(s - end()));
		}
		int i = index(s);
		Placed placed = segments.get(i);
		double t = Math.clamp((s - placed.start()) / placed.segment().length(), 0, 1);
		Vec3 wide = turnout(i, t);
		return wide != null ? wide : placed.segment().point(t);
	}

	/**
	 * La aguja se dibuja de 3×3 con una curva amplia: el tren la sigue desde el bloque de antes hasta el de después. Null
	 * si ese punto no es de una de esas curvas.
	 */
	private Vec3 turnout(int i, double t) {
		for (int at = i - 1; at <= i + 1; at++) {
			if (!wideTurn(at)) {
				continue;
			}
			Segment turn = segments.get(at).segment();
			double middle = turn.length();
			double along = at == i ? 1 + t * middle : at > i ? t : 1 + middle + t;
			return Segment.arc(turn.pos(), turn.in(), turn.out(), 1.5, along / (middle + 2));
		}
		return null;
	}

	/** ¿Es una aguja puesta en curva con sitio a los dos lados para hacerla amplia? */
	private boolean wideTurn(int at) {
		if (at < 0 || at >= segments.size()) {
			return false;
		}
		Segment turn = segments.get(at).segment();
		if (turn.third() != Segment.SWITCH || !turn.curve()) {
			return false;
		}
		for (int way = -1; way <= 1; way += 2) {
			int beside = at + way;
			if (beside < 0 || beside >= segments.size()) {
				continue;
			}
			Segment arm = segments.get(beside).segment();
			Direction side = way < 0 ? turn.in() : turn.out();
			if (arm.third() >= 0 || arm.curve() || arm.inHigh() || arm.outHigh() || !arm.pos().equals(turn.pos().relative(side))) {
				return false;
			}
			// Un hueco compartido entre dos agujas en curva: ninguna se abre.
			int other = at + 2 * way;
			if (other >= 0 && other < segments.size() && segments.get(other).segment().third() == Segment.SWITCH && segments.get(other).segment().curve()) {
				return false;
			}
		}
		return true;
	}

	/** Alarga por delante hasta cubrir {@code until}. False si se acaba la vía antes. */
	public boolean extendHead(Level level, double until) {
		while (end() < until) {
			Segment next = next(level, segments.getLast().segment(), true, chooser);
			if (next == null) {
				return false;
			}
			segments.add(new Placed(next, end()));
		}
		// Una aguja en curva se conoce un bloque antes, para que el tren entre en ella sin saltos.
		Segment ahead = next(level, segments.getLast().segment(), true, chooser);
		if (ahead != null && ahead.third() == Segment.SWITCH && ahead.curve()) {
			segments.add(new Placed(ahead, end()));
		}
		return true;
	}

	/** Alarga por detrás hasta cubrir {@code until}. False si se acaba la vía antes. */
	public boolean extendTail(Level level, double until) {
		while (start() > until) {
			Segment previous = next(level, segments.getFirst().segment(), false, chooser);
			if (previous == null) {
				return false;
			}
			segments.addFirst(new Placed(previous, start() - previous.length()));
		}
		Segment behind = next(level, segments.getFirst().segment(), false, chooser);
		if (behind != null && behind.third() == Segment.SWITCH && behind.curve()) {
			segments.addFirst(new Placed(behind, start() - behind.length()));
		}
		return true;
	}

	/** Olvida los raíles que ya quedan lejos de [from, to]. */
	public void trim(double from, double to) {
		while (segments.size() > 1 && segments.getFirst().end() < from - 2) {
			segments.removeFirst();
		}
		while (segments.size() > 1 && segments.getLast().start() > to + 2) {
			segments.removeLast();
		}
	}

	public boolean contains(BlockPos pos) {
		return segments.stream().anyMatch(p -> p.segment().pos().equals(pos));
	}

	/** ¿Hay algún raíl entre esas distancias que cumpla la condición? */
	public boolean anyBetween(double from, double to, Predicate<BlockPos> test) {
		for (Placed placed : segments) {
			if (placed.end() > from && placed.start() < to && test.test(placed.segment().pos())) {
				return true;
			}
		}
		return false;
	}

	/** Los raíles que ocupa el camino entre esas distancias. */
	public List<BlockPos> between(double from, double to) {
		List<BlockPos> found = new ArrayList<>();
		for (Placed placed : segments) {
			if (placed.end() > from && placed.start() < to) {
				found.add(placed.segment().pos());
			}
		}
		return found;
	}

	/** Lo que viene desde la distancia {@code from} hacia delante (o hacia atrás), aunque el camino aún no llegue. */
	public List<Ahead> ahead(Level level, double from, boolean forward, double reach) {
		List<Ahead> found = new ArrayList<>();
		for (int i = 0; i < segments.size(); i++) {
			Placed placed = segments.get(forward ? i : segments.size() - 1 - i);
			double distance = forward ? placed.start() - from : from - placed.end();
			double far = forward ? placed.end() - from : from - placed.start();
			if (far > 0 && distance <= reach) {
				found.add(new Ahead(placed.segment(), distance));
			}
		}
		Segment at = forward ? segments.getLast().segment() : segments.getFirst().segment();
		double distance = forward ? end() - from : from - start();
		while (distance <= reach) {
			at = next(level, at, forward, chooser);
			if (at == null) {
				break;
			}
			found.add(new Ahead(at, distance));
			distance += at.length();
		}
		return found;
	}

	/** Los raíles que pueden venir después: uno, o dos si es una aguja en automático. */
	public static List<Segment> options(Level level, Segment from, boolean forward) {
		Segment usual = next(level, from, forward, null);
		if (usual == null) {
			return List.of();
		}
		BlockState state = level.getBlockState(usual.pos());
		if (!(state.getBlock() instanceof CopperSwitchRailBlock) || !CopperSwitchRailBlock.free(state)) {
			return List.of(usual);
		}
		Direction entered = forward ? usual.in() : usual.out();
		List<Segment> found = new ArrayList<>();
		for (Direction side : CopperSwitchRailBlock.sides(state)) {
			if (side != entered) {
				Segment segment = next(level, from, forward, (pos, in, options) -> side);
				if (segment != null) {
					found.add(segment);
				}
			}
		}
		return found;
	}

	/** Un raíl de la búsqueda y de cuál se llegó a él. */
	private record Node(Segment segment, double start, Node from) {
	}

	/**
	 * Busca el primer raíl que cumpla la condición: primero debajo del tren, luego hacia delante y por último hacia atrás,
	 * probando las dos salidas de las agujas. La distancia es al centro del raíl. Null si no se puede llegar.
	 */
	public Route find(Level level, Predicate<Segment> test) {
		for (Placed placed : segments) {
			if (test.test(placed.segment())) {
				return new Route(placed.start() + placed.segment().length() / 2, Map.of());
			}
		}
		Route ahead = search(level, test, true);
		return ahead != null ? ahead : search(level, test, false);
	}

	private Route search(Level level, Predicate<Segment> test, boolean forward) {
		Segment first = forward ? segments.getLast().segment() : segments.getFirst().segment();
		ArrayDeque<Node> queue = new ArrayDeque<>();
		Set<Segment> seen = new HashSet<>();
		queue.add(new Node(first, forward ? end() - first.length() : start(), null));
		while (!queue.isEmpty() && seen.size() < SEARCH_LIMIT) {
			Node node = queue.poll();
			for (Segment next : options(level, node.segment(), forward)) {
				if (!seen.add(next)) {
					continue;
				}
				double start = forward ? node.start() + node.segment().length() : node.start() - next.length();
				Node reached = new Node(next, start, node);
				if (test.test(next)) {
					return new Route(start + next.length() / 2, turns(level, reached, forward));
				}
				queue.add(reached);
			}
		}
		return null;
	}

	/**
	 * Cuando no se llega de un tirón: se busca una aguja que, pasándola entero y volviendo por otra rama, sí lleve. La que
	 * menos haya que moverse. Null si tampoco así.
	 */
	public Shunt shunt(Level level, Predicate<Segment> test, double head, double length) {
		// El camino alargado por las dos puntas, sin tocar el del tren.
		Track whole = new Track(segments());
		double shift = start();
		whole.setChooser(null);
		whole.extendHead(level, whole.end() + 64);
		whole.extendTail(level, -64);
		Shunt best = null;
		double nearest = Double.MAX_VALUE;
		for (int i = 0; i < whole.segments.size(); i++) {
			Placed placed = whole.segments.get(i);
			if (!(level.getBlockState(placed.segment().pos()).getBlock() instanceof CopperSwitchRailBlock)) {
				continue;
			}
			double from = placed.start() + shift;
			double to = placed.end() + shift;
			// Hacia atrás: la cabeza queda antes de la aguja y sale hacia delante. Hacia delante: la cola queda después.
			for (boolean forward : new boolean[] { false, true }) {
				int behind = forward ? i + 1 : i - 1;
				double goal = forward ? to + length + 1 : from - 1;
				double move = Math.abs(goal - head);
				if (behind < 0 || behind >= whole.segments.size() || move >= nearest || (forward ? goal < head : goal > head)) {
					continue;
				}
				double far = forward ? goal : goal - length;
				if (far + 0.01 < whole.start() + shift || far - 0.01 > whole.end() + shift) {
					continue;
				}
				if (new Track(List.of(whole.segments.get(behind).segment())).search(level, test, !forward) != null) {
					best = new Shunt(goal);
					nearest = move;
				}
			}
		}
		return best;
	}

	/** Olvida lo que queda por delante de la cabeza y por detrás de la cola, para volver a elegir en las agujas. */
	public void cut(double from, double to) {
		while (segments.size() > 1 && segments.getFirst().end() < from - 0.01) {
			segments.removeFirst();
		}
		while (segments.size() > 1 && segments.getLast().start() > to + 0.01) {
			segments.removeLast();
		}
	}

	private static Map<Turn, Direction> turns(Level level, Node node, boolean forward) {
		Map<Turn, Direction> turns = new HashMap<>();
		for (Node at = node; at.from() != null; at = at.from()) {
			Segment segment = at.segment();
			if (level.getBlockState(segment.pos()).getBlock() instanceof CopperSwitchRailBlock) {
				turns.put(new Turn(segment.pos(), forward ? segment.in() : segment.out()), forward ? segment.out() : segment.in());
			}
		}
		return turns;
	}

	/** El raíl que sigue (o precede) a ese, o null si ahí se acaba la vía. */
	public static Segment next(Level level, Segment from, boolean forward, Chooser chooser) {
		Direction side = forward ? from.out() : from.in();
		boolean high = forward ? from.outHigh() : from.inHigh();
		BlockPos beside = from.pos().relative(side);
		if (high) {
			beside = beside.above();
		}
		// Al mismo nivel entra por abajo; un bloque más abajo entra por lo alto de su cuesta.
		for (int down = 0; down <= 1; down++) {
			BlockPos pos = down == 0 ? beside : beside.below();
			Segment segment = enter(level, pos, side.getOpposite(), down == 1, chooser);
			if (segment != null) {
				return forward ? segment : segment.reversed();
			}
		}
		// La aguja se dibuja de 3×3: el hueco entre una de sus salidas y la vía también es vía.
		if (!high && level.getBlockState(beside).canBeReplaced()
				&& (switchArm(level, beside.relative(side), side.getOpposite()) || switchArm(level, from.pos(), side))) {
			Segment segment = new Segment(beside.immutable(), side.getOpposite(), side, false, false);
			return forward ? segment : segment.reversed();
		}
		return null;
	}

	/** ¿Hay en {@code pos} una aguja con salida por ese lado? */
	private static boolean switchArm(Level level, BlockPos pos, Direction side) {
		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof CopperSwitchRailBlock && CopperSwitchRailBlock.sides(state).contains(side);
	}

	/** El raíl de {@code pos} recorrido entrando por {@code side}, o null si no hay o no tiene ese lado a esa altura. */
	public static Segment enter(Level level, BlockPos pos, Direction side, boolean sideHigh) {
		return enter(level, pos, side, sideHigh, null);
	}

	private static Segment enter(Level level, BlockPos pos, Direction side, boolean sideHigh, Chooser chooser) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof BaseRailBlock rail) || !BaseRailBlock.isRail(state)) {
			return null;
		}
		if (state.getBlock() instanceof CopperSwitchRailBlock) {
			List<Direction> sides = CopperSwitchRailBlock.sides(state);
			if (sideHigh || !sides.contains(side)) {
				return null;
			}
			Direction out = null;
			if (chooser != null && CopperSwitchRailBlock.free(state)) {
				out = chooser.choose(pos, side, sides.stream().filter(other -> other != side).toList());
			}
			if (out == null || out == side || !sides.contains(out)) {
				out = CopperSwitchRailBlock.through(state, side);
			}
			return new Segment(pos.immutable(), side, out, false, false, Segment.SWITCH, Optional.empty());
		}
		RailShape shape = state.getValue(rail.getShapeProperty());
		Direction[] exits = exits(shape);
		Direction up = up(shape);
		for (int i = 0; i < 2; i++) {
			if (exits[i] == side && (up == side) == sideHigh) {
				Direction other = exits[1 - i];
				RailBend bend = state.hasProperty(CopperRailBlock.BEND) ? state.getValue(CopperRailBlock.BEND) : RailBend.NONE;
				if (bend == RailBend.WIDE && side.getAxis() != other.getAxis()) {
					return new Segment(pos.immutable(), side, other, false, false, 1, Optional.empty());
				}
				if (bend.toward != null && side.getAxis() == other.getAxis()) {
					// Recto de una curva amplia: hace falta saber hacia dónde gira.
					BlockState curve = level.getBlockState(pos.relative(bend.toward));
					if (curve.is(state.getBlock()) && curve.getValue(CopperRailBlock.BEND) == RailBend.WIDE) {
						for (Direction exit : exits(curve.getValue(CopperRailBlock.SHAPE))) {
							if (exit != bend.toward.getOpposite()) {
								return new Segment(pos.immutable(), side, other, false, false, side == bend.toward ? 2 : 0, Optional.of(exit));
							}
						}
					}
				}
				return new Segment(pos.immutable(), side, other, sideHigh, up == other);
			}
		}
		return null;
	}

	/** Los dos lados por los que se sale de un raíl con esa forma. */
	public static Direction[] exits(RailShape shape) {
		return switch (shape) {
			case NORTH_SOUTH, ASCENDING_NORTH, ASCENDING_SOUTH -> new Direction[] { Direction.NORTH, Direction.SOUTH };
			case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> new Direction[] { Direction.EAST, Direction.WEST };
			case SOUTH_EAST -> new Direction[] { Direction.SOUTH, Direction.EAST };
			case SOUTH_WEST -> new Direction[] { Direction.SOUTH, Direction.WEST };
			case NORTH_WEST -> new Direction[] { Direction.NORTH, Direction.WEST };
			case NORTH_EAST -> new Direction[] { Direction.NORTH, Direction.EAST };
		};
	}

	/** El lado alto de una cuesta, o null en los raíles llanos. */
	public static Direction up(RailShape shape) {
		return switch (shape) {
			case ASCENDING_NORTH -> Direction.NORTH;
			case ASCENDING_SOUTH -> Direction.SOUTH;
			case ASCENDING_EAST -> Direction.EAST;
			case ASCENDING_WEST -> Direction.WEST;
			default -> null;
		};
	}
}
