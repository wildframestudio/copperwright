package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class RedstoneEngineBlockEntity extends SourceBlockEntity implements Container {
	public static final int RPM = 128, FORCE = 1024;
	/** Lo que dura un polvo de redstone: 5 segundos. El bloque dura como nueve. */
	public static final int TICKS_PER_DUST = 400;

	private ItemStack fuel = ItemStack.EMPTY;
	private int burn;

	public RedstoneEngineBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.REDSTONE_ENGINE, pos, state);
	}

	public static boolean isFuel(ItemStack stack) {
		return stack.is(Items.REDSTONE) || stack.is(Items.REDSTONE_BLOCK);
	}

	/** Segundos de giro que le quedan, contando lo que tiene sin gastar. */
	public int secondsLeft() {
		int each = fuel.is(Items.REDSTONE_BLOCK) ? 9 * TICKS_PER_DUST : TICKS_PER_DUST;
		return (burn + fuel.getCount() * each) / 20;
	}

	public Component status() {
		return Component.translatable("block.copperworks.redstone_engine.fuel",
				fuel.isEmpty() ? Component.literal("-") : Component.literal(fuel.getCount() + " × ").append(fuel.getHoverName()), secondsLeft());
	}

	public int addFuel(ItemStack stack) {
		if (!isFuel(stack) || !fuel.isEmpty() && !ItemStack.isSameItemSameComponents(fuel, stack)) {
			return 0;
		}
		int put = Math.min(stack.getCount(), stack.getMaxStackSize() - fuel.getCount());
		if (put <= 0) {
			return 0;
		}
		fuel = stack.copyWithCount(fuel.getCount() + put);
		changed();
		return put;
	}

	@Override
	protected void work(ServerLevel level, BlockPos pos, BlockState state) {
		boolean running = (burn > 0 || !fuel.isEmpty()) && !level.hasNeighborSignal(pos);
		if (running) {
			if (burn <= 0) {
				burn = fuel.is(Items.REDSTONE_BLOCK) ? 9 * TICKS_PER_DUST : TICKS_PER_DUST;
				fuel.shrink(1);
				changed();
			}
			burn--;
			setChanged();
			if (level.getGameTime() % 8 == 0) {
				level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.08f, 1.9f);
			}
		}
		if (state.getValue(RedstoneEngineBlock.LIT) != running) {
			level.setBlock(pos, state.setValue(RedstoneEngineBlock.LIT, running), Block.UPDATE_ALL);
		}
		if (running && level.getGameTime() % 20 == 0) {
			changed();
		}
	}

	@Override
	protected int speedNow(ServerLevel level, BlockPos pos, BlockState state) {
		return state.getValue(RedstoneEngineBlock.LIT) ? RPM : 0;
	}

	@Override
	protected int forceNow(ServerLevel level, BlockPos pos, BlockState state) {
		return FORCE;
	}

	// ------------------------------------------------------------ el hueco de la redstone (tubos y tolvas)

	@Override
	public int getContainerSize() {
		return 1;
	}

	@Override
	public boolean isEmpty() {
		return fuel.isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return fuel;
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack taken = fuel.split(amount);
		changed();
		return taken;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack taken = fuel;
		fuel = ItemStack.EMPTY;
		changed();
		return taken;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		fuel = stack;
		changed();
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return isFuel(stack);
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		fuel = ItemStack.EMPTY;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && !fuel.isEmpty()) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), fuel);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!fuel.isEmpty()) {
			output.store("Fuel", ItemStack.CODEC, fuel);
		}
		output.putInt("Burn", burn);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		fuel = input.read("Fuel", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		burn = input.getIntOr("Burn", 0);
	}
}
