package dev.copperworks.client;

import java.util.ArrayList;
import java.util.List;

import dev.copperworks.block.AirTurbineBlockEntity;
import dev.copperworks.block.BoilerBlockEntity;
import dev.copperworks.block.CompressorBlockEntity;
import dev.copperworks.block.CrankBlock;
import dev.copperworks.block.FlywheelBlockEntity;
import dev.copperworks.block.LargeWheelBlockEntity;
import dev.copperworks.block.RedstoneEngineBlockEntity;
import dev.copperworks.block.SteamEngineBlockEntity;
import dev.copperworks.block.WaterWheelBlock;
import dev.copperworks.entity.Locomotive;
import dev.copperworks.item.AirTankItem;
import dev.copperworks.item.PaintCanItem;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * En la descripción de cada cosa, lo que gasta (en dorado) y lo que genera (en verde). La fuerza de las máquinas sale del
 * propio bloque, así que la descripción no se puede quedar atrás si cambia.
 */
public final class UsageTooltips {
	static void init() {
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			List<Component> add = describe(stack.getItem());
			if (!add.isEmpty()) {
				// Justo debajo del nombre.
				lines.addAll(Math.min(1, lines.size()), add);
			}
		});
	}

	public static List<Component> describe(Item item) {
		List<Component> out = new ArrayList<>();
		if (item instanceof BlockItem blockItem) {
			block(out, blockItem.getBlock());
		} else if (item == ModItems.AIR_TANK) {
			note(out, "air_tank", AirTankItem.CAPACITY, AirTankItem.CAPACITY / 20);
		} else if (item == ModItems.WINDMILL_SAIL) {
			note(out, "windmill_sail");
		} else if (item == ModItems.MECH_CHESTPLATE) {
			uses(out, "jetpack", AirTankItem.CAPACITY / 20);
			note(out, "jetpack_rust");
		} else if (item == ModItems.COPPER_LOCOMOTIVE) {
			uses(out, "locomotive");
			note(out, "locomotive_tank", Locomotive.AIR_CAPACITY);
		} else if (item instanceof PaintCanItem) {
			uses(out, "paint", PaintCanItem.USES);
		}
		return out;
	}

	private static void block(List<Component> out, Block block) {
		if (block == ModBlocks.WATER_WHEEL) {
			gives(out, "power", WaterWheelBlock.CAPACITY, WaterWheelBlock.RPM);
			note(out, "water_wheel");
			return;
		}
		if (block == ModBlocks.WINDMILL) {
			gives(out, "windmill");
			gives(out, "windmill_rpm");
			note(out, "windmill_room");
			return;
		}
		if (block == ModBlocks.BOILER) {
			uses(out, "boiler", BoilerBlockEntity.TICKS_PER_BUCKET / 20);
			note(out, "boiler_engine");
			return;
		}
		if (block == ModBlocks.STEAM_ENGINE) {
			gives(out, "steam_engine", SteamEngineBlockEntity.FORCE_PER_BOILER, SteamEngineBlockEntity.RPM);
			return;
		}
		if (block == ModBlocks.LARGE_WATER_WHEEL) {
			gives(out, "power", LargeWheelBlockEntity.FORCE, LargeWheelBlockEntity.RPM);
			note(out, "large_water_wheel");
			return;
		}
		if (block == ModBlocks.AIR_TURBINE) {
			gives(out, "power", AirTurbineBlockEntity.FORCE, AirTurbineBlockEntity.RPM);
			uses(out, "air_turbine");
			return;
		}
		if (block == ModBlocks.REDSTONE_ENGINE) {
			gives(out, "power", RedstoneEngineBlockEntity.FORCE, RedstoneEngineBlockEntity.RPM);
			uses(out, "redstone_engine", RedstoneEngineBlockEntity.TICKS_PER_DUST / 20);
			return;
		}
		if (block == ModBlocks.FLYWHEEL) {
			gives(out, "flywheel");
			gives(out, "flywheel_peak", FlywheelBlockEntity.PEAK);
			note(out, "flywheel_room");
			return;
		}
		if (block == ModBlocks.COPPER_CRANK) {
			gives(out, "power", CrankBlock.CAPACITY, CrankBlock.RPM);
			uses(out, "hunger");
			return;
		}
		if (block == ModBlocks.COPPER_MULTIPLIER) {
			gives(out, "multiplier");
			note(out, "multiplier_cost");
			return;
		}
		if (block == ModBlocks.ROBOT_BEACON) {
			note(out, "robots");
			uses(out, "robot_cleaner");
			uses(out, "robot_harvester");
			uses(out, "robot_guardian");
			uses(out, "robot_patrol");
			uses(out, "robot_mechanic");
			return;
		}
		if (!(block instanceof KineticBlock kinetic)) {
			return;
		}
		float perRpm = kinetic.stressPerRpm(block.defaultBlockState());
		if (perRpm <= 0f) {
			return;
		}
		// Las dos velocidades de siempre: la rueda (16) y la manivela (32).
		boolean belt = block == ModBlocks.COPPER_CONVEYOR;
		uses(out, belt ? "stress_belt" : "stress", Math.round(perRpm * 16), Math.round(perRpm * 32));
		if (block == ModBlocks.COMPRESSOR) {
			gives(out, "air", Math.round(AirTankItem.CAPACITY / (0.4f * 20f)));
			uses(out, "water", CompressorBlockEntity.TICKS_PER_BUCKET / 20);
		} else if (block == ModBlocks.WATER_PUMP) {
			gives(out, "pump");
		} else if (block == ModBlocks.COPPER_CHARGER) {
			gives(out, "charger");
			note(out, "charger_guard");
		} else if (block == ModBlocks.COPPER_QUARRY) {
			uses(out, "beams");
		}
	}

	private static void uses(List<Component> out, String key, Object... args) {
		line(out, ChatFormatting.GOLD, key, args);
	}

	private static void gives(List<Component> out, String key, Object... args) {
		line(out, ChatFormatting.GREEN, key, args);
	}

	private static void note(List<Component> out, String key, Object... args) {
		line(out, ChatFormatting.GRAY, key, args);
	}

	private static void line(List<Component> out, ChatFormatting color, String key, Object... args) {
		out.add(Component.translatable("tooltip.copperworks.use." + key, args).withStyle(color));
	}
}
