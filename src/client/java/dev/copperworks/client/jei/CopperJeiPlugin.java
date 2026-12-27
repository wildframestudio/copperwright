package dev.copperworks.client.jei;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.ArmorStationBlockEntity;
import dev.copperworks.block.CrusherBlockEntity;
import dev.copperworks.block.CrusherRecipes;
import dev.copperworks.block.Oxidation;
import dev.copperworks.block.PressBlockEntity;
import dev.copperworks.block.RobotType;
import dev.copperworks.block.Upgrade;
import dev.copperworks.client.book.ManualRecipes;
import dev.copperworks.item.AirTankItem;
import dev.copperworks.item.BlueprintItem;
import dev.copperworks.registry.ModBlocks;
import dev.copperworks.registry.ModComponents;
import dev.copperworks.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * Lo que JEI no puede saber solo: lo que hace cada máquina del mod. JEI carga esta clase únicamente si está instalado
 * (entrada {@code jei_mod_plugin} de fabric.mod.json), así que el mod funciona igual sin él.
 */
@JeiPlugin
public class CopperJeiPlugin implements IModPlugin {
	private record Machine(IRecipeType<Exchange> type, ItemLike station) {
	}

	private static final Machine CRUSHER = machine("crusher", ModBlocks.CRUSHER);
	private static final Machine PRESS = machine("press", ModBlocks.COPPER_PRESS);
	private static final Machine ASSEMBLER = machine("assembler", ModBlocks.ASSEMBLER_PANEL);
	private static final Machine DESIGN = machine("design", ModBlocks.BLUEPRINT_TABLE);
	private static final Machine COMPRESSOR = machine("compressor", ModBlocks.COMPRESSOR);
	private static final Machine ARMOR = machine("armor_station", ModBlocks.ARMOR_STATION);
	private static final Machine ROBOTS = machine("robots", ModBlocks.ROBOT_BEACON);
	private static final List<Machine> MACHINES = List.of(CRUSHER, PRESS, ASSEMBLER, DESIGN, COMPRESSOR, ARMOR, ROBOTS);

	private static Machine machine(String name, ItemLike station) {
		return new Machine(IRecipeType.create(CopperWorks.id(name), Exchange.class), station);
	}

	@Override
	public Identifier getPluginUid() {
		return CopperWorks.id("jei");
	}

	@Override
	public void registerItemSubtypes(ISubtypeRegistration registration) {
		// Cada plano es distinto según lo que fabrica; el tanque, según esté lleno o no.
		registration.registerFromDataComponentTypes(ModItems.BLUEPRINT, ModComponents.BLUEPRINT);
		registration.registerSubtypeInterpreter(ModItems.AIR_TANK,
				(stack, context) -> AirTankItem.air(stack) >= AirTankItem.CAPACITY ? "full" : "empty");
	}

	@Override
	public void registerCategories(IRecipeCategoryRegistration registration) {
		Map<IRecipeType<Exchange>, List<Exchange>> recipes = recipes();
		for (Machine machine : MACHINES) {
			registration.addRecipeCategories(new MachineCategory(machine.type(),
					Component.translatable("jei.copperworks." + machine.type().getUid().getPath()), new ItemStack(machine.station()),
					registration.getJeiHelpers().getGuiHelper(), recipes.get(machine.type())));
		}
	}

	@Override
	public void registerRecipes(IRecipeRegistration registration) {
		recipes().forEach(registration::addRecipes);
		info(registration);
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		for (Machine machine : MACHINES) {
			registration.addCraftingStation(machine.type(), machine.station());
		}
		registration.addCraftingStation(ASSEMBLER.type(), ModBlocks.ASSEMBLER_ARM);
	}

	// ------------------------------------------------------------------ recetas

	static Map<IRecipeType<Exchange>, List<Exchange>> recipes() {
		Map<IRecipeType<Exchange>, List<Exchange>> out = new LinkedHashMap<>();
		out.put(CRUSHER.type(), crusher());
		out.put(PRESS.type(), press());
		out.put(ASSEMBLER.type(), assembler());
		out.put(DESIGN.type(), designs());
		out.put(COMPRESSOR.type(), compressor());
		out.put(ARMOR.type(), armor());
		out.put(ROBOTS.type(), robots());
		return out;
	}

	private static Exchange.Note note(int icon, String key, Object... args) {
		return new Exchange.Note(icon, Component.translatable("jei.copperworks." + key, args));
	}

	private static Identifier id(String machine, Item item) {
		return CopperWorks.id(machine + "/" + BuiltInRegistries.ITEM.getKey(item).getPath());
	}

	private static List<Exchange> crusher() {
		List<Exchange> out = new ArrayList<>();
		CrusherRecipes.all().forEach((item, result) -> {
			List<Exchange.Note> notes = new ArrayList<>();
			notes.add(note(JeiArt.CLOCK, "work", CrusherBlockEntity.WORK_PER_ITEM / 20));
			if (result.bonusChance() > 0) {
				notes.add(note(JeiArt.CHANCE, "bonus", Math.round(result.bonusChance() * 100)));
			}
			out.add(new Exchange(id("crusher", item), List.of(List.of(new ItemStack(item))),
					List.of(new ItemStack(result.item().get(), result.count())), notes, null));
		});
		return out;
	}

	private static List<Exchange> press() {
		List<Exchange> out = new ArrayList<>();
		for (Item ingot : List.of(Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT)) {
			out.add(new Exchange(id("press", ingot), List.of(List.of(new ItemStack(ingot))),
					List.of(new ItemStack(PressBlockEntity.plateFor(new ItemStack(ingot)))),
					List.of(note(JeiArt.CLOCK, "press.work", PressBlockEntity.WORK_PER_ITEM / 20)), null));
		}
		return out;
	}

	/** Los objetos del mod: las recetas de la ensambladora y de la mesa llevan el nombre de lo que fabrican. */
	private static List<Item> ours() {
		return BuiltInRegistries.ITEM.stream()
				.filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(CopperWorks.MOD_ID)).toList();
	}

	private static List<Exchange> assembler() {
		List<Exchange> out = new ArrayList<>();
		for (Item item : ours()) {
			ManualRecipes.Assembly recipe = ManualRecipes.assembly(BuiltInRegistries.ITEM.getKey(item).getPath());
			if (recipe == null) {
				continue;
			}
			List<List<ItemStack>> inputs = new ArrayList<>();
			inputs.add(List.of(BlueprintItem.of(BuiltInRegistries.ITEM.getKey(item))));
			inputs.addAll(recipe.ingredients());
			out.add(new Exchange(id("assembler", item), inputs, List.of(recipe.result()),
					List.of(note(JeiArt.CLOCK, "work", recipe.time() / 20), note(JeiArt.SPIN, "assembler.spin")), null));
		}
		return out;
	}

	private static List<Exchange> designs() {
		List<Exchange> out = new ArrayList<>();
		for (Item item : ours()) {
			ManualRecipes.Design design = ManualRecipes.design(BuiltInRegistries.ITEM.getKey(item).getPath());
			if (design == null) {
				continue;
			}
			List<List<ItemStack>> inputs = new ArrayList<>();
			inputs.add(List.of(new ItemStack(ModItems.BLUEPRINT_BLANK)));
			inputs.add(List.of(new ItemStack(Items.LAPIS_LAZULI, design.ink())));
			inputs.addAll(design.materials());
			out.add(new Exchange(id("design", item), inputs, List.of(BlueprintItem.of(BuiltInRegistries.ITEM.getKey(item))),
					List.of(note(JeiArt.INK, "design.requires", design.requires().getHoverName())), null));
		}
		return out;
	}

	private static List<Exchange> compressor() {
		ItemStack full = new ItemStack(ModItems.AIR_TANK);
		AirTankItem.setAir(full, AirTankItem.CAPACITY);
		return List.of(new Exchange(CopperWorks.id("compressor/air_tank"), List.of(List.of(new ItemStack(ModItems.AIR_TANK))),
				List.of(full), List.of(note(JeiArt.SPIN, "compressor.spin"), note(JeiArt.DROP, "compressor.water")), null));
	}

	private static List<Exchange> armor() {
		return List.of(new Exchange(CopperWorks.id("armor_station/mech"),
				ArmorStationBlockEntity.cost().stream().map(List::of).toList(),
				List.of(new ItemStack(ModItems.MECH_HELMET), new ItemStack(ModItems.MECH_CHESTPLATE),
						new ItemStack(ModItems.MECH_LEGGINGS), new ItemStack(ModItems.MECH_BOOTS)),
				List.of(note(JeiArt.SPIN, "armor_station.spin")), null));
	}

	private static List<Exchange> robots() {
		List<Exchange> out = new ArrayList<>();
		for (RobotType robot : RobotType.values()) {
			String name = robot.name().toLowerCase(java.util.Locale.ROOT);
			out.add(new Exchange(CopperWorks.id("robots/" + name), robot.cost().stream().map(List::of).toList(), List.of(),
					List.of(new Exchange.Note(JeiArt.SPIN, Component.translatable("entity.copperworks." + name + "_robot"))), robot));
		}
		return out;
	}

	// ------------------------------------------------------------------ páginas de información

	private static void info(IRecipeRegistration registration) {
		registration.addItemStackInfo(List.of(new ItemStack(ModBlocks.COPPER_QUARRY), new ItemStack(ModBlocks.QUARRY_MARKER),
				new ItemStack(ModItems.QUARRY_BEAM)), Component.translatable("jei.copperworks.info.quarry"));
		ModItems.UPGRADES.forEach((upgrade, item) -> registration.addIngredientInfo(item,
				Component.translatable("item.copperworks." + upgrade.id + ".desc"),
				Component.translatable("tooltip.copperworks.upgrade." + who(upgrade)),
				Component.translatable("jei.copperworks.info.upgrade")));
		registration.addIngredientInfo(ModBlocks.ROBOT_BEACON, Component.translatable("jei.copperworks.info.beacon"));
		List<ItemStack> knight = new ArrayList<>(List.of(new ItemStack(ModItems.BROKEN_SWORD), new ItemStack(ModItems.KNIGHT_SWORD)));
		ModItems.KNIGHT_ESSENCES.forEach(essence -> knight.add(new ItemStack(essence)));
		registration.addItemStackInfo(knight, Component.translatable("jei.copperworks.info.knight"));
		// El óxido va el último, para que lo propio de cada cosa salga en la primera página.
		List<ItemStack> rusting = ours().stream()
				.filter(item -> item instanceof BlockItem block && block.getBlock().defaultBlockState().hasProperty(Oxidation.STAGE))
				.map(ItemStack::new).toList();
		registration.addItemStackInfo(rusting, Component.translatable("jei.copperworks.info.rust"));
	}

	private static String who(Upgrade upgrade) {
		return upgrade.only == null ? "global" : upgrade.only.name().toLowerCase(java.util.Locale.ROOT);
	}
}
