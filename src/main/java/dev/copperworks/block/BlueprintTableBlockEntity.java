package dev.copperworks.block;

import dev.copperworks.registry.ModBlockEntities;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** La mesa no guarda nada: solo sabe si alguien la tiene abierta, para que se despliegue. */
public class BlueprintTableBlockEntity extends BlockEntity implements ExtendedMenuProvider<BlueprintTableData> {
	/** Cuántos la están mirando (en el servidor). */
	private int viewers;
	private boolean open;
	/** En el cliente: cuándo se abrió o se cerró por última vez, para la animación. */
	private long changedAt = -1000;

	public BlueprintTableBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.BLUEPRINT_TABLE, pos, state);
	}

	public void startViewing() {
		if (viewers++ == 0) {
			setOpen(true);
		}
	}

	public void stopViewing() {
		if (viewers > 0 && --viewers == 0) {
			setOpen(false);
		}
	}

	private void setOpen(boolean now) {
		open = now;
		if (level != null && !level.isClientSide()) {
			level.playSound(null, worldPosition, now ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5f, 1.2f);
			level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, now ? 0.8f : 1f);
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	public boolean open() {
		return open;
	}

	/** Segundos desde que se abrió o se cerró. */
	public float since(float partialTick) {
		return level == null ? 1000f : (level.getGameTime() - changedAt + partialTick) / 20f;
	}

	@Override
	public BlueprintTableData getScreenOpeningData(ServerPlayer player) {
		return BlueprintTableData.of(worldPosition, player);
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("gui.copperworks.table.title");
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new BlueprintTableMenu(id, inventory, getScreenOpeningData((ServerPlayer) player), this);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, registries);
		saveAdditional(output);
		output.putBoolean("Open", open);
		return output.buildResult();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		boolean now = input.getBooleanOr("Open", false);
		if (now != open) {
			open = now;
			changedAt = level == null ? -1000 : level.getGameTime();
		}
	}
}
