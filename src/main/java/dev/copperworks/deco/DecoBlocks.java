package dev.copperworks.deco;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import dev.copperworks.CopperWorks;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Los bloques de adorno de fábrica y su pestaña del creativo. No se oxidan. */
public final class DecoBlocks {
	/** En el orden de la pestaña del creativo. */
	private static final List<Block> ALL = new ArrayList<>();

	static {
		full("riveted_plates", DecoBlocks::metal, true, true);
		full("industrial_bricks", DecoBlocks::brick, true, true);
		add("cracked_industrial_bricks", Block::new, brick());
		add("sooty_industrial_bricks", Block::new, brick());
		full("plated_concrete", DecoBlocks::concrete, true, true);
		full("corrugated_sheet", DecoBlocks::metal, true, false);
		add("metal_grate", Block::new, metal().noOcclusion().sound(SoundType.COPPER_GRATE)
				.isViewBlocking((state, level, pos) -> false).isSuffocating((state, level, pos) -> false));
		add("safety_floor", Block::new, metal().mapColor(MapColor.COLOR_YELLOW));
		add("copper_beam", BeamBlock::new, metal().noOcclusion());
		add("riveted_pillar", RotatedPillarBlock::new, metal());
		add("catwalk", CatwalkBlock::new, metal().noOcclusion().sound(SoundType.COPPER_GRATE));
		add("copper_railing", FenceBlock::new, metal().noOcclusion());
		add("copper_ladder", p -> new LadderBlock(p) {
		}, metal().noOcclusion().pushReaction(PushReaction.DESTROY));
		add("industrial_window", p -> new IronBarsBlock(p) {
		}, metal().noOcclusion().sound(SoundType.GLASS));
		add("sliding_door", SlidingDoorBlock::new, metal().noOcclusion().pushReaction(PushReaction.DESTROY), DoubleHighBlockItem::new);
		add("roller_shutter", ShutterBlock::new, metal().noOcclusion());
		add("deco_pipe", DecoPipeBlock::new, metal().noOcclusion());
		add("deco_valve_pipe", DecoValveBlock::new, metal().noOcclusion());
		add("pressure_gauge", p -> new WallDecorBlock(p, 3, 3, 12, 13, 13, 16), metal().noOcclusion().noCollision());
		add("wall_dial", p -> new WallDecorBlock(p, 2, 2, 13, 14, 14, 16), metal().noOcclusion().noCollision());
		add("chimney", ChimneyBlock::new, brick().noOcclusion());
		add("industrial_lamp", LampBlock::new, metal().noOcclusion().sound(SoundType.LANTERN)
				.lightLevel(state -> state.getValue(LampBlock.LIT) ? 15 : 0));
		add("deco_gear", DecoGearBlock::new, metal().noOcclusion());
		add("factory_crate", p -> new StorageCrateBlock(p, Block.box(0, 0, 0, 16, 16, 16)), wood().noOcclusion());
		add("factory_barrel", p -> new StorageCrateBlock(p, Block.box(1, 0, 1, 15, 16, 15)), wood().noOcclusion());
		add("sign_danger", p -> new WallDecorBlock(p, 1, 3, 14, 15, 13, 16), metal().noOcclusion().noCollision());
		add("sign_voltage", p -> new WallDecorBlock(p, 1, 3, 14, 15, 13, 16), metal().noOcclusion().noCollision());
		add("sign_exit", p -> new WallDecorBlock(p, 1, 3, 14, 15, 13, 16), metal().noOcclusion().noCollision());
		add("heavy_chain", ChainBlock::new, metal().noOcclusion().sound(SoundType.CHAIN));
		add("ceiling_hook", HookBlock::new, metal().noOcclusion().noCollision().sound(SoundType.CHAIN));
	}

	public static final BlockEntityType<SlidingDoorBlockEntity> SLIDING_DOOR_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("sliding_door"),
			FabricBlockEntityTypeBuilder.create(SlidingDoorBlockEntity::new, block("sliding_door")).build());

	public static final BlockEntityType<DecoGearBlockEntity> DECO_GEAR_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("deco_gear"),
			FabricBlockEntityTypeBuilder.create(DecoGearBlockEntity::new, block("deco_gear")).build());

	public static final BlockEntityType<DecoValveBlockEntity> VALVE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("deco_valve"),
			FabricBlockEntityTypeBuilder.create(DecoValveBlockEntity::new, block("deco_valve_pipe")).build());

	public static final BlockEntityType<StorageCrateBlockEntity> CRATE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, CopperWorks.id("storage_crate"),
			FabricBlockEntityTypeBuilder.create(StorageCrateBlockEntity::new, block("factory_crate"), block("factory_barrel")).build());

	public static final MenuType<ChestMenu> CRATE_MENU = Registry.register(BuiltInRegistries.MENU, CopperWorks.id("storage_crate"),
			new MenuType<>((id, inventory) -> new ChestMenu(DecoBlocks.CRATE_MENU, id, inventory, new SimpleContainer(27), 3),
					FeatureFlags.VANILLA_SET));

	public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, CopperWorks.id("main_deco"),
			FabricCreativeModeTab.builder()
					.title(Component.translatable("itemGroup.copperworks.deco"))
					.icon(() -> new ItemStack(block("industrial_bricks")))
					.backgroundTexture(CopperWorks.id("textures/gui/creative_copper.png"))
					.displayItems((params, output) -> {
						ALL.forEach(output::accept);
						// Las patas de cinta también decoran.
						output.accept(dev.copperworks.registry.ModBlocks.CONVEYOR_LEGS);
					})
					.build());

	private DecoBlocks() {
	}

	public static void init() {
	}

	public static Block block(String name) {
		return BuiltInRegistries.BLOCK.getValue(CopperWorks.id(name));
	}

	private static BlockBehaviour.Properties metal() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).sound(SoundType.COPPER).strength(2.5f, 6f);
	}

	private static BlockBehaviour.Properties brick() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).sound(SoundType.STONE).strength(2f, 6f);
	}

	private static BlockBehaviour.Properties concrete() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).sound(SoundType.STONE).strength(2f, 6f);
	}

	private static BlockBehaviour.Properties wood() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(2f, 3f);
	}

	/** Un material de construcción: bloque, losa, escaleras y, si toca, muro. */
	private static void full(String name, java.util.function.Supplier<BlockBehaviour.Properties> properties, boolean stairs, boolean wall) {
		Block base = add(name, Block::new, properties.get());
		add(name + "_slab", SlabBlock::new, properties.get());
		if (stairs) {
			add(name + "_stairs", p -> new StairBlock(base.defaultBlockState(), p) {
			}, properties.get());
		}
		if (wall) {
			add(name + "_wall", WallBlock::new, properties.get());
		}
	}

	private static Block add(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		return add(name, factory, properties, BlockItem::new);
	}

	private static Block add(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties,
			java.util.function.BiFunction<Block, Item.Properties, Item> itemFactory) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, CopperWorks.id(name));
		Block block = factory.apply(properties.setId(blockKey));
		Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, CopperWorks.id(name));
		Item item = itemFactory.apply(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
		Registry.register(BuiltInRegistries.ITEM, itemKey, item);
		ALL.add(block);
		return block;
	}
}
