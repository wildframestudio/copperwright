package dev.copperworks.item;

import dev.copperworks.block.AssemblerRecipes;
import dev.copperworks.net.BlueprintPayload;
import dev.copperworks.registry.ModComponents;
import dev.copperworks.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Plano grabado: la ensambladora fabrica lo que diga. */
public class BlueprintItem extends Item {
	public BlueprintItem(Properties properties) {
		super(properties);
	}

	public static ItemStack of(Identifier result) {
		ItemStack stack = new ItemStack(ModItems.BLUEPRINT);
		stack.set(ModComponents.BLUEPRINT, result);
		return stack;
	}

	/** Clic derecho: desenrollarlo y mirarlo. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		AssemblerRecipes.Recipe recipe = AssemblerRecipes.forResult(player.getItemInHand(hand).get(ModComponents.BLUEPRINT));
		if (player instanceof ServerPlayer serverPlayer && recipe != null) {
			ServerPlayNetworking.send(serverPlayer, new BlueprintPayload(recipe.ingredients().stream().map(AssemblerRecipes.Part::icon).toList(),
					recipe.output(), recipe.time()));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public Component getName(ItemStack stack) {
		Identifier result = stack.get(ModComponents.BLUEPRINT);
		if (result == null) {
			return super.getName(stack);
		}
		return Component.translatable("item.copperworks.blueprint.of",
				new ItemStack(BuiltInRegistries.ITEM.getValue(result)).getHoverName());
	}
}
