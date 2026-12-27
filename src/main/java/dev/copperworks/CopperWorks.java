package dev.copperworks;

import dev.copperworks.block.CrusherRecipes;
import dev.copperworks.registry.ModBlockEntities;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.registry.ModCreativeTab;
import dev.copperworks.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CopperWorks implements ModInitializer {
	public static final String MOD_ID = "copperworks";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		dev.copperworks.registry.ModComponents.init();
		dev.copperworks.kinetic.Kinetics.init();
		ModBlocks.init();
		ModItems.init();
		dev.copperworks.registry.ModLoot.init();
		dev.copperworks.registry.ModEntities.init();
		ModBlockEntities.init();
		dev.copperworks.registry.ModGameRules.init();
		dev.copperworks.registry.ModMenus.init();
		ModCreativeTab.init();
		dev.copperworks.deco.DecoBlocks.init();
		dev.copperworks.item.SuitIntegrity.init();
		// Lo que InventoryMixin no dejó caer pasa al jugador que reaparece.
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.COPY_FROM.register((old, player, alive) -> {
			for (var slot : dev.copperworks.block.ArmorStationBlockEntity.SLOTS) {
				if (!alive && old.getItemBySlot(slot).getItem() instanceof dev.copperworks.item.MechArmorItem) {
					player.setItemSlot(slot, old.getItemBySlot(slot).copy());
				}
			}
		});
		dev.copperworks.item.WrenchItem.init();
		dev.copperworks.link.LinkServer.init();
		dev.copperworks.block.CrankBlock.init();
		CrusherRecipes.init();
		dev.copperworks.block.AssemblerRecipes.init();
		dev.copperworks.block.BlueprintDesigns.init();
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay().register(dev.copperworks.net.KnightEffectPayload.TYPE,
				dev.copperworks.net.KnightEffectPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay().register(dev.copperworks.net.KnightChallengePayload.TYPE,
				dev.copperworks.net.KnightChallengePayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.serverboundPlay().register(dev.copperworks.net.KnightAcceptPayload.TYPE,
				dev.copperworks.net.KnightAcceptPayload.CODEC);
		dev.copperworks.registry.ModSounds.init();
		dev.copperworks.registry.ModParticles.init();
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay().register(dev.copperworks.net.BlueprintPayload.TYPE,
				dev.copperworks.net.BlueprintPayload.CODEC);
		dev.copperworks.registry.ModCommands.init();
		dev.copperworks.net.StorageInfoServer.init();
		dev.copperworks.net.BlockInfoServer.init();
		dev.copperworks.net.Jetpack.init();
		dev.copperworks.arena.KnightArena.init();
		dev.copperworks.arena.Invocation.init();
		dev.copperworks.item.KnightSwordItem.init();
		dev.copperworks.item.KnightPowers.init();
		dev.copperworks.net.TrainNet.init();
		dev.copperworks.paint.Paint.init();
		dev.copperworks.book.Manual.init();
		LOGGER.info("Copperwright cargado");
	}
}
