package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import com.mojang.serialization.MapCodec;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Estación de carga: un hangar para el robot limpiador con una terminal al lado, de 2 de ancho por 2 de alto por 1 de fondo.
 * El bloque "hangar" (abajo) lleva el modelo entero y manda; los otros tres solo ocupan sitio, como la prensa.
 * La terminal queda a la izquierda de quien mira de frente al hangar. FACING es el lado de la abertura.
 */
public class ChargerBlock extends net.minecraft.world.level.block.BaseEntityBlock implements KineticBlock {
	public static final MapCodec<ChargerBlock> CODEC = simpleCodec(ChargerBlock::new);
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, KineticNetwork.MAX_LEVEL);
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

	/** Partes del 2x2: desplazamiento hacia la terminal (side) y hacia arriba (up) respecto al hangar. */
	public enum Part implements StringRepresentable {
		HANGAR("hangar", 0, 0), TERMINAL("terminal", 1, 0), HANGAR_UP("hangar_up", 0, 1), TERMINAL_UP("terminal_up", 1, 1);

		public final String name;
		public final int side;
		public final int up;

		Part(String name, int side, int up) {
			this.name = name;
			this.side = side;
			this.up = up;
		}

		@Override
		public String getSerializedName() {
			return name;
		}

		public static Part of(int side, int up) {
			for (Part p : values()) {
				if (p.side == side && p.up == up) {
					return p;
				}
			}
			return null;
		}
	}

	/** Cajas de colisión por parte, en píxeles, con la abertura al norte. */
	private static final double[][][] BOXES = {
			{ { 0, 0, 0, 16, 0.5, 16 }, { 0.4, 0.5, 0, 2, 14.4, 16 }, { 2, 0.5, 14.4, 16, 16, 16 }, { 2, 14.4, 0, 4.7, 16, 16 } },
			{ { 0, 0, 0, 16, 0.5, 16 }, { 1, 0.5, 0, 3, 14.4, 16 }, { 0, 0.5, 14.4, 1, 16, 16 }, { 3, 0.5, 0.6, 16, 1.5, 16 },
					{ 4, 1.5, 1, 15, 10, 15 } },
			{ { 0, 0, 0, 16, 2.8, 16 } },
			{ { 0, 0, 0, 3, 2.8, 16 }, { 9, 0, 11, 15.5, 7, 15.5 } } };
	private static final VoxelShape[][] SHAPES = buildShapes(BOXES);
	/** Hangar y terminal juntos, hasta la punta de la baliza. */
	private static final VoxelShape[][] OUTLINES = buildShapes(outlineBoxes());

	private static double[][][] outlineBoxes() {
		double[][][] boxes = new double[4][][];
		for (Part part : Part.values()) {
			double x = -16 * part.side, y = -16 * part.up;
			boxes[part.ordinal()] = new double[][] { { x, y, 0, x + 32, y + 21, 16 } };
		}
		return boxes;
	}

	private static VoxelShape[][] buildShapes(double[][][] boxes) {
		VoxelShape[][] out = new VoxelShape[4][4];
		for (int part = 0; part < 4; part++) {
			for (int rot = 0; rot < 4; rot++) {
				VoxelShape shape = Shapes.empty();
				for (double[] b : boxes[part]) {
					double x1 = b[0], z1 = b[2], x2 = b[3], z2 = b[5];
					for (int r = 0; r < rot; r++) {
						double nx1 = 16 - z2, nx2 = 16 - z1, nz1 = x1, nz2 = x2;
						x1 = nx1; x2 = nx2; z1 = nz1; z2 = nz2;
					}
					shape = Shapes.or(shape, Block.box(x1, b[1], z1, x2, b[4], z2));
				}
				out[part][rot] = shape;
			}
		}
		return out;
	}

	public ChargerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0).setValue(PART, Part.HANGAR));
	}

	@Override
	protected MapCodec<? extends ChargerBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWER, PART);
	}

	// ------------------------------------------------------------ geometría del 2x2

	/** Posición de la parte indicada, dado el hangar. */
	public static BlockPos partPos(BlockPos hangar, Direction facing, Part part) {
		return hangar.relative(facing.getClockWise(), part.side).above(part.up);
	}

	/** Posición del hangar a partir de cualquier parte. */
	public static BlockPos hangarOf(BlockState state, BlockPos pos) {
		Part part = state.getValue(PART);
		return pos.relative(state.getValue(FACING).getCounterClockWise(), part.side).below(part.up);
	}

	/** Dónde queda aparcado el robot (centro de su base) en coordenadas del mundo. */
	public static net.minecraft.world.phys.Vec3 parkedPos(BlockPos hangar, Direction facing) {
		double dx = 0.094, dz = 0.0875;
		double rx = dx, rz = dz;
		switch (facing) {
			case EAST -> { rx = -dz; rz = dx; }
			case SOUTH -> { rx = -dx; rz = -dz; }
			case WEST -> { rx = dz; rz = -dx; }
			default -> { }
		}
		return new net.minecraft.world.phys.Vec3(hangar.getX() + 0.5 + rx, hangar.getY() + 0.044, hangar.getZ() + 0.5 + rz);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction facing = context.getHorizontalDirection().getOpposite();
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		for (Part part : Part.values()) {
			BlockPos at = partPos(pos, facing, part);
			if (at.getY() >= level.getMaxY() || !level.getBlockState(at).canBeReplaced(context)) {
				return null;
			}
		}
		return defaultBlockState().setValue(FACING, facing);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
		Direction facing = state.getValue(FACING);
		for (Part part : Part.values()) {
			if (part != Part.HANGAR) {
				level.setBlock(partPos(pos, facing, part), state.setValue(PART, part), Block.UPDATE_ALL);
			}
		}
	}

	/** Si falta cualquier otra parte, esta desaparece (así se rompe toda la estación a la vez). */
	@Override
	protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
			BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
		Part mine = state.getValue(PART);
		Direction facing = state.getValue(FACING);
		BlockPos hangar = hangarOf(state, pos);
		for (Part other : Part.values()) {
			if (other != mine && partPos(hangar, facing, other).equals(neighborPos)) {
				boolean ok = neighborState.is(this) && neighborState.getValue(PART) == other && neighborState.getValue(FACING) == facing;
				if (!ok) {
					return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
				}
			}
		}
		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
	}

	/** Romper cualquier parte da el objeto una sola vez (lo suelta el hangar). */
	@Override
	public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) == Part.HANGAR ? new ChargerBlockEntity(pos, state) : null;
	}

	/** Lo pone el cliente: enseña u oculta el rango de la estación cuyo hangar está en esa posición. */
	public static java.util.function.Consumer<BlockPos> toggleRange = pos -> {};

	@Override
	protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
		// Con un bloque en la mano se coloca (ejes contra el hangar, por ejemplo) en vez de abrir la ventana.
		if (stack.getItem() instanceof net.minecraft.world.item.BlockItem) {
			return net.minecraft.world.InteractionResult.PASS;
		}
		if (!stack.is(dev.copperworks.registry.ModItems.COPPER_WRENCH)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (level.isClientSide()) {
			toggleRange.accept(hangarOf(state, pos));
		}
		return net.minecraft.world.InteractionResult.SUCCESS;
	}

	@Override
	protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.phys.BlockHitResult hit) {
		// Con una sola caja no se distingue qué parte se toca: toda la estación abre la ventana.
		if (level.isClientSide()) {
			return net.minecraft.world.InteractionResult.SUCCESS;
		}
		BlockPos hangar = hangarOf(state, pos);
		if (level.getBlockEntity(hangar) instanceof ChargerBlockEntity be && player instanceof net.minecraft.server.level.ServerPlayer sp) {
			sp.openMenu(new net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider<BlockPos>() {
				@Override
				public BlockPos getScreenOpeningData(net.minecraft.server.level.ServerPlayer p) {
					return pos;
				}

				@Override
				public net.minecraft.network.chat.Component getDisplayName() {
					return net.minecraft.network.chat.Component.translatable("block.copperworks.copper_charger");
				}

				@Override
				public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player p) {
					int[] selected = { 0 };
					return new ChargerMenu(id, inv, pos, be.getUpgrades(), robotData((ServerLevel) level, hangar, selected), selected);
				}
			});
		}
		return net.minecraft.world.InteractionResult.CONSUME;
	}

	/** Datos en vivo del robot elegido en las pestañas. */
	private static net.minecraft.world.inventory.ContainerData robotData(ServerLevel level, BlockPos hangar, int[] selected) {
		return new net.minecraft.world.inventory.ContainerData() {
			@Override
			public int get(int i) {
				BlockState st = level.getBlockState(hangar);
				java.util.List<BlockPos> beacons = level.getBlockEntity(hangar) instanceof ChargerBlockEntity be ? be.beacons() : java.util.List.of();
				int count = beacons.size();
				int index = Math.max(0, Math.min(selected[0], count - 1));
				dev.copperworks.entity.CleanerRobot r = count > 0 && level.getBlockEntity(beacons.get(index)) instanceof RobotBeaconBlockEntity beacon
						? beacon.robot(level) : null;
				return switch (i) {
					case ChargerMenu.DATA_BATTERY -> r == null ? 0 : r.getBattery();
					case ChargerMenu.DATA_MAX -> r == null ? dev.copperworks.entity.CleanerRobot.MAX_BATTERY : r.maxBattery();
					case ChargerMenu.DATA_POWER -> st.getBlock() instanceof ChargerBlock ? Kinetics.rpm(level, hangar) : 0;
					case ChargerMenu.DATA_ACTIVITY -> r == null ? 0 : r.displayActivity();
					case ChargerMenu.DATA_STAGE -> r == null ? 0 : r.getStage();
					case ChargerMenu.DATA_WAXED -> r != null && r.isWaxed() ? 1 : 0;
					case ChargerMenu.DATA_ROBOT -> r == null ? 0 : 1;
					case ChargerMenu.DATA_SELECTED -> index;
					case ChargerMenu.DATA_HARVESTERS, ChargerMenu.DATA_GUARDIANS, ChargerMenu.DATA_MECHANICS -> {
						RobotType wanted = i == ChargerMenu.DATA_HARVESTERS ? RobotType.HARVESTER
								: i == ChargerMenu.DATA_GUARDIANS ? RobotType.GUARDIAN : RobotType.MECHANIC;
						int mask = 0;
						for (int n = 0; n < count && n < 15; n++) {
							if (level.getBlockEntity(beacons.get(n)) instanceof RobotBeaconBlockEntity b && b.type() == wanted) {
								mask |= 1 << n;
							}
						}
						yield mask;
					}
					default -> count;
				};
			}

			@Override
			public void set(int i, int v) {
			}

			@Override
			public int getCount() {
				return ChargerMenu.DATA_COUNT;
			}
		};
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && state.getValue(PART) != Part.HANGAR) {
			BlockPos hangar = hangarOf(state, pos);
			if (level.getBlockState(hangar).is(this)) {
				level.destroyBlock(hangar, !player.isCreative(), player);
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(PART) == Part.HANGAR ? RenderShape.MODEL : RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// Una sola caja de selección para toda la estación: cada parte devuelve la misma, desplazada a su sitio.
		return OUTLINES[state.getValue(PART).ordinal()][rotation(state)];
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return solidShape(state);
	}

	private static VoxelShape solidShape(BlockState state) {
		return SHAPES[state.getValue(PART).ordinal()][rotation(state)];
	}

	private static int rotation(BlockState state) {
		return switch (state.getValue(FACING)) {
			case EAST -> 1;
			case SOUTH -> 2;
			case WEST -> 3;
			default -> 0;
		};
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0f;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	// ------------------------------------------------------------ giro

	/** Solo el hangar recibe giro: por su lado exterior (el contrario a la terminal), por detrás y por abajo. */
	@Override
	public boolean connectsTo(BlockState state, Direction side) {
		Direction facing = state.getValue(FACING);
		return switch (state.getValue(PART)) {
			case HANGAR -> side == facing.getOpposite();
			default -> false;
		};
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		scheduleCheck(level, pos);
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean movedByPiston) {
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
		Part part = state.getValue(PART);
		if (part != Part.HANGAR) {
			return;
		}
		int power = KineticNetwork.tickSync(level, pos);
				if (power > 0) {
			level.scheduleTick(pos, this, KineticNetwork.recheck(level));
		}
	}

	@Override
	public float stressPerRpm(BlockState state) {
		return 4f;
	}
}
