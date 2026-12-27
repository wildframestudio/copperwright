package dev.copperworks.registry;

import java.util.Set;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * La espada rota no se fabrica: es un botín raro. Donde más sale es en el cofre de las ruinas (su tabla,
 * {@code loot_table/chests/knight_ruins}); aquí se añade, mucho más rara, a otros cofres del mundo para que quien no la
 * encuentre allí, o la pierda en el reto, pueda dar con otra.
 */
public final class ModLoot {
	private static final float CHANCE = 0.08f;

	private static final Set<ResourceKey<LootTable>> CHESTS = Set.of(BuiltInLootTables.SIMPLE_DUNGEON,
			BuiltInLootTables.ABANDONED_MINESHAFT, BuiltInLootTables.STRONGHOLD_CORRIDOR, BuiltInLootTables.STRONGHOLD_CROSSING,
			BuiltInLootTables.ANCIENT_CITY, BuiltInLootTables.DESERT_PYRAMID, BuiltInLootTables.JUNGLE_TEMPLE,
			BuiltInLootTables.SHIPWRECK_TREASURE);

	private ModLoot() {
	}

	public static void init() {
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			// Si un paquete de datos ha cambiado ese cofre, se respeta lo que haya puesto.
			if (source.isBuiltin() && CHESTS.contains(key)) {
				table.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1))
						.when(LootItemRandomChanceCondition.randomChance(CHANCE))
						.add(LootItem.lootTableItem(ModItems.BROKEN_SWORD)));
			}
		});
	}
}
