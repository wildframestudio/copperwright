package dev.copperworks.item;

import dev.copperworks.entity.Locomotive;
import dev.copperworks.train.Wagon;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BaseRailBlock;

/** Un vagón: se engancha usándolo en el tren o en una vía que el tren tenga debajo. */
public class WagonItem extends Item {
	private final Wagon.Kind kind;

	public WagonItem(Properties properties) {
		this(properties, Wagon.Kind.CARGO);
	}

	public WagonItem(Properties properties, Wagon.Kind kind) {
		super(properties);
		this.kind = kind;
	}

	public Wagon.Kind kind() {
		return kind;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!BaseRailBlock.isRail(context.getLevel().getBlockState(context.getClickedPos()))) {
			return InteractionResult.PASS;
		}
		if (context.getLevel() instanceof ServerLevel server && context.getPlayer() instanceof ServerPlayer player) {
			Locomotive loco = Locomotive.on(server, context.getClickedPos());
			if (loco == null) {
				player.sendOverlayMessage(Component.translatable("message.copperworks.train.no_train"));
				return InteractionResult.FAIL;
			}
			loco.addWagon(server, player, context.getItemInHand());
		}
		return InteractionResult.SUCCESS;
	}
}
