package dev.copperworks.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.copperworks.CopperWorks;
import dev.copperworks.net.OpenRoutePayload;
import dev.copperworks.net.SaveRoutePayload;
import dev.copperworks.train.RouteSheet;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/** La hoja de ruta: una línea por parada, con su estación y lo que se hace en ella. */
public class RouteSheetScreen extends Screen {
	private static final Identifier TEXTURE = CopperWorks.id("textures/gui/route_sheet.png");
	private static final int SIZE = 200;
	private static final int ROW_Y = 22, ROW_HEIGHT = 22;
	private static final int ACTION_X = 100, OPTIONS_X = 154, REMOVE_X = 174;
	/** La vista de una parada: cuándo salir, el filtro y el inventario de donde elegir. */
	private static final int SLOT_X = 19, FILTER_Y = 62, BAG_Y = 100, HOTBAR_Y = 158;
	private static final int SAVE_X = 60, SAVE_Y = 181, SAVE_WIDTH = 80, SAVE_HEIGHT = 16;
	private static final int TEXT = 0xFFEAF4FF, FAINT = 0xFF9A8A7C, ACCENT = 0xFFFFB878, HOVER = 0x28FFFFFF;

	private final boolean mainHand;
	private final List<String> stations;
	private final List<RouteSheet.Stop> stops;
	/** La parada que se está ajustando, o -1 en la lista. */
	private int editing = -1;

	public RouteSheetScreen(OpenRoutePayload open) {
		super(Component.translatable("gui.copperworks.route.title"));
		this.mainHand = open.mainHand();
		this.stations = open.stations();
		this.stops = new ArrayList<>(open.stops());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private int left() {
		return (width - SIZE) / 2;
	}

	private int top() {
		return (height - SIZE) / 2;
	}

	private static boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	/** La estación que va después (o antes) de esa en la lista. */
	private String cycle(String station, int step) {
		int at = stations.indexOf(station);
		return stations.get(Math.floorMod(at < 0 ? 0 : at + step, stations.size()));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double x = event.x() - left();
		double y = event.y() - top();
		int step = event.button() == 1 ? -1 : 1;
		if (over(x, y, SAVE_X, SAVE_Y, SAVE_WIDTH, SAVE_HEIGHT)) {
			click();
			if (editing >= 0) {
				editing = -1;
			} else {
				onClose();
			}
			return true;
		}
		if (editing >= 0) {
			return clickDetail(x, y, step);
		}
		int row = y < ROW_Y ? -1 : (int) (y - ROW_Y) / ROW_HEIGHT;
		if (row >= 0 && row < RouteSheet.MAX_STOPS && x >= 8 && x < 192) {
			if (row < stops.size()) {
				RouteSheet.Stop stop = stops.get(row);
				if (x >= REMOVE_X) {
					stops.remove(row);
				} else if (x >= OPTIONS_X) {
					editing = row;
				} else if (x >= ACTION_X) {
					stops.set(row, stop.withAction(stop.what().next().ordinal()));
				} else if (!stations.isEmpty()) {
					stops.set(row, stop.withStation(cycle(stop.station(), step)));
				}
				click();
			} else if (row == stops.size() && !stations.isEmpty()) {
				// Cada parada nueva propone la estación siguiente a la anterior.
				String station = stops.isEmpty() ? stations.getFirst() : cycle(stops.getLast().station(), 1);
				stops.add(new RouteSheet.Stop(station, stops.isEmpty() ? 0 : 1));
				click();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	/** Las formas de salir, en el orden en que se van pasando; las de tiempo llevan sus segundos. */
	private static final int[][] LEAVES = { { 0, 30 }, { 1, 30 }, { 2, 30 }, { 3, 10 }, { 3, 30 }, { 3, 60 }, { 3, 120 }, { 4, 30 } };

	private static Component leaves(RouteSheet.Stop stop) {
		return stop.leaves() == RouteSheet.When.TIME ? Component.translatable("gui.copperworks.route.when.time", stop.seconds())
				: Component.translatable("gui.copperworks.route.when." + stop.leaves().name().toLowerCase(Locale.ROOT));
	}

	/** La casilla del inventario del jugador bajo el ratón, o -1. */
	private static int bagSlot(double x, double y) {
		int column = (int) Math.floor((x - SLOT_X) / 18);
		if (column < 0 || column >= 9) {
			return -1;
		}
		if (y >= BAG_Y && y < BAG_Y + 54) {
			return 9 + (int) (y - BAG_Y) / 18 * 9 + column;
		}
		return y >= HOTBAR_Y && y < HOTBAR_Y + 18 ? column : -1;
	}

	private static int filterSlot(double x, double y) {
		int column = (int) Math.floor((x - SLOT_X) / 18);
		return column >= 0 && column < RouteSheet.FILTER_SIZE && y >= FILTER_Y && y < FILTER_Y + 18 ? column : -1;
	}

	private boolean clickDetail(double x, double y, int step) {
		RouteSheet.Stop stop = stops.get(editing);
		if (over(x, y, 8, ROW_Y, 184, 20) && stop.what() != RouteSheet.Action.PASS) {
			int at = 0;
			for (int i = 0; i < LEAVES.length; i++) {
				if (LEAVES[i][0] == stop.leaves().ordinal() && (stop.leaves() != RouteSheet.When.TIME || LEAVES[i][1] == stop.seconds())) {
					at = i;
				}
			}
			int[] next = LEAVES[Math.floorMod(at + step, LEAVES.length)];
			stops.set(editing, stop.withWhen(next[0], next[1]));
			click();
			return true;
		}
		List<String> filter = new ArrayList<>(stop.filter());
		int slot = filterSlot(x, y);
		int bag = bagSlot(x, y);
		if (slot >= 0 && slot < filter.size()) {
			filter.remove(slot);
		} else if (bag >= 0) {
			ItemStack picked = minecraft.player.getInventory().getItem(bag);
			String id = picked.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(picked.getItem()).toString();
			if (id == null || filter.contains(id) || filter.size() >= RouteSheet.FILTER_SIZE) {
				return true;
			}
			filter.add(id);
		} else {
			return true;
		}
		stops.set(editing, stop.withFilter(filter));
		click();
		return true;
	}

	private void slot(GuiGraphicsExtractor g, int x, int y, boolean hovered) {
		g.fill(x, y, x + 18, y + 18, 0xFFD9774F);
		g.fill(x, y, x + 17, y + 17, 0xFF151210);
		g.fill(x + 1, y + 1, x + 17, y + 17, hovered ? 0xFF5A4A40 : 0xFF241F1C);
	}

	private void detail(GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY) {
		RouteSheet.Stop stop = stops.get(editing);
		double mx = mouseX - left, my = mouseY - top;
		// Tapa las filas de la lista con el fondo del panel.
		g.fill(left + 7, top + ROW_Y - 1, left + 193, top + 178, 0xFF4A4038);
		g.fill(left + 9, top + ROW_Y, left + 191, top + ROW_Y + 20, 0xFF241F1C);
		if (stop.what() == RouteSheet.Action.PASS) {
			g.centeredText(font, Component.translatable("gui.copperworks.route.pass"), left + SIZE / 2, top + ROW_Y + 6, FAINT);
		} else {
			if (over(mx, my, 8, ROW_Y, 184, 20)) {
				g.fill(left + 9, top + ROW_Y, left + 191, top + ROW_Y + 20, HOVER);
			}
			g.text(font, Component.translatable("gui.copperworks.route.leave"), left + 14, top + ROW_Y + 6, FAINT, false);
			g.centeredText(font, leaves(stop), left + 122, top + ROW_Y + 6, ACCENT);
		}
		g.centeredText(font, Component.translatable("gui.copperworks.route.filter"), left + SIZE / 2, top + FILTER_Y - 13, TEXT);
		ItemStack tip = ItemStack.EMPTY;
		for (int i = 0; i < RouteSheet.FILTER_SIZE; i++) {
			int x = SLOT_X + i * 18;
			boolean hovered = filterSlot(mx, my) == i;
			slot(g, left + x, top + FILTER_Y, hovered);
			if (i < stop.filter().size()) {
				ItemStack item = BuiltInRegistries.ITEM.getOptional(Identifier.parse(stop.filter().get(i))).map(ItemStack::new).orElse(ItemStack.EMPTY);
				g.item(item, left + x + 1, top + FILTER_Y + 1);
				if (hovered) {
					tip = item;
				}
			}
		}
		g.centeredText(font, Component.translatable("gui.copperworks.route.pick"), left + SIZE / 2, top + BAG_Y - 13, FAINT);
		for (int index = 0; index < 36; index++) {
			int x = SLOT_X + index % 9 * 18;
			int y = index < 9 ? HOTBAR_Y : BAG_Y + (index / 9 - 1) * 18;
			boolean hovered = bagSlot(mx, my) == index;
			slot(g, left + x, top + y, hovered);
			ItemStack item = minecraft.player.getInventory().getItem(index);
			if (!item.isEmpty()) {
				g.item(item, left + x + 1, top + y + 1);
				if (hovered) {
					tip = item;
				}
			}
		}
		if (!tip.isEmpty()) {
			g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
		}
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
	}

	@Override
	public void removed() {
		ClientPlayNetworking.send(new SaveRoutePayload(mainHand, stops));
		super.removed();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int left = left(), top = top();
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0, 0, SIZE, SIZE, 256, 256);
		double mx = mouseX - left, my = mouseY - top;
		if (editing >= 0) {
			g.centeredText(font, font.plainSubstrByWidth((editing + 1) + ". " + stops.get(editing).station(), 170), left + SIZE / 2, top + 7, TEXT);
			detail(g, left, top, mouseX, mouseY);
			g.centeredText(font, Component.translatable("gui.copperworks.route.back"), left + SAVE_X + SAVE_WIDTH / 2, top + SAVE_Y + 4,
					over(mx, my, SAVE_X, SAVE_Y, SAVE_WIDTH, SAVE_HEIGHT) ? 0xFFFFFFFF : 0xFFFFE0CC);
			return;
		}
		g.centeredText(font, title, left + SIZE / 2, top + 7, TEXT);
		if (stations.isEmpty()) {
			g.centeredText(font, Component.translatable("gui.copperworks.route.no_stations"), left + SIZE / 2, top + ROW_Y + 6, ACCENT);
			return;
		}
		for (int row = 0; row < RouteSheet.MAX_STOPS && row <= stops.size(); row++) {
			int y = ROW_Y + row * ROW_HEIGHT;
			if (row == stops.size()) {
				if (over(mx, my, 8, y, 184, 20)) {
					g.fill(left + 9, top + y + 1, left + 191, top + y + 19, HOVER);
				}
				g.centeredText(font, Component.translatable("gui.copperworks.route.add"), left + SIZE / 2, top + y + 6, FAINT);
				continue;
			}
			RouteSheet.Stop stop = stops.get(row);
			if (over(mx, my, 8, y, ACTION_X - 8, 20)) {
				g.fill(left + 9, top + y + 1, left + ACTION_X - 2, top + y + 19, HOVER);
			} else if (over(mx, my, ACTION_X, y, OPTIONS_X - ACTION_X, 20)) {
				g.fill(left + ACTION_X, top + y + 1, left + OPTIONS_X - 2, top + y + 19, HOVER);
			} else if (over(mx, my, OPTIONS_X, y, REMOVE_X - OPTIONS_X, 20)) {
				g.fill(left + OPTIONS_X, top + y + 1, left + REMOVE_X - 2, top + y + 19, HOVER);
			} else if (over(mx, my, REMOVE_X, y, 192 - REMOVE_X, 20)) {
				g.fill(left + REMOVE_X, top + y + 1, left + 191, top + y + 19, HOVER);
			}
			String name = (row + 1) + ". " + stop.station();
			g.text(font, font.plainSubstrByWidth(name, ACTION_X - 16), left + 13, top + y + 6,
					stations.contains(stop.station()) ? TEXT : FAINT, false);
			Component action = Component.translatable("gui.copperworks.route." + stop.what().name().toLowerCase(Locale.ROOT));
			g.centeredText(font, action, left + (ACTION_X + OPTIONS_X) / 2, top + y + 6, ACCENT);
			// El engranaje se enciende si la parada tiene filtro o una salida distinta de la normal.
			boolean custom = !stop.filter().isEmpty() || stop.leaves() != RouteSheet.When.DONE;
			g.centeredText(font, "≡", left + (OPTIONS_X + REMOVE_X) / 2, top + y + 6, custom ? ACCENT : FAINT);
			g.centeredText(font, "×", left + (REMOVE_X + 192) / 2, top + y + 6, FAINT);
		}
		g.centeredText(font, Component.translatable("gui.copperworks.route.save"), left + SAVE_X + SAVE_WIDTH / 2, top + SAVE_Y + 4,
				over(mx, my, SAVE_X, SAVE_Y, SAVE_WIDTH, SAVE_HEIGHT) ? 0xFFFFFFFF : 0xFFFFE0CC);
	}
}
