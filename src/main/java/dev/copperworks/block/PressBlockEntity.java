package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import java.util.Map;

import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class PressBlockEntity extends BlockEntity implements WorldlyContainer, dev.copperworks.kinetic.PoweredEntity {
	/** Ticks por placa a potencia baja (a media va el doble de rápido y a alta el triple). */
	public static final int WORK_PER_ITEM = 120;
	/** Tres golpes por lingote. El impacto cae a media carrera de cada golpe (progreso 20, 60 y 100). */
	public static final int STROKE = WORK_PER_ITEM / 3;
	private static final int[] SLOTS = {0, 1};

	private ItemStack input = ItemStack.EMPTY;
	/** La placa terminada se queda sobre el yunque hasta que la coja un brazo, una tolva o el jugador. */
	private ItemStack output = ItemStack.EMPTY;
	private float progress;
	private int powerLevel;
	/** Solo cliente: progreso simulado entre sincronizaciones. */
	private float clientProgress;
	private float previousClientProgress;
	private float gearAngle;
	private float previousGearAngle;

	public PressBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.PRESS, pos, state);
	}

	public static Item plateFor(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}
		Item item = stack.getItem();
		if (item == Items.COPPER_INGOT) {
			return ModItems.COPPER_PLATE;
		}
		if (item == Items.IRON_INGOT) {
			return ModItems.IRON_PLATE;
		}
		if (item == Items.GOLD_INGOT) {
			return ModItems.GOLD_PLATE;
		}
		return null;
	}

	public static boolean hasRecipe(ItemStack stack) {
		return plateFor(stack) != null;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, PressBlockEntity press) {
		if (level.getGameTime() % 10 == 0) {
			int newPower = KineticNetwork.tickSync(level, pos);
			if (newPower != press.powerLevel) {
				press.powerLevel = newPower;
				press.setChanged();
			}
		}
		Item plate = plateFor(press.input);
		boolean working = plate != null && press.powerLevel > 0 && press.output.isEmpty();
		if (state.getValue(PressBlock.POWER) != press.powerLevel || state.getValue(PressBlock.WORKING) != working) {
			level.setBlock(pos, state.setValue(PressBlock.POWER, press.powerLevel).setValue(PressBlock.WORKING, working), Block.UPDATE_ALL);
		}
		if (plate == null || press.powerLevel == 0 || !press.output.isEmpty()) {
			if (press.progress != 0 && plate == null) {
				press.progress = 0;
				press.setChanged();
			}
			return;
		}
		float before = press.progress;
		press.progress += Kinetics.pace(press);
		// Un golpe de yunque (con partículas) cuando el cabezal toca el objeto, en cada uno de los tres golpes.
		for (int impact = STROKE / 2; impact < WORK_PER_ITEM; impact += STROKE) {
			if (before < impact && press.progress >= impact) {
				press.impact(level, pos);
			}
		}
		if (level.getGameTime() % 10 == 0) {
			level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
		}
		if (press.progress >= WORK_PER_ITEM) {
			press.progress = 0;
			press.input.shrink(1);
			press.output = new ItemStack(plate);
			level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
		}
		press.setChanged();
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, PressBlockEntity press) {
		press.previousClientProgress = press.clientProgress;
		press.previousGearAngle = press.gearAngle;
		float power = Kinetics.pace(press);
		// Los engranajes giran siempre que hay potencia (un giro completo por golpe).
		press.gearAngle = (press.gearAngle + 360f / STROKE * power) % 360f;
		// El progreso avanza solo mientras trabaja; si el giro se corta, se queda quieto.
		if (!press.output.isEmpty()) {
			// Con la placa ya hecha el cabezal queda arriba.
			press.clientProgress = 0f;
			press.previousClientProgress = 0f;
		} else if (state.getValue(PressBlock.WORKING)) {
			press.clientProgress = Math.min(press.clientProgress + power, WORK_PER_ITEM - 0.01f);
		}
	}

	private float shownProgress(float partialTick) {
		return Mth.lerp(partialTick, previousClientProgress, clientProgress);
	}

	/** Golpes ya dados al lingote actual (0 a 3). */
	public int getStage(float partialTick) {
		return Math.min(3, (int) ((shownProgress(partialTick) + STROKE / 2f) / STROKE));
	}

	/** Los engranajes giran con el mismo reloj que los ejes, para ir acompasados con ellos. */
	public float getGearAngle(float partialTick) {
		return dev.copperworks.kinetic.Spin.angle(this, partialTick);
	}

	/** 0 = cabezal arriba, 1 = abajo del todo (en el impacto). Baja deprisa y sube más despacio. */
	public float getPress(float partialTick) {
		float t = (shownProgress(partialTick) % STROKE) / STROKE;
		if (t < 0.5f) {
			float u = t / 0.5f;
			return u * u;
		}
		float u = (t - 0.5f) / 0.5f;
		return 1f - u * u * (3f - 2f * u);
	}

	/** Pequeño empujón de escala justo en el impacto. */
	public float getImpactPulse(float partialTick) {
		float t = (shownProgress(partialTick) % STROKE) / STROKE;
		return Math.max(0f, 1f - Math.abs(t - 0.5f) / 0.08f);
	}

	/** Objeto que se dibuja sobre el yunque según los golpes dados (lingote, dos fases aplastadas y placa). */
	public ItemStack getDisplayStack(float partialTick) {
		if (!output.isEmpty()) {
			return output.copyWithCount(1);
		}
		if (input.isEmpty()) {
			return ItemStack.EMPTY;
		}
		int stage = getStage(partialTick);
		Item item = input.getItem();
		if (stage == 0) {
			return input.copyWithCount(1);
		}
		if (stage == 3) {
			Item plate = plateFor(input);
			return plate == null ? ItemStack.EMPTY : new ItemStack(plate);
		}
		Item pressed;
		if (item == Items.COPPER_INGOT) {
			pressed = stage == 1 ? ModItems.COPPER_PRESSED_1 : ModItems.COPPER_PRESSED_2;
		} else if (item == Items.IRON_INGOT) {
			pressed = stage == 1 ? ModItems.IRON_PRESSED_1 : ModItems.IRON_PRESSED_2;
		} else {
			pressed = stage == 1 ? ModItems.GOLD_PRESSED_1 : ModItems.GOLD_PRESSED_2;
		}
		return new ItemStack(pressed);
	}

	/** Golpe de yunque suave con partículas del objeto. */
	private void impact(Level level, BlockPos pos) {
		var random = level.getRandom();
		level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.25f, 1.2f + random.nextFloat() * 0.2f);
		if (level instanceof net.minecraft.server.level.ServerLevel server && !input.isEmpty()) {
			server.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM, input.getItem()),
					pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 4, 0.12, 0.02, 0.12, 0.05);
		}
	}

	public int insert(ItemStack stack) {
		if (!hasRecipe(stack)) {
			return 0;
		}
		if (input.isEmpty()) {
			int amount = Math.min(stack.getCount(), stack.getMaxStackSize());
			input = stack.copyWithCount(amount);
			setChanged();
			syncToClient();
			return amount;
		}
		if (ItemStack.isSameItemSameComponents(input, stack)) {
			int amount = Math.min(stack.getCount(), input.getMaxStackSize() - input.getCount());
			input.grow(amount);
			setChanged();
			syncToClient();
			return amount;
		}
		return 0;
	}

	public ItemStack takeAll() {
		if (!output.isEmpty()) {
			ItemStack plate = output;
			output = ItemStack.EMPTY;
			setChanged();
			syncToClient();
			return plate;
		}
		ItemStack taken = input;
		input = ItemStack.EMPTY;
		progress = 0;
		setChanged();
		syncToClient();
		return taken;
	}

	private void syncToClient() {
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	public ItemStack getInput() {
		return input;
	}

	public ItemStack getOutput() {
		return output;
	}

	public int getProgressPercent() {
		return Math.min(100, (int) (progress * 100 / WORK_PER_ITEM));
	}

	public int getPowerLevel() {
		return powerLevel;
	}

	@Override
	public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
		return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!input.isEmpty()) {
			output.store("Input", ItemStack.CODEC, input);
		}
		if (!this.output.isEmpty()) {
			output.store("Output", ItemStack.CODEC, this.output);
		}
		output.putFloat("Progress", progress);
		output.putInt("Power", powerLevel);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		input = in.read("Input", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		output = in.read("Output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		progress = in.getFloatOr("Progress", 0);
		clientProgress = progress;
		previousClientProgress = progress;
		powerLevel = in.getIntOr("Power", 0);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null) {
			if (!input.isEmpty()) {
				Block.popResource(level, pos, input);
				input = ItemStack.EMPTY;
			}
			if (!output.isEmpty()) {
				Block.popResource(level, pos, output);
				output = ItemStack.EMPTY;
			}
		}
		super.preRemoveSideEffects(pos, state);
	}

	@Override
	public int[] getSlotsForFace(Direction side) {
		return SLOTS;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
		return slot == 0 && hasRecipe(stack) && (input.isEmpty() || ItemStack.isSameItemSameComponents(input, stack));
	}

	/** Solo se puede sacar la placa terminada; los lingotes de entrada no. */
	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return slot == 1;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return slot == 0 && hasRecipe(stack);
	}

	@Override
	public int getContainerSize() {
		return 2;
	}

	@Override
	public boolean isEmpty() {
		return input.isEmpty() && output.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return slot == 0 ? input : output;
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack result = slot == 0 ? input.split(amount) : output.split(amount);
		setChanged();
		syncToClient();
		return result;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack result;
		if (slot == 0) {
			result = input;
			input = ItemStack.EMPTY;
		} else {
			result = output;
			output = ItemStack.EMPTY;
		}
		return result;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		if (slot == 0) {
			input = stack;
		} else {
			output = stack;
		}
		setChanged();
		syncToClient();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		input = ItemStack.EMPTY;
		output = ItemStack.EMPTY;
	}

	@Override
	public void setPowerLevel(int level) {
		if (powerLevel != level) {
			powerLevel = level;
			setChanged();
		}
	}
}
