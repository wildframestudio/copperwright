package dev.copperworks.item;

import dev.copperworks.block.RegulatorBlock;
import dev.copperworks.block.RegulatorMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Mando del regulador: clic derecho abre desde lejos el panel del regulador que se le enlazó con el emparejador. */
public class RegulatorRemoteItem extends Item {
	public RegulatorRemoteItem(Properties properties) {
		super(properties);
	}

	/** Regulador enlazado, o null. */
	public static BlockPos linked(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return null;
		}
		return data.copyTag().getIntArray("Reg").filter(a -> a.length == 3).map(a -> new BlockPos(a[0], a[1], a[2])).orElse(null);
	}

	private static String dimension(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? "" : data.copyTag().getStringOr("Dim", "");
	}

	public static boolean linksTo(ItemStack stack, Level level, BlockPos pos) {
		return pos.equals(linked(stack)) && level.dimension().identifier().toString().equals(dimension(stack));
	}

	/** Lo enlaza el emparejador. */
	public static void link(ItemStack stack, Level level, BlockPos pos) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			tag.putIntArray("Reg", new int[] { pos.getX(), pos.getY(), pos.getZ() });
			tag.putString("Dim", level.dimension().identifier().toString());
		});
	}

	public static void unlink(ItemStack stack) {
		stack.remove(DataComponents.CUSTOM_DATA);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = linked(stack);
		String problem = null;
		if (pos == null) {
			problem = "remote_unlinked";
		} else if (!level.dimension().identifier().toString().equals(dimension(stack))) {
			problem = "remote_dimension";
		} else if (!level.isLoaded(pos)) {
			problem = "remote_too_far";
		} else if (!(level.getBlockState(pos).getBlock() instanceof RegulatorBlock)) {
			problem = "remote_missing";
		}
		if (problem != null) {
			player.sendOverlayMessage(Component.translatable("message.copperworks." + problem));
			return InteractionResult.FAIL;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.openMenu(new ExtendedMenuProvider<BlockPos>() {
				@Override
				public BlockPos getScreenOpeningData(ServerPlayer p) {
					return pos;
				}

				@Override
				public Component getDisplayName() {
					return level.getBlockState(pos).getBlock().getName();
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
					return new RegulatorMenu(id, inv, pos, true);
				}
			});
		}
		return InteractionResult.SUCCESS;
	}
}
