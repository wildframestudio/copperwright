package dev.copperworks.item;

import java.util.function.Consumer;

import dev.copperworks.net.TrainNet;
import dev.copperworks.train.RouteSheet;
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

/** La hoja de ruta: se abre con clic derecho y se mete en la locomotora. */
public class RouteSheetItem extends Item {
	public RouteSheetItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer user) {
			TrainNet.openRoute(user, hand);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		int number = 1;
		for (RouteSheet.Stop stop : RouteSheet.stops(stack)) {
			var line = Component.literal(number++ + ". " + stop.station() + " · ")
					.append(Component.translatable("gui.copperworks.route." + stop.what().name().toLowerCase(java.util.Locale.ROOT)));
			if (stop.what() != RouteSheet.Action.PASS && stop.leaves() != RouteSheet.When.DONE) {
				line.append(" · ").append(stop.leaves() == RouteSheet.When.TIME ? Component.translatable("gui.copperworks.route.when.time", stop.seconds())
						: Component.translatable("gui.copperworks.route.when." + stop.leaves().name().toLowerCase(java.util.Locale.ROOT)));
			}
			if (!stop.filter().isEmpty()) {
				line.append(" · ").append(Component.translatable("gui.copperworks.route.filtered", stop.filter().size()));
			}
			lines.accept(line.withStyle(ChatFormatting.GRAY));
		}
	}
}
