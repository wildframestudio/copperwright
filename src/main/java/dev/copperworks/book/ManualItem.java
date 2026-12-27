package dev.copperworks.book;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** El manual del ingeniero de cobre: con clic derecho se abre. */
public class ManualItem extends Item {
	public ManualItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer server) {
			Manual.open(server, Manual.oxidation(player.getItemInHand(hand)), false);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("item.copperworks.copper_manual.desc").withStyle(ChatFormatting.GRAY));
		if (Manual.waxed(stack)) {
			lines.accept(Component.translatable("item.copperworks.knight_sword.waxed").withStyle(ChatFormatting.GOLD));
		}
	}
}
