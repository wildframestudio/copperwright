package dev.copperworks.block;

import dev.copperworks.kinetic.Kinetics;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class CrusherBlockEntity extends BlockEntity implements WorldlyContainer, dev.copperworks.kinetic.PoweredEntity {
	/** Ticks que tarda un ítem a potencia baja. A media va el doble de rápido y a alta el triple. */
	public static final int WORK_PER_ITEM = 120;
	private static final int[] SLOTS = {0};

	private ItemStack input = ItemStack.EMPTY;
	private float progress;
	private int powerLevel;
	private float angle;
	private float previousAngle;

	public CrusherBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CRUSHER, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, CrusherBlockEntity crusher) {
		// Recalcular la red cada medio segundo es suficiente y barato.
		if (level.getGameTime() % 10 == 0) {
			int newPower = KineticNetwork.tickSync(level, pos);
			if (newPower != crusher.powerLevel) {
				crusher.powerLevel = newPower;
				crusher.setChanged();
			}
		}

		CrusherRecipes.Result recipe = CrusherRecipes.get(crusher.input);
		boolean working = recipe != null && crusher.powerLevel > 0;
		if (state.getValue(CrusherBlock.POWER) != crusher.powerLevel || state.getValue(CrusherBlock.WORKING) != working) {
			level.setBlock(pos, state.setValue(CrusherBlock.POWER, crusher.powerLevel).setValue(CrusherBlock.WORKING, working),
					Block.UPDATE_ALL);
		}
		if (recipe == null || crusher.powerLevel == 0) {
			if (crusher.progress != 0 && recipe == null) {
				crusher.progress = 0;
				crusher.setChanged();
			}
			return;
		}

		crusher.progress += Kinetics.pace(crusher);
		if (level.getGameTime() % 10 == 0) {
			level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
		}
		crusher.playWorkingSounds(level, pos);
		if (crusher.progress >= WORK_PER_ITEM) {
			crusher.progress = 0;
			crusher.input.shrink(1);
			crusher.output(level, pos, recipe.roll(level.getRandom()));
			// Al terminar cada pieza: un crujido de piedra y un golpe metálico.
			level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.4f, 0.8f + level.getRandom().nextFloat() * 0.2f);
			level.playSound(null, pos, SoundEvents.COPPER_HIT, SoundSource.BLOCKS, 0.35f, 0.7f);
		}
		crusher.setChanged();
	}

	/** Mezcla de sonidos de Minecraft, bajitos y con variación para que no canse. */
	private void playWorkingSounds(Level level, BlockPos pos) {
		RandomSource random = level.getRandom();
		long time = level.getGameTime();
		if (time % 6 == 0 && random.nextFloat() < 0.5f) {
			level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.2f, 0.5f + random.nextFloat() * 0.3f);
		}
		if (time % 14 == 0 && random.nextFloat() < 0.6f) {
			level.playSound(null, pos, SoundEvents.GRAVEL_HIT, SoundSource.BLOCKS, 0.25f, 0.6f + random.nextFloat() * 0.3f);
		}
		if (time % 40 == 0) {
			level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.12f, 0.6f + random.nextFloat() * 0.2f);
		}
		if (time % 30 == 0 && random.nextFloat() < 0.4f) {
			level.playSound(null, pos, SoundEvents.DEEPSLATE_HIT, SoundSource.BLOCKS, 0.2f, 0.5f);
		}
	}

	/** Solo en el cliente: acumula el ángulo de los rodillos para la animación. */
	public static void clientTick(Level level, BlockPos pos, BlockState state, CrusherBlockEntity crusher) {
		crusher.previousAngle = crusher.angle;
		if (state.getValue(CrusherBlock.WORKING)) {
			crusher.angle = (crusher.angle + 6f * Kinetics.pace(crusher)) % 360f;
		}
	}

	public float getAngle(float partialTick) {
		float from = previousAngle;
		float to = angle;
		if (to < from) {
			to += 360f;
		}
		return net.minecraft.util.Mth.lerp(partialTick, from, to) % 360f;
	}

	private void output(Level level, BlockPos pos, ItemStack result) {
		Container below = HopperBlockEntity.getContainerAt(level, pos.below());
		if (below != null) {
			result = HopperBlockEntity.addItem(this, below, result, Direction.UP);
		}
		if (!result.isEmpty()) {
			Block.popResourceFromFace(level, pos, Direction.UP, result);
		}
	}

	/** Mete todo lo posible del stack y devuelve cuántos ítems entraron. */
	public int insert(ItemStack stack) {
		if (!CrusherRecipes.hasRecipe(stack)) {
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

	public int getProgressPercent() {
		return Math.min(100, (int) (progress * 100 / WORK_PER_ITEM));
	}

	@Override
	public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
		return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	public int getPowerLevel() {
		return powerLevel;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!input.isEmpty()) {
			output.store("Input", ItemStack.CODEC, input);
		}
		output.putFloat("Progress", progress);
		output.putInt("Power", powerLevel);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		input = in.read("Input", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		progress = in.getFloatOr("Progress", 0);
		powerLevel = in.getIntOr("Power", 0);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !input.isEmpty()) {
			Block.popResource(level, pos, input);
			input = ItemStack.EMPTY;
		}
		super.preRemoveSideEffects(pos, state);
	}

	// --- Contenedor de 1 hueco para que las tolvas puedan alimentarlo ---

	@Override
	public int[] getSlotsForFace(Direction side) {
		return SLOTS;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
		return CrusherRecipes.hasRecipe(stack) && (input.isEmpty() || ItemStack.isSameItemSameComponents(input, stack));
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return false;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return CrusherRecipes.hasRecipe(stack);
	}

	@Override
	public int getContainerSize() {
		return 1;
	}

	@Override
	public boolean isEmpty() {
		return input.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return input;
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack result = input.split(amount);
		setChanged();
		return result;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack result = input;
		input = ItemStack.EMPTY;
		return result;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		input = stack;
		setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		input = ItemStack.EMPTY;
	}

	@Override
	public void setPowerLevel(int level) {
		if (powerLevel != level) {
			powerLevel = level;
			setChanged();
		}
	}
}
