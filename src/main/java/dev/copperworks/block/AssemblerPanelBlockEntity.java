package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import java.util.ArrayList;
import java.util.List;

import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.registry.ModComponents;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * El cerebro de la máquina. Coge de la cinta del medio (y de cofres pegados a las cintas de los extremos) lo que pide el
 * plano activo; lo que sirve para alguno de los planos puestos lo guarda en su almacén, y lo demás sigue su camino.
 * Cuando lo tiene todo, los brazos montan la pieza y la dejan en la cinta.
 */
public class AssemblerPanelBlockEntity extends BlockEntity implements Container, ExtendedMenuProvider<BlockPos> {
	public static final int PLANS = 4;
	/** Huecos del almacén de materiales; van detrás de las ranuras de los planos. */
	public static final int STORE = 9;
	public static final int MAX_QUANTITY = 999;
	/** Lo que tarda la pinza en coger algo de la cinta y ponerlo (su animación). */
	public static final int PICK_TICKS = 52;
	/** Cuánto mide, en píxeles, la pieza que cuelga del imán. */
	public static final float PIECE_SIZE = 6.4f;
	/** En cuántas capas se va formando. */
	private static final int LAYERS = 12;
	/** Duración aproximada de una pasada de los brazos mientras montan. */
	private static final float CYCLE_TICKS = 54f;
	/** Dónde se deja la pieza terminada (0 = principio de la cinta del medio, 1 = final). */
	private static final float OUTPUT_AT = 0.6f;

	private final NonNullList<ItemStack> plans = NonNullList.withSize(PLANS, ItemStack.EMPTY);
	/** Lo ya recogido para la pieza en curso. */
	private final List<ItemStack> buffer = new ArrayList<>();
	/** Materiales guardados para más adelante: como mucho un montón de cada uno. */
	private final NonNullList<ItemStack> store = NonNullList.withSize(STORE, ItemStack.EMPTY);
	/** Dónde está el cofre que puso la máquina, o null. */
	private BlockPos chest;
	/** La pinza lleva lo último al cofre, no a la pieza. */
	private boolean pickToStore;
	/** Cuándo se cogió la última parte de la pieza en curso: no se monta hasta que la pinza la ponga. */
	private long partPickAt = -1000;
	private int selected;
	private int quantity = 1;
	private boolean endless;
	private boolean running;
	private int produced;
	private float progress;
	/** El resultado para el que se ha recogido lo que hay guardado. */
	private Identifier building;

	/** Cuándo se montó la máquina y cuándo cogió la pinza lo último (para las animaciones). */
	private long formedAt = -1000;
	private long pickAt = -1000;
	private ItemStack picked = ItemStack.EMPTY;
	/** En el cliente: cuánto de la pieza está ya formado (0 a 1), suavizado. */
	private float built;
	private float previousBuilt;
	/** En el cliente: cuándo llegó el último aviso del servidor. */
	private long receivedAt;

	/** En el cliente: qué pide el plano activo y qué sale. */
	private final List<ItemStack> shownNeed = new ArrayList<>();
	private ItemStack shownResult = ItemStack.EMPTY;

	public AssemblerPanelBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ASSEMBLER, pos, state);
	}

	// --- Lo que consulta el panel ---

	public int selected() {
		return selected;
	}

	public int quantity() {
		return quantity;
	}

	public boolean endless() {
		return endless;
	}

	public boolean running() {
		return running;
	}

	public int produced() {
		return produced;
	}

	public float progress() {
		return progress;
	}

	public AssemblerRecipes.Recipe recipe() {
		ItemStack plan = plans.get(selected);
		return plan.is(ModItems.BLUEPRINT) ? AssemblerRecipes.forResult(plan.get(ModComponents.BLUEPRINT)) : null;
	}

	/** Cuánto hay recogido de este ingrediente. */
	public int stored(AssemblerRecipes.Part part) {
		int count = 0;
		for (ItemStack stack : buffer) {
			if (part.matches(stack)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	public List<ItemStack> shownNeed() {
		return shownNeed;
	}

	public ItemStack shownResult() {
		return shownResult;
	}

	// --- Botones ---

	/** 0-3 elige plano, 4/5 resta o suma 1, 6 sin fin, 7 fabricar o parar, 8/9 resta o suma 8. */
	public boolean press(int id) {
		if (id >= 0 && id < PLANS) {
			if (selected != id) {
				selected = id;
				stop();
				produced = 0;
			}
		} else if (id == 4 || id == 8) {
			quantity = Math.max(1, quantity - (id == 4 ? 1 : 8));
		} else if (id == 5 || id == 9) {
			quantity = Math.min(MAX_QUANTITY, quantity == 1 && id == 9 ? 8 : quantity + (id == 5 ? 1 : 8));
		} else if (id == 6) {
			endless = !endless;
		} else if (id == 7) {
			if (running) {
				stop();
			} else if (recipe() != null) {
				running = true;
				produced = 0;
			}
		} else {
			return false;
		}
		changed();
		return true;
	}

	/** Para y guarda lo que se había recogido. */
	private void stop() {
		running = false;
		progress = 0;
		giveBack();
	}

	private void giveBack() {
		if (level != null) {
			for (ItemStack stack : buffer) {
				// Lo que no quepa en el almacén sale por arriba.
				stack.shrink(insert(stack, stack.getCount()));
				if (!stack.isEmpty()) {
					Block.popResource(level, worldPosition.above(), stack);
				}
			}
		}
		buffer.clear();
		building = null;
	}

	// --- Trabajo ---

	public static void serverTick(Level level, BlockPos pos, BlockState state, AssemblerPanelBlockEntity be) {
		long time = level.getGameTime();
		AssemblerStructure machine = AssemblerStructure.find(level, pos, null);
		if (state.getValue(AssemblerPanelBlock.FORMED) != (machine != null)) {
			state = state.setValue(AssemblerPanelBlock.FORMED, machine != null);
			level.setBlock(pos, state, Block.UPDATE_ALL);
			KineticNetwork.sync(level, pos);
			AssemblerPanelBlock.resync(level, pos);
			be.formedAt = time;
			be.changed();
			if (machine != null) {
				level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5f, 1.6f);
				((ServerLevel) level).sendParticles(ParticleTypes.WAX_ON, machine.middle().getX() + 0.5, machine.middle().getY() + 0.8,
						machine.middle().getZ() + 0.5, 20, 0.8, 0.3, 0.8, 0.02);
			}
		} else if (time % 10 == 0) {
			KineticNetwork.sync(level, pos);
		}
		state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof AssemblerPanelBlock)) {
			return;
		}
		if (machine == null) {
			be.removeChest();
			return;
		}
		be.keepChest(level, machine, state);
		// Cada brazo apunta a esta terminal: el de la izquierda (según avanza la cinta) suelda y el otro lleva la pinza.
		link(level, machine.left(), pos, true);
		link(level, machine.right(), pos, false);
		float power = Kinetics.pace(be);
		AssemblerRecipes.Recipe recipe = be.recipe();
		if (be.running && recipe == null) {
			be.stop();
			be.changed();
		}
		if (!be.running || power == 0) {
			return;
		}
		Identifier target = be.plans.get(be.selected).get(ModComponents.BLUEPRINT);
		if (be.building != null && !be.building.equals(target)) {
			be.giveBack();
		}
		be.building = target;
		be.takeFromStore(recipe);
		be.takeFromBelt(level, machine, recipe);
		if (time % 10 == 0) {
			be.takeFromChests(level, machine, recipe);
		}
		// Primero acaba de poner lo que lleva la pinza.
		if (be.missing(recipe) || time - be.partPickAt < PICK_TICKS) {
			return;
		}
		if (be.progress < recipe.time()) {
			be.progress = Math.min(recipe.time(), be.progress + power);
			if (time % 4 == 0 || be.progress >= recipe.time()) {
				be.changed();
			} else {
				be.setChanged();
			}
			return;
		}
		if (level.getBlockEntity(machine.middle()) instanceof ConveyorBlockEntity belt && belt.add(be.inherit(recipe.output()), OUTPUT_AT, 0f)) {
			be.buffer.clear();
			be.building = null;
			be.progress = 0;
			be.produced += recipe.result().count();
			if (!be.endless && be.produced >= be.quantity) {
				be.running = false;
			}
			level.playSound(null, machine.middle(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3f, 1.5f);
			be.changed();
		}
	}

	// --- El cofre ---

	public BlockPos chest() {
		return chest;
	}

	/** La pinza está llevando algo al cofre. */
	public boolean pickToStore() {
		return pickToStore && chest != null;
	}

	/** Pone el cofre si hay sitio y lo mantiene con el mismo óxido que la terminal. */
	private void keepChest(Level level, AssemblerStructure machine, BlockState panel) {
		var wanted = ModBlocks.ASSEMBLER_CHEST.defaultBlockState()
				.setValue(AssemblerChestBlock.FACING, machine.facing().getCounterClockWise())
				.setValue(Oxidation.STAGE, panel.getValue(Oxidation.STAGE))
				.setValue(Oxidation.WAXED, panel.getValue(Oxidation.WAXED));
		if (chest != null && machine.chestSpots().contains(chest)) {
			BlockState there = level.getBlockState(chest);
			if (there == wanted) {
				return;
			}
			if (there.is(ModBlocks.ASSEMBLER_CHEST) || free(there)) {
				level.setBlock(chest, wanted, Block.UPDATE_ALL);
				return;
			}
		}
		removeChest();
		for (BlockPos spot : machine.chestSpots()) {
			if (free(level.getBlockState(spot))) {
				level.setBlock(spot, wanted, Block.UPDATE_ALL);
				chest = spot;
				changed();
				return;
			}
		}
	}

	/** Aire, hierba y cosas así; nunca agua ni lava. */
	private static boolean free(BlockState state) {
		return state.canBeReplaced() && state.getFluidState().isEmpty();
	}

	private void removeChest() {
		if (level != null && chest != null) {
			if (level.getBlockState(chest).is(ModBlocks.ASSEMBLER_CHEST)) {
				level.removeBlock(chest, false);
			}
			chest = null;
			changed();
		}
	}

	private int lacking(AssemblerRecipes.Part part) {
		return part.count() - stored(part);
	}

	public boolean missing(AssemblerRecipes.Recipe recipe) {
		return recipe.ingredients().stream().anyMatch(part -> lacking(part) > 0);
	}

	/** La armadura del Caballero se queda con los encantamientos y el nombre de la pieza de netherita que gasta. */
	private ItemStack inherit(ItemStack result) {
		if (result.getItem() instanceof dev.copperworks.item.KnightArmorItem) {
			for (ItemStack used : buffer) {
				if (used.has(net.minecraft.core.component.DataComponents.EQUIPPABLE)) {
					for (var type : java.util.List.of(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
							net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.core.component.DataComponents.TRIM)) {
						copy(used, result, type);
					}
				}
			}
		}
		return result;
	}

	private static <T> void copy(ItemStack from, ItemStack to, net.minecraft.core.component.DataComponentType<T> type) {
		T value = from.get(type);
		if (value != null) {
			to.set(type, value);
		}
	}

	/** Guarda de {@code offered} lo que falte y devuelve cuántas unidades se ha quedado. */
	private int keep(AssemblerRecipes.Recipe recipe, ItemStack offered) {
		for (AssemblerRecipes.Part part : recipe.ingredients()) {
			if (part.matches(offered)) {
				int take = Math.min(offered.getCount(), lacking(part));
				if (take > 0) {
					buffer.add(offered.copyWithCount(take));
					return take;
				}
			}
		}
		return 0;
	}

	private void takeFromBelt(Level level, AssemblerStructure machine, AssemblerRecipes.Recipe recipe) {
		if (!(level.getBlockEntity(machine.middle()) instanceof ConveyorBlockEntity belt)) {
			return;
		}
		List<AssemblerRecipes.Part> useful = planParts();
		for (ConveyorBlockEntity.Held held : new ArrayList<>(belt.getItems())) {
			// Lo que la máquina acaba de fabricar va por delante del punto de salida: eso no se vuelve a coger.
			if (held.pos > OUTPUT_AT - 0.05f) {
				continue;
			}
			ItemStack seen = held.stack.copyWithCount(1);
			int part = keep(recipe, held.stack);
			if (part > 0) {
				belt.take(held, part);
			}
			int saved = held.stack.isEmpty() ? 0 : save(useful, held.stack);
			if (saved > 0) {
				belt.take(held, saved);
			}
			if (part == 0 && saved == 0) {
				continue;
			}
			// La pinza hace el gesto si ha terminado el anterior.
			long time = level.getGameTime();
			if (time - pickAt >= PICK_TICKS) {
				pickAt = time;
				picked = seen;
				pickToStore = part == 0;
			}
			if (part > 0) {
				partPickAt = pickAt;
			}
			changed();
		}
	}

	/** Lo que piden todos los planos puestos, el activo o no. */
	private List<AssemblerRecipes.Part> planParts() {
		List<AssemblerRecipes.Part> parts = new ArrayList<>();
		for (ItemStack plan : plans) {
			AssemblerRecipes.Recipe recipe = plan.is(ModItems.BLUEPRINT) ? AssemblerRecipes.forResult(plan.get(ModComponents.BLUEPRINT)) : null;
			if (recipe != null) {
				parts.addAll(recipe.ingredients());
			}
		}
		return parts;
	}

	/** Guarda en el almacén lo que sirva para algún plano, hasta un montón de cada material. Devuelve cuánto se ha quedado. */
	private int save(List<AssemblerRecipes.Part> useful, ItemStack offered) {
		for (AssemblerRecipes.Part part : useful) {
			if (!part.matches(offered)) {
				continue;
			}
			int held = 0;
			for (ItemStack stack : store) {
				if (part.matches(stack)) {
					held += stack.getCount();
				}
			}
			return insert(offered, Math.min(offered.getCount(), offered.getMaxStackSize() - held));
		}
		return 0;
	}

	/** Mete hasta {@code amount} unidades en el almacén, sin tocar {@code offered}. Devuelve cuántas han cabido. */
	private int insert(ItemStack offered, int amount) {
		int left = amount;
		for (int i = 0; i < STORE && left > 0; i++) {
			ItemStack stack = store.get(i);
			if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, offered)) {
				int move = Math.min(left, stack.getMaxStackSize() - stack.getCount());
				stack.grow(move);
				left -= move;
			}
		}
		for (int i = 0; i < STORE && left > 0; i++) {
			if (store.get(i).isEmpty()) {
				int move = Math.min(left, offered.getMaxStackSize());
				store.set(i, offered.copyWithCount(move));
				left -= move;
			}
		}
		return Math.max(0, amount) - Math.max(0, left);
	}

	/** Pasa del almacén a la pieza en curso lo que le falte. */
	private void takeFromStore(AssemblerRecipes.Recipe recipe) {
		boolean moved = false;
		for (int i = 0; i < STORE; i++) {
			ItemStack stack = store.get(i);
			if (!stack.isEmpty()) {
				int taken = keep(recipe, stack);
				if (taken > 0) {
					stack.shrink(taken);
					moved = true;
				}
			}
		}
		if (moved) {
			changed();
		}
	}

	private void takeFromChests(Level level, AssemblerStructure machine, AssemblerRecipes.Recipe recipe) {
		if (!missing(recipe)) {
			return;
		}
		for (BlockPos belt : new BlockPos[] { machine.entry(), machine.exit() }) {
			for (var side : new net.minecraft.core.Direction[] { machine.facing().getClockWise(), machine.facing().getCounterClockWise() }) {
				BlockPos at = belt.relative(side);
				Container chest = HopperBlockEntity.getContainerAt(level, at);
				// Ni esta terminal ni la de otra ensambladora cuentan como cofre.
				if (chest == null || chest instanceof AssemblerPanelBlockEntity) {
					continue;
				}
				for (int slot = 0; slot < chest.getContainerSize(); slot++) {
					ItemStack stack = chest.getItem(slot);
					if (!stack.isEmpty() && chest.canTakeItem(this, slot, stack)) {
						int taken = keep(recipe, stack);
						if (taken > 0) {
							chest.removeItem(slot, taken);
							chest.setChanged();
							changed();
						}
					}
				}
			}
		}
	}

	private static void link(Level level, BlockPos arm, BlockPos panel, boolean welder) {
		if (level.getBlockEntity(arm) instanceof AssemblerArmBlockEntity found) {
			found.link(panel, welder);
		}
	}

	// --- Las animaciones (en el cliente) ---

	public boolean formed() {
		return getBlockState().getValue(AssemblerPanelBlock.FORMED);
	}

	/** Ticks desde que se montó. */
	public float formedAge(float partialTick) {
		return level == null ? 1000f : level.getGameTime() - formedAt + partialTick;
	}

	/** Ticks desde que la pinza empezó a coger lo último. */
	public float pickAge(float partialTick) {
		return level == null ? 1000f : level.getGameTime() - pickAt + partialTick;
	}

	/** Ticks desde que la pinza cogió la última parte de la pieza en curso. */
	private float partPickAge(float partialTick) {
		return level == null ? 1000f : level.getGameTime() - partPickAt + partialTick;
	}

	public ItemStack picked() {
		return picked;
	}

	/** Ya está todo lo que pide el plano. */
	public boolean shownComplete() {
		for (int i = 0; i < shownNeed.size(); i++) {
			if (shownHave(i) < shownNeed.get(i).getCount()) {
				return false;
			}
		}
		return !shownNeed.isEmpty();
	}

	/** Los brazos están montando la pieza. */
	public boolean working() {
		return formed() && running && getBlockState().getValue(AssemblerPanelBlock.POWER) > 0 && shownComplete()
				&& progress < shownTime && partPickAge(0f) >= PICK_TICKS;
	}

	/** Progreso entre aviso y aviso del servidor. */
	public float shownProgress(float partialTick) {
		if (!working()) {
			return progress;
		}
		float since = level.getGameTime() + partialTick - Math.max(receivedAt, partPickAt + PICK_TICKS);
		return Math.min(shownTime, progress + Kinetics.pace(this) * Math.max(0f, since));
	}

	/** Cuánto de la pieza está formado: avanza de capa en capa. */
	public float built(float partialTick) {
		float value = Mth.lerp(partialTick, previousBuilt, built);
		return Math.min(1f, (float) Math.ceil(value * LAYERS - 0.05f) / LAYERS);
	}

	/** Las partes puestas hacen el 40 % de arriba y el montaje, el resto. */
	private void grow() {
		previousBuilt = built;
		float target = 0f;
		if (running) {
			int have = 0, need = 0;
			for (int i = 0; i < shownNeed.size(); i++) {
				have += Math.min(shownHave(i), shownNeed.get(i).getCount());
				need += shownNeed.get(i).getCount();
			}
			target = need == 0 ? 0f : 0.4f * have / need;
			// Lo que la pinza aún lleva en la mano no está puesto.
			if (partPickAge(0f) < 36f) {
				target = Math.min(target, built);
			}
			target += 0.6f * (shownTime == 0 ? 0f : Math.min(1f, shownProgress(0f) / shownTime));
		}
		if (target < built - 0.25f) {
			// Pieza nueva.
			built = target;
			previousBuilt = target;
		} else if (target > built) {
			built = Math.min(target, built + Math.max(0.015f, (target - built) * 0.2f));
		}
	}

	/** En qué pasada de los brazos va y cuánto lleva de ella (p. ej. 1,5: a mitad de la segunda). */
	public float cycle(float partialTick) {
		float power = Math.max(0.5f, Kinetics.pace(this));
		int passes = Math.max(1, Math.round(shownTime / power / CYCLE_TICKS));
		return shownTime == 0 ? 0f : shownProgress(partialTick) / shownTime * passes;
	}

	/** Chispas y ruidos de las herramientas, al compás de la animación del soldador y la pinza. */
	public static void clientTick(Level level, BlockPos pos, BlockState state, AssemblerPanelBlockEntity be) {
		if (!be.formed()) {
			return;
		}
		be.grow();
		boolean working = be.working();
		boolean picking = be.pickAge(0f) < PICK_TICKS;
		if (!working && !picking) {
			return;
		}
		AssemblerStructure machine = AssemblerStructure.find(level, pos, null);
		if (machine == null) {
			return;
		}
		float cycle = be.cycle(0f);
		float grab = picking ? be.pickAge(0f) / 20f : working ? (cycle % 1f) * 2.6f : -1f;
		if (crossed(grab, 0.8f) || crossed(grab, 1.82f)) {
			sound(level, machine.middle(), SoundEvents.ITEM_PICKUP, 0.25f, crossed(grab, 0.8f) ? 0.8f : 0.6f);
		}
		if (!working) {
			return;
		}
		// Chispas por la línea donde se está formando.
		if (level.getGameTime() % 2 == 0 && be.built < 1f) {
			double y = 16.4 - PIECE_SIZE * be.built(0f);
			Vec3 spark = machine.at(5.5 + 5 * level.getRandom().nextFloat(), y, 6.5 + 3 * level.getRandom().nextFloat());
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, spark.x, spark.y, spark.z, 0.0, 0.01, 0.0);
		}
		float weld = (cycle % 1f) * 2.7f;
		if (weld >= 0.5f && weld <= 1.1f) {
			// La punta del soplete recorre la costura.
			float along = (weld - 0.5f) / 0.6f;
			Vec3 tip = machine.at(11.4, 12, 9.5 - 3 * along);
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, tip.x, tip.y, tip.z, 0.0, 0.02, 0.0);
			level.addParticle(ParticleTypes.SMALL_FLAME, tip.x, tip.y, tip.z, 0.0, 0.0, 0.0);
			if (crossed(weld, 0.5f) || crossed(weld, 0.8f)) {
				sound(level, machine.middle(), SoundEvents.FIRE_EXTINGUISH, 0.15f, 1.9f);
			}
		} else if (weld >= 1.6f && weld <= 2.2f) {
			Vec3 tip = machine.at(11, 14.5, 8);
			if (crossed(weld, 1.6f)) {
				for (int i = 0; i < 4; i++) {
					level.addParticle(ParticleTypes.ELECTRIC_SPARK, tip.x, tip.y, tip.z, 0.0, 0.05, 0.0);
				}
			}
			if (level.getGameTime() % 3 == 0) {
				sound(level, machine.middle(), SoundEvents.TRIPWIRE_CLICK_ON, 0.3f, 1.6f);
			}
		}
	}

	/** ¿La animación acaba de pasar por ese segundo? */
	private static boolean crossed(float now, float mark) {
		return now >= mark && now < mark + 0.05f;
	}

	private static void sound(Level level, BlockPos at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		level.playLocalSound(at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, sound, SoundSource.BLOCKS, volume, pitch, false);
	}

	private void changed() {
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null) {
			plans.forEach(stack -> Block.popResource(level, pos, stack));
			buffer.forEach(stack -> Block.popResource(level, pos, stack));
			store.forEach(stack -> Block.popResource(level, pos, stack));
			plans.clear();
			buffer.clear();
			store.clear();
			removeChest();
		}
	}

	// --- Menú ---

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return worldPosition;
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new AssemblerMenu(id, inventory, worldPosition, this);
	}

	// --- Las ranuras: primero los planos y luego el almacén ---

	@Override
	public int getContainerSize() {
		return PLANS + STORE;
	}

	@Override
	public boolean isEmpty() {
		return plans.stream().allMatch(ItemStack::isEmpty) && store.stream().allMatch(ItemStack::isEmpty);
	}

	@Override
	public ItemStack getItem(int slot) {
		return slot < PLANS ? plans.get(slot) : store.get(slot - PLANS);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack out = slot < PLANS ? ContainerHelper.removeItem(plans, slot, amount) : ContainerHelper.removeItem(store, slot - PLANS, amount);
		changed();
		return out;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return slot < PLANS ? ContainerHelper.takeItem(plans, slot) : ContainerHelper.takeItem(store, slot - PLANS);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		if (slot >= PLANS) {
			store.set(slot - PLANS, stack);
			changed();
			return;
		}
		plans.set(slot, stack);
		// Si el activo está vacío, se activa el que acaban de meter.
		if (!stack.isEmpty() && plans.get(selected).isEmpty()) {
			stop();
			selected = slot;
			produced = 0;
		}
		changed();
	}

	/** Para las tolvas: planos en sus ranuras y, en el almacén, solo lo que sirva. */
	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return slot < PLANS ? stack.is(ModItems.BLUEPRINT) && plans.get(slot).isEmpty()
				: planParts().stream().anyMatch(part -> part.matches(stack));
	}

	/** Las tolvas no se llevan los planos. */
	@Override
	public boolean canTakeItem(Container into, int slot, ItemStack stack) {
		return slot >= PLANS;
	}

	@Override
	public boolean stillValid(Player player) {
		// También se abre desde el cofre, que puede estar un par de bloques más allá.
		return Container.stillValidBlockEntity(this, player, 8f);
	}

	@Override
	public void clearContent() {
		plans.clear();
		store.clear();
		changed();
	}

	// --- Guardar y sincronizar ---

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, registries);
		saveAdditional(output);
		AssemblerRecipes.Recipe recipe = recipe();
		if (recipe != null) {
			var need = output.list("Need", ItemStack.CODEC);
			var have = new java.util.ArrayList<Integer>();
			for (AssemblerRecipes.Part part : recipe.ingredients()) {
				need.add(part.icon());
				have.add(stored(part));
			}
			output.store("Have", com.mojang.serialization.Codec.INT.listOf(), have);
			output.store("Result", ItemStack.CODEC, recipe.output());
			output.putInt("Time", recipe.time());
		}
		return output.buildResult();
	}

	private int shownTime;
	private List<Integer> shownHave = List.of();

	/** Cuánto hay recogido del ingrediente {@code index} (en el cliente). */
	public int shownHave(int index) {
		return index < shownHave.size() ? shownHave.get(index) : 0;
	}

	public int shownTime() {
		return shownTime;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, plans);
		var list = output.list("Buffer", ItemStack.CODEC);
		buffer.forEach(list::add);
		ContainerHelper.saveAllItems(output.child("Store"), store);
		output.putLong("PartPickAt", partPickAt);
		output.putBoolean("PickToStore", pickToStore);
		if (chest != null) {
			output.store("Chest", BlockPos.CODEC, chest);
		}
		output.putInt("Selected", selected);
		output.putInt("Quantity", quantity);
		output.putBoolean("Endless", endless);
		output.putBoolean("Running", running);
		output.putInt("Produced", produced);
		output.putFloat("Progress", progress);
		output.putLong("FormedAt", formedAt);
		output.putLong("PickAt", pickAt);
		if (!picked.isEmpty()) {
			output.store("Picked", ItemStack.CODEC, picked);
		}
		if (building != null) {
			output.store("Building", Identifier.CODEC, building);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		plans.clear();
		ContainerHelper.loadAllItems(input, plans);
		buffer.clear();
		input.listOrEmpty("Buffer", ItemStack.CODEC).forEach(buffer::add);
		store.clear();
		ContainerHelper.loadAllItems(input.childOrEmpty("Store"), store);
		partPickAt = input.getLongOr("PartPickAt", -1000);
		pickToStore = input.getBooleanOr("PickToStore", false);
		chest = input.read("Chest", BlockPos.CODEC).orElse(null);
		selected = Math.max(0, Math.min(PLANS - 1, input.getIntOr("Selected", 0)));
		quantity = input.getIntOr("Quantity", 1);
		endless = input.getBooleanOr("Endless", false);
		running = input.getBooleanOr("Running", false);
		produced = input.getIntOr("Produced", 0);
		progress = input.getFloatOr("Progress", 0);
		formedAt = input.getLongOr("FormedAt", -1000);
		pickAt = input.getLongOr("PickAt", -1000);
		picked = input.read("Picked", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		receivedAt = level == null ? 0 : level.getGameTime();
		building = input.read("Building", Identifier.CODEC).orElse(null);
		shownNeed.clear();
		input.listOrEmpty("Need", ItemStack.CODEC).forEach(shownNeed::add);
		shownResult = input.read("Result", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		shownHave = input.read("Have", com.mojang.serialization.Codec.INT.listOf()).orElse(List.of());
		shownTime = input.getIntOr("Time", 0);
	}
}
