package dev.copperworks.block;

import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Cinta transportadora: mueve lo que hay encima hacia donde mira, más rápido con más potencia.
 * Al final pasa los objetos a la siguiente cinta o los mete en un cofre, tolva o máquina.
 */
public class ConveyorBlock extends BaseEntityBlock implements KineticBlock {
	public static final MapCodec<ConveyorBlock> CODEC = simpleCodec(ConveyorBlock::new);
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<Slope> SLOPE = EnumProperty.create("slope", Slope.class);
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);
	/** La primera cinta colocada de un conjunto: la única con entrada de eje. */
	public static final BooleanProperty LEAD = BooleanProperty.create("lead");
	/** Curva: por qué lado entra. Se forma sola, como en los raíles. */
	public static final EnumProperty<Turn> TURN = EnumProperty.create("turn", Turn.class);
	/** Una curva es un cuarto de vuelta: recorre algo menos que un bloque recto. */
	public static final float CURVE_LENGTH = 0.8f;
	/** Altura de la superficie de la banda, en píxeles. */
	public static final int HEIGHT = 7;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, HEIGHT, 16);
	/** Formas de colisión por [pendiente][orientación]: las cuestas son escalones de 1 píxel. */
	private static final VoxelShape[][] SHAPES = buildShapes();

	/** Plana, o cuesta que sube hacia donde mira, o cuesta que baja hacia donde mira (ocupa también 7 píxeles del bloque de arriba). */
	public enum Slope implements net.minecraft.util.StringRepresentable {
		FLAT("flat"), UP("up"), DOWN("down");

		private final String name;

		Slope(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	public enum Turn implements net.minecraft.util.StringRepresentable {
		STRAIGHT("straight"), LEFT("left"), RIGHT("right");

		private final String name;

		Turn(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	/** Hacia dónde van los objetos al entrar en esta cinta (en una curva, distinto de hacia dónde salen). */
	public static Direction travelIn(BlockState state) {
		Direction facing = state.getValue(FACING);
		return switch (state.getValue(TURN)) {
			case LEFT -> facing.getClockWise();
			case RIGHT -> facing.getCounterClockWise();
			default -> facing;
		};
	}

	/** ¿La pieza pegada a {@code pos} por el lado {@code side} le echa objetos encima? */
	private static boolean feeds(Level level, BlockPos pos, Direction side) {
		Direction toUs = side.getOpposite();
		BlockPos at = pos.relative(side);
		BlockState state = level.getBlockState(at);
		if (state.getBlock() instanceof ConveyorBlock) {
			// Una cuesta que sube no entrega a su altura, sino un bloque más arriba.
			return state.getValue(FACING) == toUs && state.getValue(SLOPE) != Slope.UP;
		}
		if (state.getBlock() instanceof BeltJunctionBlock junction) {
			return junction.outputs(state).contains(toUs);
		}
		BlockState below = level.getBlockState(at.below());
		return below.getBlock() instanceof ConveyorBlock && below.getValue(FACING) == toUs && below.getValue(SLOPE) == Slope.UP;
	}

	/** Curva solo si nada entra por detrás y entra exactamente por un lado. */
	static Turn turnFor(Level level, BlockPos pos, BlockState state) {
		Direction facing = state.getValue(FACING);
		if (state.getValue(SLOPE) != Slope.FLAT || AssemblerStructure.around(level, pos) != null || feeds(level, pos, facing.getOpposite())) {
			return Turn.STRAIGHT;
		}
		boolean left = feeds(level, pos, facing.getCounterClockWise());
		boolean right = feeds(level, pos, facing.getClockWise());
		return left == right ? Turn.STRAIGHT : left ? Turn.LEFT : Turn.RIGHT;
	}

	/**
	 * Como en los raíles: si esta cinta nueva sale del costado del final de una línea, ese final gira hacia ella.
	 */
	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level.isClientSide() || state.getValue(SLOPE) != Slope.FLAT) {
			return;
		}
		Direction facing = state.getValue(FACING);
		BlockPos at = pos.relative(facing.getOpposite());
		BlockState end = level.getBlockState(at);
		if (!(end.getBlock() instanceof ConveyorBlock) || end.getValue(SLOPE) != Slope.FLAT
				|| end.getValue(FACING).getAxis() == facing.getAxis() || AssemblerStructure.around(level, at) != null) {
			return;
		}
		BlockPos front = at.relative(end.getValue(FACING));
		boolean leadsSomewhere = level.getBlockState(front).getBlock() instanceof ConveyorBlock
				|| level.getBlockState(front).getBlock() instanceof BeltJunctionBlock
				|| HopperBlockEntity.getContainerAt(level, front) != null;
		Direction into = travelIn(end);
		// Solo si ya recibía objetos y no tendría que devolverlos por donde vienen.
		if (leadsSomewhere || into == facing.getOpposite() || !feeds(level, at, into.getOpposite())) {
			return;
		}
		BlockState turned = end.setValue(FACING, facing);
		level.setBlock(at, turned.setValue(TURN, turnFor(level, at, turned)), Block.UPDATE_ALL);
	}

	private static VoxelShape[][] buildShapes() {
		VoxelShape[][] shapes = new VoxelShape[3][4];
		Direction[] facings = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
		for (int slope = 0; slope < 3; slope++) {
			for (int f = 0; f < 4; f++) {
				VoxelShape shape = SHAPE;
				if (slope > 0) {
					for (int i = 0; i < 16; i++) {
						// En el sistema "mira al norte": sube hacia z=0 (UP) o hacia z=16 (DOWN).
						double top = slope == 1 ? 23 - i : 7 + i + 1;
						double x1 = 0, x2 = 16, z1 = i, z2 = i + 1;
						for (int r = 0; r < f; r++) {
							double nx1 = 16 - z2, nx2 = 16 - z1, nz1 = x1, nz2 = x2;
							x1 = nx1; x2 = nx2; z1 = nz1; z2 = nz2;
						}
						shape = net.minecraft.world.phys.shapes.Shapes.or(shape, Block.box(x1, 0, z1, x2, top, z2));
					}
				}
				shapes[slope][f] = shape;
			}
		}
		return shapes;
	}

	/** Altura media de la superficie (en píxeles): las cuestas la tienen a medio camino. */
	public static float surfaceHeight(BlockState state) {
		return state.getValue(SLOPE) == Slope.FLAT ? HEIGHT : 15f;
	}

	public ConveyorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0).setValue(SLOPE, Slope.FLAT).setValue(Oxidation.STAGE, 0).setValue(Oxidation.WAXED, false).setValue(LEAD, false).setValue(TURN, Turn.STRAIGHT));
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		// La cinta avanza hacia donde miras.
		Direction facing = context.getHorizontalDirection();
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		Slope slope = Slope.FLAT;
		BlockPos front = pos.relative(facing);
		// Se acopla solo a una cinta que continúe más arriba (las cuestas de bajada se ponen con la llave), si arriba hay sitio.
		if (!(level.getBlockState(front).getBlock() instanceof ConveyorBlock) && level.getBlockState(pos.above()).canBeReplaced()) {
			BlockState up = level.getBlockState(front.above());
			if (up.getBlock() instanceof ConveyorBlock && up.getValue(FACING) == facing && up.getValue(SLOPE) == Slope.FLAT) {
				slope = Slope.UP;
			} else {
				// Una cinta justo detrás y un bloque más arriba: esta baja desde ella.
				BlockState high = level.getBlockState(pos.relative(facing.getOpposite()).above());
				if (high.getBlock() instanceof ConveyorBlock && high.getValue(FACING) == facing && high.getValue(SLOPE) != Slope.UP) {
					slope = Slope.DOWN;
				}
			}

		}
		BlockState placed = defaultBlockState().setValue(FACING, facing).setValue(SLOPE, slope);
		return placed.setValue(TURN, turnFor(level, pos, placed));
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected MapCodec<? extends ConveyorBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWER, SLOPE, LEAD, TURN, Oxidation.STAGE, Oxidation.WAXED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES[state.getValue(SLOPE).ordinal()][switch (state.getValue(FACING)) {
			case EAST -> 1;
			case SOUTH -> 2;
			case WEST -> 3;
			default -> 0;
		}];
	}

	/** Una cuesta comparte giro con la cinta que continúa más arriba (y esa con la cuesta). */
	@Override
	public java.util.List<BlockPos> extraLinks(Level level, BlockPos pos, BlockState state) {
		Direction facing = state.getValue(FACING);
		java.util.List<BlockPos> links = new java.util.ArrayList<>(2);
		switch (state.getValue(SLOPE)) {
			case UP -> {
				links.add(pos.relative(facing).above());
				links.add(pos.relative(facing));
			}
			case DOWN -> {
				links.add(pos.relative(facing.getOpposite()).above());
				links.add(pos.relative(facing.getOpposite()));
			}
			default -> {
			}
		}
		links.addAll(slopesBelow(level, pos));
		// Las cintas pegadas unas a otras se pasan el giro entre ellas.
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos next = pos.relative(side);
			if (!links.contains(next) && (level.getBlockState(next).getBlock() instanceof ConveyorBlock
					|| level.getBlockState(next).getBlock() instanceof BeltJunctionBlock)) {
				links.add(next);
			}
		}
		// Montada una ensambladora, la cinta le pasa el giro.
		AssemblerStructure machine = AssemblerStructure.around(level, pos);
		if (machine != null) {
			links.add(machine.panel());
		}
		return links;
	}

	/**
	 * Las cuestas de un bloque más abajo que terminan en {@code pos}, miren hacia donde miren las piezas de arriba
	 * (una curva no sale hacia donde le entra): así la línea se ve entera desde cualquiera de sus cintas.
	 */
	static java.util.List<BlockPos> slopesBelow(Level level, BlockPos pos) {
		java.util.List<BlockPos> slopes = new java.util.ArrayList<>(1);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos at = pos.relative(side).below();
			BlockState state = level.getBlockState(at);
			if (!(state.getBlock() instanceof ConveyorBlock)) {
				continue;
			}
			Slope slope = state.getValue(SLOPE);
			if (slope == Slope.UP && state.getValue(FACING) == side.getOpposite()
					|| slope == Slope.DOWN && state.getValue(FACING) == side) {
				slopes.add(at);
			}
		}
		return slopes;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ConveyorBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, dev.copperworks.registry.ModBlockEntities.CONVEYOR,
				level.isClientSide() ? ConveyorBlockEntity::clientTick : ConveyorBlockEntity::serverTick);
	}

	@Override
	protected boolean isRandomlyTicking(BlockState state) {
		return Oxidation.canAdvance(state);
	}

	@Override
	protected void randomTick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
		Oxidation.applyRandomTick(state, level, pos, random);
	}

	@Override
	public float getOxidationLoss(BlockState state) {
		// Las cintas se oxidan solo por fuera: una fábrica usa muchas y no deben quitar potencia.
		return 0f;
	}

	@Override
	protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level,
			BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
			net.minecraft.world.phys.BlockHitResult hit) {
		if (stack.is(dev.copperworks.registry.ModItems.COPPER_WRENCH)) {
			// Con la llave inglesa: plana -> sube -> baja -> plana (las cuestas necesitan el bloque de arriba libre).
			Slope next = Slope.values()[(state.getValue(SLOPE).ordinal() + 1) % 3];
			if (next != Slope.FLAT && !level.getBlockState(pos.above()).canBeReplaced()) {
				next = Slope.FLAT;
			}
			BlockState sloped = state.setValue(SLOPE, next);
			level.setBlock(pos, sloped.setValue(TURN, turnFor(level, pos, sloped)), Block.UPDATE_ALL);
			level.playSound(null, pos, net.minecraft.sounds.SoundEvents.COPPER_HIT, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.2f);
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		return Oxidation.use(stack, state, level, pos, player, hand);
	}

	/** Agachado y con la llave inglesa: la entrada de eje de toda la línea pasa a esta cinta. */
	public void chooseLead(Level level, BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof ConveyorBlockEntity belt) {
			belt.choose(level.getGameTime());
			electLead(level, pos);
			KineticNetwork.sync(level, pos);
			scheduleCheck(level, pos);
			level.playSound(null, pos, net.minecraft.sounds.SoundEvents.COPPER_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.4f);
		}
	}

	/** Con la mano vacía se coge el objeto que va más adelante. */
	@Override
	protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
		if (level.getBlockEntity(pos) instanceof ConveyorBlockEntity belt) {
			ConveyorBlockEntity.Held first = belt.first();
			if (first == null) {
				return net.minecraft.world.InteractionResult.PASS;
			}
			if (!level.isClientSide()) {
				ItemStack all = first.stack.copy();
				belt.getItems().remove(first);
				belt.setChanged();
				level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
				player.getInventory().placeItemBackInInventory(all);
			}
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		return net.minecraft.world.InteractionResult.PASS;
	}

	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		// Un eje solo entra en la primera del conjunto, por un lado de sus rodillos.
		return state.getValue(LEAD) && state.getValue(TURN) == Turn.STRAIGHT && side.getAxis().isHorizontal() && side.getAxis() != state.getValue(FACING).getAxis();
	}

	/** Deja la entrada de eje en la última cinta elegida a mano o, si no hay, en la más antigua de las unidas. */
	private void electLead(Level level, BlockPos start) {
		java.util.Set<BlockPos> seen = new java.util.LinkedHashSet<>();
		java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
		queue.add(start);
		seen.add(start);
		BlockPos lead = null;
		long oldest = Long.MAX_VALUE;
		BlockPos picked = null;
		long latest = 0;
		while (!queue.isEmpty() && seen.size() < 512) {
			BlockPos pos = queue.poll();
			BlockState state = level.getBlockState(pos);
			// La línea sigue a través de divisores y unificadores, así solo hay una entrada de eje.
			if (state.getBlock() instanceof BeltJunctionBlock junction) {
				for (BlockPos link : junction.extraLinks(level, pos, state)) {
					if (seen.add(link)) {
						queue.add(link);
					}
				}
				continue;
			}
			if (!(state.getBlock() instanceof ConveyorBlock belt)) {
				continue;
			}
			if (state.getValue(TURN) == Turn.STRAIGHT && level.getBlockEntity(pos) instanceof ConveyorBlockEntity entity) {
				if (entity.chosen() > latest) {
					latest = entity.chosen();
					picked = pos;
				}
				long placed = entity.placed();
				if (placed < oldest || placed == oldest && pos.compareTo(lead) < 0) {
					oldest = placed;
					lead = pos;
				}
			}
			for (BlockPos link : belt.extraLinks(level, pos, state)) {
				Block other = level.getBlockState(link).getBlock();
				if ((other instanceof ConveyorBlock || other instanceof BeltJunctionBlock) && seen.add(link)) {
					queue.add(link);
				}
			}
		}
		if (picked != null) {
			lead = picked;
		}
		for (BlockPos pos : seen) {
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof ConveyorBlock && state.getValue(LEAD) != pos.equals(lead)) {
				level.setBlock(pos, state.setValue(LEAD, pos.equals(lead)), Block.UPDATE_ALL);
			}
		}
	}

	// --- potencia: igual que el eje, con ticks programados ---

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		scheduleCheck(level, pos);
		// Las cintas en diagonal (cuestas) no avisan solas: que miren si tienen que curvarse.
		if (!oldState.is(this)) {
			for (Direction side : Direction.Plane.HORIZONTAL) {
				for (BlockPos near : new BlockPos[] { pos.relative(side).above(), pos.relative(side).below() }) {
					if (level.getBlockState(near).is(this)) {
						scheduleCheck(level, near);
					}
				}
			}
		}
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation,
			boolean movedByPiston) {
		super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
		scheduleCheck(level, pos);
	}

	private void scheduleCheck(Level level, BlockPos pos) {
		if (!level.isClientSide() && !level.getBlockTicks().hasScheduledTick(pos, this)) {
			level.scheduleTick(pos, this, 2);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		Turn turn = turnFor(level, pos, state);
		if (turn != state.getValue(TURN)) {
			level.setBlock(pos, state.setValue(TURN, turn), Block.UPDATE_ALL);
		}
		electLead(level, pos);
		int power = KineticNetwork.tickSync(level, pos);
				if (power > 0) {
			level.scheduleTick(pos, this, KineticNetwork.recheck(level));
		}
	}

	// --- movimiento de lo que hay encima ---

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		push(level, pos, state, entity);
	}

	/** Mueve una entidad que está sobre la cinta (la llama el juego al pisarla, y el bloque para lo que va alto en una cuesta). */
	public static void push(Level level, BlockPos pos, BlockState state, Entity entity) {
		int power = state.getValue(POWER);
		// Los objetos sueltos los recoge la propia cinta (los lleva como "hijos") y a los robots no los arrastra.
		if (power == 0 || entity.isSteppingCarefully() || entity instanceof ItemEntity || entity instanceof dev.copperworks.entity.CleanerRobot) {
			return;
		}
		Direction facing = state.getValue(FACING);
		Direction into = travelIn(state);
		if (into != facing && (entity.getX() - pos.getX() - 0.5) * into.getStepX() + (entity.getZ() - pos.getZ() - 0.5) * into.getStepZ() < 0) {
			facing = into;
		}
		// 0,5 / 1 / 1,5 píxeles por tick (el rozamiento del suelo se lleva casi la mitad, por eso el número es mayor).
		double speed = 0.055 * power;
		Vec3 motion = entity.getDeltaMovement();
		// Velocidad a lo largo de la cinta, y un empujoncito para centrarlo en ella.
		double sideOffset = facing.getAxis() == Direction.Axis.X ? (pos.getZ() + 0.5 - entity.getZ()) : (pos.getX() + 0.5 - entity.getX());
		double dx = facing.getStepX() * speed;
		double dz = facing.getStepZ() * speed;
		if (facing.getAxis() == Direction.Axis.X) {
			dz += Math.max(-0.05, Math.min(0.05, sideOffset * 0.3));
		} else {
			dx += Math.max(-0.05, Math.min(0.05, sideOffset * 0.3));
		}
		double dy = motion.y;
		if (state.getValue(SLOPE) == Slope.UP) {
			// Sube la cuesta a 45 grados: igual de rápido hacia arriba que hacia delante.
			dy = Math.max(dy, 0.1 + speed * 2);
		}
		entity.setDeltaMovement(dx, dy, dz);
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 0.5f;
	}
}
