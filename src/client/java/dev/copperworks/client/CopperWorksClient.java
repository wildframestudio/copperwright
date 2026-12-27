package dev.copperworks.client;

import dev.copperworks.registry.ModBlockEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;

public class CopperWorksClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		dev.copperworks.block.ChargerBlock.toggleRange = Highlights::toggle;
		UsageTooltips.init();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(JetpackClient::tick);
		BlockEntityRendererRegistry.register(ModBlockEntities.ITEM_PIPE, ItemPipeRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.QUARRY, QuarryRenderers.QuarryRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.QUARRY_MARKER, QuarryRenderers.MarkerRenderer::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.QUARRY, QuarryScreen::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.CHARGER, ChargerTerminalRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.STATION_SIGN, StationSignRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.STATION_CLOCK, StationDecorRenderers.Clock::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.TRACK_SIGNAL, TrackSignalRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.STATION_PLANTER, StationDecorRenderers.Planter::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.ROBOT_BEACON, SpinningRenderers.BeaconRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.WATER_WHEEL, SpinningRenderers.WheelRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.CRANK, SpinningRenderers.CrankRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.GEARBOX, SpinningRenderers.GearboxRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.SHAFT, SpinningRenderers.ShaftRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.CRUSHER, SpinningRenderers.CrusherRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.PRESS, SpinningRenderers.PressRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.DRILL, SpinningRenderers.DrillRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.CONVEYOR, SpinningRenderers.ConveyorRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.BELT_JUNCTION, SpinningRenderers.JunctionRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.ARM, SpinningRenderers.ArmRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.ELBOW, SpinningRenderers.ElbowRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.WATER_PUMP, SpinningRenderers.PumpRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.WATER_TAP, SpinningRenderers.TapRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.COMPRESSOR, SpinningRenderers.CompressorRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.ELEVATOR_MOTOR, ElevatorRenderers.Motor::new);
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(ElevatorPlatformModel.LAYER, ElevatorPlatformModel::createBodyLayer);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.ELEVATOR_PLATFORM, ElevatorRenderers.Platform::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.ELEVATOR_PANEL, net.minecraft.client.renderer.entity.NoopRenderer::new);
		BlockEntityRendererRegistry.register(dev.copperworks.deco.DecoBlocks.SLIDING_DOOR_ENTITY, DecoRenderers.Door::new);
		BlockEntityRendererRegistry.register(dev.copperworks.deco.DecoBlocks.DECO_GEAR_ENTITY, DecoRenderers.Gear::new);
		BlockEntityRendererRegistry.register(dev.copperworks.deco.DecoBlocks.VALVE_ENTITY, DecoRenderers.Valve::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.deco.DecoBlocks.CRATE_MENU, StorageCrateScreen::new);
		ConnectedTextures.register();
		dev.copperworks.client.paint.PaintClient.register();
		dev.copperworks.client.link.LinkerOverlay.init();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(dev.copperworks.client.link.LinkerOverlay::tick);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(dev.copperworks.client.link.LinkerOverlay::render);
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(dev.copperworks.CopperWorks.id("linker"),
				new dev.copperworks.client.link.LinkerHud());
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.LinkerMenuPayload.TYPE,
				(payload, context) -> context.client().setScreen(new dev.copperworks.client.link.LinkerWheelScreen(payload)));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.LinkerLinksPayload.TYPE,
				(payload, context) -> dev.copperworks.client.link.LinkerOverlay.receive(payload));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.LinkerShowPayload.TYPE,
				(payload, context) -> {
					payload.range().ifPresent(Highlights::toggle);
					dev.copperworks.client.link.LinkerOverlay.receive(payload);
				});
		MechArmorRenderer.register();
		KnightArmorRenderer.register();
		BlockEntityRendererRegistry.register(ModBlockEntities.ARMOR_STATION, ArmorStationRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.ASSEMBLER_ARM, AssemblerRenderers.Arm::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.ASSEMBLER, AssemblerRenderers.Panel::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.BLUEPRINT_TABLE, BlueprintTableRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(dev.copperworks.CopperWorks.id("air"), new AirHud());
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(CleanerRobotModel.LAYER, CleanerRobotModel::createBodyLayer);
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(GuardianRobotModel.LAYER, GuardianRobotModel::createBodyLayer);
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(MechanicRobotModel.LAYER, MechanicRobotModel::createBodyLayer);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.CLEANER_ROBOT, CleanerRobotModel.Renderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(HarvesterRobotModel.LAYER, HarvesterRobotModel::createBodyLayer);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.HARVESTER_ROBOT, HarvesterRobotModel.Renderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.GUARDIAN_ROBOT, GuardianRobotModel.Renderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.MECHANIC_ROBOT, MechanicRobotModel.Renderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.MECH_SUIT, MechSuitRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(CopperKnightRenderer.LAYER, KnightGeometry::createBodyLayer);
		net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(KnightThroneRenderer.LAYER, ThroneGeometry::createBodyLayer);
		BlockEntityRendererRegistry.register(ModBlockEntities.KNIGHT_THRONE, KnightThroneRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.COPPER_KNIGHT, CopperKnightRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.PHANTOM_SWORD,
				PhantomSwordRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.STUCK_SWORD,
				StuckSwordRenderer::new);
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.KnightChallengePayload.TYPE,
				(payload, context) -> context.client().setScreen(new KnightChallengeScreen(payload.pedestal(), payload.wins())));
		var keys = net.minecraft.client.KeyMapping.Category.register(dev.copperworks.CopperWorks.id("main"));
		net.minecraft.client.KeyMapping gogglesKey = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
				new net.minecraft.client.KeyMapping("key.copperworks.goggles", com.mojang.blaze3d.platform.InputConstants.KEY_G,
						keys));
		SuitKey.register(keys);
		dev.copperworks.client.guide.GuideKeys.register(keys);
		dev.copperworks.client.book.ManualClient.register(keys);
		KnightPowersHud.register(keys);
		net.minecraft.client.KeyMapping trainKey = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(
				new net.minecraft.client.KeyMapping("key.copperworks.train_drive", com.mojang.blaze3d.platform.InputConstants.KEY_COMMA, keys));
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (trainKey.consumeClick()) {
				if (client.player != null && client.player.getVehicle() instanceof dev.copperworks.entity.TrainPart) {
					net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new dev.copperworks.net.TrainModePayload());
				}
			}
		});
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(TrainRide::tick);
		dev.copperworks.entity.TrainPart.localAboard = () -> {
			var player = net.minecraft.client.Minecraft.getInstance().player;
			return player != null && player.getVehicle() instanceof dev.copperworks.entity.TrainPart;
		};
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.TRAIN_LOCO,
				TrainRenderers.Car<dev.copperworks.entity.Locomotive>::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.TRAIN_WAGON,
				TrainRenderers.Car<dev.copperworks.entity.TrainCar>::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.TRAIN_PART,
				net.minecraft.client.renderer.entity.NoopRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(dev.copperworks.registry.ModEntities.STATION_SEAT,
				net.minecraft.client.renderer.entity.NoopRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(dev.copperworks.CopperWorks.id("train"), new TrainHud());
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.OpenRoutePayload.TYPE,
				(payload, context) -> context.client().setScreen(new RouteSheetScreen(payload)));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.OpenStationPayload.TYPE,
				(payload, context) -> context.client().setScreen(new StationScreen(payload)));
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (gogglesKey.consumeClick()) {
				GogglesHud.toggle();
			}
		});
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(Highlights::tick);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(KnightMusic::tick);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(KnightEffects::tick);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(SwordEffects::tick);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(PlayerMoves::tick);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(KnightEffects::render);
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.KnightEffectPayload.TYPE,
				(payload, context) -> KnightEffects.receive(payload));
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(dev.copperworks.CopperWorks.id("knight_bar"), new KnightBar());
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(dev.copperworks.CopperWorks.id("knight_drop"), new KnightDrop());
		net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance().register(dev.copperworks.registry.ModParticles.KNIGHT_SMOKE,
				KnightSmokeParticle.Provider::new);
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.StorageInfoPayload.TYPE,
				(payload, context) -> GogglesHud.receive(payload));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.BlockInfoPayload.TYPE,
				(payload, context) -> AimedInfo.receive(payload));
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(dev.copperworks.net.BlueprintPayload.TYPE,
				(payload, context) -> context.client().setScreen(new BlueprintScreen(payload)));
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.BELT_FILTER, BeltFilterScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.BELT_FILTER_ITEM, BeltFilterItemScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.CHARGER, ChargerScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.REGULATOR, RegulatorScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.ROBOT_BEACON, BeaconScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.HOSPITAL, HospitalScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.COMPRESSOR, CompressorScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.ARMOR_STATION, ArmorStationScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.ASSEMBLER, AssemblerScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(dev.copperworks.registry.ModMenus.BLUEPRINT_TABLE, BlueprintTableScreen::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.REGULATOR, SpinningRenderers.RegulatorRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.MULTIPLIER, SpinningRenderers.MultiplierRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.FLYWHEEL, SpinningRenderers.FlywheelRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.WINDMILL, SourceRenderers.Windmill::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.BOILER, SourceRenderers.Boiler::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.STEAM_ENGINE, SourceRenderers.SteamEngine::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.LARGE_WATER_WHEEL, SourceRenderers.LargeWheel::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.AIR_TURBINE, SourceRenderers.AirTurbine::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.REDSTONE_ENGINE, SourceRenderers.RedstoneEngine::new);
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(dev.copperworks.CopperWorks.id("goggles"), new GogglesHud());
	}
}
