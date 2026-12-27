package dev.copperworks.block;

import java.util.List;
import java.util.UUID;

import dev.copperworks.item.MechArmorItem;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class ArmorStationBlockEntity extends BlockEntity {
	public static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	/** Lo que dura la animación y en qué momento cambia de sitio la armadura. */
	public static final int ANIMATION_TICKS = 40;
	private static final int SWAP_TICK = 20;

	private final ItemStack[] armor = { ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY };
	/** Momento (tiempo de juego) en que empezó la animación en marcha. */
	private long started = -1000;
	private UUID wearer;
	private boolean equipping;

	public ArmorStationBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ARMOR_STATION, pos, state);
	}

	/** Lo que cuesta la armadura entera. */
	public static List<ItemStack> cost() {
		return List.of(new ItemStack(ModItems.COPPER_PLATE, 24), new ItemStack(net.minecraft.world.item.Items.REDSTONE, 4),
				new ItemStack(ModItems.JETPACK));
	}

	public static boolean canPay(Player player) {
		return player.hasInfiniteMaterials()
				|| cost().stream().allMatch(price -> player.getInventory().countItem(price.getItem()) >= price.getCount());
	}

	public ItemStack piece(EquipmentSlot slot) {
		for (int i = 0; i < SLOTS.length; i++) {
			if (SLOTS[i] == slot) {
				return armor[i];
			}
		}
		return ItemStack.EMPTY;
	}

	public boolean holding() {
		for (ItemStack stack : armor) {
			if (!stack.isEmpty()) {
				return true;
			}
		}
		return false;
	}

	public long started() {
		return started;
	}

	private boolean busy() {
		return level != null && level.getGameTime() - started < ANIMATION_TICKS;
	}

	private static boolean wearsMech(Player player) {
		for (EquipmentSlot slot : SLOTS) {
			if (player.getItemBySlot(slot).getItem() instanceof MechArmorItem && !cursed(player.getItemBySlot(slot))) {
				return true;
			}
		}
		return false;
	}

	private static boolean cursed(ItemStack stack) {
		return EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
	}

	/** Clic derecho: ponerse la armadura guardada, guardar la puesta o abrir el panel. */
	public void use(ServerPlayer player) {
		if (busy()) {
			return;
		}
		if (!player.isShiftKeyDown() && (holding() || wearsMech(player))) {
			// Los brazos se mueven con la fuerza del eje.
			if (getBlockState().getValue(ArmorStationBlock.POWER) == 0) {
				player.sendOverlayMessage(Component.translatable("gui.copperworks.station.no_power"));
				return;
			}
			wearer = player.getUUID();
			equipping = holding();
			started = level.getGameTime();
			// Primero se quita el bulto macizo: el jugador se sube a la plataforma.
			setSolid(false);
			standOnPlatform(player);
			level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8f, 1.2f);
			changed();
			return;
		}
		player.openMenu(new net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider<BlockPos>() {
			@Override
			public BlockPos getScreenOpeningData(ServerPlayer p) {
				return worldPosition;
			}

			@Override
			public Component getDisplayName() {
				return getBlockState().getBlock().getName();
			}

			@Override
			public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player p) {
				return new ArmorStationMenu(id, inv, worldPosition);
			}
		});
	}

	/** Coloca al jugador en el centro de la plataforma, mirando hacia fuera. */
	private void standOnPlatform(ServerPlayer player) {
		float yaw = getBlockState().getValue(ArmorStationBlock.FACING).toYRot();
		net.minecraft.core.Direction front = getBlockState().getValue(ArmorStationBlock.FACING);
		player.teleportTo((ServerLevel) level, worldPosition.getX() + 0.5 + front.getStepX() * 0.1, worldPosition.getY() + 0.125,
				worldPosition.getZ() + 0.5 + front.getStepZ() * 0.1,
				java.util.Set.of(), yaw, 0f, true);
	}

	/** Fabrica una armadura nueva si la estación está vacía y el jugador tiene los materiales. */
	public boolean craft(ServerPlayer player) {
		if (busy() || holding() || !canPay(player)) {
			return false;
		}
		if (!player.hasInfiniteMaterials()) {
			for (ItemStack price : cost()) {
				player.getInventory().clearOrCountMatchingItems(s -> s.is(price.getItem()), price.getCount(), player.inventoryMenu.getCraftSlots());
			}
		}
		Item[] pieces = { ModItems.MECH_HELMET, ModItems.MECH_CHESTPLATE, ModItems.MECH_LEGGINGS, ModItems.MECH_BOOTS };
		for (int i = 0; i < pieces.length; i++) {
			armor[i] = new ItemStack(pieces[i]);
		}
		level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7f, 1.3f);
		changed();
		return true;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, ArmorStationBlockEntity be) {
		if (level.getGameTime() % 10 == 0) {
			dev.copperworks.kinetic.KineticNetwork.tickSync(level, pos);
		}
		if (level.getGameTime() % 5 == 0) {
			// Solo se vuelve maciza cuando no hay nadie dentro: así no atrapa al que acaba de dejar la armadura.
			be.setSolid(be.holding() && !be.busy()
					&& (state.getValue(ArmorStationBlock.SUIT) || level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
							new net.minecraft.world.phys.AABB(pos).expandTowards(0, 1, 0)).isEmpty()));
		}
		long age = level.getGameTime() - be.started;
		if (be.wearer == null || age < 0 || age > ANIMATION_TICKS) {
			return;
		}
		ServerLevel server = (ServerLevel) level;
		if (age > 4 && age % 4 == 0) {
			server.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.3, 0.6, 0.3, 0.02);
		}
		if (age == SWAP_TICK) {
			Player player = level.getPlayerByUUID(be.wearer);
			// Si se ha ido o ha muerto, no se mueve nada.
			if (player == null || !player.isAlive() || player.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) > 4.0) {
				return;
			}
			if (be.equipping) {
				be.equip(player);
			} else {
				be.store(player);
			}
			level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_COPPER.value(), SoundSource.BLOCKS, 1f, 1f);
			be.changed();
		} else if (age == ANIMATION_TICKS - 8) {
			level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.8f, 1.2f);
		}
	}

	private void equip(Player player) {
		for (int i = 0; i < SLOTS.length; i++) {
			if (armor[i].isEmpty()) {
				continue;
			}
			ItemStack worn = player.getItemBySlot(SLOTS[i]);
			if (cursed(worn)) {
				continue;
			}
			ItemStack piece = armor[i];
			armor[i] = ItemStack.EMPTY;
			player.setItemSlot(SLOTS[i], piece);
			// Lo que llevaba antes va al inventario.
			if (!worn.isEmpty() && !player.getInventory().add(worn)) {
				player.drop(worn, false);
			}
		}
	}

	private void store(Player player) {
		if (player instanceof ServerPlayer server) {
			dev.copperworks.item.SuitIntegrity.forget(server);
		}
		for (int i = 0; i < SLOTS.length; i++) {
			ItemStack worn = player.getItemBySlot(SLOTS[i]);
			if (armor[i].isEmpty() && worn.getItem() instanceof MechArmorItem && !cursed(worn)) {
				armor[i] = worn.copy();
				player.setItemSlot(SLOTS[i], ItemStack.EMPTY);
			}
		}
	}

	/** Pone o quita la caja maciza en las dos mitades. */
	private void setSolid(boolean solid) {
		for (BlockPos half : new BlockPos[] { worldPosition, worldPosition.above() }) {
			BlockState state = level.getBlockState(half);
			if (state.getBlock() instanceof ArmorStationBlock && state.getValue(ArmorStationBlock.SUIT) != solid) {
				level.setBlock(half, state.setValue(ArmorStationBlock.SUIT, solid), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}

	private void changed() {
		setChanged();
		if (level != null) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/** La armadura guardada es parte de la estación: si se rompe, se rompe con ella y no suelta nada. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null && holding()) {
			level.playSound(null, pos, SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 1f, 0.8f);
		}
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		for (int i = 0; i < SLOTS.length; i++) {
			if (!armor[i].isEmpty()) {
				output.store(SLOTS[i].getName(), ItemStack.CODEC, armor[i]);
			}
		}
		output.putLong("Started", started);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		for (int i = 0; i < SLOTS.length; i++) {
			armor[i] = input.read(SLOTS[i].getName(), ItemStack.CODEC).orElse(ItemStack.EMPTY);
		}
		started = input.getLongOr("Started", -1000);
	}
}
