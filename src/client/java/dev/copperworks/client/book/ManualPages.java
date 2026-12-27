package dev.copperworks.client.book;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.copperworks.CopperWorks;
import dev.copperworks.book.ManualNotesPayload;
import dev.copperworks.block.ArmorStationBlockEntity;
import dev.copperworks.block.CrusherBlockEntity;
import dev.copperworks.block.CrusherRecipes;
import dev.copperworks.block.PressBlockEntity;
import dev.copperworks.block.RobotType;
import dev.copperworks.client.UsageTooltips;
import dev.copperworks.client.guide.SceneScreen;
import dev.copperworks.registry.ModItems;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Las páginas del manual. Cada lado del libro es una lista de piezas que se dibujan (y, al dibujarse, apuntan qué se
 * puede pulsar); el texto se reparte solo en los lados que haga falta.
 */
final class ManualPages {
	/** El hueco de cada lado, en píxeles. */
	static final int W = 140, H = 180;

	interface Part {
		void draw(GuiGraphicsExtractor g, Ctx c);
	}

	/** Dónde cae el lado que se está dibujando. */
	record Ctx(ManualScreen screen, Font font, int x, int y, boolean right) {
	}

	static final class Side {
		final List<Part> parts = new ArrayList<>();
	}

	/** Va llenando lados de arriba abajo. */
	static final class Flow {
		final List<Side> sides = new ArrayList<>();
		private Side side;
		int y;
		/** En el lado actual ya hay una ventana en 3D: solo cabe una por lado. */
		private boolean view;
		/** Un título que aún no se ha puesto: va con lo primero que venga debajo, nunca solo al pie de un lado. */
		private java.util.function.BiFunction<Integer, Flow, Part> title;
		private int titleHeight;

		Flow() {
			next();
		}

		void next() {
			side = new Side();
			sides.add(side);
			y = 0;
			view = false;
		}

		/** Pasa de lado si no caben {@code height} píxeles. */
		void room(int height) {
			if (y > 0 && y + height > H) {
				next();
			}
		}

		void add(int height, java.util.function.BiFunction<Integer, Flow, Part> maker) {
			if (title != null) {
				room(titleHeight + 4 + height);
				gap(4);
				java.util.function.BiFunction<Integer, Flow, Part> waiting = title;
				title = null;
				put(titleHeight, waiting);
			} else {
				room(height);
			}
			put(height, maker);
		}

		private void put(int height, java.util.function.BiFunction<Integer, Flow, Part> maker) {
			side.parts.add(maker.apply(y, this));
			y += height;
		}

		void title(int height, java.util.function.BiFunction<Integer, Flow, Part> maker) {
			flush();
			title = maker;
			titleHeight = height;
		}

		/** Pone el título que quedara esperando. */
		void flush() {
			if (title != null) {
				java.util.function.BiFunction<Integer, Flow, Part> waiting = title;
				title = null;
				room(titleHeight + 4);
				gap(4);
				put(titleHeight, waiting);
			}
		}

		/** {@code below} es lo que va pegado debajo (el pie de la figura): no se separa de ella. */
		void view(int height, int below, java.util.function.BiFunction<Integer, Flow, Part> maker) {
			if (view) {
				next();
			} else {
				room((title != null ? titleHeight + 4 : 0) + height + below);
			}
			add(height, maker);
			view = true;
		}

		void gap(int height) {
			if (y > 0) {
				y += height;
			}
		}
	}

	private static final int RULE = 0xFFB87A4B, FAINT = 0xFF8C6F55;

	private final ManualScreen screen;
	private final ManualContent content;
	private final Font font;

	ManualPages(ManualScreen screen, ManualContent content, Font font) {
		this.screen = screen;
		this.content = content;
		this.font = font;
	}

	// ------------------------------------------------------------------ piezas sueltas

	private void line(Flow flow, RichText.Line line) {
		flow.add(line.height(), (y, f) -> (g, c) -> spans(g, c, line, c.x(), c.y() + y + line.gap(), RichText.INK));
	}

	/** Una línea ya partida: la tinta normal se cambia por {@code ink} y los enlaces se pueden pulsar. */
	private static void spans(GuiGraphicsExtractor g, Ctx c, RichText.Line line, int left, int top, int ink) {
		for (RichText.Span span : line.spans()) {
			int x = left + span.x();
			boolean over = span.link() != null && c.screen().hovering(x, top - 1, span.width(), RichText.LINE);
			g.text(c.font(), span.text(), x, top,
					over ? RichText.STRONG : span.color() == RichText.INK ? ink : span.color(), false);
			if (span.link() != null) {
				g.fill(x, top + 9, x + span.width(), top + 10, over ? RichText.STRONG : 0x80146B63);
				c.screen().link(x, top - 1, span.width(), RichText.LINE, span.link());
			}
		}
	}

	private void text(Flow flow, String markup) {
		for (RichText.Line line : RichText.layout(markup, font, W)) {
			line(flow, line);
		}
	}

	/** Un título con su rayita de cobre. */
	private void heading(Flow flow, Component title) {
		List<FormattedCharSequence> lines = font.split(title.copy().withStyle(ChatFormatting.BOLD), W);
		flow.title(lines.size() * 10 + 4, (y, f) -> (g, c) -> {
			for (int i = 0; i < lines.size(); i++) {
				g.text(c.font(), lines.get(i), c.x(), c.y() + y + i * 10, RichText.STRONG, false);
			}
			g.fill(c.x(), c.y() + y + lines.size() * 10, c.x() + W, c.y() + y + lines.size() * 10 + 1, RULE);
		});
	}

	/** La cabecera de una entrada: su icono y el nombre. */
	private void header(Flow flow, ItemStack icon, Component title) {
		List<FormattedCharSequence> lines = font.split(title.copy().withStyle(ChatFormatting.BOLD), W - 22);
		int height = Math.max(20, lines.size() * 10 + 4);
		flow.add(height + 4, (y, f) -> (g, c) -> {
			g.item(icon, c.x(), c.y() + y + (height - 16) / 2);
			int top = c.y() + y + (height - lines.size() * 10) / 2 + 1;
			for (int i = 0; i < lines.size(); i++) {
				g.text(c.font(), lines.get(i), c.x() + 22, top + i * 10, RichText.STRONG, false);
			}
			g.fill(c.x(), c.y() + y + height + 1, c.x() + W, c.y() + y + height + 2, RULE);
		});
	}

	/** Una línea corta centrada y en letra apagada. */
	private void note(Flow flow, Component text) {
		for (FormattedCharSequence line : font.split(text, W)) {
			flow.add(10, (y, f) -> (g, c) -> g.text(c.font(), line, c.x() + (W - c.font().width(line)) / 2, c.y() + y, FAINT, false));
		}
	}

	private static ItemStack cycle(ManualScreen screen, List<ItemStack> choices) {
		return choices.isEmpty() ? ItemStack.EMPTY : choices.get((int) (screen.seconds()) % choices.size());
	}

	/** Una fila que se puede pulsar: icono, nombre y lo que haga falta a la derecha. */
	private void row(Flow flow, ManualContent.Entry entry) {
		flow.add(18, (y, f) -> (g, c) -> {
			boolean open = c.screen().unlocked(entry.unlock());
			int x = c.x(), top = c.y() + y;
			boolean over = c.screen().hovering(x, top, W, 17);
			if (over) {
				g.fill(x, top, x + W, top + 17, 0x30A8622E);
			}
			if (open) {
				g.item(entry.icon(), x + 1, top);
			} else {
				c.screen().icon(g, x + 1, top, ManualScreen.LOCK);
			}
			Component name = open ? entry.title() : Component.translatable("manual.copperworks.locked");
			List<FormattedCharSequence> shown = c.font().split(name, W - 34);
			int ink = open ? RichText.INK : FAINT;
			if (shown.size() == 1) {
				g.text(c.font(), shown.get(0), x + 20, top + 5, ink, false);
			} else {
				g.text(c.font(), shown.get(0), x + 20, top, ink, false);
				g.text(c.font(), shown.get(1), x + 20, top + 9, ink, false);
			}
			if (open && !c.screen().read(entry.id())) {
				c.screen().icon(g, x + W - 14, top, ManualScreen.NEW);
			}
			c.screen().zone(x, top, W, 17, () -> c.screen().openEntry(entry.id()),
					open ? null : Component.translatable(hintKey(entry)));
		});
	}

	static String hintKey(ManualContent.Entry entry) {
		return "manual.copperworks.entry." + entry.id() + ".hint";
	}

	// ------------------------------------------------------------------ portada

	List<Side> home() {
		Flow flow = new Flow();
		Component title = Component.translatable("item.copperworks.copper_manual");
		List<FormattedCharSequence> lines = font.split(title.copy().withStyle(ChatFormatting.BOLD), W);
		flow.add(lines.size() * 11 + 6, (y, f) -> (g, c) -> {
			for (int i = 0; i < lines.size(); i++) {
				g.text(c.font(), lines.get(i), c.x() + (W - c.font().width(lines.get(i))) / 2, c.y() + y + i * 11, RichText.STRONG, false);
			}
			g.fill(c.x() + 20, c.y() + y + lines.size() * 11 + 1, c.x() + W - 20, c.y() + y + lines.size() * 11 + 2, RULE);
		});
		String version = FabricLoader.getInstance().getModContainer(CopperWorks.MOD_ID)
				.map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
		note(flow, Component.translatable("manual.copperworks.home.version", version));
		flow.gap(4);
		text(flow, words("manual.copperworks.home.intro"));
		// Las notas, el buscador y la animación van al pie del lado.
		flow.y = Math.max(flow.y + 4, H - 54);
		flow.add(20, (y, f) -> (g, c) -> {
			int x = c.x(), top = c.y() + y;
			boolean over = c.screen().hovering(x, top, W, 17);
			if (over) {
				g.fill(x, top, x + W, top + 17, 0x30A8622E);
			}
			c.screen().icon(g, x + 1, top, ManualScreen.NOTES);
			g.text(c.font(), Component.translatable("manual.copperworks.notes"), x + 20, top + 5, over ? RichText.STRONG : RichText.INK, false);
			c.screen().zone(x, top, W, 17, c.screen()::openNotes, null);
		});
		flow.add(16, (y, f) -> (g, c) -> {
			int x = c.x(), top = c.y() + y;
			boolean over = c.screen().hovering(x, top, W, 15);
			g.fill(x, top, x + W, top + 15, over ? 0xFF8A3E12 : RULE);
			g.fill(x + 1, top + 1, x + W - 1, top + 14, 0xFFEBDDBE);
			c.screen().icon(g, x + 1, top, ManualScreen.SEARCH);
			g.text(c.font(), Component.translatable("manual.copperworks.search"), x + 20, top + 4, FAINT, false);
			c.screen().zone(x, top, W, 15, c.screen()::openSearch, null);
		});
		flow.add(12, (y, f) -> (g, c) -> {
			Component label = Component.translatable(
					c.screen().animated() ? "manual.copperworks.animation.on" : "manual.copperworks.animation.off");
			int width = c.font().width(label), x = c.x() + (W - width) / 2, top = c.y() + y + 2;
			boolean over = c.screen().hovering(x, top - 1, width, 10);
			g.text(c.font(), label, x, top, over ? RichText.STRONG : RichText.LINK, false);
			c.screen().zone(x, top - 1, width, 10, c.screen()::toggleAnimation, null);
		});

		flow.next();
		for (ManualContent.Category category : content.categories.values()) {
			flow.add(16, (y, f) -> (g, c) -> {
				int x = c.x(), top = c.y() + y;
				boolean over = c.screen().hovering(x, top, W, 16);
				if (over) {
					g.fill(x, top, x + W, top + 16, 0x30A8622E);
				}
				g.fill(x, top + 2, x + 3, top + 14, 0xFF000000 | category.ribbon());
				g.item(category.icon(), x + 6, top);
				g.text(c.font(), category.title(), x + 26, top + 4, over ? RichText.STRONG : RichText.INK, false);
				if (category.entries().stream().anyMatch(e -> c.screen().unlocked(e.unlock()) && !c.screen().read(e.id()))) {
					c.screen().icon(g, x + W - 14, top, ManualScreen.NEW);
				}
				c.screen().zone(x, top, W, 16, () -> c.screen().openCategory(category.id()), null);
			});
		}
		return flow.sides;
	}

	// ------------------------------------------------------------------ una categoría

	List<Side> category(ManualContent.Category category) {
		Flow flow = new Flow();
		flow.add(40, (y, f) -> (g, c) -> {
			g.pose().pushMatrix();
			g.pose().translate(c.x() + W / 2f - 16, c.y() + y + 4);
			g.pose().scale(2f, 2f);
			g.item(category.icon(), 0, 0);
			g.pose().popMatrix();
		});
		heading(flow, category.title());
		text(flow, words("manual.copperworks.category." + category.id() + ".desc"));
		flow.gap(6);
		long total = category.entries().size();
		flow.add(10, (y, f) -> (g, c) -> {
			long read = category.entries().stream().filter(e -> c.screen().read(e.id())).count();
			Component count = Component.translatable("manual.copperworks.read", read, total);
			g.text(c.font(), count, c.x() + (W - c.font().width(count)) / 2, c.y() + y, FAINT, false);
		});
		flow.next();
		for (ManualContent.Entry entry : category.entries()) {
			row(flow, entry);
		}
		return flow.sides;
	}

	// ------------------------------------------------------------------ una entrada

	List<Side> locked(ManualContent.Entry entry) {
		Flow flow = new Flow();
		flow.add(70, (y, f) -> (g, c) -> {
			g.pose().pushMatrix();
			g.pose().translate(c.x() + W / 2f - 24, c.y() + y + 16);
			g.pose().scale(3f, 3f);
			c.screen().icon(g, 0, 0, ManualScreen.LOCK);
			g.pose().popMatrix();
		});
		heading(flow, Component.translatable("manual.copperworks.locked"));
		text(flow, words(hintKey(entry)));
		return flow.sides;
	}

	List<Side> entry(ManualContent.Entry entry) {
		Flow flow = new Flow();
		header(flow, entry.icon(), entry.title());
		boolean first = true;
		for (JsonObject page : entry.pages()) {
			if (!first) {
				flow.gap(6);
			}
			first = false;
			page(flow, page);
		}
		List<ManualContent.Entry> related = entry.related().stream().map(content.entries::get).filter(java.util.Objects::nonNull).toList();
		if (!related.isEmpty()) {
			heading(flow, Component.translatable("manual.copperworks.see_also"));
			for (ManualContent.Entry other : related) {
				row(flow, other);
			}
		}
		flow.flush();
		return flow.sides;
	}

	/** El texto tal cual está escrito: con {@code I18n}, un «%» suelto saca «Format error» en la página. */
	private static String words(String key) {
		return Language.getInstance().getOrDefault(key);
	}

	private static String string(JsonObject page, String key, String fallback) {
		JsonElement value = page.get(key);
		return value == null ? fallback : value.getAsString();
	}

	private void page(Flow flow, JsonObject page) {
		String type = string(page, "type", "text");
		if (page.has("title")) {
			heading(flow, Component.translatable(page.get("title").getAsString()));
		}
		switch (type) {
			case "crafting" -> {
				for (JsonElement id : page.getAsJsonArray("recipes")) {
					crafting(flow, id.getAsString());
				}
			}
			case "machine" -> machine(flow, page);
			case "spotlight" -> spotlight(flow, ManualContent.stack(page.get("item").getAsString()));
			case "creature" -> creature(flow, page.get("entity").getAsString());
			case "assembly" -> assembly(flow, page.get("scene").getAsString());
			case "quest" -> quest(flow, page);
			case "data" -> data(flow, ManualContent.stack(page.get("item").getAsString()));
			case "image" -> image(flow, page);
			case "uses" -> uses(flow, ManualContent.stack(page.get("item").getAsString()));
			default -> {
			}
		}
		if (page.has("text")) {
			text(flow, words(page.get("text").getAsString()));
		}
	}

	// ------------------------------------------------------------------ recetas

	private void crafting(Flow flow, String name) {
		ManualRecipes.Crafting recipe = ManualRecipes.crafting(name);
		if (recipe == null) {
			CopperWorks.LOGGER.warn("El manual no encuentra la receta {}", name);
			return;
		}
		if (recipe.isTable()) {
			flow.add(62, (y, f) -> (g, c) -> {
				int x = c.x() + 4, top = c.y() + y + 2;
				for (int i = 0; i < 9; i++) {
					slot(g, c, x + i % 3 * 18, top + i / 3 * 18, cycle(c.screen(), recipe.grid().get(i)));
				}
				c.screen().arrow(g, x + 60, top + 20);
				output(g, c, x + 86, top + 14, recipe.result());
				c.screen().itemZone(g, x + 115, top + 19, recipe.station());
			});
		} else {
			flow.add(32, (y, f) -> (g, c) -> {
				int x = c.x() + 16, top = c.y() + y + 6;
				slot(g, c, x, top, cycle(c.screen(), recipe.grid().get(0)));
				c.screen().arrow(g, x + 26, top + 2);
				output(g, c, x + 56, top - 4, recipe.result());
				c.screen().itemZone(g, x + 92, top + 1, recipe.station());
			});
		}
	}

	private void slot(GuiGraphicsExtractor g, Ctx c, int x, int y, ItemStack stack) {
		c.screen().slot(g, x, y);
		if (!stack.isEmpty()) {
			c.screen().itemZone(g, x + 1, y + 1, stack);
		}
	}

	private void output(GuiGraphicsExtractor g, Ctx c, int x, int y, ItemStack stack) {
		c.screen().bigSlot(g, x, y);
		c.screen().itemZone(g, x + 5, y + 5, stack);
		g.itemDecorations(c.font(), stack, x + 5, y + 5);
	}

	/** Cosas que entran (cada una con su cantidad) y la que sale. */
	private void exchange(Flow flow, List<List<ItemStack>> in, ItemStack out) {
		int perRow = 4, rows = Math.max(1, (in.size() + perRow - 1) / perRow);
		flow.add(rows * 20 + 10, (y, f) -> (g, c) -> {
			int x = c.x() + 2, top = c.y() + y + 4;
			for (int i = 0; i < in.size(); i++) {
				ItemStack stack = cycle(c.screen(), in.get(i));
				int sx = x + i % perRow * 20, sy = top + i / perRow * 20;
				slot(g, c, sx, sy, stack);
				g.itemDecorations(c.font(), stack, sx + 1, sy + 1);
			}
			if (!out.isEmpty()) {
				int middle = top + rows * 10 - 13;
				c.screen().arrow(g, x + 82, middle + 5);
				output(g, c, x + 108, middle, out);
			}
		});
	}

	private static List<List<ItemStack>> singles(List<ItemStack> stacks) {
		return stacks.stream().map(List::of).toList();
	}

	private void machine(Flow flow, JsonObject page) {
		String kind = page.get("machine").getAsString();
		if (page.has("item")) {
			spotlight(flow, ManualContent.stack(page.get("item").getAsString()));
		}
		switch (kind) {
			case "crusher" -> {
				List<ItemStack> in = new ArrayList<>(), out = new ArrayList<>();
				CrusherRecipes.all().forEach((item, result) -> {
					in.add(new ItemStack(item));
					out.add(new ItemStack(result.item().get(), result.count()));
				});
				flow.add(36, (y, f) -> (g, c) -> {
					int x = c.x() + 20, top = c.y() + y + 6;
					int i = (int) c.screen().seconds() % in.size();
					slot(g, c, x, top + 4, in.get(i));
					c.screen().arrow(g, x + 30, top + 6);
					output(g, c, x + 64, top, out.get(i));
				});
				note(flow, Component.translatable("manual.copperworks.work", CrusherBlockEntity.WORK_PER_ITEM / 20));
			}
			case "press" -> {
				List<ItemStack> in = List.of(new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT));
				List<ItemStack> out = List.of(new ItemStack(ModItems.COPPER_PLATE), new ItemStack(ModItems.IRON_PLATE),
						new ItemStack(ModItems.GOLD_PLATE));
				flow.add(36, (y, f) -> (g, c) -> {
					int x = c.x() + 20, top = c.y() + y + 6;
					int i = (int) c.screen().seconds() % in.size();
					slot(g, c, x, top + 4, in.get(i));
					c.screen().arrow(g, x + 30, top + 6);
					output(g, c, x + 64, top, out.get(i));
				});
				note(flow, Component.translatable("manual.copperworks.work", PressBlockEntity.WORK_PER_ITEM / 20));
			}
			case "assembler" -> {
				ManualRecipes.Assembly recipe = ManualRecipes.assembly(page.get("result").getAsString());
				if (recipe != null) {
					exchange(flow, recipe.ingredients(), recipe.result());
					note(flow, Component.translatable("manual.copperworks.work", recipe.time() / 20));
				}
			}
			case "design" -> {
				String result = page.get("result").getAsString();
				ManualRecipes.Design design = ManualRecipes.design(result);
				if (design != null) {
					ItemStack blueprint = new ItemStack(ModItems.BLUEPRINT);
					exchange(flow, design.materials(), blueprint);
					note(flow, Component.translatable("manual.copperworks.ink", design.ink()));
				}
			}
			case "armor_station" -> exchange(flow, singles(ArmorStationBlockEntity.cost()), ItemStack.EMPTY);
			case "robot" -> exchange(flow,
					singles(RobotType.valueOf(page.get("robot").getAsString().toUpperCase(java.util.Locale.ROOT)).cost()), ItemStack.EMPTY);
			default -> {
			}
		}
	}

	/** Lo que gasta y genera, tal cual sale en la descripción del objeto. */
	private void data(Flow flow, ItemStack stack) {
		for (Component component : UsageTooltips.describe(stack.getItem())) {
			int color = component.getStyle().getColor() != null
					&& component.getStyle().getColor().getValue() == ChatFormatting.GREEN.getColor() ? 0xFF2F6B2A : RichText.STRONG;
			List<FormattedCharSequence> lines = font.split(component.copy().setStyle(net.minecraft.network.chat.Style.EMPTY), W - 8);
			// Cada dato entero en el mismo lado.
			flow.add(lines.size() * 10, (y, f) -> (g, c) -> {
				g.fill(c.x() + 1, c.y() + y + 2, c.x() + 4, c.y() + y + 5, color);
				for (int i = 0; i < lines.size(); i++) {
					g.text(c.font(), lines.get(i), c.x() + 8, c.y() + y + i * 10, color, false);
				}
			});
		}
		flow.gap(4);
	}

	/** En qué otras recetas del mod se usa. */
	private void uses(Flow flow, ItemStack stack) {
		List<ItemStack> found = usesOf(stack);
		if (found.isEmpty()) {
			return;
		}
		int perRow = 7, rows = (found.size() + perRow - 1) / perRow;
		flow.add(rows * 18 + 4, (y, f) -> (g, c) -> {
			for (int i = 0; i < found.size(); i++) {
				int x = c.x() + i % perRow * 20, top = c.y() + y + i / perRow * 18;
				slot(g, c, x, top, found.get(i));
			}
		});
	}

	private static final Map<net.minecraft.world.item.Item, List<ItemStack>> USES = new HashMap<>();

	private static List<ItemStack> usesOf(ItemStack stack) {
		if (USES.isEmpty()) {
			BuiltInRegistries.ITEM.stream().filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(CopperWorks.MOD_ID))
					.forEach(item -> {
						String name = BuiltInRegistries.ITEM.getKey(item).getPath();
						List<List<ItemStack>> needs = new ArrayList<>();
						ManualRecipes.Crafting crafting = ManualRecipes.crafting(name);
						if (crafting != null) {
							needs.addAll(crafting.grid());
						}
						ManualRecipes.Assembly assembly = ManualRecipes.assembly(name);
						if (assembly != null) {
							needs.addAll(assembly.ingredients());
						}
						needs.stream().flatMap(List::stream).map(ItemStack::getItem).distinct().forEach(input -> {
							if (input != item) {
								USES.computeIfAbsent(input, k -> new ArrayList<>()).add(new ItemStack(item));
							}
						});
					});
		}
		List<ItemStack> found = USES.getOrDefault(stack.getItem(), List.of());
		return found.size() > 21 ? found.subList(0, 21) : found;
	}

	// ------------------------------------------------------------------ cosas en 3D

	private void spotlight(Flow flow, ItemStack stack) {
		ManualViews.Spin spin = ManualViews.item(stack);
		flow.view(74, font.split(stack.getHoverName(), W).size() * 10, (y, f) -> (g, c) -> {
			g.fill(c.x() + 20, c.y() + y + 66, c.x() + W - 20, c.y() + y + 67, 0x40A8622E);
			spin.draw(c.screen(), c.right(), c.x(), c.y() + y, W, 70);
		});
		note(flow, stack.getHoverName());
		flow.gap(4);
	}

	private void creature(Flow flow, String entity) {
		ManualViews.Spin spin = ManualViews.entity(entity);
		if (spin == null) {
			return;
		}
		Component drag = Component.translatable("manual.copperworks.drag");
		flow.view(120, font.split(drag, W).size() * 10, (y, f) -> (g, c) -> {
			g.fill(c.x() + 14, c.y() + y + 112, c.x() + W - 14, c.y() + y + 113, 0x40A8622E);
			spin.draw(c.screen(), c.right(), c.x(), c.y() + y, W, 116);
		});
		note(flow, drag);
		flow.gap(4);
	}

	private void assembly(Flow flow, String scene) {
		ManualViews.Build build = ManualViews.build(scene);
		if (build == null) {
			CopperWorks.LOGGER.warn("El manual no encuentra la escena {}", scene);
			return;
		}
		flow.view(130, 0, (y, f) -> (g, c) -> {
			build.draw(c.screen(), c.right(), c.x(), c.y() + y, W, 112);
			int top = c.y() + y + 112;
			c.screen().button(g, c.x() + 2, top, ManualScreen.DOWN, () -> build.layer(-1),
					Component.translatable("manual.copperworks.layer.down"));
			c.screen().button(g, c.x() + 20, top, ManualScreen.UP, () -> build.layer(1),
					Component.translatable("manual.copperworks.layer.up"));
			g.text(c.font(), Component.translatable("manual.copperworks.layer", build.shown(), build.layers()), c.x() + 40, top + 4, FAINT, false);
			c.screen().button(g, c.x() + W - 36, top, ManualScreen.SEARCH, () -> c.screen().minecraft().setScreen(
					new SceneScreen(build.model().scene(), c.screen().returnTo())), Component.translatable("manual.copperworks.watch"));
			c.screen().button(g, c.x() + W - 18, top, ManualScreen.WORLD, () -> c.screen().placeInWorld(build.model()),
					Component.translatable("manual.copperworks.in_world"));
		});
	}

	// ------------------------------------------------------------------ misiones e imágenes

	private void quest(Flow flow, JsonObject page) {
		for (JsonElement element : page.getAsJsonArray("tasks")) {
			JsonObject task = element.getAsJsonObject();
			String advancement = task.get("advancement").getAsString();
			List<RichText.Line> lines = RichText.layout(words(task.get("text").getAsString()), font, W - 20);
			flow.add(Math.max(18, lines.size() * 10 + 6), (y, f) -> (g, c) -> {
				int top = c.y() + y;
				boolean done = c.screen().unlocked(advancement);
				g.fill(c.x() + 1, top + 2, c.x() + 13, top + 14, RULE);
				g.fill(c.x() + 2, top + 3, c.x() + 12, top + 13, 0xFFEBDDBE);
				if (done) {
					c.screen().icon(g, c.x() - 1, top, ManualScreen.TICK);
				}
				for (int i = 0; i < lines.size(); i++) {
					spans(g, c, lines.get(i), c.x() + 18, top + 4 + i * 10, done ? 0xFF2F6B2A : RichText.INK);
				}
			});
		}
	}

	private void image(Flow flow, JsonObject page) {
		Identifier texture = CopperWorks.id(page.get("texture").getAsString());
		int width = page.get("width").getAsInt(), height = page.get("height").getAsInt();
		flow.add(height + 8, (y, f) -> (g, c) -> {
			int x = c.x() + (W - width) / 2, top = c.y() + y + 4;
			g.fill(x - 3, top - 3, x + width + 3, top + height + 3, 0xFF6E3B1E);
			g.fill(x - 2, top - 2, x + width + 2, top + height + 2, RULE);
			c.screen().image(g, texture, x, top, width, height);
		});
	}

	// ------------------------------------------------------------------ notas

	/** Las páginas en blanco para escribir: una por lado, con sus renglones. */
	List<Side> notes() {
		Flow flow = new Flow();
		for (int i = 0; i < ManualNotesPayload.PAGES; i++) {
			int page = i;
			if (i > 0) {
				flow.next();
			}
			flow.add(H, (y, f) -> (g, c) -> c.screen().notesPage(g, c, page));
		}
		return flow.sides;
	}

	// ------------------------------------------------------------------ buscador

	List<Side> search(String query) {
		Flow flow = new Flow();
		heading(flow, Component.translatable("manual.copperworks.search.title"));
		flow.add(20, (y, f) -> (g, c) -> {
			int x = c.x(), top = c.y() + y + 2;
			g.fill(x, top, x + W, top + 15, RichText.STRONG);
			g.fill(x + 1, top + 1, x + W - 1, top + 14, 0xFFEBDDBE);
			c.screen().icon(g, x + 1, top, ManualScreen.SEARCH);
			String typed = c.screen().query();
			boolean blink = (int) (c.screen().seconds() * 2) % 2 == 0;
			g.text(c.font(), c.font().plainSubstrByWidth(typed, W - 30, true) + (blink ? "_" : ""), x + 20, top + 4, RichText.INK, false);
		});
		text(flow, words("manual.copperworks.search.help"));
		flow.next();
		List<ManualContent.Entry> found = find(query);
		if (found.isEmpty()) {
			note(flow, Component.translatable("manual.copperworks.search.nothing"));
		}
		for (ManualContent.Entry entry : found) {
			row(flow, entry);
		}
		return flow.sides;
	}

	/** Las entradas abiertas que tienen esas palabras en el nombre (primero) o en el texto. */
	private List<ManualContent.Entry> find(String query) {
		String wanted = plain(query);
		List<ManualContent.Entry> named = new ArrayList<>(), mentioned = new ArrayList<>();
		for (ManualContent.Entry entry : content.entries.values()) {
			if (!screen.unlocked(entry.unlock())) {
				continue;
			}
			if (wanted.isEmpty() || plain(entry.title().getString()).contains(wanted)) {
				named.add(entry);
			} else if (entry.pages().stream()
					.anyMatch(page -> page.has("text") && plain(words(page.get("text").getAsString())).contains(wanted))) {
				mentioned.add(entry);
			}
		}
		named.addAll(mentioned);
		return named;
	}

	/** Sin mayúsculas ni tildes, para buscar. */
	private static String plain(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).trim();
	}
}
