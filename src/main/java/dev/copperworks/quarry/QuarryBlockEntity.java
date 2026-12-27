package dev.copperworks.quarry;

import dev.copperworks.kinetic.Kinetics;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.copperworks.block.ArmBlockEntity;
import dev.copperworks.block.ConveyorBlockEntity;
import dev.copperworks.block.CrusherRecipes;
import dev.copperworks.block.Oxidation;
import dev.copperworks.entity.CleanerRobot;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.pipe.ItemPipeBlock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.copperworks.pipe.ItemPipeBlockEntity;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.registry.ModEntities;
import dev.copperworks.registry.ModGameRules;
import dev.copperworks.registry.ModItems;
import dev.copperworks.train.StationNetwork;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * La cantera. Primero levanta el marco viga a viga y después el cabezal baja la broca y vacía la zona capa a capa,
 * en zigzag, dejando lo que saca en un cofre, una tolva, una cinta o una estación.
 */
public class QuarryBlockEntity extends BlockEntity implements ExtendedMenuProvider<BlockPos> {
	/** Fases del trabajo. */
	public static final int WAITING = 0, BUILDING = 1, DIGGING = 2, DONE = 3;
	/** Qué le pasa: es lo que se lee en el panel y en las gafas. */
	public static final int NO_POWER = 0, NO_BEAMS = 1, ASSEMBLING = 2, WORKING = 3, NO_SPACE = 4, SOMEONE_BELOW = 5, FINISHED = 6;
	/** Huecos: las vigas que entran y las tres mejoras. */
	public static final int BEAM_SLOT = 0, FIRST_UPGRADE = 1, UPGRADE_SLOTS = 3;
	/** La profundidad se elige de 8 en 8; este número quiere decir hasta la roca madre. */
	public static final int DEPTH_STEP = 8;
	private static final int BUFFER_STACKS = 9;
	/** Ticks por bloque con potencia baja, media y alta. */
	/** Ticks por bloque a ritmo ×1 (32 RPM). */
	private static final int BLOCK_TICKS = 40;

	private final SimpleContainer items = new SimpleContainer(1 + UPGRADE_SLOTS) {
		@Override
		public void setChanged() {
			super.setChanged();
			QuarryBlockEntity.this.setChanged();
		}

		@Override
		public boolean stillValid(Player player) {
			return Container.stillValidBlockEntity(QuarryBlockEntity.this, player);
		}
	};
	/** Lo sacado que todavía no ha cabido en ningún sitio. */
	private final List<ItemStack> buffer = new ArrayList<>();

	/** Lo que el cañón ha lanzado y todavía va por el aire. */
	private final List<Flight> flights = new ArrayList<>();
	private int nextFlight;
	/** Solo en el cliente: lo que le queda de retroceso al tubo. */
	public int recoil;

	private int beams;
	private int markers;
	private boolean veins;
	private boolean discard;
	private int depth = 64;
	private QuarryZone zone;
	/** Con el marco empezado la zona ya no cambia. */
	private boolean locked;
	private int phase = WAITING;
	private int status = NO_POWER;
	/** Por dónde va: la viga que toca o la casilla de la excavación. */
	private int cursor;
	private int progress;
	private int powerLevel;
	private float wear;
	private BlockPos target;

	private List<BlockPos> plan;
	private boolean dirty;

	/** Solo en el cliente: dónde está dibujado el cabezal (la punta de la broca) y cuánto se ha movido y taladrado. */
	public double headX, headY, headZ, previousX, previousY, previousZ;
	public int travel, previousTravel, drilled, previousDrilled;
	private boolean headPlaced;
	/** La broca puesta, para avisar al cliente cuando cambie. */
	private boolean shownDiamond;

	public QuarryBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.QUARRY, pos, state);
	}

	/** Un objeto lanzado: desde qué casilla salió y cuánto lleva volando (negativo mientras espera su turno). */
	public static final class Flight {
		static final Codec<Flight> CODEC = RecordCodecBuilder.create(i -> i.group(
				ItemStack.CODEC.fieldOf("item").forGetter(f -> f.stack),
				BlockPos.CODEC.fieldOf("from").forGetter(f -> f.from),
				Codec.INT.fieldOf("age").forGetter(f -> f.age),
				Codec.INT.fieldOf("ticks").forGetter(f -> f.ticks),
				Codec.INT.fieldOf("id").forGetter(f -> f.id)).apply(i, Flight::new));

		public final ItemStack stack;
		public final BlockPos from;
		public int age;
		public final int ticks, id;
		private boolean fired;

		private Flight(ItemStack stack, BlockPos from, int age, int ticks, int id) {
			this.stack = stack;
			this.from = from;
			this.age = age;
			this.ticks = ticks;
			this.id = id;
		}
	}

	public List<Flight> flights() {
		return flights;
	}

	public SimpleContainer items() {
		return items;
	}

	public Direction facing() {
		return getBlockState().getValue(QuarryBlock.FACING);
	}

	public QuarryZone zone() {
		return zone != null ? zone : QuarryZone.behind(worldPosition, facing());
	}

	public boolean locked() {
		return locked;
	}

	/** Si la zona todavía sin empezar la marcan unos hitos. */
	public boolean hasMarkers() {
		return !locked && zone != null;
	}

	public int phase() {
		return phase;
	}

	public int status() {
		return status;
	}

	public int power() {
		return powerLevel;
	}

	public String statusKey() {
		return statusKey(status);
	}

	/** El final de la clave de idioma de cada estado. */
	public static String statusKey(int status) {
		return switch (status) {
			case NO_BEAMS -> "no_beams";
			case ASSEMBLING -> "building";
			case WORKING -> "working";
			case NO_SPACE -> "no_space";
			case SOMEONE_BELOW -> "someone";
			case FINISHED -> "done";
			default -> "no_power";
		};
	}

	public BlockPos target() {
		return target;
	}

	public boolean veins() {
		return veins;
	}

	public boolean discards() {
		return discard;
	}

	public int depthChoice() {
		return depth;
	}

	public int beams() {
		return beams;
	}

	public boolean has(net.minecraft.world.item.Item upgrade) {
		for (int i = 0; i < UPGRADE_SLOTS; i++) {
			if (items.getItem(FIRST_UPGRADE + i).is(upgrade)) {
				return true;
			}
		}
		return false;
	}

	/** Vigas que faltan para terminar el marco. */
	public int beamsNeeded() {
		if (level == null || phase == DIGGING || phase == DONE) {
			return 0;
		}
		List<BlockPos> frame = plan();
		int missing = 0;
		for (int i = phase == BUILDING ? cursor : 0; i < frame.size(); i++) {
			BlockPos at = frame.get(i);
			if (level.isLoaded(at) && !level.getBlockState(at).is(ModBlocks.QUARRY_FRAME) && level.getBlockState(at).canBeReplaced()) {
				missing++;
			}
		}
		return Math.max(0, missing - beams);
	}

	private List<BlockPos> plan() {
		if (plan == null) {
			plan = zone().frame(worldPosition);
		}
		return plan;
	}

	/** Cuántas capas se excavan: las tres del marco y las de debajo, sin pasar de la roca madre. */
	public int layers() {
		int lowest = level == null ? -64 : level.getMinY();
		int below = worldPosition.getY() - lowest;
		return QuarryZone.FRAME_HEIGHT + 1 + (depth <= 0 ? below : Math.min(depth, below));
	}

	public int volume() {
		QuarryZone area = zone();
		return area.width() * area.depth() * layers();
	}

	/** Por dónde va la excavación, contando casillas. */
	public int dug() {
		return phase == DIGGING ? cursor : phase == DONE ? volume() : 0;
	}

	/** La casilla número {@code index}: de arriba abajo y, en cada capa, en zigzag. */
	private BlockPos cell(int index) {
		QuarryZone area = zone();
		int width = area.width(), rows = area.depth();
		int layer = index / (width * rows);
		int inside = index % (width * rows);
		// Las capas se recorren alternando el sentido, para que el cabezal no cruce la zona en cada una.
		if (layer % 2 == 1) {
			inside = width * rows - 1 - inside;
		}
		int row = inside / width;
		int column = inside % width;
		if (row % 2 == 1) {
			column = width - 1 - column;
		}
		return new BlockPos(area.x0() + column, worldPosition.getY() + QuarryZone.FRAME_HEIGHT - layer, area.z0() + row);
	}

	// ------------------------------------------------------------ botones del panel

	public void toggleVeins() {
		veins = !veins;
		restartDig();
	}

	public void toggleDiscard() {
		discard = !discard;
		changed();
	}

	/** Más o menos hondo, de 8 en 8; pasado el fondo vuelve a ser hasta la roca madre. */
	public void changeDepth(int steps) {
		int deepest = level == null ? 128 : worldPosition.getY() - level.getMinY();
		int choice = depth <= 0 ? (deepest / DEPTH_STEP + 1) * DEPTH_STEP : depth;
		choice = Math.max(DEPTH_STEP, choice + steps * DEPTH_STEP);
		depth = choice > deepest ? 0 : choice;
		if (phase == DONE) {
			restartDig();
		}
		changed();
	}

	private void restartDig() {
		if (phase == DIGGING || phase == DONE) {
			phase = DIGGING;
			cursor = 0;
			progress = 0;
			target = null;
		}
		changed();
	}

	/** Desmonta el marco, recupera las vigas y lo monta en la zona de al lado. */
	public void nextZone() {
		if (!locked || !(level instanceof ServerLevel server)) {
			return;
		}
		beams += dismantle(server);
		zone = zone().next(facing().getOpposite());
		plan = null;
		phase = BUILDING;
		cursor = 0;
		progress = 0;
		target = null;
		changed();
	}

	/** Repasa las uniones de las vigas puestas (las de mundos anteriores no llegaban al suelo). */
	private void tidyFrame(ServerLevel server) {
		if (!locked) {
			return;
		}
		for (BlockPos at : plan()) {
			if (!server.isLoaded(at)) {
				continue;
			}
			BlockState there = server.getBlockState(at);
			if (there.getBlock() instanceof QuarryFrameBlock beam) {
				BlockState joined = beam.joined(server, at, there);
				if (joined != there) {
					server.setBlock(at, joined, Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	/** Quita las vigas puestas y dice cuántas eran. */
	private int dismantle(ServerLevel server) {
		int removed = 0;
		for (BlockPos at : plan()) {
			if (server.getBlockState(at).is(ModBlocks.QUARRY_FRAME)) {
				server.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				removed++;
			}
		}
		return removed;
	}

	// ------------------------------------------------------------ trabajo

	public static void serverTick(Level level, BlockPos pos, BlockState state, QuarryBlockEntity quarry) {
		ServerLevel server = (ServerLevel) level;
		long time = level.getGameTime();
		if (time % 10 == 0) {
			int power = KineticNetwork.tickSync(level, pos);
			if (power != quarry.powerLevel) {
				quarry.powerLevel = power;
				quarry.changed();
			}
		}
		quarry.takeBeams();
		if (time % 10 == 5) {
			quarry.flush(server);
		}
		if (time % 100 == 7) {
			quarry.tidyFrame(server);
		}
		quarry.land(server);
		int before = quarry.status;
		quarry.work(server);
		if (quarry.status != before) {
			quarry.changed();
		}
		if (time % 20 == 0) {
			quarry.keepLoaded(server);
		}
		quarry.light(server);
		if (quarry.shownDiamond != quarry.has(ModItems.DIAMOND_BIT)) {
			quarry.shownDiamond = !quarry.shownDiamond;
			quarry.changed();
		}
		if (quarry.dirty && time % 4 == 0) {
			quarry.dirty = false;
			server.sendBlockUpdated(pos, quarry.getBlockState(), quarry.getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private void changed() {
		dirty = true;
		setChanged();
	}

	/** Las vigas del hueco pasan al almacén, solo las que hacen falta. */
	private void takeBeams() {
		ItemStack stack = items.getItem(BEAM_SLOT);
		if (stack.isEmpty() || level.getGameTime() % 5 != 0) {
			return;
		}
		int wanted = Math.min(beamsNeeded(), stack.getCount());
		if (wanted > 0) {
			beams += wanted;
			stack.shrink(wanted);
			items.setChanged();
			changed();
		}
	}

	private void work(ServerLevel level) {
		if (!locked) {
			resolveZone(level);
		}
		if (phase == DONE) {
			status = FINISHED;
			return;
		}
		if (powerLevel <= 0) {
			status = NO_POWER;
			return;
		}
		switch (phase) {
			case WAITING -> {
				if (beams <= 0) {
					status = NO_BEAMS;
					return;
				}
				lock(level);
			}
			case BUILDING -> build(level);
			default -> dig(level);
		}
	}

	/** La zona que marquen los hitos de al lado; sin hitos, la de por defecto. */
	private void resolveZone(ServerLevel level) {
		if (level.getGameTime() % 20 != 0) {
			return;
		}
		QuarryZone found = null;
		for (QuarryMarkerBlockEntity marker : nearbyMarkers(level)) {
			QuarryZone marked = marker.zone();
			if (marked != null && marker.getBlockPos().getY() == worldPosition.getY() && marked.borders(worldPosition)) {
				found = marked;
				break;
			}
		}
		if (!java.util.Objects.equals(found, zone)) {
			zone = found;
			plan = null;
			changed();
		}
	}

	private List<QuarryMarkerBlockEntity> nearbyMarkers(ServerLevel level) {
		List<QuarryMarkerBlockEntity> found = new ArrayList<>();
		ChunkPos here = ChunkPos.containing(worldPosition);
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				var chunk = level.getChunkSource().getChunkNow(here.x() + x, here.z() + z);
				if (chunk == null) {
					continue;
				}
				for (BlockEntity entity : chunk.getBlockEntities().values()) {
					if (entity instanceof QuarryMarkerBlockEntity marker) {
						found.add(marker);
					}
				}
			}
		}
		return found;
	}

	/** Empieza a montar: la zona queda fija y los hitos se guardan dentro de la cantera. */
	private void lock(ServerLevel level) {
		zone = zone();
		locked = true;
		for (QuarryMarkerBlockEntity marker : nearbyMarkers(level)) {
			if (zone.equals(marker.zone())) {
				level.setBlock(marker.getBlockPos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				markers++;
			}
		}
		phase = BUILDING;
		cursor = 0;
		plan = null;
		changed();
	}

	private void build(ServerLevel level) {
		status = ASSEMBLING;
		if (level.getGameTime() % Math.max(1, Math.round(8 / Math.max(0.5f, Kinetics.pace(this)))) != 0) {
			return;
		}
		List<BlockPos> frame = plan();
		while (cursor < frame.size()) {
			BlockPos at = frame.get(cursor);
			if (!level.isLoaded(at)) {
				return;
			}
			BlockState there = level.getBlockState(at);
			if (there.is(ModBlocks.QUARRY_FRAME) || !there.canBeReplaced()) {
				cursor++;
				continue;
			}
			if (beams <= 0) {
				status = NO_BEAMS;
				return;
			}
			beams--;
			cursor++;
			level.setBlock(at, ((QuarryFrameBlock) ModBlocks.QUARRY_FRAME).at(level, at), Block.UPDATE_ALL);
			level.playSound(null, at, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 0.6f, 0.9f + level.getRandom().nextFloat() * 0.3f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 5, 0.25, 0.25, 0.25, 0.08);
			level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 1, 0.15, 0.15, 0.15, 0.01);
			changed();
			return;
		}
		phase = DIGGING;
		cursor = 0;
		progress = 0;
		target = null;
		changed();
	}

	private void dig(ServerLevel level) {
		// Si alguien ha quitado una viga, primero se repone.
		if (level.getGameTime() % 100 == 0) {
			measureWear(level);
			for (BlockPos at : plan()) {
				if (level.isLoaded(at) && level.getBlockState(at).canBeReplaced()) {
					phase = BUILDING;
					cursor = 0;
					return;
				}
			}
		}
		if (buffer.size() >= BUFFER_STACKS) {
			status = NO_SPACE;
			return;
		}
		status = WORKING;
		if (target == null && !advance(level)) {
			return;
		}
		if (!level.isLoaded(target)) {
			return;
		}
		if (!diggable(level, target)) {
			target = null;
			cursor++;
			return;
		}
		if (someoneBelow(level, target)) {
			status = SOMEONE_BELOW;
			return;
		}
		BlockState state = level.getBlockState(target);
		if (++progress < ticksFor(state, level, target)) {
			if (level.getGameTime() % 4 == 0 && !(state.getBlock() instanceof LiquidBlock)) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5,
						4, 0.25, 0.1, 0.25, 0.05);
				level.playSound(null, target, state.getSoundType().getHitSound(), SoundSource.BLOCKS, 0.5f, 0.6f);
			}
			return;
		}
		mine(level, target, state);
		progress = 0;
		target = null;
		cursor++;
		changed();
	}

	/** Busca la siguiente casilla con algo que sacar; falso si ya no queda (o si hay que seguir en otro tick). */
	private boolean advance(ServerLevel level) {
		int end = volume();
		for (int scanned = 0; scanned < 1024 && cursor < end; scanned++, cursor++) {
			BlockPos at = cell(cursor);
			if (!level.isLoaded(at)) {
				return false;
			}
			if (diggable(level, at)) {
				target = at;
				changed();
				return true;
			}
		}
		if (cursor >= end) {
			phase = DONE;
			status = FINISHED;
			level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.8f, 1.4f);
		}
		changed();
		return false;
	}

	/** Ni aire, ni la roca madre, ni nada con contenido o de una máquina. */
	private boolean diggable(ServerLevel level, BlockPos at) {
		BlockState state = level.getBlockState(at);
		if (state.isAir()) {
			return false;
		}
		if (state.getBlock() instanceof LiquidBlock) {
			// En modo vetas no hace falta tapar nada: no se abre un hoyo.
			return !veins;
		}
		if (state.getDestroySpeed(level, at) < 0 || state.hasBlockEntity() || state.getBlock() instanceof KineticBlock
				|| state.getBlock() instanceof QuarryFrameBlock) {
			return false;
		}
		if (state.is(BlockTags.NEEDS_DIAMOND_TOOL) && !has(ModItems.DIAMOND_BIT)) {
			return false;
		}
		return !veins || state.is(ConventionalBlockTags.ORES) || state.is(Blocks.ANCIENT_DEBRIS);
	}

	/** Un jugador o un robot bajo el cabezal: se espera a que se aparte. */
	private boolean someoneBelow(ServerLevel level, BlockPos at) {
		AABB column = new AABB(at.getX(), at.getY(), at.getZ(), at.getX() + 1, worldPosition.getY() + QuarryZone.FRAME_HEIGHT + 1, at.getZ() + 1);
		return !level.getEntitiesOfClass(LivingEntity.class, column, who -> who instanceof Player player && !player.isSpectator()
				|| who instanceof CleanerRobot).isEmpty();
	}

	private int ticksFor(BlockState state, ServerLevel level, BlockPos at) {
		float ticks = BLOCK_TICKS / Math.max(0.5f, Kinetics.pace(this));
		if (state.getBlock() instanceof LiquidBlock) {
			return Math.max(1, (int) (ticks / 2));
		}
		if (state.getDestroySpeed(level, at) > 20f) {
			ticks *= 4;
		}
		if (has(ModItems.DIAMOND_BIT)) {
			ticks /= 1.5f;
		}
		return Math.max(1, Math.round(ticks * (1f + 0.25f * wear)));
	}

	/** Óxido medio del marco (0 a 3): con él viejo el cabezal va más despacio. */
	private void measureWear(ServerLevel level) {
		int total = 0, count = 0;
		for (BlockPos at : plan()) {
			BlockState state = level.isLoaded(at) ? level.getBlockState(at) : null;
			if (state != null && state.getBlock() instanceof QuarryFrameBlock) {
				total += state.getValue(Oxidation.STAGE);
				count++;
			}
		}
		wear = count == 0 ? 0f : (float) total / count;
	}

	private ItemStack tool(ServerLevel level) {
		ItemStack tool = new ItemStack(has(ModItems.DIAMOND_BIT) ? Items.DIAMOND_PICKAXE : Items.IRON_PICKAXE);
		if (has(ModItems.SILK_BIT)) {
			tool.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
		}
		return tool;
	}

	private void mine(ServerLevel level, BlockPos at, BlockState state) {
		if (state.getBlock() instanceof LiquidBlock) {
			cap(level, at);
			return;
		}
		List<ItemStack> drops = Block.getDrops(state, level, at, null, null, tool(level));
		level.destroyBlock(at, false);
		// Lo que estaba bajo el agua la deja detrás: también se tapa.
		if (!veins && level.getBlockState(at).getBlock() instanceof LiquidBlock) {
			cap(level, at);
		}
		seal(level, at);
		boolean crush = has(ModItems.QUARRY_CRUSHER);
		int shots = 0;
		for (ItemStack drop : drops) {
			if (crush) {
				CrusherRecipes.Result result = mineral(drop) ? CrusherRecipes.get(drop) : null;
				if (result != null) {
					ItemStack crushed = ItemStack.EMPTY;
					for (int i = 0; i < drop.getCount(); i++) {
						ItemStack one = result.roll(level.getRandom());
						if (crushed.isEmpty()) {
							crushed = one;
						} else {
							crushed.grow(one.getCount());
						}
					}
					drop = crushed;
				}
			}
			if (discard && rubble(drop)) {
				continue;
			}
			if (!drop.isEmpty()) {
				launch(at, drop, shots++);
			}
		}
	}

	/** El cañón lanza el objeto al embudo desde donde está el carro. */
	private void launch(BlockPos at, ItemStack stack, int turn) {
		BlockPos column = new BlockPos(at.getX(), worldPosition.getY(), at.getZ());
		int ticks = QuarryCannon.ticks(at.getX() - worldPosition.getX() + 0.5, at.getZ() - worldPosition.getZ() + 0.5);
		flights.add(new Flight(stack, column, -4 * turn, ticks, nextFlight++));
	}

	/** Lo que llega al embudo entra en la cantera y sigue por la salida. */
	private void land(ServerLevel level) {
		for (int i = 0; i < flights.size(); i++) {
			Flight flight = flights.get(i);
			if (++flight.age >= flight.ticks) {
				flights.remove(i--);
				ItemStack left = push(level, flight.stack.copy());
				if (!left.isEmpty()) {
					buffer.add(left);
				}
				setChanged();
			}
		}
	}

	/** El triturador de la cantera solo toca los minerales: la piedra sale como está. */
	private static boolean mineral(ItemStack stack) {
		return stack.is(Items.RAW_IRON) || stack.is(Items.RAW_COPPER) || stack.is(Items.RAW_GOLD) || stack.is(Items.IRON_ORE)
				|| stack.is(Items.DEEPSLATE_IRON_ORE) || stack.is(Items.COPPER_ORE) || stack.is(Items.DEEPSLATE_COPPER_ORE)
				|| stack.is(Items.GOLD_ORE) || stack.is(Items.DEEPSLATE_GOLD_ORE);
	}

	private static boolean rubble(ItemStack stack) {
		return stack.is(Items.COBBLESTONE) || stack.is(Items.STONE) || stack.is(Items.COBBLED_DEEPSLATE) || stack.is(Items.DEEPSLATE)
				|| stack.is(Items.DIRT) || stack.is(Items.COARSE_DIRT) || stack.is(Items.GRASS_BLOCK) || stack.is(Items.GRAVEL)
				|| stack.is(Items.GRANITE) || stack.is(Items.DIORITE) || stack.is(Items.ANDESITE) || stack.is(Items.TUFF)
				|| stack.is(Items.NETHERRACK);
	}

	/** El agua y la lava que asomen por las paredes o el fondo se tapan con roca. */
	private void seal(ServerLevel level, BlockPos at) {
		if (veins) {
			return;
		}
		for (Direction side : Direction.values()) {
			if (side == Direction.UP) {
				continue;
			}
			BlockPos next = at.relative(side);
			if (level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof LiquidBlock
					&& (side == Direction.DOWN || !zone().contains(next.getX(), next.getZ()))) {
				cap(level, next);
			}
		}
	}

	private void cap(ServerLevel level, BlockPos at) {
		level.setBlock(at, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
		level.playSound(null, at, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.5f, 0.8f);
	}

	// ------------------------------------------------------------ salida

	private void flush(ServerLevel level) {
		if (buffer.isEmpty()) {
			return;
		}
		for (int i = buffer.size() - 1; i >= 0; i--) {
			ItemStack left = push(level, buffer.get(i));
			if (left.isEmpty()) {
				buffer.remove(i);
			} else {
				buffer.set(i, left);
			}
		}
		setChanged();
	}

	/** Deja lo sacado en lo que tenga pegado y devuelve lo que no quepa. */
	private ItemStack push(ServerLevel level, ItemStack stack) {
		for (Direction side : Direction.values()) {
			BlockPos next = worldPosition.relative(side);
			// Por arriba está el embudo: ahí solo entra.
			if (side == Direction.UP || !level.isLoaded(next) || stack.isEmpty()) {
				continue;
			}
			if (level.getBlockEntity(next) instanceof ItemPipeBlockEntity pipe) {
				// Por las tuberías solo sale por la boca de abajo.
				if (side == Direction.DOWN && pipe.insert(stack, Direction.UP)) {
					return ItemStack.EMPTY;
				}
				continue;
			}
			if (level.getBlockEntity(next) instanceof ConveyorBlockEntity belt) {
				if (belt.place(stack.copy(), 0.5f, 0f, false)) {
					return ItemStack.EMPTY;
				}
				continue;
			}
			Container container = ArmBlockEntity.containerAt(level, next);
			if (container != null) {
				stack = HopperBlockEntity.addItem(null, container, stack, side.getOpposite());
			}
			// Pegada al suelo de una estación, llega a sus cofres.
			if (StationNetwork.piece(level, next)) {
				stack = pushToStation(level, next, stack);
			}
		}
		return stack;
	}

	/** A los cofres y tolvas de la estación que tiene al lado. */
	private ItemStack pushToStation(ServerLevel level, BlockPos piece, ItemStack stack) {
		BlockPos core = stack.isEmpty() ? null : StationNetwork.core(level, piece);
		if (core == null) {
			return stack;
		}
		for (var touching : StationNetwork.around(level, core).entrySet()) {
			BlockPos pos = touching.getKey();
			if (stack.isEmpty()) {
				break;
			}
			Container container = HopperBlockEntity.getContainerAt(level, pos);
			if (container != null) {
				stack = HopperBlockEntity.addItem(null, container, stack, touching.getValue().getOpposite());
			}
		}
		return stack;
	}

	// ------------------------------------------------------------ chunks, luz y rotura

	/** Mientras trabaja mantiene cargados su zona, su sitio y lo que le da giro. */
	private void keepLoaded(ServerLevel level) {
		if (powerLevel <= 0 || phase != BUILDING && phase != DIGGING || !level.getGameRules().get(ModGameRules.QUARRY_LOADS_CHUNKS)) {
			return;
		}
		Set<ChunkPos> chunks = new HashSet<>();
		chunks.add(ChunkPos.containing(worldPosition));
		QuarryZone area = zone();
		for (int x = area.x0() >> 4; x <= area.x1() >> 4; x++) {
			for (int z = area.z0() >> 4; z <= area.z1() >> 4; z++) {
				chunks.add(new ChunkPos(x, z));
			}
		}
		int extra = 0;
		for (BlockPos part : KineticNetwork.analyze(level, worldPosition).rpm().keySet()) {
			if (extra < 4 && chunks.add(ChunkPos.containing(part))) {
				extra++;
			}
		}
		// Y las tuberías por las que salen las cosas, para que no se queden a medias.
		int piped = 0;
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		Set<BlockPos> seen = new HashSet<>();
		open.add(worldPosition);
		while (!open.isEmpty() && seen.size() < 128) {
			BlockPos from = open.poll();
			for (Direction side : Direction.values()) {
				BlockPos next = from.relative(side);
				if (level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof ItemPipeBlock && seen.add(next)) {
					open.add(next);
					if (piped < 4 && chunks.add(ChunkPos.containing(next))) {
						piped++;
					}
				}
			}
		}
		for (ChunkPos chunk : chunks) {
			level.getChunkSource().addTicketWithRadius(ModEntities.QUARRY_TICKET, chunk, 2);
		}
	}

	private void light(ServerLevel level) {
		int lamp = powerLevel <= 0 ? 0 : status == ASSEMBLING ? 1 : status == WORKING ? 2 : 3;
		BlockState state = getBlockState();
		if (state.getValue(QuarryBlock.LAMP) != lamp) {
			level.setBlock(worldPosition, state.setValue(QuarryBlock.LAMP, lamp), Block.UPDATE_ALL);
		}
	}

	/** Al romperla se desmonta el marco y sale todo lo que guardaba. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (!(level instanceof ServerLevel server)) {
			return;
		}
		int back = beams + (locked ? dismantle(server) : 0);
		beams = 0;
		while (back > 0) {
			int count = Math.min(64, back);
			Block.popResource(server, pos, new ItemStack(ModItems.QUARRY_BEAM, count));
			back -= count;
		}
		if (markers > 0) {
			Block.popResource(server, pos, new ItemStack(ModBlocks.QUARRY_MARKER, markers));
			markers = 0;
		}
		buffer.forEach(stack -> Block.popResource(server, pos, stack));
		buffer.clear();
		flights.forEach(flight -> Block.popResource(server, pos, flight.stack));
		flights.clear();
		Containers.dropContents(server, pos, items);
	}

	// ------------------------------------------------------------ dibujo (cliente)

	public static void clientTick(Level level, BlockPos pos, BlockState state, QuarryBlockEntity quarry) {
		quarry.previousTravel = quarry.travel;
		quarry.previousDrilled = quarry.drilled;
		quarry.fly(level);
		if (quarry.status == WORKING) {
			quarry.drilled++;
		}
		quarry.previousX = quarry.headX;
		quarry.previousY = quarry.headY;
		quarry.previousZ = quarry.headZ;
		if (quarry.phase != DIGGING) {
			// En reposo se recoge hasta dejar un solo tramo de tubo.
			quarry.headY = approach(quarry.headY, pos.getY() + REST_TIP);
		} else if (quarry.target != null) {
			double x = quarry.target.getX() + 0.5, z = quarry.target.getZ() + 0.5;
			quarry.headX = approach(quarry.headX, x);
			quarry.headZ = approach(quarry.headZ, z);
			// Primero llega encima y después baja la broca; nunca más arriba de lo que deja el cabezal.
			boolean above = Math.abs(quarry.headX - x) < 0.6 && Math.abs(quarry.headZ - z) < 0.6;
			double wanted = above ? quarry.target.getY() + 0.6 : Math.max(quarry.headY, quarry.target.getY() + 1.0);
			quarry.headY = approach(quarry.headY, Math.min(wanted, pos.getY() + HIGHEST_TIP));
		}
		if (Math.abs(quarry.headX - quarry.previousX) > 0.01 || Math.abs(quarry.headZ - quarry.previousZ) > 0.01
				|| Math.abs(quarry.headY - quarry.previousY) > 0.01) {
			quarry.travel++;
			if (quarry.travel % 6 == 0) {
				level.playLocalSound(quarry.headX, pos.getY() + QuarryZone.FRAME_HEIGHT + 0.5, quarry.headZ, SoundEvents.CHAIN_STEP,
						SoundSource.BLOCKS, 0.4f, 0.8f, false);
			}
		}
	}

	/** Alturas de la punta de la broca sobre la cantera: recogida y lo más alto que sube. */
	/** El vuelo en el cliente: fogonazo y retroceso al salir, y un tintineo al caer en el embudo. */
	private void fly(Level level) {
		if (recoil > 0) {
			recoil--;
		}
		for (int i = 0; i < flights.size(); i++) {
			Flight flight = flights.get(i);
			if (!flight.fired && flight.age >= 0) {
				flight.fired = true;
				recoil = 8;
				double x = flight.from.getX() - worldPosition.getX() + 0.5, z = flight.from.getZ() - worldPosition.getZ() + 0.5;
				Vec3 mouth = QuarryCannon.muzzle(x, z).add(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
				for (int puff = 0; puff < 4; puff++) {
					level.addParticle(ParticleTypes.SMOKE, mouth.x, mouth.y, mouth.z, (level.getRandom().nextDouble() - 0.5) * 0.04, 0.03,
							(level.getRandom().nextDouble() - 0.5) * 0.04);
				}
				level.playLocalSound(mouth.x, mouth.y, mouth.z, SoundEvents.DISPENSER_LAUNCH, SoundSource.BLOCKS, 0.5f,
						0.8f + level.getRandom().nextFloat() * 0.2f, false);
			}
			if (++flight.age >= flight.ticks) {
				flights.remove(i--);
				level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5,
						SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.3f, 0.7f + level.getRandom().nextFloat() * 0.3f, false);
			}
		}
	}

	private static final double REST_TIP = 0.25, HIGHEST_TIP = 1.25;

	private static double approach(double from, double to) {
		double step = Math.max(0.12, Math.abs(to - from) * 0.25);
		return Math.abs(to - from) <= step ? to : from + Math.signum(to - from) * step;
	}

	// ------------------------------------------------------------ guardado y red

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = saveCustomOnly(registries);
		tag.putInt("Power", powerLevel);
		tag.putInt("Status", status);
		return tag;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		beams = input.getIntOr("Beams", 0);
		markers = input.getIntOr("Markers", 0);
		veins = input.getBooleanOr("Veins", false);
		discard = input.getBooleanOr("Discard", false);
		depth = input.getIntOr("Depth", 64);
		zone = QuarryZone.load(input);
		plan = null;
		locked = input.getBooleanOr("Locked", false);
		phase = input.getIntOr("Phase", WAITING);
		status = input.getIntOr("Status", NO_POWER);
		cursor = input.getIntOr("Cursor", 0);
		powerLevel = input.getIntOr("Power", 0);
		target = input.read("Target", BlockPos.CODEC).orElse(null);
		items.clearContent();
		net.minecraft.core.NonNullList<ItemStack> slots = net.minecraft.core.NonNullList.withSize(items.getContainerSize(), ItemStack.EMPTY);
		net.minecraft.world.ContainerHelper.loadAllItems(input, slots);
		for (int i = 0; i < slots.size(); i++) {
			items.getItems().set(i, slots.get(i));
		}
		buffer.clear();
		input.listOrEmpty("Buffer", ItemStack.CODEC).forEach(buffer::add);
		loadFlights(input);
		// La primera vez que llega al cliente, el cabezal aparece en su sitio en vez de viajar hasta él.
		if (!headPlaced) {
			headPlaced = true;
			QuarryZone area = zone();
			headX = previousX = target != null ? target.getX() + 0.5 : area.x0() + 0.5;
			headZ = previousZ = target != null ? target.getZ() + 0.5 : area.z0() + 0.5;
			headY = previousY = worldPosition.getY() + (target != null ? Math.min(HIGHEST_TIP, target.getY() + 0.6 - worldPosition.getY()) : REST_TIP);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Beams", beams);
		output.putInt("Markers", markers);
		output.putBoolean("Veins", veins);
		output.putBoolean("Discard", discard);
		output.putInt("Depth", depth);
		if (zone != null) {
			zone.save(output);
		}
		output.putBoolean("Locked", locked);
		output.putInt("Phase", phase);
		output.putInt("Cursor", cursor);
		if (target != null) {
			output.store("Target", BlockPos.CODEC, target);
		}
		net.minecraft.world.ContainerHelper.saveAllItems(output, items.getItems());
		ValueOutput.TypedOutputList<ItemStack> list = output.list("Buffer", ItemStack.CODEC);
		buffer.forEach(list::add);
		ValueOutput.TypedOutputList<Flight> flying = output.list("Flights", Flight.CODEC);
		flights.forEach(flying::add);
	}

	private void loadFlights(ValueInput input) {
		boolean client = level != null && level.isClientSide();
		if (!client) {
			flights.clear();
			input.listOrEmpty("Flights", Flight.CODEC).forEach(flights::add);
			flights.forEach(flight -> nextFlight = Math.max(nextFlight, flight.id + 1));
			return;
		}
		// En el cliente los que ya vuelan siguen a su ritmo: solo se añaden los recién lanzados.
		for (Flight flight : input.listOrEmpty("Flights", Flight.CODEC)) {
			if (flight.age <= 8 && flights.stream().noneMatch(other -> other.id == flight.id)) {
				flights.add(flight);
			}
		}
	}

	// ------------------------------------------------------------ panel

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return worldPosition;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.copperworks.copper_quarry");
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new QuarryMenu(id, inventory, worldPosition);
	}
}
