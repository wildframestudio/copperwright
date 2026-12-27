package dev.copperworks.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.ChatFormatting;
import dev.copperworks.kinetic.Kinetics;
import java.util.ArrayList;
import java.util.List;

import dev.copperworks.CopperWorks;
import dev.copperworks.block.CrusherBlock;
import dev.copperworks.block.CrusherBlockEntity;
import dev.copperworks.block.Oxidation;
import dev.copperworks.kinetic.KineticBlock;
import dev.copperworks.kinetic.KineticNetwork;
import dev.copperworks.registry.ModItems;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Panel de la esquina superior izquierda que aparece con las gafas puestas al mirar un bloque (diseño de Blockbench). */
public final class GogglesHud implements HudElement {
	/** Último contenido recibido del servidor y cuándo (para no mostrar datos viejos). */
	private static dev.copperworks.net.StorageInfoPayload storage;
	private static long storageTime;
	private static boolean enabled = loadEnabled();

	private static java.nio.file.Path configFile() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("copperworks-goggles.txt");
	}

	private static boolean loadEnabled() {
		try {
			return !"off".equals(java.nio.file.Files.readString(configFile()).trim());
		} catch (java.io.IOException e) {
			return true;
		}
	}

	public static boolean isEnabled() {
		return enabled;
	}

	/** Tecla de las gafas: las enciende o apaga y lo recuerda para la próxima vez. */
	public static void toggle() {
		enabled = !enabled;
		try {
			java.nio.file.Files.writeString(configFile(), enabled ? "on" : "off");
		} catch (java.io.IOException ignored) {
			// Si no se puede guardar, solo se pierde la preferencia al reiniciar.
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.sendOverlayMessage(Component.translatable(enabled ? "message.copperworks.goggles_on" : "message.copperworks.goggles_off"));
		}
	}

	public static void receive(dev.copperworks.net.StorageInfoPayload payload) {
		storage = payload;
		storageTime = System.currentTimeMillis();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.options.hideGui) {
			return;
		}
		if (!enabled || !mc.player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.COPPER_GOGGLES)) {
			return;
		}
		// Mirando a un tren: lo que cuenta el servidor de él.
		if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult aimed && aimed.getEntity() instanceof dev.copperworks.entity.TrainPart) {
			var train = AimedInfo.train();
			if (train != null) {
				draw(graphics, mc, Component.translatable("entity.copperworks.train_part"), new ItemStack(ModItems.COPPER_LOCOMOTIVE),
						train.rows().stream().map(row -> new Row(icon(row.label()), row.label(), row.value())).toList());
			}
			return;
		}
		if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return;
		}
		var hitPos = hit.getBlockPos();
		BlockState state = mc.level.getBlockState(hitPos);
		hitPos = dev.copperworks.net.BlockInfoServer.root(mc.level, hitPos);
		state = mc.level.getBlockState(hitPos);
		dev.copperworks.net.StorageInfoPayload info = storage;
		boolean hasStorage = info != null && System.currentTimeMillis() - storageTime < 1500
				&& (info.pos().equals(hit.getBlockPos()) || info.pos().equals(hitPos));
		List<Row> rows = new ArrayList<>();
		addWater(rows, mc, hitPos, state);
		var paint = dev.copperworks.client.paint.PaintClient.color(hit.getBlockPos());
		if (paint != null) {
			rows.add(new Row(ICON_WAX, text("paint"), Component.translatable("color.minecraft." + paint.getName())));
		}
		// Lo de balizas, bases y brazos lo cuenta el servidor.
		var extra = AimedInfo.get(mc);
		if (extra != null) {
			for (var row : extra.rows()) {
				rows.add(new Row(icon(row.label()), row.label(), row.value()));
			}
		}
		if (state.getBlock() instanceof dev.copperworks.block.WaterTankBlock || state.getBlock() instanceof dev.copperworks.block.WaterTapBlock) {
			draw(graphics, mc, state, rows);
			return;
		}
		if (!(state.getBlock() instanceof KineticBlock kinetic)) {
			addSource(rows, mc.level, hitPos, state);
			if (hasStorage && !(state.getBlock() instanceof dev.copperworks.block.BoilerBlock)) {
				addStorage(rows, info);
			}
			if (!rows.isEmpty()) {
				draw(graphics, mc, state, rows);
			}
			return;
		}

		var net = KineticNetwork.analyze(mc.level, hitPos);
		addSpin(rows, mc.level, hitPos, state, kinetic, net);
		if (mc.level.getBlockEntity(hitPos) instanceof dev.copperworks.block.FlywheelBlockEntity wheel) {
			rows.add(new Row(ICON_PROGRESS, text("inertia"), Component.literal(wheel.percent() + " %")));
			rows.add(new Row(ICON_CHARGE, Component.empty(), Component.empty(), wheel.percent() / 100f));
			String mode = wheel.mode().name().toLowerCase(java.util.Locale.ROOT);
			rows.add(new Row(ICON_SOURCE, text("flywheel"), Component.translatable("goggles.copperworks.row." + mode, wheel.flow())));
		}
		addSource(rows, mc.level, hitPos, state);
		if (state.hasProperty(Oxidation.STAGE)) {
			int stage = state.getValue(Oxidation.STAGE);
			float cost = kinetic.getOxidationLoss(state);
			rows.add(new Row(ICON_OXIDE, text("oxidation"), Component.literal(stage + "/3" + (cost > 0f ? " (+" + Math.round(cost * 100) + " %)" : ""))));
			rows.add(new Row(ICON_WAX, text("wax"), text(state.getValue(Oxidation.WAXED) ? "yes" : "no")));
		}
		if (state.getBlock() instanceof CrusherBlock && mc.level.getBlockEntity(hitPos) instanceof CrusherBlockEntity crusher) {
			var input = crusher.getInput();
			if (input.isEmpty()) {
				rows.add(new Row(ICON_PROGRESS, text("crusher"), text("empty")));
			} else {
				rows.add(new Row(ICON_PROGRESS, input.getHoverName(), state.getValue(CrusherBlock.POWER) == 0
						? text("no_power") : Component.literal(crusher.getProgressPercent() + "%")));
			}
		}

		if (mc.level.getBlockEntity(hitPos) instanceof dev.copperworks.block.ConveyorBlockEntity belt) {
			addBeltItems(rows, belt);
		}

		if (hasStorage) {
			addStorage(rows, info);
		}
		draw(graphics, mc, state, rows);
	}

	private static void addWater(List<Row> rows, Minecraft mc, net.minecraft.core.BlockPos pos, BlockState state) {
		if (state.getBlock() instanceof dev.copperworks.block.WaterTankBlock) {
			int[] total = dev.copperworks.block.WaterTankBlockEntity.total(mc.level, pos);
			rows.add(new Row(ICON_SOURCE, text("water"), Component.translatable("goggles.copperworks.row.buckets", total[0], total[1])));
		} else if (mc.level.getBlockEntity(pos) instanceof dev.copperworks.block.CompressorBlockEntity compressor) {
			rows.add(new Row(ICON_SOURCE, text("air"), Component.literal(compressor.tank().isEmpty() ? "-"
					: 100 * dev.copperworks.item.AirTankItem.air(compressor.tank()) / dev.copperworks.item.AirTankItem.CAPACITY + " %")));
			rows.add(new Row(ICON_SOURCE, text("compressor"), text(compressor.fromTurbine() ? "turbine_air"
					: compressor.overheated() ? "overheated" : compressor.running() ? "working" : "stopped")));
		} else if (state.getBlock() instanceof dev.copperworks.block.WaterTapBlock) {
			rows.add(new Row(ICON_SOURCE, text("tap"), text(state.getValue(dev.copperworks.block.WaterTapBlock.OPEN) ? "open" : "closed")));
		} else if (state.getBlock() instanceof dev.copperworks.block.ElevatorMotorBlock) {
			rows.add(new Row(ICON_SOURCE, text("elevator"), text(switch (state.getValue(dev.copperworks.block.ElevatorMotorBlock.MOVE)) {
				case 1 -> "elevator_up";
				case 2 -> "elevator_down";
				default -> "elevator_still";
			})));
		} else if (state.getBlock() instanceof dev.copperworks.block.WaterPumpBlock) {
			rows.add(new Row(ICON_SOURCE, text("pump"), text(!dev.copperworks.block.WaterPumpBlockEntity.hasSource(mc.level, pos) ? "no_source"
					: state.getValue(dev.copperworks.block.WaterPumpBlock.POWER) == 0 ? "no_spin" : "pumping")));
		}
	}

	/** Lo propio de cada fuente: velas, calderas, combustible, aire... */
	private static void addSource(List<Row> rows, Level level, BlockPos pos, BlockState state) {
		var entity = level.getBlockEntity(pos);
		if (entity instanceof dev.copperworks.block.WindmillBlockEntity mill) {
			rows.add(new Row(ICON_PROGRESS, text("sails"), Component.literal(mill.sails() + "/" + dev.copperworks.block.WindmillBlockEntity.MAX_SAILS)));
			rows.add(new Row(ICON_SOURCE, text("wind"), Component.literal(dev.copperworks.block.WindmillBlockEntity.windAt(level, pos) + " RPM")));
			rows.add(new Row(ICON_SOURCE, text("state"), text(mill.sails() < dev.copperworks.block.WindmillBlockEntity.MIN_SAILS ? "few_sails"
					: mill.covered() ? "covered" : "turning")));
		} else if (entity instanceof dev.copperworks.block.BoilerBlockEntity boiler) {
			rows.add(new Row(ICON_SOURCE, text("boiler"), text(boiler.state())));
			rows.add(new Row(ICON_SOURCE, text("water"), Component.translatable("goggles.copperworks.row.buckets", boiler.buckets(),
					dev.copperworks.block.BoilerBlockEntity.TANK_BUCKETS)));
			var fuel = boiler.getItem(0);
			rows.add(new Row(ICON_STORAGE, text("fuel"), fuel.isEmpty() ? Component.literal("-")
					: Component.literal(fuel.getCount() + " × ").append(fuel.getHoverName())));
		} else if (entity instanceof dev.copperworks.block.SteamEngineBlockEntity engine) {
			rows.add(new Row(ICON_PROGRESS, text("boilers"), Component.literal(engine.boilers() + "/" + dev.copperworks.block.BoilerBlockEntity.PER_ENGINE)));
		} else if (entity instanceof dev.copperworks.block.LargeWheelBlockEntity) {
			rows.add(new Row(ICON_PROGRESS, text("current"), Component.literal(dev.copperworks.block.LargeWheelBlockEntity.currents(level, pos, state)
					+ "/" + dev.copperworks.block.LargeWheelBlockEntity.NEEDED)));
		} else if (entity instanceof dev.copperworks.block.AirTurbineBlockEntity turbine) {
			int left = turbine.percent();
			rows.add(new Row(ICON_PROGRESS, text("air"), Component.literal(left < 0 ? "-" : left + " %")));
		} else if (entity instanceof dev.copperworks.block.RedstoneEngineBlockEntity engine) {
			rows.add(new Row(ICON_PROGRESS, text("redstone"), Component.literal(engine.secondsLeft() + " s")));
		}
	}

	private static int icon(Component label) {
		String key = label.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents contents ? contents.getKey() : "";
		if (key.endsWith(".oxidation")) {
			return ICON_OXIDE;
		}
		if (key.endsWith(".wax")) {
			return ICON_WAX;
		}
		if (key.endsWith(".drop") || key.endsWith(".source") || key.endsWith(".target")) {
			return ICON_STORAGE;
		}
		return ICON_SOURCE;
	}

	private static Component text(String key) {
		return Component.translatable("goggles.copperworks.row." + key);
	}

	/** Lo que va sobre la cinta, agrupado por tipo. */
	private static void addBeltItems(List<Row> rows, dev.copperworks.block.ConveyorBlockEntity belt) {
		java.util.Map<Component, Integer> counts = new java.util.LinkedHashMap<>();
		for (var held : belt.getItems()) {
			counts.merge(held.stack.getHoverName(), held.stack.getCount(), Integer::sum);
		}
		rows.add(new Row(ICON_STORAGE, text("belt"), counts.isEmpty() ? text("empty") : Component.empty()));
		counts.forEach((name, count) -> rows.add(new Row(-1, name, Component.literal("×" + count))));
	}

	private static void addStorage(List<Row> rows, dev.copperworks.net.StorageInfoPayload info) {
		if (info.totalItems() == 0) {
			rows.add(new Row(ICON_STORAGE, text("contents"), text("empty")));
			return;
		}
		rows.add(new Row(ICON_STORAGE, text("contents"), Component.literal(info.totalItems() + " (" + info.usedSlots() + "/" + info.totalSlots() + ")")));
		for (int i = 0; i < info.types().size(); i++) {
			rows.add(new Row(-1, info.types().get(i).getHoverName(), Component.literal("×" + info.counts().get(i))));
		}
		if (info.moreTypes() > 0) {
			rows.add(new Row(-1, Component.translatable("goggles.copperworks.storage_more", info.moreTypes()), Component.empty()));
		}
	}

	/** Velocidad de la pieza, fuerza de la red (con su barra) y lo que aporta o gasta este bloque. */
	private static void addSpin(List<Row> rows, Level level, BlockPos pos, BlockState state, KineticBlock kinetic, KineticNetwork.Result net) {
		if (state.getBlock() instanceof dev.copperworks.block.RegulatorBlock) {
			rows.add(new Row(ICON_SOURCE, text("setting"), Component.literal(
					dev.copperworks.block.RegulatorBlock.limit(level.getBlockEntity(pos), state) + " RPM")));
		}
		int rpm = net.rpmAt(pos);
		rows.add(new Row(ICON_RPM, text("speed"), Component.literal(rpm + " RPM")));
		if (state.getBlock() instanceof dev.copperworks.block.MultiplierBlock && rpm > 0) {
			rows.add(new Row(ICON_RPM, text("output"), Component.literal(Math.min(Kinetics.MAX_RPM, rpm * 2) + " RPM")));
		}
		Component force = Component.literal(Math.round(net.stress()) + "/" + net.capacity() + " SU");
		float used = net.capacity() > 0 ? net.stress() / net.capacity() : 0f;
		if (net.overloaded()) {
			rows.add(new Row(ICON_OVERLOAD, text("overload").copy().withStyle(ChatFormatting.RED), force.copy().withStyle(ChatFormatting.RED)));
		} else {
			rows.add(new Row(ICON_STRESS, text("stress"), force));
		}
		rows.add(new Row(-1, Component.empty(), Component.empty(), net.overloaded() ? Math.max(1.01f, used) : used));
		if (kinetic.sourceRpm(level, pos, state) > 0) {
			rows.add(new Row(ICON_SOURCE, text("gives"), Component.literal("+" + kinetic.sourceCapacity(level, pos, state) + " SU")));
		}
		float per = kinetic.stressPerRpm(state);
		if (per > 0) {
			float cost = per * (1f + kinetic.getOxidationLoss(state)) * net.wanted().getOrDefault(pos, 0);
			rows.add(new Row(ICON_STRESS, text("uses"), Component.literal(Math.round(cost) + " SU")));
		}
	}

	/** Una línea del panel: icono (-1 = ninguno), nombre y valor; o la barra de fuerza si {@code bar} no es negativo. */
	private record Row(int icon, Component label, Component value, float bar) {
		Row(int icon, Component label, Component value) {
			this(icon, label, value, -1f);
		}
	}

	private static final Identifier TEXTURE = CopperWorks.id("textures/gui/goggles_hud.png");
	private static final int ICON_OXIDE = 9, ICON_WAX = 18, ICON_STORAGE = 27, ICON_PROGRESS = 36, ICON_SOURCE = 45;
	/** Iconos y barra de la hoja de velocidad y estrés (se marcan con números negativos). */
	private static final Identifier STRESS_TEXTURE = CopperWorks.id("textures/gui/stress_hud.png");
	private static final int ICON_RPM = -2, ICON_STRESS = -3, ICON_OVERLOAD = -4;
	/** La barra de lo que guarda el volante. */
	private static final int ICON_CHARGE = -100;
	private static final int TITLE = 0xFFFFE08A, LINE = 0xFF164A31, LABEL = 0xFF4FB878, VALUE = 0xFF7DFFA0;
	private static final int BORDER = 6, CENTRE = 12, MARGIN = 4, BAR = 100;

	private static void draw(GuiGraphicsExtractor g, Minecraft mc, BlockState state, List<Row> rows) {
		draw(g, mc, state.getBlock().getName(), new ItemStack(state.getBlock()), rows);
	}

	private static void draw(GuiGraphicsExtractor g, Minecraft mc, Component name, ItemStack symbol, List<Row> rows) {
		Font font = mc.font;
		int width = Math.max(110, 30 + font.width(name));
		for (Row row : rows) {
			int needed = row.bar() >= 0 ? BAR + 12 : 18 + font.width(row.label()) + 10 + font.width(row.value()) + 6;
			width = Math.max(width, needed);
		}
		int height = 24 + rows.size() * 11 + 4;
		int x = MARGIN, y = MARGIN;
		frame(g, x, y, width, height);
		g.item(symbol, x + 4, y + 3);
		g.text(font, name, x + 23, y + 7, TITLE);
		g.fill(x + 5, y + 20, x + width - 5, y + 21, LINE);
		int rowY = y + 24;
		for (Row row : rows) {
			if (row.bar() >= 0) {
				bar(g, x + (width - BAR) / 2, rowY - 1, row.bar(), row.icon() == ICON_CHARGE);
				rowY += 11;
				continue;
			}
			if (row.icon() >= 0) {
				part(g, x + 5, rowY - 1, row.icon(), 32, 9, 9);
			} else if (row.icon() <= ICON_RPM) {
				stress(g, x + 5, rowY - 1, (ICON_RPM - row.icon()) * 9, 0, 9, 9);
			}
			g.text(font, row.label(), x + 18, rowY, LABEL);
			int valueX = x + width - 6 - font.width(row.value());
			g.text(font, row.value(), valueX, rowY, VALUE);
			rowY += 11;
		}
	}

	/** Verde hasta el 70 % de la fuerza, amarillo hasta el tope y rojo si se ha pasado. La de carga, siempre verde. */
	private static void bar(GuiGraphicsExtractor g, int x, int y, float used, boolean charge) {
		stress(g, x, y, 0, 10, BAR, 9);
		int fill = Math.round(Math.min(1f, used) * 96);
		if (fill > 0) {
			stress(g, x + 2, y + 2, 0, charge ? 20 : used > 1f ? 32 : used > 0.7f ? 26 : 20, fill, 5);
		}
	}

	private static void stress(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, STRESS_TEXTURE, x, y, (float) u, (float) v, w, h, 128, 64);
	}

	private static void part(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, (float) u, (float) v, w, h, 64, 64);
	}

	/** Marco de nueve trozos: esquinas fijas y los lados y el centro repetidos en mosaico. */
	private static void frame(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int[] dx = { x, x + BORDER, x + w - BORDER };
		int[] dy = { y, y + BORDER, y + h - BORDER };
		int[] dw = { BORDER, w - 2 * BORDER, BORDER };
		int[] dh = { BORDER, h - 2 * BORDER, BORDER };
		int[] uv = { 0, BORDER, BORDER + CENTRE };
		int[] size = { BORDER, CENTRE, BORDER };
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				for (int oy = 0; oy < dh[row]; oy += size[row]) {
					for (int ox = 0; ox < dw[col]; ox += size[col]) {
						part(g, dx[col] + ox, dy[row] + oy, uv[col], uv[row], Math.min(size[col], dw[col] - ox), Math.min(size[row], dh[row] - oy));
					}
				}
			}
		}
	}
}
