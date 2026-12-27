package dev.copperworks.item;

import dev.copperworks.block.ArmBlock;
import dev.copperworks.block.ChargerBlock;
import dev.copperworks.block.ConveyorBlock;
import dev.copperworks.block.RobotBeaconBlock;
import dev.copperworks.block.ElbowBlock;
import dev.copperworks.block.ShaftBlock;
import dev.copperworks.block.WaterPipeBlock;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Llave inglesa. Agachado no se llama al bloque, así que ese clic se atiende aquí. */
public class WrenchItem extends Item {
	public WrenchItem(Properties properties) {
		super(properties);
	}

	/** Un golpe con la llave arranca al instante una tubería, un eje o un codo, y suelta el objeto. */
	public static void init() {
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			var state = level.getBlockState(pos);
			Block block = state.getBlock();
			if (!player.getItemInHand(hand).is(ModItems.COPPER_WRENCH) || player.isSpectator() || !player.mayBuild()
					|| !(block instanceof ShaftBlock || block instanceof ElbowBlock || block instanceof WaterPipeBlock
					|| block instanceof dev.copperworks.pipe.ItemPipeBlock)) {
				return InteractionResult.PASS;
			}
			if (level instanceof ServerLevel server && server.mayInteract(player, pos)) {
				server.destroyBlock(pos, !player.isCreative(), player);
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** La llave ya no empareja: si se intenta, se avisa de que ahora lo hace el emparejador. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		var level = context.getLevel();
		var pos = context.getClickedPos();
		var player = context.getPlayer();
		if (player == null || !player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		var block = level.getBlockState(pos).getBlock();
		if (block instanceof RobotBeaconBlock || block instanceof ChargerBlock || block instanceof ArmBlock) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.copperworks.use_linker"));
			}
			return InteractionResult.SUCCESS;
		}
		if (!(block instanceof ConveyorBlock belt)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			belt.chooseLead(level, pos);
		}
		return InteractionResult.SUCCESS;
	}
}
